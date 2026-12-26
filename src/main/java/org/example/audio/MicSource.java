package org.example.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.TargetDataLine;

/** Captures the default recording device (microphone, line-in or "Stereo Mix"). */
public final class MicSource extends AudioSource {
    private static final float SR = 44100f;
    private volatile TargetDataLine line;
    private volatile boolean running;
    private Thread thread;

    @Override
    public String name() {
        return "Line-in / Microphone";
    }

    @Override
    public float sampleRate() {
        return SR;
    }

    @Override
    public long position() {
        return buffer.written();
    }

    @Override
    public void start() throws Exception {
        AudioFormat format = new AudioFormat(SR, 16, 1, true, false);
        TargetDataLine l = AudioSystem.getTargetDataLine(format);
        l.open(format, 4096);
        l.start();
        line = l;
        running = true;
        thread = new Thread(() -> {
            byte[] buf = new byte[1024];
            float[] mono = new float[512];
            while (running) {
                int n = l.read(buf, 0, buf.length);
                if (n > 0) buffer.write(mono, decode16(buf, n, 1, mono));
            }
            l.stop();
            l.close();
        }, "audio-mic");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void stop() {
        running = false;
        TargetDataLine l = line;
        if (l != null) l.flush();
        if (thread != null) {
            try { thread.join(500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
    }
}
