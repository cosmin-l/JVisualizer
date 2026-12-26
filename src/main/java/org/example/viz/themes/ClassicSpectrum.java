package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;

/** The classic Winamp analyzer: segmented LED bars, green to red, with falling peak caps. */
public final class ClassicSpectrum implements Visualizer {
    private static final Color PEAK = new Color(225, 225, 235);
    private float[] peak = new float[0], peakVel = new float[0], hold = new float[0];
    private Color[] lit = new Color[0], dim = new Color[0];

    @Override
    public String name() {
        return "Classic Spectrum";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);

        int margin = Math.max(10, Math.min(w, h) / 30);
        int bars = Math.max(16, Math.min(76, w / 16));
        float[] v = Viz.resample(f.bands, bars);
        if (peak.length != bars) {
            peak = new float[bars];
            peakVel = new float[bars];
            hold = new float[bars];
        }

        int segH = Math.max(2, h / 90), gap = Math.max(1, segH / 2), pitch = segH + gap;
        int segs = Math.max(4, (h - margin * 2) / pitch);
        if (lit.length != segs) buildColors(segs);

        double slot = (w - margin * 2) / (double) bars;
        int barW = (int) Math.max(2, slot * 0.78);
        int bottom = h - margin;

        for (int i = 0; i < bars; i++) {
            int x = margin + (int) (i * slot + (slot - barW) / 2);
            float val = Math.min(1f, v[i]);
            int on = Math.round(val * segs);
            for (int s = 0; s < segs; s++) {
                g.setColor(s < on ? lit[s] : dim[s]);
                g.fillRect(x, bottom - (s + 1) * pitch + gap, barW, segH);
            }

            if (val >= peak[i]) {
                peak[i] = val;
                peakVel[i] = 0;
                hold[i] = 0.35f;
            } else if (hold[i] > 0) {
                hold[i] -= f.dt;
            } else {
                peakVel[i] += f.dt * 1.6f;
                peak[i] = Math.max(0, peak[i] - peakVel[i] * f.dt);
            }
            if (peak[i] > 0.02f) {
                int ps = Math.min(segs - 1, Math.round(peak[i] * segs));
                g.setColor(PEAK);
                g.fillRect(x, bottom - (ps + 1) * pitch + gap, barW, segH);
            }
        }
    }

    private void buildColors(int segs) {
        int[] pal = Viz.gradient(segs, 0x14C814, 0x7CE014, 0xF0E000, 0xFF8C00, 0xFF1E1E);
        lit = new Color[segs];
        dim = new Color[segs];
        for (int s = 0; s < segs; s++) {
            lit[s] = new Color(pal[s]);
            dim[s] = new Color(Viz.lerpRgb(0x000000, pal[s], 0.09f));
        }
    }
}
