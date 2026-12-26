package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;

/** Three analog VU meters (bass / mid / treble) with spring-damped needles and clip LEDs. */
public final class VuMeters implements Visualizer {
    private static final String[] LABELS = {"BASS", "MID", "TREBLE"};
    private static final int[] DB_MARKS = {-20, -10, -7, -5, -3, -2, -1, 0, 1, 2, 3};
    private static final double SWEEP = Math.toRadians(48);
    private final float[] pos = new float[3], vel = new float[3], led = new float[3];

    @Override
    public String name() {
        return "Analog VU Meters";
    }

    /** VU scale position 0..1 for a dB value (amplitude-linear, like a real meter). */
    private static double dbPos(double db) {
        double lo = Math.pow(10, -20 / 20.0), hi = Math.pow(10, 3 / 20.0);
        return (Math.pow(10, db / 20) - lo) / (hi - lo);
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        Viz.smooth(g);
        g.setPaint(new GradientPaint(0, 0, new Color(0x26262B), 0, h, new Color(0x09090B)));
        g.fillRect(0, 0, w, h);

        float[] target = {f.bass * 1.2f, f.mid * 1.35f, f.treble * 1.6f};
        for (int i = 0; i < 3; i++) {
            float t = Math.min(1.08f, target[i]);
            vel[i] += ((t - pos[i]) * 140 - vel[i] * 16) * f.dt;
            pos[i] = Math.max(-0.02f, Math.min(1.1f, pos[i] + vel[i] * f.dt));
            led[i] = pos[i] > dbPos(0) ? 1 : Math.max(0, led[i] - f.dt * 1.5f);
        }

        boolean row = w > h * 1.25;
        int gap = Math.max(12, Math.min(w, h) / 30);
        float mw, mh;
        if (row) {
            mw = Math.min((w - gap * 4) / 3f, (h - gap * 2) / 0.66f);
        } else {
            mw = Math.min(w - gap * 2, (h - gap * 4) / 3f / 0.66f);
        }
        mh = mw * 0.66f;
        for (int i = 0; i < 3; i++) {
            float x, y;
            if (row) {
                x = (w - (mw * 3 + gap * 2)) / 2 + i * (mw + gap);
                y = (h - mh) / 2;
            } else {
                x = (w - mw) / 2;
                y = (h - (mh * 3 + gap * 2)) / 2 + i * (mh + gap);
            }
            meter(g, x, y, mw, mh, pos[i], led[i], LABELS[i], f.level);
        }
    }

