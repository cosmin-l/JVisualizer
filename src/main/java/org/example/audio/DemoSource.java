package org.example.audio;

import javax.sound.sampled.AudioFormat;

/** A tiny procedural techno loop so the visualizer has something to show with no files. */
public final class DemoSource extends PlaybackSource {
    private static final float SR = 44100f;
    private static final double BPM = 124;
    private static final double TWO_PI = Math.PI * 2;
    private static final int[] ROOTS = {45, 41, 48, 43};                    // A, F, C, G
    private static final int[][] CHORDS = {{0, 3, 7}, {0, 4, 7}, {0, 4, 7}, {0, 4, 7}};
    private static final int[] BASS = {0, 0, 12, 0, 0, 12, 0, 7};            // per eighth note

    private final double samplesPerStep = SR * 60 / BPM / 4;                  // 16th notes
    private final float[] delay = new float[(int) SR * 2];
    private final int delayLen = (int) (samplesPerStep * 3);
    private final double[] padPh = new double[3], padHz = new double[3];

    private long n;
    private int lastStep = -1, dIdx, seed = 0x2545F491;
    private double kT = 9, sT = 9, hT = 9, bT = 9, aT = 9;
    private double kPh, bPh, aPh, lp, hPrev;
    private double bHz = 55, aHz = 440;
    private boolean hOpen, drums = true;

    @Override
    public String name() {
        return "Demo synth (built-in)";
    }

    @Override
    protected AudioFormat openFormat() {
        return new AudioFormat(SR, 16, 1, true, false);
    }

    @Override
    protected int render(byte[] buf) {
        int frames = buf.length / 2;
        for (int i = 0; i < frames; i++) {
            int v = (int) (next() * 32767);
            buf[2 * i] = (byte) v;
            buf[2 * i + 1] = (byte) (v >> 8);
        }
        return frames * 2;
    }

    private static double midi(int note) {
        return 440 * Math.pow(2, (note - 69) / 12.0);
    }

    private double noise() {
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return seed / (double) Integer.MAX_VALUE;
    }

    private void trigger(int step) {
        int s = step % 16, bar = (step / 16) % 4;
        int section = (step / 64) % 4;
        drums = !(section == 3 && bar < 3);                // breakdown every 16 bars
        int root = ROOTS[bar];
        int[] chord = CHORDS[bar];

        if (drums && s % 4 == 0) { kT = 0; kPh = 0; }
        if (drums && (s == 4 || s == 12)) sT = 0;
        if (drums || s % 2 == 0) { hT = 0; hOpen = s % 4 == 2; }
        if (s % 2 == 0) { bT = 0; bHz = midi(root - 12 + BASS[(s / 2) % 8]); }
        aT = 0;
        aHz = midi(root + 12 + chord[s % 3] + ((s / 3) % 2) * 12);
        if (s == 0) for (int k = 0; k < 3; k++) padHz[k] = midi(root + 12 + chord[k]);
    }

    private float next() {
        int step = (int) (n / samplesPerStep);
        if (step != lastStep) { lastStep = step; trigger(step); }
        double dt = 1 / SR;

        double kick = 0;
        if (kT < 1) {
            kPh += TWO_PI * (45 + 160 * Math.exp(-kT * 40)) * dt;
            kick = Math.sin(kPh) * Math.exp(-kT * 6.5);
        }
        double snare = 0;
        if (sT < 0.5) snare = (noise() * 0.7 + Math.sin(TWO_PI * 185 * sT) * 0.5) * Math.exp(-sT * 16);
        double hat = 0;
        if (hT < 0.5) {
            double nz = noise();
            hat = (nz - hPrev) * Math.exp(-hT * (hOpen ? 10 : 55)) * 0.2;
            hPrev = nz;
        }

        bPh += bHz * dt;
        bPh -= Math.floor(bPh);
        lp += ((2 * bPh - 1) - lp) * (0.04 + 0.25 * Math.exp(-bT * 9));
        double bass = lp * Math.exp(-bT * 2.5) * 0.55;

        aPh += aHz * dt;
        aPh -= Math.floor(aPh);
        double tri = 1 - 4 * Math.abs(aPh - 0.5);
        double arp = (tri * 0.7 + Math.sin(TWO_PI * aPh * 2) * 0.3) * Math.exp(-aT * 7) * 0.2;

        double pad = 0;
        for (int k = 0; k < 3; k++) {
            padPh[k] += padHz[k] * dt;
            padPh[k] -= Math.floor(padPh[k]);
            pad += Math.sin(TWO_PI * padPh[k]) + 0.3 * Math.sin(2 * TWO_PI * padPh[k]);
        }
        pad *= 0.035;

        float echo = delay[(dIdx - delayLen + delay.length) % delay.length];
        delay[dIdx] = (float) (arp + echo * 0.4);
        dIdx = (dIdx + 1) % delay.length;

        double duck = drums ? 1 - 0.7 * Math.exp(-kT * 8) : 1;
        double mix = kick * 0.9 + snare * 0.35 + hat + (bass + pad + arp + echo * 0.5) * duck;

        kT += dt; sT += dt; hT += dt; bT += dt; aT += dt;
        n++;
        return (float) (Math.tanh(mix * 1.1) * 0.7);
    }
}
