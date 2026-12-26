package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** AVS-style texture tunnel: you fly through it with the bass, its walls light up with the spectrum. */
public final class Tunnel implements Visualizer {
    private final int[] pal = new int[256];
    private final int[] bandOfAngle = new int[256];
    private BufferedImage img;
    private int[] pix, angTab, depthTab, shadeTab;
    private int tw, th;
    private double move, rot, hue;

    public Tunnel() {
        for (int a = 0; a < 256; a++) {
            double u = a < 128 ? a / 127.0 : (255 - a) / 127.0;   // mirrored: symmetric walls
            bandOfAngle[a] = (int) (u * (AudioFrame.BANDS - 1));
        }
    }

    @Override
    public String name() {
        return "Tunnel";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int ntw = Math.max(160, Math.min(480, w / 3));
        int nth = Math.max(90, (int) ((long) ntw * h / Math.max(1, w)));
        if (img == null || ntw != tw || nth != th) {
            tw = ntw;
            th = nth;
            img = new BufferedImage(tw, th, BufferedImage.TYPE_INT_RGB);
            pix = Viz.pixels(img);
            angTab = new int[tw * th];
            depthTab = new int[tw * th];
            shadeTab = new int[tw * th];
            double maxR = Math.hypot(tw, th) / 2;
            for (int y = 0; y < th; y++) {
                for (int x = 0; x < tw; x++) {
                    double dx = x - tw / 2.0, dy = y - th / 2.0, d = Math.hypot(dx, dy) + 1e-3;
                    int i = y * tw + x;
                    angTab[i] = (int) ((Math.atan2(dy, dx) / (2 * Math.PI) + 1) * 256) & 255;
                    depthTab[i] = (int) (40.0 * th / d);
                    shadeTab[i] = (int) (Math.min(1, Math.pow(d / (maxR * 0.75), 0.8)) * 256);
                }
            }
        }

        move += f.dt * (30 + f.bass * 180 + f.beatPulse * 90);
        rot += f.dt * (10 + f.mid * 50);
        hue += f.dt * 0.04;
        for (int i = 0; i < 256; i++)
            pal[i] = Color.HSBtoRGB((float) (hue + 0.4 * Math.sin(i * Math.PI / 128)), 0.75f, 1f);

        int[] boost = new int[AudioFrame.BANDS];
        for (int b = 0; b < boost.length; b++) boost[b] = Math.min(256, 60 + (int) (f.bands[b] * 260));

        int mo = (int) move, ro = (int) rot;
        for (int i = 0; i < pix.length; i++) {
            int a = (angTab[i] + ro) & 255;
            int d = (depthTab[i] + mo) & 255;
            int s = shadeTab[i] * (((a ^ d) & 16) != 0 ? 256 : 96) >> 8;
            s = s * boost[bandOfAngle[a]] >> 8;
            if ((d & 63) < 3) s = Math.min(256, s + (shadeTab[i] >> 1));     // glowing rings
            int p = pal[d];
            pix[i] = ((((p & 0xFF00FF) * s) >>> 8) & 0xFF00FF) | ((((p & 0xFF00) * s) >>> 8) & 0xFF00);
        }
        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);
    }
}
