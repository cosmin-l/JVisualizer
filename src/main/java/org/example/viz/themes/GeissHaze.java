package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Homage to the Geiss plug-in: a single-channel intensity buffer is pushed through a precomputed
 * warp map every frame and shown through a slowly morphing palette. Beats switch the map.
 */
public final class GeissHaze implements Visualizer {
    private static final int[][] PALETTES = {
            Viz.gradient(256, 0x000000, 0x06104A, 0x1450C8, 0x40D0FF, 0xFFFFFF),
            Viz.gradient(256, 0x000000, 0x3A0630, 0xC01848, 0xFF9030, 0xFFFFD0),
            Viz.gradient(256, 0x000000, 0x04301C, 0x10904A, 0xA0F050, 0xFFFFE0),
            Viz.gradient(256, 0x000000, 0x200850, 0x8020D0, 0xFF60C0, 0xFFF0FF),
            Viz.gradient(256, 0x000000, 0x102838, 0x207880, 0xF0A040, 0xFFF8E0),
    };
    private static final int MAX = 255 << 8;

    private final Random rnd = new Random();
    private final int[] pal = new int[256];
    private BufferedImage img;
    private int[] pix, cur, prev, mapIdx, mapFrac;
    private int bw, bh, shape, palFrom, palTo = 1;
    private double mapTimer, palMix, orbit;

