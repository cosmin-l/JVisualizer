package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Green CRT radar: the sweep paints a polar spectrogram (bass at the centre, treble at the rim). */
public final class Radar implements Visualizer {
    private static final Color GRID = new Color(60, 255, 120, 55);
    private final Random rnd = new Random();
    private BufferedImage trail;
    private double angle;

    @Override
    public String name() {
        return "Radar";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        trail = Viz.ensure(trail, w, h);
        Viz.fade(Viz.pixels(trail), 238);
        float cx = w / 2f, cy = h / 2f, R = Math.min(w, h) * 0.46f;
        double last = angle;
        angle += f.dt * (1.6 + f.bass * 2.5);

        Graphics2D tg = trail.createGraphics();
        Viz.smooth(tg);
        double start = -Math.toDegrees(last), extent = -Math.toDegrees(angle - last) - 0.6;
        float ring = R * 0.92f / AudioFrame.BANDS;
        tg.setStroke(new BasicStroke(ring + 0.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        for (int b = 0; b < AudioFrame.BANDS; b++) {
            float v = f.bands[b];
            if (v < 0.06f) continue;
            float rm = R * 0.08f + (b + 0.5f) * ring;
            tg.setColor(Viz.hsb(0.36 - v * 0.2, 0.9, 0.2 + v * 0.8));
            tg.draw(new Arc2D.Double(cx - rm, cy - rm, rm * 2, rm * 2, start, extent, Arc2D.OPEN));
        }
        if (f.beat) {                       // contact!
            double a = rnd.nextDouble() * Math.PI * 2, d = R * (0.2 + rnd.nextDouble() * 0.7);
            float s = R * 0.04f;
            tg.setColor(new Color(220, 255, 220));
            tg.fill(new Ellipse2D.Double(cx + Math.cos(a) * d - s / 2, cy + Math.sin(a) * d - s / 2, s, s));
        }
        tg.dispose();

        g.setColor(new Color(0x010A04));
        g.fillRect(0, 0, w, h);
        g.drawImage(trail, 0, 0, null);
        Viz.smooth(g);

        // sweep beam with an afterglow wedge
        for (int j = 24; j >= 0; j--) {
            double a = angle - j * 0.018;
            g.setColor(new Color(90, 255, 140, j == 0 ? 220 : (int) (60 * (1 - j / 25.0))));
            g.setStroke(new BasicStroke(j == 0 ? 2f : 3f));
            g.draw(new Line2D.Double(cx, cy, cx + Math.cos(a) * R, cy + Math.sin(a) * R));
        }

        // graticule
        g.setStroke(new BasicStroke(1f));
        g.setColor(GRID);
        for (int k = 1; k <= 4; k++) {
            float rr = R * k / 4f;
            g.draw(new Ellipse2D.Float(cx - rr, cy - rr, rr * 2, rr * 2));
        }
        g.draw(new Line2D.Float(cx - R, cy, cx + R, cy));
        g.draw(new Line2D.Float(cx, cy - R, cx, cy + R));
        for (int deg = 0; deg < 360; deg += 10) {
            double a = Math.toRadians(deg);
            float len = deg % 30 == 0 ? R * 0.05f : R * 0.025f;
            g.draw(new Line2D.Double(cx + Math.cos(a) * R, cy + Math.sin(a) * R,
                    cx + Math.cos(a) * (R - len), cy + Math.sin(a) * (R - len)));
        }
        g.setStroke(new BasicStroke(3f));
        g.setColor(new Color(60, 255, 120, 120));
        g.draw(new Ellipse2D.Float(cx - R, cy - R, R * 2, R * 2));
    }
}
