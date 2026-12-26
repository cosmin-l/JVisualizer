package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.image.BufferedImage;
import java.util.Random;

/** A tilted spiral galaxy: spin follows the bass, stars glow with the band matching their distance from the core. */
public final class Galaxy implements Visualizer {
    private static final int N = 4500, ARMS = 3;
    private final float[] r = new float[N], a0 = new float[N], hue = new float[N], sat = new float[N];
    private final int[] band = new int[N];
    private BufferedImage trail;
    private double spin;

    public Galaxy() {
        Random rnd = new Random(3);
        for (int i = 0; i < N; i++) {
            float rr = (float) (Math.pow(rnd.nextDouble(), 1.6) * 0.95 + 0.02);
            int arm = i % ARMS;
            r[i] = rr;
            a0[i] = (float) (arm * 2 * Math.PI / ARMS + rr * 4.5 + rnd.nextGaussian() * 0.32 * (1.1 - rr * 0.5));
            band[i] = Math.min(AudioFrame.BANDS - 1, (int) (rr * AudioFrame.BANDS));
            if (rr < 0.15) { hue[i] = 0.1f; sat[i] = 0.35f; }
            else if (rnd.nextFloat() < 0.08) { hue[i] = 0.93f; sat[i] = 0.55f; }
            else { hue[i] = 0.58f + (rnd.nextFloat() - 0.5f) * 0.1f; sat[i] = 0.2f + rnd.nextFloat() * 0.3f; }
        }
    }

    @Override
    public String name() {
        return "Galaxy";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        trail = Viz.ensure(trail, w, h);
        Viz.fade(Viz.pixels(trail), 175);
        Graphics2D tg = trail.createGraphics();

        spin += f.dt * (0.12 + f.bass * 0.7 + f.beatPulse * 0.4);
        float cx = w / 2f, cy = h / 2f;
        float sx = Math.min(w * 0.42f, h * 0.78f) * (1 + f.beatPulse * 0.04f), sy = sx * 0.5f;
        double tilt = -0.35, ct = Math.cos(tilt), st = Math.sin(tilt);

        for (int i = 0; i < N; i++) {
            double ang = a0[i] + spin + 0.25 * Math.sin(spin * 0.5 + r[i] * 3) * (1 - r[i]);
            double px = Math.cos(ang) * r[i] * sx, py = Math.sin(ang) * r[i] * sy;
            int x = (int) (cx + px * ct - py * st), y = (int) (cy + px * st + py * ct);
            float v = f.bands[band[i]];
            tg.setColor(Viz.hsb(hue[i], sat[i], 0.5 + v * 0.5 + f.beatPulse * 0.15));
            int s = v > 0.4f ? 2 : 1;
            tg.fillRect(x, y, s, s);
        }
        tg.dispose();
        g.drawImage(trail, 0, 0, null);

        // core glow drawn on top each frame (not into the trail, so it never saturates)
        float glowR = sx * (0.2f + f.bass * 0.12f);
        Viz.smooth(g);
        g.setPaint(new RadialGradientPaint(cx, cy, glowR, new float[]{0f, 0.35f, 1f}, new Color[]{
                new Color(1f, 0.92f, 0.75f, Math.min(1f, 0.55f + f.beatPulse * 0.3f)),
                new Color(1f, 0.75f, 0.45f, 0.18f + f.bass * 0.15f), new Color(1f, 0.6f, 0.3f, 0f)}));
        g.fillOval((int) (cx - glowR), (int) (cy - glowR), (int) (glowR * 2), (int) (glowR * 2));
    }
}
