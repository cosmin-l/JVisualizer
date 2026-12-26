package org.example.audio;

/**
 * Thread-safe ring buffer of mono samples, indexed by absolute frame number.
 * The audio thread writes; the render thread reads the window that ends at the
 * frame currently coming out of the speakers, which keeps visuals in sync.
 */
public final class SampleBuffer {
    private final float[] data;
    private final int mask;
    private long written;

    public SampleBuffer(int sizePowerOfTwo) {
        if (Integer.bitCount(sizePowerOfTwo) != 1) throw new IllegalArgumentException("size must be a power of two");
        data = new float[sizePowerOfTwo];
        mask = sizePowerOfTwo - 1;
    }

    public synchronized void write(float[] src, int n) {
        for (int i = 0; i < n; i++) {
            data[(int) (written & mask)] = src[i];
            written++;
        }
    }

    public synchronized long written() {
        return written;
    }

    /** Fills dst with the dst.length samples that end at endPos (exclusive). */
    public synchronized void read(long endPos, float[] dst) {
        long end = Math.min(endPos, written);
        long start = end - dst.length;
        long oldest = written - data.length;
        for (int i = 0; i < dst.length; i++) {
            long p = start + i;
            dst[i] = (p < 0 || p < oldest) ? 0f : data[(int) (p & mask)];
        }
    }
}
