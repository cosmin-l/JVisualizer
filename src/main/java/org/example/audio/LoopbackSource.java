package org.example.audio;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_BYTE;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;
import static java.lang.foreign.ValueLayout.JAVA_SHORT;

/**
 * Captures whatever the default Windows playback device is playing, using WASAPI loopback
 * through the Foreign Function &amp; Memory API (no native libraries or "Stereo Mix" needed).
 * If the output device changes (e.g. headphones plugged in) capture reconnects automatically.
 */
public final class LoopbackSource extends AudioSource {
    private static final String CLSID_MMDEVICE_ENUMERATOR = "BCDE0395-E52F-467C-8E3D-C4579291692E";
    private static final String IID_IMMDEVICE_ENUMERATOR = "A95664D2-9614-4F35-A746-DE8DB63617E6";
    private static final String IID_IAUDIO_CLIENT = "1CB9AD4C-DBFA-4C32-B178-C2F568A703B2";
    private static final String IID_IAUDIO_CAPTURE_CLIENT = "C8ADBD64-E71E-48A0-A4DE-185C395CD317";
    private static final int CLSCTX_ALL = 0x17;
    private static final int E_RENDER = 0, E_MULTIMEDIA = 1;
    private static final int SHAREMODE_SHARED = 0, STREAMFLAGS_LOOPBACK = 0x00020000;
    private static final int BUFFERFLAGS_SILENT = 0x2;
    private static final int WAVE_FORMAT_IEEE_FLOAT = 3, WAVE_FORMAT_EXTENSIBLE = 0xFFFE;

    // COM vtable slots
    private static final int RELEASE = 2;
    private static final int ENUM_GET_DEFAULT_ENDPOINT = 4;
    private static final int DEVICE_ACTIVATE = 3;
    private static final int CLIENT_INITIALIZE = 3, CLIENT_GET_MIX_FORMAT = 8, CLIENT_START = 10, CLIENT_STOP = 11, CLIENT_GET_SERVICE = 14;
    private static final int CAPTURE_GET_BUFFER = 3, CAPTURE_RELEASE_BUFFER = 4, CAPTURE_GET_NEXT_PACKET_SIZE = 5;

    private static final Linker LINKER = Linker.nativeLinker();
    private static final Map<FunctionDescriptor, MethodHandle> HANDLES = new ConcurrentHashMap<>();

    private volatile boolean running;
    private volatile float rate = 48000f;
    private volatile String error;
    private Thread thread;

    public static boolean isSupported() {
        return System.getProperty("os.name", "").toLowerCase().contains("windows");
    }

    @Override
    public String name() {
        return "System audio (what you hear)";
    }

    @Override
    public float sampleRate() {
        return rate;
    }

    @Override
    public long position() {
        return buffer.written();
    }

    @Override
    public void start() throws Exception {
        if (!isSupported()) throw new UnsupportedOperationException("system audio capture is only implemented for Windows");
        CountDownLatch ready = new CountDownLatch(1);
        running = true;
        thread = new Thread(() -> run(ready), "audio-loopback");
        thread.setDaemon(true);
        thread.start();
        if (!ready.await(5, TimeUnit.SECONDS)) error = "timed out opening the output device";
        if (error != null) {
            running = false;
            throw new Exception(error);
        }
    }

