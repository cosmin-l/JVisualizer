package org.example.audio;

/** Something that produces audio samples into a {@link SampleBuffer}. */
public abstract class AudioSource {
    protected final SampleBuffer buffer = new SampleBuffer(1 << 16);

    public abstract String name();

    public abstract float sampleRate();

    /** Frame number currently being heard (or captured), used as the analysis window end. */
    public abstract long position();

    public abstract void start() throws Exception;

    public abstract void stop();

    public void setPaused(boolean paused) {}

    public boolean isPaused() { return false; }

    public SampleBuffer buffer() { return buffer; }

    /** Decodes 16-bit signed little-endian PCM into mono floats; returns frame count. */
    static int decode16(byte[] buf, int bytes, int channels, float[] out) {
        int frameSize = channels * 2;
        int frames = Math.min(bytes / frameSize, out.length);
        for (int f = 0, o = 0; f < frames; f++) {
            float sum = 0;
            for (int c = 0; c < channels; c++, o += 2) {
                sum += (short) ((buf[o + 1] << 8) | (buf[o] & 0xFF)) / 32768f;
            }
            out[f] = sum / channels;
        }
        return frames;
    }
}
