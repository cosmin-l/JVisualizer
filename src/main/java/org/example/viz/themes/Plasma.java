package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Classic demoscene plasma: summed sine fields with palette cycling driven by the bass. */
public final class Plasma implements Visualizer {
    private static final int LUT = 1024, MASK = LUT - 1;
    private static final float[] SIN = new float[LUT];

    static {
        for (int i = 0; i < LUT; i++) SIN[i] = (float) Math.sin(i * 2 * Math.PI / LUT);
    }

    private final int[] pal = new int[256];
    private BufferedImage img;
    private int[] pix;
    private float[] dist, colT = new float[0], rowT = new float[0], diagT = new float[0];
    private int pw, ph;
    private double shift, hue;

    @Override
    public String name() {
        return "Plasma";
    }

    private static int idx(double cycles) {
        return (int) (cycles * LUT) & MASK;
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int npw = Math.max(120, Math.min(420, w / 4));
        int nph = Math.max(68, (int) ((long) npw * h / Math.max(1, w)));
        if (img == null || npw != pw || nph != ph) {
            pw = npw;
            ph = nph;
            img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
            pix = Viz.pixels(img);
            dist = new float[pw * ph];
            for (int y = 0; y < ph; y++)
                for (int x = 0; x < pw; x++)
                    dist[y * pw + x] = (float) (Math.hypot(x - pw / 2.0, y - ph / 2.0) / pw);
            colT = new float[pw];
            rowT = new float[ph];
            diagT = new float[pw + ph];
        }

        double t = f.time;
        hue += f.dt * (0.02 + f.mid * 0.12);
        shift += f.dt * (25 + f.bass * 260 + f.beatPulse * 140);
        double glow = 0.65 + f.level * 0.5;
        for (int i = 0; i < 256; i++) {
            double p = i / 256.0;
            double s = 0.5 + 0.5 * Math.sin(p * Math.PI * 4);
            pal[i] = Color.HSBtoRGB((float) (hue + 0.22 * Math.sin(p * Math.PI * 2)), 0.8f,
                    (float) Math.min(1, 0.12 + 0.88 * s * glow));
        }

        double k1 = 1.5 + f.treble * 1.5, k2 = 1.2 + f.mid * 1.2, k3 = 1.0, k4 = 4 + f.bass * 8;
        for (int x = 0; x < pw; x++) colT[x] = SIN[idx(x * k1 / pw + t * 0.11)];
        for (int y = 0; y < ph; y++) rowT[y] = SIN[idx(y * k2 / ph + t * 0.14)];
        for (int d = 0; d < pw + ph; d++) diagT[d] = SIN[idx(d * k3 / pw - t * 0.09)];
        int sh = (int) shift;
        for (int y = 0; y < ph; y++) {
            int row = y * pw;
            float ry = rowT[y];
            for (int x = 0; x < pw; x++) {
                float v = colT[x] + ry + diagT[x + y] + SIN[idx(dist[row + x] * k4 - t * 0.3)];
                pix[row + x] = pal[((int) ((v + 4) * 32) + sh) & 255];
            }
        }
        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);
    }
}
