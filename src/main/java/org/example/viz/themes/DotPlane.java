package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Color;
import java.awt.Graphics2D;

/** Homage to the AVS "Dot Plane": a rotating sheet of dots, the spectrum enters at one edge and rolls across. */
public final class DotPlane implements Visualizer {
    private static final int N = 64;
    private static final double ROWS_PER_SEC = 32;
    private static final int[] RAMP = Viz.gradient(256, 0x2030A0, 0x2090E0, 0x30E090, 0xF0E040, 0xFF4020, 0xFFE0D0);

    private final float[][] rows = new float[N][N];      // rows[0] is the newest
    private double shift, rot;

    @Override
    public String name() {
        return "Dot Plane";
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);

        shift += f.dt * ROWS_PER_SEC;
        while (shift >= 1) {
            shift--;
            float[] last = rows[N - 1];
            System.arraycopy(rows, 0, rows, 1, N - 1);
            rows[0] = last;
            for (int i = 0; i < N; i++) last[i] = f.band(i / (N - 1.0));
        }
        rot += f.dt * (0.25 + f.mid * 0.5);

        double tilt = 0.5 + 0.12 * Math.sin(f.time * 0.3);
        double cr = Math.cos(rot), sr = Math.sin(rot), ct = Math.cos(tilt), st = Math.sin(tilt);
        double scale = Math.min(w * 0.62, h * 1.0);
        double kick = 1 + f.beatPulse * 0.15;
        // Walk the grid back to front so near dots cover far ones.
        boolean flipX = sr < 0, flipZ = cr < 0;
        for (int a = 0; a < N; a++) {
            int zi = flipZ ? a : N - 1 - a;
            double z = (zi + shift) / (N - 1.0) * 2 - 1;
            float age = 1 - zi / (float) N;
            for (int b = 0; b < N; b++) {
                int xi = flipX ? b : N - 1 - b;
                double x = xi / (N - 1.0) * 2 - 1;
                float v = rows[zi][xi] * (0.35f + 0.65f * age);
                double y = v * 0.62 * kick;
                double x1 = x * cr - z * sr, z1 = x * sr + z * cr;
                double yy = y * ct + z1 * st, zz = z1 * ct - y * st;
                double p = 3 / (3 + zz);
                int px = (int) (w / 2.0 + x1 * p * scale * 0.48), py = (int) (h * 0.56 - yy * p * scale * 0.48);
                int size = Math.max(2, (int) (scale / 190 * p * p));
                float light = (float) Viz.clamp(0.25 + (p - 0.7) * 0.9 + v * 0.5);
                g.setColor(new Color(Viz.lerpRgb(0, RAMP[(int) (Viz.clamp(v * 1.15) * 255)], light)));
                g.fillRect(px, py, size, size);
            }
        }
    }
}
