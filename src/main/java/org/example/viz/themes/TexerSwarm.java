package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Homage to the AVS "Texer": hundreds of additive glow sprites strung along a morphing 3D knot. */
public final class TexerSwarm implements Visualizer {
    private static final int COUNT = 320, KERNEL = 64;
    private static final int[][] KNOTS = {{2, 3, 5}, {3, 4, 7}, {1, 3, 4}, {3, 5, 2}, {2, 5, 3}};
    private final float[] kernel = new float[KERNEL * KERNEL];
    private BufferedImage img;
    private double rx, ry, flow, morph = 1;
    private int from, to = 1;

    public TexerSwarm() {
        for (int y = 0; y < KERNEL; y++) {
            for (int x = 0; x < KERNEL; x++) {
                double d = Math.hypot(x - KERNEL / 2.0 + 0.5, y - KERNEL / 2.0 + 0.5) / (KERNEL / 2.0);
                double soft = Math.max(0, 1 - d);
                kernel[y * KERNEL + x] = (float) (soft * soft * 0.45 + Math.pow(soft, 7) * 1.4);
            }
        }
    }

    @Override
    public String name() {
        return "Texer Swarm";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int bw = Math.max(160, Math.min(960, w / 2)), bh = Math.max(90, (int) ((long) bw * h / Math.max(1, w)));
        img = Viz.ensure(img, bw, bh);
        int[] pix = Viz.pixels(img);
        Viz.fade(pix, 190);

        rx += f.dt * (0.2 + f.mid * 0.5);
        ry += f.dt * (0.3 + f.treble * 0.6);
        flow += f.dt * (0.05 + f.bass * 0.25);
        morph += f.dt / 2.5;
        if (morph > 4) {                                       // hold a shape for a while, then blend to the next
            morph = 0;
            from = to;
            to = (to + 1) % KNOTS.length;
        }
        double m = Viz.clamp(morph);
        m = m * m * (3 - 2 * m);
        double cx = Math.cos(rx), sx = Math.sin(rx), cy = Math.cos(ry), sy = Math.sin(ry);
        double scale = Math.min(bw * 0.6, bh) * (0.29 + f.beatPulse * 0.04);

        for (int i = 0; i < COUNT; i++) {
            double u = i / (double) COUNT, a = (u + flow * 0.1) * 2 * Math.PI;
            float v = f.band(1 - Math.abs(2 * u - 1));
            double[] p = knot(KNOTS[from], a), q = knot(KNOTS[to], a);
            double k = 1 + v * 0.3;
            double x = (p[0] + (q[0] - p[0]) * m) * k, y = (p[1] + (q[1] - p[1]) * m) * k, z = (p[2] + (q[2] - p[2]) * m) * k;
            double x1 = x * cy + z * sy, z1 = z * cy - x * sy;
            double y1 = y * cx - z1 * sx, z2 = y * sx + z1 * cx;
            double persp = 3 / (3 + z2);
            double size = bh * (0.022 + v * 0.075) * persp;
            int rgb = Color.HSBtoRGB((float) (u + f.time * 0.05), 0.75f, 1f);
            splat(pix, bw, bh, bw / 2.0 + x1 * persp * scale, bh / 2.0 + y1 * persp * scale, size, rgb,
                    (float) ((0.16 + v * 0.5) * Math.min(1.2, persp)));
        }
        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);
    }

    private static double[] knot(int[] k, double a) {
        return new double[]{Math.sin(a * k[0]) + 0.25 * Math.sin(a * k[2]), Math.cos(a * k[1]), Math.sin(a * k[2])};
    }

    /** Adds one scaled glow sprite, saturating each channel. */
    private void splat(int[] pix, int bw, int bh, double cx, double cy, double r, int rgb, float gain) {
        int x0 = Math.max(0, (int) (cx - r)), x1 = Math.min(bw - 1, (int) (cx + r));
        int y0 = Math.max(0, (int) (cy - r)), y1 = Math.min(bh - 1, (int) (cy + r));
        double step = KERNEL / (2 * r);
        float cr = (rgb >> 16 & 255) * gain, cg = (rgb >> 8 & 255) * gain, cb = (rgb & 255) * gain;
        for (int y = y0; y <= y1; y++) {
            int ky = (int) ((y - cy + r) * step);
            if (ky < 0 || ky >= KERNEL) continue;
            for (int x = x0; x <= x1; x++) {
                int kx = (int) ((x - cx + r) * step);
                if (kx < 0 || kx >= KERNEL) continue;
                float k = kernel[ky * KERNEL + kx];
                int i = y * bw + x, p = pix[i];
                pix[i] = Math.min(255, (p >> 16 & 255) + (int) (cr * k)) << 16
                        | Math.min(255, (p >> 8 & 255) + (int) (cg * k)) << 8
                        | Math.min(255, (p & 255) + (int) (cb * k));
            }
        }
    }
}
