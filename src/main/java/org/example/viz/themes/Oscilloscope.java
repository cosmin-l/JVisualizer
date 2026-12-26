package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Winamp-style oscilloscope with a zero-crossing trigger and phosphor glow trails. */
public final class Oscilloscope implements Visualizer {
    private static final int SPAN = 1024;
    private BufferedImage trail;
    private double hue = 0.3;

    @Override
    public String name() {
        return "Phosphor Scope";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        trail = Viz.ensure(trail, w, h);
        Viz.fade(Viz.pixels(trail), 205);

        float[] wave = f.wave;
        int start = 0;
        for (int i = 1; i < wave.length - SPAN; i++) {
            if (wave[i - 1] < 0 && wave[i] >= 0) { start = i; break; }
        }

        Path2D.Float path = new Path2D.Float();
        float cy = h / 2f, amp = h * 0.42f;
        int stepPx = Math.max(1, w / 900);
        for (int x = 0; x <= w; x += stepPx) {
            int idx = start + (int) ((long) x * (SPAN - 1) / Math.max(1, w));
            float s = (wave[idx - 1 < 0 ? 0 : idx - 1] + wave[idx] * 2 + wave[idx + 1]) * 0.25f; // light low-pass
            float y = cy - s * amp;
            if (x == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }

        hue += f.dt * (0.03 + f.treble * 0.25);
        Graphics2D tg = trail.createGraphics();
        Viz.smooth(tg);
        tg.setColor(Viz.hsb(hue, 0.85, 0.9));
        tg.setStroke(new BasicStroke(2f + f.beatPulse * 3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        tg.draw(path);
        tg.dispose();

        g.drawImage(trail, 0, 0, null);

        // graticule
        g.setColor(new Color(255, 255, 255, 18));
        for (int i = 1; i < 10; i++) g.drawLine(i * w / 10, 0, i * w / 10, h);
        for (int i = 1; i < 8; i++) g.drawLine(0, i * h / 8, w, i * h / 8);

        Viz.smooth(g);
        g.setColor(Viz.hsba(hue, 0.35, 1, 0.6));
        g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(path);
        g.setColor(new Color(255, 255, 255, 230));
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(path);
    }
}
