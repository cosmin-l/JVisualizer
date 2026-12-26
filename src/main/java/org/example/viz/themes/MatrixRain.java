package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Digital rain: each column falls at a speed set by its frequency band. */
public final class MatrixRain implements Visualizer {
    private final Random rnd = new Random();
    private BufferedImage trail;
    private Font font;
    private String glyphs;
    private int cell, cols;
    private float[] head = new float[0], jitter = new float[0];

    @Override
    public String name() {
        return "Digital Rain";
    }

    private void init(int w, int h) {
        cell = Math.max(12, h / 42);
        Font jp = new Font("MS Gothic", Font.PLAIN, cell);
        StringBuilder sb = new StringBuilder("0123456789Z:.=*+-<>|");
        if (jp.canDisplay('\uFF71')) {
            font = jp;
            for (char c = '\uFF66'; c <= '\uFF9D'; c++) sb.append(c);
        } else {
            font = new Font(Font.MONOSPACED, Font.BOLD, cell);
            sb.append("ABCDEFGHJKLMNPQRSTUVWXYZ$#@%&");
        }
        glyphs = sb.toString();
        cols = w / cell + 1;
        head = new float[cols];
        jitter = new float[cols];
        for (int c = 0; c < cols; c++) {
            head[c] = -rnd.nextFloat() * h;
            jitter[c] = 0.7f + rnd.nextFloat() * 0.6f;
        }
    }

    private char glyph() {
        return glyphs.charAt(rnd.nextInt(glyphs.length()));
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        BufferedImage prev = trail;
        trail = Viz.ensure(trail, w, h);
        if (trail != prev || font == null) init(w, h);
        Viz.fade(Viz.pixels(trail), 243);

        Graphics2D tg = trail.createGraphics();
        tg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        tg.setFont(font);
        for (int c = 0; c < cols; c++) {
            float v = f.band(c / (double) Math.max(1, cols - 1));
            float speed = cell * (6 + v * 34 + f.beatPulse * 8) * jitter[c];
            int prevRow = (int) Math.floor(head[c] / cell);
            head[c] += speed * f.dt;
            int row = (int) Math.floor(head[c] / cell);
            int x = c * cell;
            Color body = Viz.hsb(0.33 - v * 0.05, 1 - v * 0.35, 0.45 + v * 0.55);
            for (int r = prevRow; r < row; r++) {              // turn the old head into tail
                if (r < 0) continue;
                tg.setColor(Color.BLACK);
                tg.fillRect(x, r * cell, cell, cell);
                tg.setColor(body);
                tg.drawString(String.valueOf(glyph()), x, (r + 1) * cell - cell / 6);
            }
            if (row >= 0 && row != prevRow) {
                tg.setColor(Color.BLACK);
                tg.fillRect(x, row * cell, cell, cell);
                tg.setColor(new Color(0.85f, 1f, 0.9f));
                tg.drawString(String.valueOf(glyph()), x, (row + 1) * cell - cell / 6);
            }
            if (head[c] > h + rnd.nextFloat() * h * 0.6f) {
                head[c] = -rnd.nextFloat() * h * 0.4f;
                jitter[c] = 0.7f + rnd.nextFloat() * 0.6f;
            }
        }
        // occasional flicker of glyphs in place
        int flick = 4 + (int) (f.level * 20);
        for (int i = 0; i < flick; i++) {
            int x = rnd.nextInt(cols) * cell, r = rnd.nextInt(h / cell + 1);
            tg.setColor(Color.BLACK);
            tg.fillRect(x, r * cell, cell, cell);
            tg.setColor(new Color(0, 0.35f, 0.1f));
            tg.drawString(String.valueOf(glyph()), x, (r + 1) * cell - cell / 6);
        }
        tg.dispose();
        g.drawImage(trail, 0, 0, null);
    }
}
