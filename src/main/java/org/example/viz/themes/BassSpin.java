package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Homage to the AVS "Bass Spin": two counter-rotating rotors sweep out glowing blades, driven by the low end. */
public final class BassSpin implements Visualizer {
    private static final int ARMS = 3;
    private final double[] angle = {0, Math.PI / 2}, last = {0, Math.PI / 2};
    private final double[] radius = new double[2], lastRadius = new double[2];
    private BufferedImage a, b;
    private double hue;

    @Override
    public String name() {
        return "Bass Spin";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int bw = Math.max(160, w / 2), bh = Math.max(90, h / 2);
        a = Viz.ensure(a, bw, bh);
        b = Viz.ensure(b, bw, bh);
        Graphics2D bg = b.createGraphics();
        bg.setColor(Color.BLACK);
        bg.fillRect(0, 0, bw, bh);
        Viz.bilinear(bg);
        double zoom = 1.008 + f.bass * 0.012;                // blades drift outward as they fade
        bg.translate(bw / 2.0, bh / 2.0);
        bg.scale(zoom, zoom);
        bg.translate(-bw / 2.0, -bh / 2.0);
        bg.drawImage(a, 0, 0, null);
        bg.setTransform(new java.awt.geom.AffineTransform());
        Viz.fade(Viz.pixels(b), 243);

        Viz.smooth(bg);
        hue += f.dt * 0.05;
        double s = Math.min(bw * 0.5, bh);
        for (int side = 0; side < 2; side++) {
            float drive = side == 0 ? f.bass : f.bass * 0.5f + f.mid * 0.5f;
            last[side] = angle[side];
            lastRadius[side] = radius[side];
            angle[side] += (side == 0 ? 1 : -1) * f.dt * (0.5 + drive * drive * 9 + f.beatPulse * 3);
            radius[side] += (s * (0.05 + 0.5 * drive) - radius[side]) * Math.min(1, f.dt * 14);
            double cx = bw * (side == 0 ? 0.27 : 0.73), cy = bh / 2.0;
            for (int arm = 0; arm < ARMS; arm++) {
                double off = arm * 2 * Math.PI / ARMS;
                double a0 = last[side] + off, a1 = angle[side] + off, r0 = lastRadius[side], r1 = radius[side];
                Path2D.Double blade = new Path2D.Double();
                blade.moveTo(cx, cy);
                blade.lineTo(cx + Math.cos(a0) * r0, cy + Math.sin(a0) * r0);
                blade.lineTo(cx + Math.cos(a1) * r1, cy + Math.sin(a1) * r1);
                blade.closePath();
                Color c = Viz.hsb(hue + side * 0.45 + arm * 0.06, 0.85 - f.beatPulse * 0.4, 0.45 + drive * 0.6);
                bg.setColor(c);
                bg.fill(blade);
                bg.draw(blade);
                double d = s * (0.012 + 0.03 * f.treble);
                bg.setColor(Color.WHITE);
                bg.fill(new java.awt.geom.Ellipse2D.Double(cx + Math.cos(a1) * r1 - d / 2, cy + Math.sin(a1) * r1 - d / 2, d, d));
            }
        }
        bg.dispose();
        Viz.bilinear(g);
        g.drawImage(b, 0, 0, w, h, null);
        BufferedImage t = a;
        a = b;
        b = t;
    }
}
