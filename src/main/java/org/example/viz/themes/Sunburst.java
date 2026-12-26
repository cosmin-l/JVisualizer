package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Radial mirrored spectrum around a beating core, smeared outward by a zoom-feedback trail. */
public final class Sunburst implements Visualizer {
    private static final int HALF = 64, TOTAL = HALF * 2;
    private BufferedImage a, b;
    private double rot;

    @Override
    public String name() {
        return "Sunburst";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        a = Viz.ensure(a, w, h);
        b = Viz.ensure(b, w, h);

        Graphics2D cg = b.createGraphics();
        cg.setColor(Color.BLACK);
        cg.fillRect(0, 0, w, h);
        double zoom = 1.012 + f.bass * 0.03;
        int dw = (int) (w * zoom), dh = (int) (h * zoom);
        Viz.bilinear(cg);
        cg.drawImage(a, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
        Viz.fade(Viz.pixels(b), 212);

        Viz.smooth(cg);
        float cx = w / 2f, cy = h / 2f, s = Math.min(w, h);
        float r0 = s * 0.14f * (1 + f.bass * 0.25f + f.beatPulse * 0.12f);
        float maxLen = s * 0.33f;
        rot += f.dt * (0.08 + f.mid * 0.6);

        float stroke = (float) Math.max(2, 2 * Math.PI * r0 / TOTAL * 0.75);
        cg.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.CAP_ROUND));
        Line2D.Float line = new Line2D.Float();
        for (int j = 0; j < TOTAL; j++) {
            int bi = j < HALF ? j : TOTAL - 1 - j;
            float v = f.bands[bi];
            double ang = rot + j * Math.PI * 2 / TOTAL;
            float c = (float) Math.cos(ang), sn = (float) Math.sin(ang);
            float len = 2 + v * maxLen;
            cg.setColor(Viz.hsb(j / (double) TOTAL + f.time * 0.05, 0.85, 0.45 + v * 0.55));
            line.setLine(cx + c * r0, cy + sn * r0, cx + c * (r0 + len), cy + sn * (r0 + len));
            cg.draw(line);
        }

        // core
        float cr = r0 * 0.92f;
        cg.setPaint(new RadialGradientPaint(cx, cy, cr, new float[]{0f, 0.7f, 1f}, new Color[]{
                Viz.hsba(f.time * 0.05 + 0.5, 0.7, 0.25 + f.beatPulse * 0.6, 1),
                new Color(0, 0, 0, 255), new Color(0, 0, 0, 255)}));
        cg.fill(new java.awt.geom.Ellipse2D.Float(cx - cr, cy - cr, cr * 2, cr * 2));

        Path2D.Float path = new Path2D.Float();
        int pts = 180;
        for (int i = 0; i < pts; i++) {
            double ang = -rot * 1.5 + i * Math.PI * 2 / pts;
            float rr = cr * 0.7f * (1 + f.wave[i * 8] * 0.35f);
            float x = cx + (float) Math.cos(ang) * rr, y = cy + (float) Math.sin(ang) * rr;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.closePath();
        cg.setStroke(new BasicStroke(2f));
        cg.setColor(new Color(255, 255, 255, 210));
        cg.draw(path);
        cg.dispose();

        g.drawImage(b, 0, 0, null);
        BufferedImage t = a; a = b; b = t;
    }
}