    @Override
    public void stop() {
        running = false;
        if (thread != null) {
            try { thread.join(500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
    }

    // ------------------------------------------------------------------ capture thread

    private record Format(int channels, int bits, int blockAlign, boolean isFloat) {}

    private void run(CountDownLatch ready) {
        SymbolLookup ole32 = SymbolLookup.libraryLookup("ole32", Arena.global());
        boolean first = true;
        try {
            int hr = (int) handle(FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT))
                    .invokeExact(ole32.findOrThrow("CoInitializeEx"), MemorySegment.NULL, 0 /* MTA */);
            if (hr < 0) throw new IllegalStateException("CoInitializeEx failed " + hex(hr));
        } catch (Throwable t) {
            error = String.valueOf(t.getMessage());
            ready.countDown();
            return;
        }

        while (running) {
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment[] objects = new MemorySegment[4]; // enumerator, device, client, capture
                try {
                    Format fmt = open(arena, ole32, objects);
                    if (first) { first = false; ready.countDown(); }
                    capture(arena, objects[2], objects[3], fmt);
                } finally {
                    if (objects[2] != null) com(objects[2], CLIENT_STOP);
                    for (int i = objects.length - 1; i >= 0; i--) if (objects[i] != null) com(objects[i], RELEASE);
                }
            } catch (Throwable t) {
                if (first) {
                    error = String.valueOf(t.getMessage());
                    ready.countDown();
                    return;
                }
            }
            if (running) sleep(500); // device lost/changed: reconnect to the new default
        }
        try {
            handle(FunctionDescriptor.ofVoid()).invokeExact(ole32.findOrThrow("CoUninitialize"));
        } catch (Throwable ignored) {}
    }

    private Format open(Arena arena, SymbolLookup ole32, MemorySegment[] o) throws Throwable {
        MemorySegment pp = arena.allocate(ADDRESS);
        int hr = (int) handle(FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, ADDRESS, ADDRESS))
                .invokeExact(ole32.findOrThrow("CoCreateInstance"), guid(arena, CLSID_MMDEVICE_ENUMERATOR),
                        MemorySegment.NULL, CLSCTX_ALL, guid(arena, IID_IMMDEVICE_ENUMERATOR), pp);
        check(hr, "CoCreateInstance(MMDeviceEnumerator)");
        o[0] = deref(pp);

        check(com(o[0], ENUM_GET_DEFAULT_ENDPOINT, E_RENDER, E_MULTIMEDIA, pp), "no default output device");
        o[1] = deref(pp);

        check(com(o[1], DEVICE_ACTIVATE, guid(arena, IID_IAUDIO_CLIENT), CLSCTX_ALL, MemorySegment.NULL, pp), "IMMDevice.Activate");
        o[2] = deref(pp);

        check(com(o[2], CLIENT_GET_MIX_FORMAT, pp), "IAudioClient.GetMixFormat");
        MemorySegment wfx = deref(pp).reinterpret(40);
        Format fmt;
        try {
            int tag = Short.toUnsignedInt(wfx.get(JAVA_SHORT, 0));
            int channels = Short.toUnsignedInt(wfx.get(JAVA_SHORT, 2));
            rate = wfx.get(JAVA_INT, 4);
            int blockAlign = Short.toUnsignedInt(wfx.get(JAVA_SHORT, 12));
            int bits = Short.toUnsignedInt(wfx.get(JAVA_SHORT, 14));
            boolean isFloat = tag == WAVE_FORMAT_IEEE_FLOAT
                    || (tag == WAVE_FORMAT_EXTENSIBLE && wfx.get(JAVA_INT, 24) == WAVE_FORMAT_IEEE_FLOAT);
            fmt = new Format(channels, bits, blockAlign, isFloat);
            check(com(o[2], CLIENT_INITIALIZE, SHAREMODE_SHARED, STREAMFLAGS_LOOPBACK, 10_000_000L, 0L, wfx,
                    MemorySegment.NULL), "IAudioClient.Initialize(loopback)");
        } finally {
            handle(FunctionDescriptor.ofVoid(ADDRESS)).invokeExact(ole32.findOrThrow("CoTaskMemFree"), wfx);
        }

        check(com(o[2], CLIENT_GET_SERVICE, guid(arena, IID_IAUDIO_CAPTURE_CLIENT), pp), "IAudioClient.GetService");
        o[3] = deref(pp);
        check(com(o[2], CLIENT_START), "IAudioClient.Start");
        return fmt;
    }

