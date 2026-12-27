package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Homage to the AVS "Dot Fountain": rings of dots thrown up by the spectrum, falling back in a rotating bowl. */
public final class DotFountain implements Visualizer {
    private static final int RINGS = 110, DIVS = 60;
    private static final double RATE = 45, GRAVITY = 1.55;
    private static final int[] RAMP = Viz.gradient(256, 0x3020B0, 0x9030E0, 0xFF3080, 0xFF9030, 0xFFF0A0);

    private final float[][] power = new float[RINGS][DIVS];   // launch strength of each dot
    private int head;
    private double emit, rot;
    private BufferedImage trail;

    @Override
    public String name() {
        return "Dot Fountain";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        trail = Viz.ensure(trail, w, h);
        Viz.fade(Viz.pixels(trail), 165);
        Graphics2D tg = trail.createGraphics();

        emit += f.dt * RATE;
        while (emit >= 1) {
            emit--;
            head = (head + 1) % RINGS;
            for (int i = 0; i < DIVS; i++) {
                double u = 1 - Math.abs(i * 2.0 / DIVS - 1);  // mirrored, so the ring has no seam
                power[head][i] = f.band(u * 0.9) * (1 + f.beatPulse * 0.2f);
            }
        }
        rot += f.dt * (0.35 + f.mid * 0.8);

        double tilt = 0.42 + 0.1 * Math.sin(f.time * 0.4), ct = Math.cos(tilt), st = Math.sin(tilt);
        double scale = Math.min(w * 0.6, h) * 0.62;
        for (int k = RINGS - 1; k >= 0; k--) {
            float[] ring = power[Math.floorMod(head - k, RINGS)];
            double t = (k + emit) / RATE;
            double fadeOut = 1 - t * RATE / RINGS;
            for (int i = 0; i < DIVS; i++) {
                float v = ring[i];
                if (v < 0.02f) continue;
                double r = 0.1 + t * (0.34 + v * 0.16);
                double y = t * (0.35 + v * 1.45) - GRAVITY * t * t / 2 - 0.35;
                if (y < -1.1) continue;
                double a = rot + i * 2 * Math.PI / DIVS + t * 0.25;
                double x = Math.cos(a) * r, z = Math.sin(a) * r;
                double yy = y * ct + z * st, zz = z * ct - y * st, p = 2.6 / (2.6 + zz);
                int size = Math.max(2, (int) (scale / 130 * p * (0.6 + v)));
                int c = RAMP[(int) (Viz.clamp(v * 1.1) * 255)];
                tg.setColor(new java.awt.Color(Viz.lerpRgb(0, c, (float) Viz.clamp((0.3 + v * 0.8) * Math.sqrt(fadeOut) * p))));
                tg.fillRect((int) (w / 2.0 + x * p * scale), (int) (h * 0.55 - yy * p * scale), size, size);
            }
        }
        tg.dispose();
        g.drawImage(trail, 0, 0, null);
    }
}
