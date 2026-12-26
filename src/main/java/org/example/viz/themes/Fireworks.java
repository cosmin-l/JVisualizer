package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Beats launch firework bursts; a spectral fountain sprays sparks from the bottom edge. */
public final class Fireworks implements Visualizer {
    private static final int MAX = 5000;
    private final float[] x = new float[MAX], y = new float[MAX], vx = new float[MAX], vy = new float[MAX];
    private final float[] life = new float[MAX], maxLife = new float[MAX], size = new float[MAX];
    private final int[] rgb = new int[MAX];
    private final Random rnd = new Random();
    private BufferedImage trail;
    private int n;
    private double sinceBurst;

    @Override
    public String name() {
        return "Fireworks";
    }

    private void add(float px, float py, float pvx, float pvy, float l, float s, int color) {
        if (n >= MAX) return;
        x[n] = px; y[n] = py; vx[n] = pvx; vy[n] = pvy;
        life[n] = maxLife[n] = l;
        size[n] = s;
        rgb[n] = color;
        n++;
    }

    private void burst(int w, int h, AudioFrame f) {
        sinceBurst = 0;
        float bx = w * (0.15f + rnd.nextFloat() * 0.7f), by = h * (0.12f + rnd.nextFloat() * 0.4f);
        int count = 70 + (int) (f.bass * 140);
        float hue = rnd.nextFloat(), speed = Math.min(w, h) * (0.25f + rnd.nextFloat() * 0.3f + f.bass * 0.35f);
        boolean ring = rnd.nextInt(4) == 0;
        for (int i = 0; i < count; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            float sp = speed * (ring ? 0.95f + rnd.nextFloat() * 0.1f : (float) Math.sqrt(rnd.nextFloat()));
            int c = Color.HSBtoRGB(hue + rnd.nextFloat() * 0.08f, 0.55f + rnd.nextFloat() * 0.4f, 1f);
            add(bx, by, (float) Math.cos(a) * sp, (float) Math.sin(a) * sp, 1.1f + rnd.nextFloat() * 1.1f, 2 + rnd.nextFloat() * 2, c);
        }
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        trail = Viz.ensure(trail, w, h);
        Viz.fade(Viz.pixels(trail), 214);

        sinceBurst += f.dt;
        if (f.beat || (sinceBurst > 1.6 && f.level > 0.05)) burst(w, h, f);

        int sparks = (int) (f.treble * 10 + f.mid * 6);
        for (int i = 0; i < sparks; i++) {
            float u = rnd.nextFloat();
            float v = f.band(u);
            int c = Color.HSBtoRGB(0.65f - u * 0.65f, 0.7f, 1f);
            add(u * w, h + 2, (rnd.nextFloat() - 0.5f) * w * 0.05f, -h * (0.35f + v * 1.1f) * (0.8f + rnd.nextFloat() * 0.4f),
                    0.8f + rnd.nextFloat() * 0.6f, 1.5f + v * 2, c);
        }

        float grav = h * 0.45f, drag = (float) Math.pow(0.35, f.dt);
        Graphics2D tg = trail.createGraphics();
        for (int i = 0; i < n; i++) {
            life[i] -= f.dt;
            if (life[i] <= 0 || y[i] > h + 20) {           // swap-remove
                n--;
                x[i] = x[n]; y[i] = y[n]; vx[i] = vx[n]; vy[i] = vy[n];
                life[i] = life[n]; maxLife[i] = maxLife[n]; size[i] = size[n]; rgb[i] = rgb[n];
                i--;
                continue;
            }
            vx[i] *= drag;
            vy[i] = vy[i] * drag + grav * f.dt;
            x[i] += vx[i] * f.dt;
            y[i] += vy[i] * f.dt;
            float a = life[i] / maxLife[i];
            int alpha = (int) (255 * Math.min(1, a * 1.5f));
            tg.setColor(new Color((rgb[i] & 0xFFFFFF) | (alpha << 24), true));
            int s = Math.max(1, (int) (size[i] * (0.5f + a * 0.5f)));
            tg.fillRect((int) x[i], (int) y[i], s, s);
        }
        tg.dispose();
        g.drawImage(trail, 0, 0, null);
    }
}
