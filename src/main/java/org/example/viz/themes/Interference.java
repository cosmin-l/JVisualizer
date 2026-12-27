package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Homage to the AVS "Interferences": two drifting ring patterns beat against each other, beats split the RGB channels. */
public final class Interference implements Visualizer {
    private static final int LUT = 1024;
    private final int[] ring = new int[LUT];
    private final int[] glow = new int[1024];                 // brightness by distance from a centre
    private BufferedImage img;
    private double phase, split, spin;

    public Interference() {
        for (int i = 0; i < LUT; i++) {
            double s = Math.sin(i * 2 * Math.PI / LUT);
            ring[i] = (int) (127 * Math.tanh(s * 2.2) / Math.tanh(2.2));   // nearly square, but anti-aliased
        }
    }

    @Override
    public String name() {
        return "Interference";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int bw = Math.max(160, Math.min(640, w / 2)), bh = Math.max(90, (int) ((long) bw * h / Math.max(1, w)));
        img = Viz.ensure(img, bw, bh);
        int[] pix = Viz.pixels(img);

        phase += f.dt * (0.5 + f.bass * 2.5);
        spin += f.dt * (0.4 + f.mid * 1.5);
        split += ((0.012 + f.beatPulse * 0.07 + f.treble * 0.02) - split) * Math.min(1, f.dt * 12);
        double freq = 9 + 2.5 * Math.sin(f.time * 0.21);      // rings per half-height
        for (int i = 0; i < glow.length; i++)
            glow[i] = (int) (45 + 235 * f.band(i / (double) glow.length));

        float half = bh / 2f;
        float[] ax = new float[3], ay = new float[3], bx = new float[3], by = new float[3];
        double t = f.time;
        for (int c = 0; c < 3; c++) {
            double o = spin + c * 2 * Math.PI / 3, ox = Math.cos(o) * split, oy = Math.sin(o) * split;
            ax[c] = (float) (0.75 * Math.sin(t * 0.43) + ox);
            ay[c] = (float) (0.5 * Math.cos(t * 0.57) + oy);
            bx[c] = (float) (0.75 * Math.sin(t * 0.37 + 2.4) - ox);
            by[c] = (float) (0.5 * Math.cos(t * 0.49 + 1.1) - oy);
        }
        float k = (float) (freq * LUT);
        int ph = (int) (phase * LUT);
        for (int y = 0, i = 0; y < bh; y++) {
            float py = (y - half) / half;
            for (int x = 0; x < bw; x++, i++) {
                float px = (x - bw / 2f) / half;
                int rgb = 0;
                for (int c = 0; c < 3; c++) {
                    float dx = px - ax[c], dy = py - ay[c], ex = px - bx[c], ey = py - by[c];
                    float d1 = (float) Math.sqrt(dx * dx + dy * dy), d2 = (float) Math.sqrt(ex * ex + ey * ey);
                    int m = ring[(int) (d1 * k) - ph & LUT - 1] * ring[(int) (d2 * k) - ph & LUT - 1];
                    int v = (m >> 7) + 127;                    // product of the two patterns, 0..254
                    int l = glow[Math.min(1023, (int) (Math.min(d1, d2) * 800))];
                    rgb = rgb << 8 | Math.min(255, v * l >> 8);
                }
                pix[i] = rgb;
            }
        }
        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);
    }
}
