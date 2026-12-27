package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** AVS "Roto Blitter" meets the demoscene rotozoomer: a live spectrum tile, spun, zoomed and mirrored to infinity. */
public final class RotoZoomer implements Visualizer {
    private static final int T = 256, BARS = 16;
    private final BufferedImage tile = new BufferedImage(T, T, BufferedImage.TYPE_INT_RGB);
    private final int[] tex = Viz.pixels(tile);
    private BufferedImage img;
    private double rot, dir = 1, panX, panY;

    @Override
    public String name() {
        return "Roto Zoomer";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        drawTile(f);
        int bw = Math.max(160, Math.min(800, w / 2)), bh = Math.max(90, (int) ((long) bw * h / Math.max(1, w)));
        img = Viz.ensure(img, bw, bh);
        int[] pix = Viz.pixels(img);

        if (f.beat && Math.sin(f.time * 0.7) > 0.8) dir = -dir;
        rot += dir * f.dt * (0.15 + f.mid * 0.7);
        panX += f.dt * 40;
        panY += f.dt * 26;
        double zoom = (1.7 + 0.9 * Math.sin(f.time * 0.37)) * (1 - f.beatPulse * 0.14) * 360 / bh;
        int du = (int) (Math.cos(rot) * zoom * 65536), dv = (int) (Math.sin(rot) * zoom * 65536);
        int cx = bw / 2, cy = bh / 2;
        for (int y = 0; y < bh; y++) {
            // 16.16 fixed point; overflow is harmless because the coordinates wrap anyway
            int u = (int) (long) (panX * 65536) - cx * du - (y - cy) * dv;
            int v = (int) (long) (panY * 65536) - cx * dv + (y - cy) * du;
            for (int x = 0, i = y * bw; x < bw; x++, i++) {
                int tu = (u >> 16) & 511, tv = (v >> 16) & 511;
                int cell = ((u >> 25) + (v >> 25)) & 1;
                if (tu > 255) tu = 511 - tu;                 // mirror so neighbouring tiles join up
                if (tv > 255) tv = 511 - tv;
                int p = tex[tv << 8 | tu];
                pix[i] = cell == 0 ? p : (p & 0xFF00) | (p >> 16 & 0xFF) | (p & 0xFF) << 16;  // swap red and blue
                u += du;
                v += dv;
            }
        }
        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);
    }

    private void drawTile(AudioFrame f) {
        Graphics2D g = tile.createGraphics();
        Viz.smooth(g);
        double hue = f.time * 0.04;
        g.setColor(Viz.hsb(hue + 0.6, 0.9, 0.12 + f.beatPulse * 0.2));
        g.fillRect(0, 0, T, T);
        int bar = T / BARS;
        for (int i = 0; i < BARS; i++) {
            float v = f.band((i + 0.5) / BARS);
            int bh = (int) (v * T * 0.8);
            g.setColor(Viz.hsb(hue + i * 0.025, 0.85, 0.35 + v * 0.65));
            g.fillRect(i * bar + 1, T - bh, bar - 2, bh);
        }
        double r = T * (0.13 + f.bass * 0.14);
        g.setColor(Viz.hsb(hue + 0.5, 0.7, 0.4 + f.bass * 0.6));
        g.setStroke(new BasicStroke(9));
        g.draw(new Ellipse2D.Double(T / 2.0 - r, T * 0.38 - r, r * 2, r * 2));
        Path2D.Float wave = new Path2D.Float();
        for (int i = 0; i <= 128; i++) {
            float y = T * 0.38f - f.wave[i * 6] * T * 0.22f;
            if (i == 0) wave.moveTo(0, y); else wave.lineTo(i * 2, y);
        }
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(3));
        g.draw(wave);
        g.dispose();
    }
}
