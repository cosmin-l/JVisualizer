package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Random;

/** Northern lights: shimmering curtains whose height follows the spectrum, over a mountain skyline. */
public final class Aurora implements Visualizer {
    private static final int LAYERS = 3;
    private final float[] starX = new float[160], starY = new float[160], starP = new float[160];
    private final float[] ridgeBack = new float[200], ridgeFront = new float[200];
    private BufferedImage img;
    private int[] pix;
    private float[] r = new float[0], gr = new float[0], b = new float[0];
    private int aw, ah;

    public Aurora() {
        Random rnd = new Random(11);
        for (int i = 0; i < starX.length; i++) {
            starX[i] = rnd.nextFloat();
            starY[i] = rnd.nextFloat() * 0.75f;
            starP[i] = rnd.nextFloat() * 6.28f;
        }
        ridge(ridgeBack, rnd);
        ridge(ridgeFront, rnd);
    }

    private static void ridge(float[] out, Random rnd) {
        double[] ph = {rnd.nextDouble() * 6, rnd.nextDouble() * 6, rnd.nextDouble() * 6};
        for (int i = 0; i < out.length; i++) {
            double x = i / (double) out.length;
            out[i] = (float) (0.5 + 0.3 * Math.sin(x * 7 + ph[0]) + 0.15 * Math.sin(x * 19 + ph[1])
                    + 0.07 * Math.sin(x * 47 + ph[2]) + rnd.nextGaussian() * 0.015);
        }
    }

    @Override
    public String name() {
        return "Aurora";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int naw = Math.max(160, Math.min(480, w / 3));
        int nah = Math.max(90, (int) ((long) naw * h / Math.max(1, w)));
        if (img == null || naw != aw || nah != ah) {
            aw = naw;
            ah = nah;
            img = new BufferedImage(aw, ah, BufferedImage.TYPE_INT_ARGB);
            pix = Viz.pixels(img);
            r = new float[aw * ah];
            gr = new float[aw * ah];
            b = new float[aw * ah];
        }
        Arrays.fill(r, 0);
        Arrays.fill(gr, 0);
        Arrays.fill(b, 0);

        double t = f.time;
        for (int layer = 0; layer < LAYERS; layer++) {
            double phase = layer * 1.7;
            float strength = layer == 0 ? 1f : 0.65f;
            for (int x = 0; x < aw; x++) {
                double xf = x / (double) aw;
                double u = Math.abs(Math.sin(xf * Math.PI * (1.1 + layer * 0.35) + layer + t * 0.05));
                float band = f.band(u);
                double base = ah * (0.45 + 0.08 * Math.sin(xf * 5 + t * 0.25 + phase)
                        + 0.04 * Math.sin(xf * 13 - t * 0.6 + phase * 2) + layer * 0.05);
                double height = ah * (0.1 + band * 0.5 + f.beatPulse * 0.05)
                        * (0.65 + 0.35 * Math.sin(xf * 45 + t * 2.5 + phase));
                double top = base - height;
                float amp = strength * (0.5f + band * 0.7f);
                int y0 = Math.max(0, (int) top), y1 = Math.min(ah - 1, (int) base + 4);
                for (int y = y0; y <= y1; y++) {
                    double tt = (y - top) / height;
                    double a = y > base ? (1 - (y - base) / 4.0) : Math.pow(Math.max(0, tt), 1.6);
                    a *= amp;
                    double c = Math.pow(Viz.clamp(tt), 0.7);            // magenta at the top, green at the base
                    int i = y * aw + x;
                    r[i] += (float) (a * (0.75 - 0.5 * c));
                    gr[i] += (float) (a * (0.25 + 0.75 * c));
                    b[i] += (float) (a * (1.0 - 0.45 * c));
                }
            }
        }
        for (int i = 0; i < pix.length; i++) {
            float m = Math.max(r[i], Math.max(gr[i], b[i]));
            if (m < 0.004f) { pix[i] = 0; continue; }
            float a = Math.min(1f, m);
            pix[i] = ((int) (a * 255) << 24) | ((int) (r[i] / m * 255) << 16) | ((int) (gr[i] / m * 255) << 8) | (int) (b[i] / m * 255);
        }

        g.setPaint(new GradientPaint(0, 0, new Color(0x020617), 0, h * 0.8f, new Color(0x0D2240)));
        g.fillRect(0, 0, w, h);
        for (int i = 0; i < starX.length; i++) {
            float tw = (float) (0.35 + 0.65 * Math.abs(Math.sin(t * 1.3 + starP[i])));
            g.setColor(new Color(1f, 1f, 1f, tw * 0.8f));
            g.fillRect((int) (starX[i] * w), (int) (starY[i] * h), 2, 2);
        }
        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);

        Viz.smooth(g);
        mountains(g, w, h, ridgeBack, 0.8f, 0.14f, new Color(0x0A1326));
        mountains(g, w, h, ridgeFront, 0.9f, 0.1f, new Color(0x03060D));
    }

    private static void mountains(Graphics2D g, int w, int h, float[] ridge, float base, float amp, Color c) {
        Path2D.Float p = new Path2D.Float();
        p.moveTo(0, h);
        for (int i = 0; i < ridge.length; i++) p.lineTo(i * w / (ridge.length - 1f), h * (base - ridge[i] * amp));
        p.lineTo(w, h);
        p.closePath();
        g.setColor(c);
        g.fill(p);
    }
}
