package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Demoscene water ripples: beats drop stones, the treble makes it rain; the pool floor refracts. */
public final class RipplePool implements Visualizer {
    private final Random rnd = new Random();
    private BufferedImage img;
    private int[] pix, cur, prev, tex;
    private int rw, rh;
    private double rain;

    @Override
    public String name() {
        return "Ripple Pool";
    }

    private void alloc(int w, int h) {
        rw = Math.max(160, Math.min(420, w / 3));
        rh = Math.max(90, (int) ((long) rw * h / Math.max(1, w)));
        img = new BufferedImage(rw, rh, BufferedImage.TYPE_INT_RGB);
        pix = Viz.pixels(img);
        cur = new int[rw * rh];
        prev = new int[rw * rh];
        tex = new int[rw * rh];
        int tile = Math.max(14, rw / 10);
        for (int y = 0; y < rh; y++) {
            for (int x = 0; x < rw; x++) {
                float depth = y / (float) rh;
                int base = Viz.lerpRgb(0x1593A0, 0x08405E, depth * 0.8f + (float) (Math.sin(x * 0.05) * 0.05));
                // soft grout lines plus a faint caustic shimmer
                int gx = Math.min(x % tile, tile - x % tile), gy = Math.min(y % tile, tile - y % tile);
                float grout = Math.max(0, 1 - Math.min(gx, gy) / 2f);
                float caustic = (float) Math.pow(Math.abs(Math.sin(x * 0.11 + Math.sin(y * 0.07) * 2) * Math.sin(y * 0.09 + Math.sin(x * 0.05) * 2)), 6);
                int c = Viz.lerpRgb(base, 0x9FE7E4, grout * 0.25f);
                tex[y * rw + x] = Viz.lerpRgb(c, 0xE8FFFF, caustic * 0.25f);
            }
        }
    }

    private void drop(int x, int y, int radius, int amp) {
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (dx * dx + dy * dy > radius * radius) continue;
                int px = x + dx, py = y + dy;
                if (px > 0 && py > 0 && px < rw - 1 && py < rh - 1) cur[py * rw + px] -= amp;
            }
        }
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int nrw = Math.max(160, Math.min(420, w / 3));
        if (img == null || nrw != rw || Math.max(90, (int) ((long) nrw * h / Math.max(1, w))) != rh) alloc(w, h);

        if (f.beat) drop(rnd.nextInt(rw), rnd.nextInt(rh), 3 + (int) (f.bass * 4), (int) (700 + f.bass * 900));
        rain += f.dt * (f.treble * 45 + f.mid * 12);
        while (rain >= 1) {
            rain--;
            drop(rnd.nextInt(rw), rnd.nextInt(rh), 1, 180 + rnd.nextInt(200));
        }

        // wave equation step: prev becomes next, then swap
        for (int y = 1; y < rh - 1; y++) {
            for (int x = 1, i = y * rw + 1; x < rw - 1; x++, i++) {
                int v = ((cur[i - 1] + cur[i + 1] + cur[i - rw] + cur[i + rw]) >> 1) - prev[i];
                prev[i] = v - (v >> 5);
            }
        }
        int[] t = cur; cur = prev; prev = t;

        // refract the pool floor and add a specular highlight from the slope
        for (int y = 0; y < rh; y++) {
            for (int x = 0, i = y * rw; x < rw; x++, i++) {
                if (x == 0 || y == 0 || x == rw - 1 || y == rh - 1) { pix[i] = tex[i]; continue; }
                int dx = cur[i - 1] - cur[i + 1], dy = cur[i - rw] - cur[i + rw];
                int sx = Math.max(0, Math.min(rw - 1, x + (dx >> 5)));
                int sy = Math.max(0, Math.min(rh - 1, y + (dy >> 5)));
                int c = tex[sy * rw + sx];
                int light = (dx - dy) >> 3;
                int rr = clamp(((c >> 16) & 255) + light), gg = clamp(((c >> 8) & 255) + light), bb = clamp((c & 255) + light);
                pix[i] = (rr << 16) | (gg << 8) | bb;
            }
        }
        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : Math.min(v, 255);
    }
}
