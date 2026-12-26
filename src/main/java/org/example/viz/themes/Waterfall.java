package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Scrolling spectrogram with a live filled spectrum underneath. */
public final class Waterfall implements Visualizer {
    private static final int HIST_W = 520, HIST_H = 256;
    private static final double LO = 30, HI = 16000;
    private static final int[] PAL = Viz.gradient(256, 0x000000, 0x1B0C41, 0x6A176E, 0xBB3754, 0xF1711F, 0xFBC329, 0xFCFFA4);
    private static final Font LABEL = new Font(Font.MONOSPACED, Font.PLAIN, 11);

    private final BufferedImage hist = new BufferedImage(HIST_W, HIST_H, BufferedImage.TYPE_INT_RGB);
    private final int[] data = Viz.pixels(hist);
    private final double[] rowHz = new double[HIST_H];

    public Waterfall() {
        for (int r = 0; r < HIST_H; r++) rowHz[r] = hzAt(1 - r / (double) (HIST_H - 1));
    }

    private static double hzAt(double u) {
        return LO * Math.pow(HI / LO, u);
    }

    @Override
    public String name() {
        return "Spectrogram Waterfall";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        for (int r = 0; r < HIST_H; r++) {
            int row = r * HIST_W;
            System.arraycopy(data, row + 1, data, row, HIST_W - 1);
            double v = Viz.clamp(f.spectrumAt(rowHz[r]) * 1.08);
            data[row + HIST_W - 1] = PAL[(int) (v * 255)];
        }

        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        int topH = (int) (h * 0.72);
        Viz.bilinear(g);
        g.drawImage(hist, 0, 0, w, topH, null);

        // live spectrum
        int baseY = h - 6, areaH = h - topH - 14;
        Path2D.Float area = new Path2D.Float();
        area.moveTo(0, baseY);
        int step = Math.max(2, w / 300);
        for (int x = 0; x <= w; x += step) {
            float v = f.band(x / (double) w);
            area.lineTo(x, baseY - v * areaH);
        }
        area.lineTo(w, baseY);
        area.closePath();
        Viz.smooth(g);
        g.setPaint(new LinearGradientPaint(0, baseY, 0, baseY - areaH, new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(PAL[90]), new Color(PAL[180]), new Color(PAL[250])}));
        g.fill(area);
        g.setColor(new Color(PAL[240]));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(area);

        // frequency labels
        g.setFont(LABEL);
        double[] marks = {50, 100, 250, 500, 1000, 2500, 5000, 10000};
        for (double hz : marks) {
            int y = (int) ((1 - Math.log(hz / LO) / Math.log(HI / LO)) * topH);
            g.setColor(new Color(255, 255, 255, 40));
            g.drawLine(0, y, w, y);
            g.setColor(new Color(255, 255, 255, 150));
            g.drawString(hz >= 1000 ? (int) (hz / 1000) + (hz % 1000 == 0 ? "" : ".5") + "k" : String.valueOf((int) hz), 4, y - 2);
        }
        g.setColor(new Color(255, 255, 255, 60));
        g.drawLine(0, topH, w, topH);
    }
}
