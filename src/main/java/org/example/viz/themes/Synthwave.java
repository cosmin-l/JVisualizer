package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Random;

/** Retro outrun landscape: striped sun, neon wireframe terrain built from scrolling spectrum history. */
public final class Synthwave implements Visualizer {
    private static final int ROWS = 34, COLS = 61;
    private static final double INTERVAL = 1 / 14.0, WORLD_W = 9, ROAD = 1.6;
    private static final Color SKY_TOP = new Color(0x0B0221), SKY_LOW = new Color(0x3A0B4F), GROUND = new Color(0x0D0221);
    private final float[][] hist = new float[ROWS][COLS];
    private final float[] starX = new float[140], starY = new float[140], starP = new float[140];
    private int head;
    private double acc;

    public Synthwave() {
        Random r = new Random(7);
        for (int i = 0; i < starX.length; i++) {
            starX[i] = r.nextFloat();
            starY[i] = r.nextFloat();
            starP[i] = r.nextFloat() * 6.28f;
        }
    }

    @Override
    public String name() {
        return "Synthwave";
    }

    private void push(AudioFrame f) {
        float[] row = hist[head];
        for (int c = 0; c < COLS; c++) {
            double x = Math.abs(c / (COLS - 1.0) * 2 - 1) * WORLD_W;
            if (x < ROAD) { row[c] = 0; continue; }
            double u = (x - ROAD) / (WORLD_W - ROAD);
            double rise = Viz.clamp((x - ROAD) / 1.2);
            row[c] = (float) (f.band(u * 0.9) * 1.7 * rise * (0.85 + 0.15 * Math.sin(c * 0.9 + head * 0.3)));
        }
        head = (head + 1) % ROWS;
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        acc += f.dt * (1 + f.bass * 0.8);
        while (acc >= INTERVAL) {
            acc -= INTERVAL;
            push(f);
        }
        Viz.smooth(g);
        float hz = h * 0.56f, cx = w / 2f;

        g.setPaint(new GradientPaint(0, 0, SKY_TOP, 0, hz, SKY_LOW));
        g.fillRect(0, 0, w, (int) hz + 1);
        for (int i = 0; i < starX.length; i++) {
            float tw = (float) (0.4 + 0.6 * Math.abs(Math.sin(f.time * 1.5 + starP[i])) * (0.6 + f.treble));
            g.setColor(new Color(1f, 1f, 1f, (float) Viz.clamp(tw * 0.8)));
            g.fillRect((int) (starX[i] * w), (int) (starY[i] * hz * 0.85), 2, 2);
        }

        // sun with horizontal cut-outs
        float sunR = Math.min(w, h) * 0.2f * (1 + f.bass * 0.08f + f.beatPulse * 0.05f);
        float sunCy = hz - sunR * 0.3f;
        Area sun = new Area(new Ellipse2D.Float(cx - sunR, sunCy - sunR, sunR * 2, sunR * 2));
        double scroll = (f.time * 0.25) % 1;
        for (int i = 0; i < 8; i++) {
            double p = (i + scroll) / 8;
            float y = (float) (sunCy + p * sunR);
            float th = (float) (sunR * 0.02 + p * sunR * 0.09);
            sun.subtract(new Area(new Rectangle2D.Float(cx - sunR, y, sunR * 2, th)));
        }
        g.setPaint(new GradientPaint(0, sunCy - sunR, new Color(0xFFE45E), 0, sunCy + sunR * 0.7f, new Color(0xFF2E88)));
        g.fill(sun);

        g.setColor(GROUND);
        g.fillRect(0, (int) hz, w, h - (int) hz);

        // terrain, far to near
        float fy = h - hz, fx = fy * 1.5f;
        float frac = (float) (acc / INTERVAL);
        BasicStroke stroke = new BasicStroke(1.4f);
        float[] px = new float[COLS], py = new float[COLS], nx = new float[COLS], ny = new float[COLS];
        boolean haveFar = false;
        for (int k = ROWS - 1; k >= 0; k--) {
            float z = 0.25f + (k + 1 - frac) * 0.45f;
            float[] row = hist[(head + k) % ROWS];
            for (int c = 0; c < COLS; c++) {
                double xw = (c / (COLS - 1.0) * 2 - 1) * WORLD_W;
                nx[c] = (float) (cx + xw / z * fx * 0.12);
                ny[c] = hz + (1f - row[c]) * fy * 0.45f / z;
            }
            Path2D.Float surf = new Path2D.Float();
            surf.moveTo(nx[0], ny[0]);
            for (int c = 1; c < COLS; c++) surf.lineTo(nx[c], ny[c]);
            Path2D.Float fill = new Path2D.Float(surf);
            fill.lineTo(nx[COLS - 1], h);
            fill.lineTo(nx[0], h);
            fill.closePath();
            g.setColor(GROUND);
            g.fill(fill);

            float fade = (float) Viz.clamp(1.15 - k / (double) ROWS);
            g.setStroke(stroke);
            g.setColor(Viz.hsba(0.83 + f.beatPulse * 0.05, 0.85, 1, fade));
            g.draw(surf);
            if (haveFar) {
                g.setColor(Viz.hsba(0.52, 0.8, 1, fade * 0.8));
                for (int c = 0; c < COLS; c++) g.drawLine((int) nx[c], (int) ny[c], (int) px[c], (int) py[c]);
            }
            float[] t;
            t = px; px = nx; nx = t;
            t = py; py = ny; ny = t;
            haveFar = true;
        }
        // horizon glow
        g.setPaint(new GradientPaint(0, hz - 2, Viz.hsba(0.88, 0.7, 1, 0.5 + f.bass * 0.4), 0, hz + 18, new Color(0, 0, 0, 0)));
        g.fillRect(0, (int) hz - 2, w, 20);
    }
}