    private void meter(Graphics2D g, float x, float y, float mw, float mh, float value, float ledV, String label, float level) {
        float bez = mw * 0.035f;
        g.setPaint(new GradientPaint(x, y, new Color(0x4A4A50), x, y + mh, new Color(0x1C1C20)));
        g.fill(new RoundRectangle2D.Float(x, y, mw, mh, bez * 3, bez * 3));
        float fx = x + bez, fy = y + bez, fw = mw - bez * 2, fh = mh - bez * 2;
        RoundRectangle2D.Float face = new RoundRectangle2D.Float(fx, fy, fw, fh, bez * 2, bez * 2);
        float glow = 0.75f + Math.min(0.25f, level * 0.5f);
        g.setPaint(new RadialGradientPaint(fx + fw / 2, fy + fh * 0.7f, fw * 0.75f, new float[]{0f, 1f},
                new Color[]{new Color(1f, 0.93f * glow + 0.05f, 0.7f * glow), new Color(0.78f, 0.62f, 0.38f)}));
        g.fill(face);

        float px = fx + fw / 2, py = fy + fh * 0.93f, r = fh * 0.78f;
        // red zone
        double a0 = angle(dbPos(0)), a1 = angle(dbPos(3));
        g.setStroke(new BasicStroke(fh * 0.045f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.setColor(new Color(0xC8281E));
        g.draw(new Arc2D.Double(px - r, py - r, r * 2, r * 2, 90 - Math.toDegrees(a1), Math.toDegrees(a1 - a0), Arc2D.OPEN));
        g.setStroke(new BasicStroke(Math.max(1f, fh * 0.008f)));
        g.setColor(new Color(0x2A2016));
        g.draw(new Arc2D.Double(px - r, py - r, r * 2, r * 2, 90 - Math.toDegrees(angle(0)), Math.toDegrees(angle(0) - a0), Arc2D.OPEN));

        Font small = new Font(Font.SERIF, Font.BOLD, Math.max(8, (int) (fh * 0.065f)));
        g.setFont(small);
        FontMetrics fm = g.getFontMetrics();
        for (int db : DB_MARKS) {
            double a = angle(dbPos(db));
            double s = Math.sin(a), c = Math.cos(a);
            float len = db % 5 == 0 || db >= -3 ? fh * 0.07f : fh * 0.045f;
            g.setColor(db > 0 ? new Color(0xB01E14) : new Color(0x2A2016));
            g.draw(new Line2D.Double(px + s * r, py - c * r, px + s * (r + len), py - c * (r + len)));
            String t = db > 0 ? "+" + db : String.valueOf(Math.abs(db));
            double tr = r + len + fh * 0.07f;
            g.drawString(t, (float) (px + s * tr - fm.stringWidth(t) / 2.0), (float) (py - c * tr + fm.getAscent() / 2.0));
        }

        g.setColor(new Color(0x2A2016));
        g.setFont(new Font(Font.SERIF, Font.BOLD, Math.max(10, (int) (fh * 0.16f))));
        fm = g.getFontMetrics();
        g.drawString("VU", px - fm.stringWidth("VU") / 2f, py - r * 0.38f);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(8, (int) (fh * 0.07f))));
        fm = g.getFontMetrics();
        g.drawString(label, px - fm.stringWidth(label) / 2f, py - r * 0.2f);

        // clip LED
        float lr = fh * 0.05f, lx = fx + fw - lr * 2.6f, ly = fy + lr * 1.6f;
        g.setColor(new Color(0.25f + 0.75f * ledV, 0.05f + 0.1f * ledV, 0.05f));
        g.fill(new java.awt.geom.Ellipse2D.Float(lx - lr, ly - lr, lr * 2, lr * 2));
        if (ledV > 0.05f) {
            g.setPaint(new RadialGradientPaint(lx, ly, lr * 3, new float[]{0f, 1f},
                    new Color[]{new Color(1f, 0.2f, 0.1f, 0.6f * ledV), new Color(1f, 0.2f, 0.1f, 0f)}));
            g.fill(new java.awt.geom.Ellipse2D.Float(lx - lr * 3, ly - lr * 3, lr * 6, lr * 6));
        }

        // needle (with shadow)
        double a = angle(value);
        double s = Math.sin(a), c = Math.cos(a);
        float nl = r * 1.08f;
        g.setStroke(new BasicStroke(Math.max(1.5f, fh * 0.012f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0, 0, 0, 60));
        g.draw(new Line2D.Double(px + 3, py + 3, px + s * nl + 3, py - c * nl + 3));
        g.setColor(new Color(0x151515));
        g.draw(new Line2D.Double(px, py, px + s * nl, py - c * nl));

        // pivot cover
        float cw = fw * 0.34f, ch = fh * 0.16f;
        g.setPaint(new GradientPaint(0, py - ch * 0.4f, new Color(0x3A3A40), 0, fy + fh, new Color(0x141416)));
        g.fill(new RoundRectangle2D.Float(px - cw / 2, py - ch * 0.4f, cw, fy + fh - (py - ch * 0.4f), ch * 0.5f, ch * 0.5f));
    }

    private static double angle(double p) {
        return -SWEEP + Math.max(-0.05, Math.min(1.1, p)) * SWEEP * 2;
    }
}
