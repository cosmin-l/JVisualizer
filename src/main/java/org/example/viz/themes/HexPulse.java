package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

/** Honeycomb of hexagons: the centre lights with the bass, the rim with the treble; beats send shockwaves out. */
public final class HexPulse implements Visualizer {
    private final List<Double> ripples = new ArrayList<>();

    @Override
    public String name() {
        return "Hex Pulse";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        Viz.smooth(g);

        if (f.beat) ripples.add(f.time);
        ripples.removeIf(rt -> f.time - rt > 2.5);

        float size = Math.max(14, Math.min(w, h) / 16f);
        double hexW = Math.sqrt(3) * size, rowH = 1.5 * size;
        float inner = size * 0.9f;
        double[] vx = new double[6], vy = new double[6];
        for (int k = 0; k < 6; k++) {
            double a = Math.toRadians(60 * k - 30);
            vx[k] = Math.cos(a) * inner;
            vy[k] = Math.sin(a) * inner;
        }
        double cx = w / 2.0, cy = h / 2.0, R = Math.hypot(w, h) / 2;
        int rows = (int) (h / rowH) + 2, cols = (int) (w / hexW) + 2;
        Path2D.Double hex = new Path2D.Double();

        for (int r = -1; r < rows; r++) {
            for (int c = -1; c < cols; c++) {
                double px = c * hexW + ((r & 1) != 0 ? hexW / 2 : 0), py = r * rowH;
                double d = Math.hypot(px - cx, py - cy) / R;
                double ang = Math.atan2(py - cy, px - cx);
                double boost = 0;
                for (double rt : ripples) {
                    double age = f.time - rt, diff = Math.abs(d - age * 0.55);
                    if (diff < 0.07) boost += (1 - diff / 0.07) * (1 - age / 2.5);
                }
                double bright = Viz.clamp(f.band(d) * 0.95 + boost * 0.8);
                g.setColor(Viz.hsb(0.55 + d * 0.4 + f.time * 0.03 + ang / (2 * Math.PI) * 0.08, 0.8, 0.07 + bright * 0.93));
                hex.reset();
                hex.moveTo(px + vx[0], py + vy[0]);
                for (int k = 1; k < 6; k++) hex.lineTo(px + vx[k], py + vy[k]);
                hex.closePath();
                g.fill(hex);
            }
        }
    }
}
