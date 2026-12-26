package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Vector-style geodesic sphere whose vertices spike with the spectrum, inside a counter-rotating octahedron. */
public final class Wireframe implements Visualizer {
    private static final int[][] ICO_FACES = {
            {0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8},
            {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}};
    private static final double[][] OCTA = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final int[][] OCTA_EDGES = {{0, 2}, {0, 3}, {0, 4}, {0, 5}, {1, 2}, {1, 3}, {1, 4}, {1, 5}, {2, 4}, {2, 5}, {3, 4}, {3, 5}};

    private final List<double[]> verts = new ArrayList<>();
    private final int[][] edges;
    private final int[] vBand;
    private BufferedImage trail;
    private double ax, ay, az;

    public Wireframe() {
        double t = (1 + Math.sqrt(5)) / 2;
        double[][] ico = {{-1, t, 0}, {1, t, 0}, {-1, -t, 0}, {1, -t, 0}, {0, -1, t}, {0, 1, t}, {0, -1, -t}, {0, 1, -t},
                {t, 0, -1}, {t, 0, 1}, {-t, 0, -1}, {-t, 0, 1}};
        for (double[] v : ico) verts.add(norm(v));
        Map<Long, Integer> mids = new HashMap<>();
        Set<Long> edgeSet = new LinkedHashSet<>();
        for (int[] fc : ICO_FACES) {                    // subdivide each face once
            int ab = mid(fc[0], fc[1], mids), bc = mid(fc[1], fc[2], mids), ca = mid(fc[2], fc[0], mids);
            int[][] tris = {{fc[0], ab, ca}, {fc[1], bc, ab}, {fc[2], ca, bc}, {ab, bc, ca}};
            for (int[] tr : tris)
                for (int k = 0; k < 3; k++) edgeSet.add(key(tr[k], tr[(k + 1) % 3]));
        }
        edges = new int[edgeSet.size()][];
        int i = 0;
        for (long k : edgeSet) edges[i++] = new int[]{(int) (k >> 32), (int) k};
        vBand = new int[verts.size()];
        for (int v = 0; v < vBand.length; v++)
            vBand[v] = (int) Math.min(AudioFrame.BANDS - 1, (verts.get(v)[1] * 0.5 + 0.5) * AudioFrame.BANDS);
    }

    private static long key(int a, int b) {
        return ((long) Math.min(a, b) << 32) | Math.max(a, b);
    }

    private int mid(int a, int b, Map<Long, Integer> cache) {
        return cache.computeIfAbsent(key(a, b), k -> {
            double[] p = verts.get(a), q = verts.get(b);
            verts.add(norm(new double[]{p[0] + q[0], p[1] + q[1], p[2] + q[2]}));
            return verts.size() - 1;
        });
    }

    private static double[] norm(double[] v) {
        double l = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return new double[]{v[0] / l, v[1] / l, v[2] / l};
    }

    @Override
    public String name() {
        return "Vector Geodesic";
    }

    /** Rotates and projects; returns {screenX, screenY, depth 0..1 (1 = front)}. */
    private double[] project(double x, double y, double z, double rx, double ry, double rz, float cx, float cy, float scale) {
        double c = Math.cos(rx), s = Math.sin(rx);
        double y1 = y * c - z * s, z1 = y * s + z * c;
        c = Math.cos(ry); s = Math.sin(ry);
        double x2 = x * c + z1 * s, z2 = -x * s + z1 * c;
        c = Math.cos(rz); s = Math.sin(rz);
        double x3 = x2 * c - y1 * s, y3 = x2 * s + y1 * c;
        double p = 3.2 / (3.2 + z2);
        return new double[]{cx + x3 * scale * p, cy + y3 * scale * p, Viz.clamp(0.5 - z2 * 0.3)};
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        trail = Viz.ensure(trail, w, h);
        Viz.fade(Viz.pixels(trail), 165);
        Graphics2D tg = trail.createGraphics();
        Viz.smooth(tg);

        ax += f.dt * (0.3 + f.mid * 0.8);
        ay += f.dt * (0.45 + f.bass * 0.6);
        az += f.dt * 0.1;
        float cx = w / 2f, cy = h / 2f, scale = Math.min(w, h) * 0.26f * (1 + f.beatPulse * 0.1f);
        double hue = f.time * 0.04;

        double[][] p = new double[verts.size()][];
        for (int i = 0; i < p.length; i++) {
            double[] v = verts.get(i);
            double rad = 1 + f.bands[vBand[i]] * 0.7;
            p[i] = project(v[0] * rad, v[1] * rad, v[2] * rad, ax, ay, az, cx, cy, scale);
        }
        BasicStroke glow = new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND), core = new BasicStroke(1.4f);
        Line2D.Double line = new Line2D.Double();
        for (int[] e : edges) {
            double[] a = p[e[0]], b = p[e[1]];
            double depth = (a[2] + b[2]) / 2;
            float v = (f.bands[vBand[e[0]]] + f.bands[vBand[e[1]]]) / 2;
            line.setLine(a[0], a[1], b[0], b[1]);
            tg.setStroke(glow);
            tg.setColor(Viz.hsba(hue + v * 0.3, 0.8, 1, 0.08 + depth * 0.12));
            tg.draw(line);
            tg.setStroke(core);
            tg.setColor(Viz.hsba(hue + v * 0.3, 0.6 - v * 0.4, 1, 0.2 + depth * 0.8));
            tg.draw(line);
        }
        Ellipse2D.Double dot = new Ellipse2D.Double();
        for (int i = 0; i < p.length; i++) {
            float v = f.bands[vBand[i]];
            if (v < 0.35f) continue;
            double s = 2 + v * 5;
            tg.setColor(Viz.hsba(hue + 0.1, 0.3, 1, p[i][2]));
            dot.setFrame(p[i][0] - s / 2, p[i][1] - s / 2, s, s);
            tg.fill(dot);
        }

        double os = 1.65 + f.bass * 0.25;
        double[][] q = new double[OCTA.length][];
        for (int i = 0; i < q.length; i++)
            q[i] = project(OCTA[i][0] * os, OCTA[i][1] * os, OCTA[i][2] * os, -ax * 0.7, -ay * 0.8, az, cx, cy, scale);
        tg.setStroke(new BasicStroke(1.2f));
        for (int[] e : OCTA_EDGES) {
            double[] a = q[e[0]], b = q[e[1]];
            tg.setColor(Viz.hsba(hue + 0.5, 0.7, 1, 0.15 + (a[2] + b[2]) * 0.3));
            line.setLine(a[0], a[1], b[0], b[1]);
            tg.draw(line);
        }
        tg.dispose();
        g.drawImage(trail, 0, 0, null);
    }
}