    private void capture(Arena arena, MemorySegment client, MemorySegment cap, Format fmt) throws Throwable {
        MemorySegment pData = arena.allocate(ADDRESS), pFrames = arena.allocate(JAVA_INT),
                pFlags = arena.allocate(JAVA_INT), pPacket = arena.allocate(JAVA_INT);
        float[] mono = new float[4096];
        while (running) {
            if (com(cap, CAPTURE_GET_NEXT_PACKET_SIZE, pPacket) < 0) return;        // device invalidated
            if (pPacket.get(JAVA_INT, 0) == 0) { sleep(4); continue; }
            if (com(cap, CAPTURE_GET_BUFFER, pData, pFrames, pFlags, MemorySegment.NULL, MemorySegment.NULL) < 0) return;
            int frames = pFrames.get(JAVA_INT, 0);
            if (mono.length < frames) mono = new float[frames];
            if ((pFlags.get(JAVA_INT, 0) & BUFFERFLAGS_SILENT) != 0) {
                Arrays.fill(mono, 0, frames, 0f);
            } else {
                decode(deref(pData).reinterpret((long) frames * fmt.blockAlign()), frames, fmt, mono);
            }
            buffer.write(mono, frames);
            if (com(cap, CAPTURE_RELEASE_BUFFER, frames) < 0) return;
        }
    }

    private static void decode(MemorySegment data, int frames, Format fmt, float[] out) {
        int ch = fmt.channels(), bytes = fmt.bits() / 8;
        for (int f = 0; f < frames; f++) {
            float sum = 0;
            long base = (long) f * fmt.blockAlign();
            for (int c = 0; c < ch; c++) {
                long off = base + (long) c * bytes;
                sum += switch (bytes) {
                    case 4 -> fmt.isFloat() ? data.get(JAVA_FLOAT, off) : data.get(JAVA_INT, off) / 2147483648f;
                    case 2 -> data.get(JAVA_SHORT, off) / 32768f;
                    case 3 -> ((data.get(JAVA_BYTE, off + 2) << 16) | ((data.get(JAVA_BYTE, off + 1) & 0xFF) << 8)
                            | (data.get(JAVA_BYTE, off) & 0xFF)) / 8388608f;
                    default -> 0f;
                };
            }
            out[f] = sum / ch;
        }
    }

    // ------------------------------------------------------------------ COM helpers

    private static MethodHandle handle(FunctionDescriptor fd) {
        return HANDLES.computeIfAbsent(fd, LINKER::downcallHandle);
    }

    /** Calls vtable slot {@code index} of COM object {@code obj}; ints/longs/segments map to C int/int64/pointer. */
    private static int com(MemorySegment obj, int index, Object... args) throws Throwable {
        MemoryLayout[] layouts = new MemoryLayout[args.length + 1];
        Object[] full = new Object[args.length + 2];
        layouts[0] = ADDRESS;
        full[1] = obj;
        for (int i = 0; i < args.length; i++) {
            Object a = args[i];
            layouts[i + 1] = a instanceof Integer ? JAVA_INT : a instanceof Long ? JAVA_LONG : ADDRESS;
            full[i + 2] = a;
        }
        MemorySegment vtbl = obj.reinterpret(ADDRESS.byteSize()).get(ADDRESS, 0)
                .reinterpret(ADDRESS.byteSize() * (index + 1));
        full[0] = vtbl.getAtIndex(ADDRESS, index);
        return (int) handle(FunctionDescriptor.of(JAVA_INT, layouts)).invokeWithArguments(List.of(full));
    }

    private static MemorySegment deref(MemorySegment pp) {
        return pp.get(ADDRESS, 0);
    }

    private static MemorySegment guid(Arena arena, String s) {
        String[] p = s.split("-");
        MemorySegment g = arena.allocate(16, 4);
        g.set(JAVA_INT, 0, (int) Long.parseLong(p[0], 16));
        g.set(JAVA_SHORT, 4, (short) Integer.parseInt(p[1], 16));
        g.set(JAVA_SHORT, 6, (short) Integer.parseInt(p[2], 16));
        String tail = p[3] + p[4];
        for (int i = 0; i < 8; i++) g.set(JAVA_BYTE, 8 + i, (byte) Integer.parseInt(tail.substring(i * 2, i * 2 + 2), 16));
        return g;
    }

    private static void check(int hr, String what) {
        if (hr < 0) throw new IllegalStateException(what + " failed (" + hex(hr) + ")");
    }

    private static String hex(int hr) {
        return String.format("0x%08X", hr);
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
