package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

/** Homage to the AVS "SuperScope": a rotating 3D sphere of points whose radius follows the spectrum. */
public final class Superscope implements Visualizer {
    private static final int POINTS = 900;
    private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));
    private BufferedImage trail;
    private double ax, ay;

    @Override
    public String name() {
        return "Superscope Sphere";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        trail = Viz.ensure(trail, w, h);
        Viz.fade(Viz.pixels(trail), 200);
        Graphics2D tg = trail.createGraphics();
        Viz.smooth(tg);

        ax += f.dt * (0.25 + f.mid * 0.9);
        ay += f.dt * (0.17 + f.treble * 0.6 + f.beatPulse * 0.8);
        double cax = Math.cos(ax), sax = Math.sin(ax), cay = Math.cos(ay), say = Math.sin(ay);
        float cx = w / 2f, cy = h / 2f;
        float scale = Math.min(w, h) * 0.3f * (1 + f.beatPulse * 0.12f);
        Ellipse2D.Float dot = new Ellipse2D.Float();

        for (int i = 0; i < POINTS; i++) {
            double u = (i + 0.5) / POINTS;
            double phi = Math.acos(1 - 2 * u), theta = i * GOLDEN;
            float v = f.band(u);
            double r = 1 + v * 0.65 + f.wave[(i * 2) % f.wave.length] * 0.12;
            double x = r * Math.sin(phi) * Math.cos(theta);
            double y = r * Math.cos(phi);
            double z = r * Math.sin(phi) * Math.sin(theta);

            double x1 = x * cay + z * say, z1 = -x * say + z * cay;
            double y1 = y * cax - z1 * sax, z2 = y * sax + z1 * cax;

            double persp = 2.6 / (2.6 + z2);
            float sx = (float) (cx + x1 * scale * persp), sy = (float) (cy + y1 * scale * persp);
            float size = (float) (1.2 + persp * persp * (1.2 + v * 3));
            double depth = Viz.clamp((persp - 0.6) / 0.9);
            tg.setColor(Viz.hsb(u * 0.65 + f.time * 0.06, 0.75 - v * 0.4, 0.2 + depth * 0.6 + v * 0.4));
            dot.setFrame(sx - size / 2, sy - size / 2, size, size);
            tg.fill(dot);
        }
        tg.dispose();
        g.drawImage(trail, 0, 0, null);
    }
}
