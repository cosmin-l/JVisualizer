package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.util.Random;

/** Stacked spectrum history as a ridgeline plot (in the spirit of the famous pulsar-plot album cover). */
public final class Ridgelines implements Visualizer {
    private static final int LINES = 56, PTS = 120;
    private static final double INTERVAL = 1 / 22.0;
    private final float[][] hist = new float[LINES][PTS];
    private final Random rnd = new Random();
    private int head;
    private double acc;

    @Override
    public String name() {
        return "Ridgelines";
    }

    private void push(AudioFrame f) {
        float[] row = hist[head];
        for (int p = 0; p < PTS; p++) {
            double x = p / (PTS - 1.0);
            double env = Math.exp(-Math.pow((x - 0.5) / 0.16, 2));          // peaks only in the middle
            double u = Viz.clamp((x - 0.28) / 0.44);
            row[p] = (float) Math.max(0, f.band(u) * env * 1.1 + rnd.nextGaussian() * 0.012 * (0.3 + env));
        }
        head = (head + 1) % LINES;
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        acc += f.dt;
        while (acc >= INTERVAL) {
            acc -= INTERVAL;
            push(f);
        }
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        Viz.smooth(g);

        float left = w * 0.22f, right = w * 0.78f;
        float top = h * 0.14f, bottom = h * 0.92f;
        float spacing = (bottom - top) / LINES, amp = spacing * 9;
        float frac = (float) (acc / INTERVAL);
        BasicStroke stroke = new BasicStroke(Math.max(1.2f, h / 500f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        g.setStroke(stroke);

        for (int j = 0; j < LINES; j++) {                 // oldest (top) to newest (bottom, in front)
            float[] row = hist[(head + j) % LINES];
            float base = top + (j + 1 - frac) * spacing;
            Path2D.Float curve = new Path2D.Float();
            for (int p = 0; p < PTS; p++) {
                float x = left + (right - left) * p / (PTS - 1f);
                float y = base - row[p] * amp;
                if (p == 0) curve.moveTo(x, y); else curve.lineTo(x, y);
            }
            Path2D.Float area = new Path2D.Float(curve);
            area.lineTo(right, base + spacing);
            area.lineTo(left, base + spacing);
            area.closePath();
            g.setColor(Color.BLACK);
            g.fill(area);
            float alpha = Math.min(1f, (j + 1 - frac) / 6f);   // fade in at the top
            g.setColor(new Color(1f, 1f, 1f, Math.max(0f, alpha) * 0.92f));
            g.draw(curve);
        }
    }
}
