package org.example.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/** A source that generates/decodes PCM, plays it on the speakers and records it for analysis. */
public abstract class PlaybackSource extends AudioSource {
    private static final int CHUNK_FRAMES = 1024;

    private AudioFormat format;
    private volatile SourceDataLine line;
    private volatile boolean running, paused;
    private Thread thread;

    /** 16-bit signed little-endian PCM format to play. */
    protected abstract AudioFormat openFormat() throws Exception;

    /** Fills buf with whole frames; returns bytes written, or -1 at end of stream. */
    protected abstract int render(byte[] buf) throws Exception;

    /** Called at end of stream; default loops by doing nothing (generators never end). */
    protected void rewind() throws Exception {}

    protected void close() {}

    @Override
    public float sampleRate() {
        return format != null ? format.getSampleRate() : 44100f;
    }

    @Override
    public long position() {
        SourceDataLine l = line;
        return l == null ? 0 : l.getLongFramePosition();
    }

    @Override
    public void start() throws Exception {
        format = openFormat();
        SourceDataLine l = AudioSystem.getSourceDataLine(format);
        l.open(format, (int) (format.getSampleRate() / 8) * format.getFrameSize());
        l.start();
        line = l;
        running = true;
        thread = new Thread(this::loop, "audio-" + name());
        thread.setDaemon(true);
        thread.start();
    }

    private void loop() {
        int frameSize = format.getFrameSize();
        int channels = format.getChannels();
        byte[] buf = new byte[CHUNK_FRAMES * frameSize];
        float[] mono = new float[CHUNK_FRAMES];
        SourceDataLine l = line;
        boolean emptyPass = false;
        try {
            while (running) {
                if (paused) { Thread.sleep(20); continue; }
                int n = render(buf);
                if (n < 0) {
                    if (emptyPass) break;      // stream yields nothing even after rewinding
                    emptyPass = true;
                    rewind();
                    continue;
                }
                int frames = decode16(buf, n, channels, mono);
                if (frames == 0) continue;
                emptyPass = false;
                buffer.write(mono, frames);
                l.write(buf, 0, frames * frameSize);
            }
        } catch (InterruptedException ignored) {
        } catch (Exception e) {
            System.err.println("Audio error in " + name() + ": " + e);
        } finally {
            l.stop();
            l.close();
            close();
        }
    }

    @Override
    public void stop() {
        running = false;
        SourceDataLine l = line;
        if (l != null) l.flush();
        if (thread != null) {
            thread.interrupt();
            try { thread.join(500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
    }

    @Override
    public void setPaused(boolean p) {
        paused = p;
        SourceDataLine l = line;
        if (l == null) return;
        if (p) l.stop(); else l.start();
    }

    @Override
    public boolean isPaused() {
        return paused;
    }
}