    @Override
    public String name() {
        return "Geiss Haze";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int nbw = Math.max(160, Math.min(720, w / 2));
        int nbh = Math.max(90, (int) ((long) nbw * h / Math.max(1, w)));
        if (img == null || nbw != bw || nbh != bh) {
            bw = nbw;
            bh = nbh;
            img = new BufferedImage(bw, bh, BufferedImage.TYPE_INT_RGB);
            pix = Viz.pixels(img);
            cur = new int[bw * bh];
            prev = new int[bw * bh];
            mapIdx = new int[bw * bh];
            mapFrac = new int[bw * bh];
            newMap();
        }
        mapTimer -= f.dt;
        if (mapTimer <= 0 || (f.beat && mapTimer < 6)) newMap();

        warp();
        drawWave(f);
        drawOrbiters(f);

        palMix += f.dt / 9;
        if (palMix >= 1) {
            palMix = 0;
            palFrom = palTo;
            palTo = (palTo + 1 + rnd.nextInt(PALETTES.length - 1)) % PALETTES.length;
        }
        for (int i = 0; i < 256; i++) pal[i] = Viz.lerpRgb(PALETTES[palFrom][i], PALETTES[palTo][i], (float) palMix);
        for (int i = 0; i < pix.length; i++) pix[i] = pal[cur[i] >> 8];
        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);
    }

    /** Builds a new motion field: for every pixel, where its colour comes from in the previous frame. */
    private void newMap() {
        mapTimer = 9 + rnd.nextDouble() * 5;
        shape = rnd.nextInt(3);
        int mode = rnd.nextInt(5);
        double dir = rnd.nextBoolean() ? 1 : -1, k = 3 + rnd.nextDouble() * 4, ph = rnd.nextDouble() * 6;
        int petals = 3 + rnd.nextInt(5);
        double half = bh / 2.0;
        IntStream.range(0, bh).parallel().forEach(y -> {
            for (int x = 0; x < bw; x++) {
                double dx = (x - bw / 2.0) / half, dy = (y - half) / half, r = Math.hypot(dx, dy);
                double z = 0.978, a = 0, ox = 0, oy = 0;
                switch (mode) {
                    case 0 -> { z += 0.016 * Math.sin(r * k + ph); a = 0.018; }
                    case 1 -> a = 0.028 * Math.cos(r * k + ph);
                    case 2 -> { z = 0.99 - 0.022 * r; a = 0.022 / (0.4 + r); }
                    case 3 -> { z += 0.016 * Math.sin(petals * Math.atan2(dy, dx) + r * 2); a = 0.008; }
                    default -> { ox = 0.012 * Math.sin(dy * k + ph); oy = 0.012 * Math.sin(dx * k); }
                }
                a *= dir;
                double cs = Math.cos(a) * z, sn = Math.sin(a) * z;
                double sx = (dx * cs - dy * sn + ox) * half + bw / 2.0;
                double sy = (dx * sn + dy * cs + oy) * half + half;
                sx = Math.max(0, Math.min(bw - 1.01, sx));
                sy = Math.max(0, Math.min(bh - 1.01, sy));
                int ix = (int) sx, iy = (int) sy, i = y * bw + x;
                mapIdx[i] = iy * bw + ix;
                mapFrac[i] = ((int) ((sx - ix) * 128) << 8) | (int) ((sy - iy) * 128);
            }
        });
    }

    private void warp() {
        int[] t = prev;
        prev = cur;
        cur = t;
        for (int i = 0; i < cur.length; i++) {
            int s = mapIdx[i], fx = mapFrac[i] >> 8, fy = mapFrac[i] & 255;
            int top = prev[s] * (128 - fx) + prev[s + 1] * fx >> 7;
            int bot = prev[s + bw] * (128 - fx) + prev[s + bw + 1] * fx >> 7;
            int v = top * (128 - fy) + bot * fy >> 7;
            cur[i] = Math.max(0, (v * 249 >> 8) - 40);
        }
    }

    private void drawWave(AudioFrame f) {
        int pts = 400;
        float s = Math.min(bw, bh), power = (60 + 130 * f.level) * (shape == 2 ? 0.6f : 1);
        float px = 0, py = 0;
        for (int i = 0; i <= pts; i++) {
            float v = f.wave[shape == 2 ? i : (i % pts) * 4];
            float x, y;
            if (shape == 0) {
                x = i * (bw - 1f) / pts;
                y = bh / 2f - v * bh * 0.28f;
            } else if (shape == 1) {
                // fade the wave in and out at the seam so the ring closes smoothly
                float r = s * (0.22f + 0.05f * f.bass + v * 0.12f * (float) Math.sin(Math.PI * (i % pts) / pts));
                double a = i * 2 * Math.PI / pts;
                x = bw / 2f + r * (float) Math.cos(a);
                y = bh / 2f + r * (float) Math.sin(a);
            } else {
                x = bw / 2f + v * s * 0.42f;
                y = bh / 2f + f.wave[i + 90] * s * 0.42f;
            }
            if (i > 0) line(px, py, x, y, power);
            px = x;
            py = y;
        }
    }

    private void drawOrbiters(AudioFrame f) {
        orbit += f.dt * (0.6 + f.mid * 2);
        for (int i = 0; i < 6; i++) {
            float v = f.band((i + 0.5) / 6);
            double a = orbit * (1 + i * 0.13) + i * 1.7;
            double x = bw / 2.0 + Math.cos(a) * bh * (0.12 + 0.05 * i), y = bh / 2.0 + Math.sin(a * 1.31) * bh * (0.12 + 0.05 * i);
            int r = 1 + (int) (v * bh * 0.018);
            for (int yy = -r; yy <= r; yy++)
                for (int xx = -r; xx <= r; xx++)
                    if (xx * xx + yy * yy <= r * r) add((int) x + xx, (int) y + yy, v * 150);
        }
    }

    private void line(float x0, float y0, float x1, float y1, float v) {
        int n = Math.max(1, (int) Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))));
        for (int i = 0; i < n; i++) {
            int x = (int) (x0 + (x1 - x0) * i / n), y = (int) (y0 + (y1 - y0) * i / n);
            add(x, y, v);
            add(x, y + 1, v * 0.5f);
        }
    }

    private void add(int x, int y, float v) {
        if (x < 0 || y < 0 || x >= bw || y >= bh) return;
        int i = y * bw + x;
        cur[i] = Math.min(MAX, cur[i] + (int) (v * 256));
    }
}
