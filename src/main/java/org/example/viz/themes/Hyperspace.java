package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Line2D;
import java.util.Random;

/** AVS-style starfield: warp speed follows the bass, each star glows with its own frequency band. */
public final class Hyperspace implements Visualizer {
    private static final int STARS = 1100;
    private final Random rnd = new Random();
    private final float[] x = new float[STARS], y = new float[STARS], z = new float[STARS];
    private final int[] band = new int[STARS];
    private double angle;

    public Hyperspace() {
        for (int i = 0; i < STARS; i++) spawn(i, rnd.nextFloat());
    }

    private void spawn(int i, float depth) {
        x[i] = rnd.nextFloat() * 2 - 1;
        y[i] = rnd.nextFloat() * 2 - 1;
        z[i] = 0.05f + depth * 0.95f;
        band[i] = rnd.nextInt(AudioFrame.BANDS);
    }

    @Override
    public String name() {
        return "Hyperspace";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        Viz.smooth(g);

        float cx = w / 2f, cy = h / 2f;
        float scale = Math.max(w, h) * 0.5f;

        float glowR = Math.min(w, h) * (0.12f + f.bass * 0.35f + f.beatPulse * 0.1f);
        g.setPaint(new RadialGradientPaint(cx, cy, Math.max(1, glowR), new float[]{0f, 1f},
                new Color[]{Viz.hsba(f.time * 0.03, 0.6, 1, 0.25 + f.bass * 0.5), new Color(0, 0, 0, 0)}));
        g.fillOval((int) (cx - glowR), (int) (cy - glowR), (int) (glowR * 2), (int) (glowR * 2));

        float speed = 0.12f + f.bass * 1.3f + f.beatPulse * 0.9f;
        angle += f.dt * (0.05 + f.mid * 0.5);
        float cs = (float) Math.cos(angle), sn = (float) Math.sin(angle);
        Line2D.Float line = new Line2D.Float();

        for (int i = 0; i < STARS; i++) {
            float zPrev = z[i];
            z[i] -= speed * f.dt;
            if (z[i] <= 0.02f) { spawn(i, 1f); continue; }

            float rx = x[i] * cs - y[i] * sn, ry = x[i] * sn + y[i] * cs;
            float sx = cx + rx / z[i] * scale, sy = cy + ry / z[i] * scale;
            if (sx < -50 || sy < -50 || sx > w + 50 || sy > h + 50) { spawn(i, 1f); continue; }
            float px = cx + rx / zPrev * scale, py = cy + ry / zPrev * scale;

            float near = 1 - z[i];
            float v = f.bands[band[i]];
            g.setColor(Viz.hsb(band[i] / (double) AudioFrame.BANDS * 0.8 + f.time * 0.02,
                    0.55 - v * 0.3, 0.25 + near * 0.5 + v * 0.5));
            g.setStroke(new BasicStroke(0.8f + near * 2.5f + v * 1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            line.setLine(px, py, sx, sy);
            g.draw(line);
        }
    }
}
