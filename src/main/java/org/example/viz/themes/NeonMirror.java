package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** Modern rounded neon bars with glow, floating peak dots and a mirror reflection. */
public final class NeonMirror implements Visualizer {
    private static final int N = 48;
    private final float[] cur = new float[N], peak = new float[N];

    @Override
    public String name() {
        return "Neon Mirror";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        g.setPaint(new RadialGradientPaint(w / 2f, h * 0.55f, Math.max(w, h) * 0.7f, new float[]{0f, 1f},
                new Color[]{new Color(0x1A1033), new Color(0x05040A)}));
        g.fillRect(0, 0, w, h);
        Viz.smooth(g);

        float[] v = Viz.resample(f.bands, N);
        float k = Math.min(1f, f.dt * 18);
        float mid = h * 0.58f, maxH = h * 0.44f, slot = w * 0.92f / N, bw = slot * 0.62f, x0 = w * 0.04f;
        for (int i = 0; i < N; i++) {
            cur[i] += (v[i] - cur[i]) * k;
            peak[i] = Math.max(cur[i], peak[i] - f.dt * 0.3f);
            float hgt = Math.max(bw, cur[i] * maxH);
            float x = x0 + i * slot + (slot - bw) / 2;
            double hue = 0.5 + i / (double) N * 0.45 + f.time * 0.02;

            float gl = bw * 0.4f;
            g.setColor(Viz.hsba(hue, 0.7, 1, 0.12 + cur[i] * 0.25));
            g.fill(new RoundRectangle2D.Float(x - gl, mid - hgt - gl, bw + gl * 2, hgt + gl, bw * 1.6f, bw * 1.6f));
            g.setPaint(new GradientPaint(0, mid - hgt, Viz.hsb(hue, 0.6, 1), 0, mid, Viz.hsb(hue, 0.95, 0.45)));
            g.fill(new RoundRectangle2D.Float(x, mid - hgt, bw, hgt, bw, bw));
            g.setPaint(new GradientPaint(0, mid + 3, Viz.hsba(hue, 0.9, 0.7, 0.35), 0, mid + 3 + hgt * 0.5f,
                    Viz.hsba(hue, 0.9, 0.7, 0)));
            g.fill(new RoundRectangle2D.Float(x, mid + 3, bw, hgt * 0.5f, bw, bw));

            float d = bw * 0.7f, py = mid - peak[i] * maxH - bw * 1.1f;
            g.setColor(new Color(1f, 1f, 1f, 0.85f));
            g.fill(new Ellipse2D.Float(x + (bw - d) / 2, py, d, d));
        }
        g.setColor(new Color(255, 255, 255, 50));
        g.fillRect(0, (int) mid + 1, w, 1);
    }
}
