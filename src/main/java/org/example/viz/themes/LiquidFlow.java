package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * A MilkDrop-inspired feedback visualizer: each frame the previous frame is zoomed,
 * rotated, warped and faded, then a fresh waveform is drawn on top. Random "presets"
 * change the motion every few seconds.
 */
public final class LiquidFlow implements Visualizer {
    private final Random rnd = new Random();
    private BufferedImage img;
    private int[] cur, prev;
    private int bw, bh;
    private float[] rowOff = new float[0], colOff = new float[0];

    private double presetTimer;
    private float zoom, rotSpeed, warpAmp, warpFx, warpFy, hueSpeed;
    private int decay, mode;
    private double hue;

    @Override
    public String name() {
        return "Liquid Flow (MilkDrop-ish)";
    }

    private void newPreset() {
        presetTimer = 7 + rnd.nextDouble() * 8;
        zoom = 0.965f + rnd.nextFloat() * 0.045f;
        rotSpeed = (rnd.nextFloat() - 0.5f) * 1.4f;
        warpAmp = 0.5f + rnd.nextFloat() * 3.5f;
        warpFx = 0.01f + rnd.nextFloat() * 0.05f;
        warpFy = 0.01f + rnd.nextFloat() * 0.05f;
        decay = 236 + rnd.nextInt(16);
        mode = rnd.nextInt(4);
        hueSpeed = 0.03f + rnd.nextFloat() * 0.15f;
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int nbw = Math.max(160, Math.min(960, w / 2));
        int nbh = Math.max(90, (int) ((long) nbw * h / Math.max(1, w)));
        if (img == null || nbw != bw || nbh != bh) {
            bw = nbw;
            bh = nbh;
            img = new BufferedImage(bw, bh, BufferedImage.TYPE_INT_RGB);
            cur = Viz.pixels(img);
            prev = new int[cur.length];
            rowOff = new float[bh];
            colOff = new float[bw];
            newPreset();
        }
        presetTimer -= f.dt;
        if (presetTimer <= 0 || (f.beat && rnd.nextFloat() < 0.03f)) newPreset();

        warp(f);
        drawWave(f);

        Viz.bilinear(g);
        g.drawImage(img, 0, 0, w, h, null);
    }

    private void warp(AudioFrame f) {
        System.arraycopy(cur, 0, prev, 0, cur.length);
        float t = (float) f.time;
        float frames = f.dt * 60f;
        float z = (float) Math.pow(zoom - f.bass * 0.035f - f.beatPulse * 0.012f, frames);
        float ang = rotSpeed * f.dt * (0.4f + f.mid * 1.5f);
        float cs = (float) Math.cos(ang), sn = (float) Math.sin(ang);
        float scale = 480f / bw;
        float amp = warpAmp * (0.5f + f.treble * 2f) / scale;
        for (int y = 0; y < bh; y++) rowOff[y] = (float) Math.sin(y * warpFy * scale + t * 1.3) * amp;
        for (int x = 0; x < bw; x++) colOff[x] = (float) Math.sin(x * warpFx * scale + t * 1.7) * amp;

        float cx = bw * 0.5f, cy = bh * 0.5f;
        int maxX = bw - 1, maxY = bh - 1, d = decay;
        for (int y = 0; y < bh; y++) {
            float dy = y - cy, ro = rowOff[y];
            int row = y * bw;
            for (int x = 0; x < bw; x++) {
                float dx = x - cx;
                float sx = cx + (dx * cs - dy * sn) * z + ro;
                float sy = cy + (dx * sn + dy * cs) * z + colOff[x];
                int p = 0;
                if (sx >= 0 && sy >= 0 && sx < maxX && sy < maxY) {
                    int ix = (int) sx, iy = (int) sy;
                    int fx = (int) ((sx - ix) * 256), fy = (int) ((sy - iy) * 256);
                    int i0 = iy * bw + ix;
                    p = lerp(lerp(prev[i0], prev[i0 + 1], fx), lerp(prev[i0 + bw], prev[i0 + bw + 1], fx), fy);
                    p = ((((p & 0xFF00FF) * d) >>> 8) & 0xFF00FF) | ((((p & 0xFF00) * d) >>> 8) & 0xFF00);
                }
                cur[row + x] = p;
            }
        }
    }

    private static int lerp(int a, int b, int t) {
        int it = 256 - t;
        int rb = ((((a & 0xFF00FF) * it) + ((b & 0xFF00FF) * t)) >>> 8) & 0xFF00FF;
        int g = ((((a & 0xFF00) * it) + ((b & 0xFF00) * t)) >>> 8) & 0xFF00;
        return rb | g;
    }

    private void drawWave(AudioFrame f) {
        hue += f.dt * hueSpeed * (1 + f.level * 2);
        Graphics2D g = img.createGraphics();
        Viz.smooth(g);
        float[] wave = f.wave;
        float cx = bw / 2f, cy = bh / 2f, s = Math.min(bw, bh);
        int pts = 256;
        Path2D.Float path = new Path2D.Float();

        switch (mode) {
            case 0 -> { // pulsing ring
                float r = s * 0.2f * (1 + f.bass * 0.6f);
                for (int i = 0; i < pts; i++) {
                    double a = i * Math.PI * 2 / pts;
                    float rr = r * (1 + wave[i * 4] * 0.45f);
                    float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.closePath();
            }
            case 1 -> { // horizontal line
                for (int i = 0; i < pts; i++) {
                    float x = i * bw / (float) (pts - 1), y = cy - wave[i * 4] * bh * 0.3f;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
            }
            case 2 -> { // lissajous
                for (int i = 0; i < pts * 2; i++) {
                    float x = cx + wave[i] * s * 0.45f, y = cy + wave[(i + 37) % wave.length] * s * 0.45f;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
            }
            default -> { // twin vertical waves
                for (int side = 0; side < 2; side++) {
                    float bx = bw * (side == 0 ? 0.3f : 0.7f);
                    for (int i = 0; i < pts; i++) {
                        float y = i * bh / (float) (pts - 1);
                        float x = bx + wave[i * 4 + side * 64] * bw * 0.15f * (side == 0 ? 1 : -1);
                        if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                    }
                }
            }
        }

        g.setStroke(new BasicStroke(1.5f + f.level * 2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Viz.hsb(hue, 0.75, 1));
        g.draw(path);

        if (f.beat) { // burst of dots on beats
            int n = 10 + rnd.nextInt(14);
            float r = s * (0.1f + rnd.nextFloat() * 0.3f);
            double h2 = hue + 0.5;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n;
                float d = 2 + rnd.nextFloat() * 4;
                g.setColor(Viz.hsb(h2 + i * 0.02, 0.6, 1));
                g.fill(new Ellipse2D.Float(cx + (float) Math.cos(a) * r - d / 2, cy + (float) Math.sin(a) * r - d / 2, d, d));
            }
        }
        g.dispose();
    }
}
