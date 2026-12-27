package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.stream.IntStream;

/** MilkDrop-style fractal: a Julia set whose constant is pushed around by the music. */
public final class JuliaMorph implements Visualizer {
    private static final int ITER = 56, PAL = 1024;
    private final int[] pal = new int[PAL];
    private final int[] light = new int[ITER + 1];
    private BufferedImage img;
    private double angle = 1.9, rot, scroll, push;

    @Override
    public String name() {
        return "Julia Morph";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int bw = Math.max(160, Math.min(640, w / 2)), bh = Math.max(90, (int) ((long) bw * h / Math.max(1, w)));
        img = Viz.ensure(img, bw, bh);
        int[] pix = Viz.pixels(img);

        angle += f.dt * (0.07 + f.mid * 0.16);
        rot += f.dt * (0.05 + f.treble * 0.3);
        scroll += f.dt * (40 + f.bass * 260);
        push += (f.bass * 0.035 + f.beatPulse * 0.02 - push) * Math.min(1, f.dt * 8);
        for (int i = 0; i < PAL; i++) {
            double u = i / (double) PAL;
            pal[i] = Color.HSBtoRGB((float) (f.time * 0.03 + 0.22 * Math.sin(u * 2 * Math.PI)), 0.8f,
                    (float) (0.62 + 0.38 * Math.cos(u * 4 * Math.PI)));
        }
        // Outer colour bands follow the bass, the fine detail near the set follows the treble.
        for (int i = 0; i <= ITER; i++) light[i] = (int) (256 * Math.min(1, 0.06 + i / 22.0 + f.band(i / 30.0) * 0.4));

        // Just outside the main cardioid: the most detailed region of the parameter plane.
        double m = 1.03 + push;
        double cr = m * (Math.cos(angle) / 2 - Math.cos(2 * angle) / 4);
        double ci = m * (Math.sin(angle) / 2 - Math.sin(2 * angle) / 4);
        double view = (1.25 + 0.2 * Math.sin(f.time * 0.23) - f.beatPulse * 0.06) / (bh / 2.0);
        double cs = Math.cos(rot) * view, sn = Math.sin(rot) * view;

        // z -> z^2 + c is symmetric about the origin, so half the image is enough.
        int total = bw * bh;
        IntStream.range(0, (bh + 1) / 2).parallel().forEach(y -> {
            double dy = y - (bh - 1) / 2.0;
            for (int x = 0; x < bw; x++) {
                double dx = x - (bw - 1) / 2.0;
                int p = colour(dx * cs - dy * sn, dx * sn + dy * cs, cr, ci);
                int i = y * bw + x;
                pix[i] = p;
                pix[total - 1 - i] = p;
            }
        });
        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);
    }

    private int colour(double x, double y, double cr, double ci) {
        double trap = 1e9, xx = x * x, yy = y * y;
        int n = 0;
        while (n < ITER && xx + yy < 64) {
            y = 2 * x * y + ci;
            x = xx - yy + cr;
            xx = x * x;
            yy = y * y;
            trap = Math.min(trap, xx + yy);
            n++;
        }
        double mu;
        int l;
        if (n == ITER) {                                       // inside: colour by closest approach to 0
            mu = Math.sqrt(trap) * 14;
            l = 150;
        } else {
            mu = n + 1 - Math.log(Math.log(xx + yy) / 2 / Math.log(2)) / Math.log(2);
            double q = Math.max(0, Math.min(ITER - 1, mu));    // interpolate to avoid visible steps
            int k = (int) q;
            l = (int) (light[k] + (light[k + 1] - light[k]) * (q - k));
        }
        int p = pal[(int) (mu * 42 - scroll) & PAL - 1];
        return (((p & 0xFF00FF) * l >>> 8) & 0xFF00FF) | (((p & 0xFF00) * l >>> 8) & 0xFF00);
    }
}
