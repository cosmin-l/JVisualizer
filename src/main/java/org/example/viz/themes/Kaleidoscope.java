package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Spectrum and waveform shapes mirrored into a rotating 8-fold kaleidoscope; beats drop glowing gems. */
public final class Kaleidoscope implements Visualizer {
    private static final int SEG = 8;
    private final Random rnd = new Random();
    private final List<float[]> gems = new ArrayList<>(); // r, angle, size, hue, life
    private BufferedImage trail;
    private double rot, hue;

    @Override
    public String name() {
        return "Kaleidoscope";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        trail = Viz.ensure(trail, w, h);
        Viz.fade(Viz.pixels(trail), 205);
        Graphics2D tg = trail.createGraphics();
        Viz.smooth(tg);
        tg.translate(w / 2.0, h / 2.0);
        rot += f.dt * (0.12 + f.mid * 0.6);
        hue += f.dt * (0.03 + f.treble * 0.15);
        tg.rotate(rot);
        float R = (float) Math.hypot(w, h) / 2;

        // spectrum ray (filled) and waveform ray
        Path2D.Float spec = new Path2D.Float();
        float r0 = R * 0.04f;
        spec.moveTo(r0, 0);
        for (int i = 0; i < 48; i++) {
            float u = i / 47f;
            spec.lineTo(r0 + u * R * 0.9f, f.band(u) * R * 0.22f);
        }
        spec.lineTo(r0 + R * 0.9f, 0);
        spec.closePath();
        Path2D.Float wave = new Path2D.Float();
        for (int i = 0; i < 64; i++) {
            float u = i / 63f;
            float x = u * R * 0.75f, y = R * 0.11f + f.wave[i * 6] * R * 0.1f;
            if (i == 0) wave.moveTo(x, y); else wave.lineTo(x, y);
        }

        if (f.beat) {
            for (int i = 0; i < 3; i++)
                gems.add(new float[]{R * (0.08f + rnd.nextFloat() * 0.3f), (float) (rnd.nextFloat() * Math.PI / SEG),
                        3 + rnd.nextFloat() * 9 + f.bass * 8, (float) (hue + rnd.nextFloat() * 0.3), 1});
        }
        for (int i = gems.size() - 1; i >= 0; i--) {
            float[] gm = gems.get(i);
            gm[0] += f.dt * R * 0.25f;
            gm[4] -= f.dt * 0.6f;
            if (gm[4] <= 0) gems.remove(i);
        }

        Color fill = Viz.hsba(hue, 0.8, 1, 0.12), line = Viz.hsb(hue, 0.7, 1), waveC = Viz.hsb(hue + 0.45, 0.6, 1);
        BasicStroke s1 = new BasicStroke(2f), s2 = new BasicStroke(1.5f + f.level * 2);
        Ellipse2D.Float dot = new Ellipse2D.Float();
        AffineTransform base = tg.getTransform();
        for (int k = 0; k < SEG; k++) {
            for (int mirror = 0; mirror < 2; mirror++) {
                tg.setTransform(base);
                tg.rotate(k * 2 * Math.PI / SEG);
                if (mirror == 1) tg.scale(1, -1);
                tg.setColor(fill);
                tg.fill(spec);
                tg.setStroke(s1);
                tg.setColor(line);
                tg.draw(spec);
                tg.setStroke(s2);
                tg.setColor(waveC);
                tg.draw(wave);
                for (float[] gm : gems) {
                    float x = (float) Math.cos(gm[1]) * gm[0], y = (float) Math.sin(gm[1]) * gm[0];
                    float sz = gm[2] * gm[4];
                    tg.setColor(Viz.hsba(gm[3], 0.5, 1, gm[4]));
                    dot.setFrame(x - sz / 2, y - sz / 2, sz, sz);
                    tg.fill(dot);
                }
            }
        }
        tg.dispose();
        g.drawImage(trail, 0, 0, null);
    }
}
