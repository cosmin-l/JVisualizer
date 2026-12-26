package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Metaballs: seven lava blobs drift and swell, each driven by its own slice of the spectrum. */
public final class LavaLamp implements Visualizer {
    private static final int BLOBS = 7, EDGE = 110;
    private final int[] pal = new int[256];
    private final float[] bx = new float[BLOBS], by = new float[BLOBS], br2 = new float[BLOBS];
    private BufferedImage img;
    private int[] pix;
    private int fw, fh;

    @Override
    public String name() {
        return "Lava Lamp";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int nfw = Math.max(120, Math.min(320, w / 4));
        int nfh = Math.max(68, (int) ((long) nfw * h / Math.max(1, w)));
        if (img == null || nfw != fw || nfh != fh) {
            fw = nfw;
            fh = nfh;
            img = new BufferedImage(fw, fh, BufferedImage.TYPE_INT_RGB);
            pix = Viz.pixels(img);
        }

        double t = f.time;
        float hue = (float) (0.07 * Math.sin(t * 0.03) - 0.02);            // sways red <-> magenta <-> orange
        int bg = Color.HSBtoRGB(hue + 0.78f, 0.7f, 0.12f), glow = Color.HSBtoRGB(hue + 0.97f, 0.85f, 0.55f);
        int edge = Color.HSBtoRGB(hue + 1.0f, 0.9f, 0.95f), core = Color.HSBtoRGB(hue + 0.11f, 0.45f, 1f);
        for (int i = 0; i < 256; i++) {
            if (i < EDGE - 8) pal[i] = Viz.lerpRgb(bg, glow, (float) Math.pow(i / (double) EDGE, 3) * 0.6f);
            else if (i < EDGE) pal[i] = Viz.lerpRgb(Viz.lerpRgb(bg, glow, 0.5f), edge, (i - (EDGE - 8)) / 8f); // soft rim
            else pal[i] = Viz.lerpRgb(edge, core, (float) Math.pow((i - EDGE) / (255.0 - EDGE), 0.6));
        }

        int per = AudioFrame.BANDS / BLOBS;
        float s = Math.min(fw, fh);
        for (int k = 0; k < BLOBS; k++) {
            float v = 0;
            for (int j = 0; j < per; j++) v += f.bands[k * per + j];
            v /= per;
            bx[k] = (float) (fw * (0.5 + 0.38 * Math.sin(t * (0.11 + k * 0.023) + k * 1.3)));
            by[k] = (float) (fh * (0.5 + 0.42 * Math.sin(t * (0.07 + k * 0.019) + k * 2.1)));
            float rad = s * (0.07f + v * 0.13f + f.beatPulse * 0.015f);
            br2[k] = rad * rad;
        }

        for (int y = 0; y < fh; y++) {
            for (int x = 0; x < fw; x++) {
                float sum = 0;
                for (int k = 0; k < BLOBS; k++) {
                    float dx = x - bx[k], dy = y - by[k];
                    sum += br2[k] / (dx * dx + dy * dy + 1f);
                }
                pix[y * fw + x] = pal[Math.min(255, (int) (sum * EDGE))];
            }
        }
        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);
    }
}
