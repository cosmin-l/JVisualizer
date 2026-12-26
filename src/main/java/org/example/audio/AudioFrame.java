package org.example.audio;

/** Snapshot of the analysed audio for one rendered frame. All levels are 0..1. */
public final class AudioFrame {
    public static final int BANDS = 64;

    /** Most recent samples (auto-gained), oldest first, -1..1. */
    public final float[] wave;
    /** Smoothed log-spaced bands, low to high frequency. */
    public final float[] bands = new float[BANDS];
    /** Per-FFT-bin normalized magnitude (unsmoothed). */
    public final float[] spectrum;
    public final int fftSize;
    public float sampleRate = 44100f;

    public float bass, mid, treble, level;
    /** True only on the frame a beat was detected. */
    public boolean beat;
    /** 1 on a beat, decaying toward 0. */
    public float beatPulse;
    /** Seconds since last frame / since start. */
    public float dt;
    public double time;

    AudioFrame(int fftSize) {
        this.fftSize = fftSize;
        wave = new float[fftSize];
        spectrum = new float[fftSize / 2];
    }

    /** Spectrum magnitude at a frequency, linearly interpolated between bins. */
    public float spectrumAt(double hz) {
        double bin = hz * fftSize / sampleRate;
        int i = (int) bin;
        if (i < 0) return 0;
        if (i >= spectrum.length - 1) return spectrum[spectrum.length - 1];
        double fr = bin - i;
        return (float) (spectrum[i] * (1 - fr) + spectrum[i + 1] * fr);
    }

    /** Band value at position u in 0..1 (0 = lowest band), interpolated. */
    public float band(double u) {
        double p = Math.max(0, Math.min(1, u)) * (BANDS - 1);
        int i = (int) p;
        int j = Math.min(i + 1, BANDS - 1);
        double fr = p - i;
        return (float) (bands[i] * (1 - fr) + bands[j] * fr);
    }
}
