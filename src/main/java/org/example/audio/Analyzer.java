package org.example.audio;

import java.util.Arrays;

/** Turns the raw samples of an {@link AudioSource} into an {@link AudioFrame} once per rendered frame. */
public final class Analyzer {
    private static final int N = 2048;
    private static final double MIN_HZ = 35, MAX_HZ = 16000;

    private final FFT fft = new FFT(N);
    private final float[] window = new float[N];
    private final float[] samples = new float[N];
    private final float[] re = new float[N], im = new float[N];
    private final float[] rawBands = new float[AudioFrame.BANDS];
    private final double[] bandCenter = new double[AudioFrame.BANDS];
    private final AudioFrame frame = new AudioFrame(N);

    private float[] tilt = new float[0];
    private float tiltRate = -1;
    private float agcPeak = 0.3f;
    private final float[] beatHistory = new float[48];
    private int beatIdx;
    private double lastBeat = -10;
    private long lastPos = -1;
    private double stillTime;

    public Analyzer() {
        for (int i = 0; i < N; i++) window[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (N - 1)));
    }

    public AudioFrame update(AudioSource src, float dt) {
        AudioFrame f = frame;
        f.dt = dt;
        f.time += dt;

        boolean live = false;
        if (src != null) {
            f.sampleRate = src.sampleRate();
            long pos = src.position();
            if (pos != lastPos) { lastPos = pos; stillTime = 0; } else stillTime += dt;
            if (stillTime < 0.15) {           // paused/stalled source -> treat as silence
                src.buffer().read(pos, samples);
                live = true;
            }
        }
        if (!live) Arrays.fill(samples, 0f);

        // Automatic gain so quiet inputs (microphones) still move the visuals.
        float peak = 0;
        for (float s : samples) peak = Math.max(peak, Math.abs(s));
        agcPeak = Math.max(Math.max(peak, agcPeak * (float) Math.pow(0.996, dt * 60)), 0.08f);
        float gain = Math.min(8f, Math.max(1f, 0.8f / agcPeak));

        double sum2 = 0;
        for (int i = 0; i < N; i++) {
            float s = Math.max(-1f, Math.min(1f, samples[i] * gain));
            f.wave[i] = s;
            sum2 += s * s;
            re[i] = s * window[i];
            im[i] = 0;
        }
        f.level = (float) Math.min(1, Math.sqrt(sum2 / N) * 2.5);

        fft.transform(re, im);
        ensureTilt(f.sampleRate);
        float norm = 4f / N;                  // 2/N for one-sided, /0.5 for the Hann window's gain
        double beatEnergy = 0;
        int beatLo = (int) (40 * N / f.sampleRate), beatHi = (int) Math.ceil(160 * N / f.sampleRate);
        for (int k = 0; k < N / 2; k++) {
            float mag = (float) Math.sqrt(re[k] * re[k] + im[k] * im[k]) * norm;
            if (k >= beatLo && k <= beatHi) beatEnergy += mag * mag;
            double db = 20 * Math.log10(mag + 1e-9) + tilt[k];
            f.spectrum[k] = (float) Math.max(0, Math.min(1, (db + 64) / 60));
        }

        computeBands(f);
        float attack = (float) (1 - Math.exp(-dt * 35)), release = (float) (1 - Math.exp(-dt * 9));
        float bass = 0, mid = 0, treble = 0;
        int nb = 0, nm = 0, nt = 0;
        for (int b = 0; b < AudioFrame.BANDS; b++) {
            float cur = f.bands[b], target = rawBands[b];
            f.bands[b] = cur + (target - cur) * (target > cur ? attack : release);
            double hz = bandCenter[b];
            if (hz < 250) { bass += f.bands[b]; nb++; }
            else if (hz < 4000) { mid += f.bands[b]; nm++; }
            else { treble += f.bands[b]; nt++; }
        }
        f.bass = nb > 0 ? bass / nb : 0;
        f.mid = nm > 0 ? mid / nm : 0;
        f.treble = nt > 0 ? treble / nt : 0;

        detectBeat(f, (float) beatEnergy);
        return f;
    }

    private void ensureTilt(float sr) {
        if (sr == tiltRate) return;
        tiltRate = sr;
        tilt = new float[N / 2];
        // Music falls off ~3 dB/octave; compensate a bit so highs are visible.
        for (int k = 0; k < N / 2; k++) {
            double hz = Math.max(60, k * sr / N);
            tilt[k] = (float) (2.0 * Math.log(hz / 500.0) / Math.log(2));
        }
        double maxHz = Math.min(MAX_HZ, sr * 0.48);
        for (int b = 0; b < AudioFrame.BANDS; b++)
            bandCenter[b] = MIN_HZ * Math.pow(maxHz / MIN_HZ, (b + 0.5) / AudioFrame.BANDS);
    }

    private void computeBands(AudioFrame f) {
        double maxHz = Math.min(MAX_HZ, f.sampleRate * 0.48);
        double binHz = f.sampleRate / N;
        for (int b = 0; b < AudioFrame.BANDS; b++) {
            double lo = MIN_HZ * Math.pow(maxHz / MIN_HZ, (double) b / AudioFrame.BANDS);
            double hi = MIN_HZ * Math.pow(maxHz / MIN_HZ, (double) (b + 1) / AudioFrame.BANDS);
            int k0 = (int) Math.ceil(lo / binHz), k1 = (int) Math.floor(hi / binHz);
            float v;
            if (k1 < k0) {
                v = f.spectrumAt(bandCenter[b]);
            } else {
                v = 0;
                for (int k = k0; k <= k1 && k < f.spectrum.length; k++) v = Math.max(v, f.spectrum[k]);
            }
            rawBands[b] = v;
        }
    }

    private void detectBeat(AudioFrame f, float energy) {
        float avg = 0;
        for (float e : beatHistory) avg += e;
        avg /= beatHistory.length;
        beatHistory[beatIdx] = energy;
        beatIdx = (beatIdx + 1) % beatHistory.length;

        f.beat = energy > avg * 1.45f && energy > 0.002f && f.time - lastBeat > 0.28;
        if (f.beat) {
            lastBeat = f.time;
            f.beatPulse = 1f;
        } else {
            f.beatPulse = Math.max(0f, f.beatPulse - f.dt * 3.5f);
        }
    }
}
