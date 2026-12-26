package org.example.viz;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/** Small drawing helpers shared by the themes. */
public final class Viz {
    private Viz() {}

    /** Resamples to n values: max-pooling when shrinking, linear interpolation when growing. */
    public static float[] resample(float[] src, int n) {
        float[] out = new float[n];
        int len = src.length;
        if (n <= len) {
            for (int i = 0; i < n; i++) {
                int a = i * len / n, b = Math.max(a + 1, (i + 1) * len / n);
                float m = 0;
                for (int k = a; k < b; k++) m = Math.max(m, src[k]);
                out[i] = m;
            }
        } else {
            for (int i = 0; i < n; i++) {
                double p = i * (len - 1) / (double) (n - 1);
                int a = (int) p, b = Math.min(a + 1, len - 1);
                double fr = p - a;
                out[i] = (float) (src[a] * (1 - fr) + src[b] * fr);
            }
        }
        return out;
    }

    /** Returns img if it already has this size, otherwise a fresh black RGB image. */
    public static BufferedImage ensure(BufferedImage img, int w, int h) {
        w = Math.max(1, w);
        h = Math.max(1, h);
        if (img != null && img.getWidth() == w && img.getHeight() == h) return img;
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    }

    public static int[] pixels(BufferedImage img) {
        return ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
    }

    /** Multiplies every channel by factor/256; always converges to true black (no ghosting). */
    public static void fade(int[] data, int factor) {
        for (int i = 0; i < data.length; i++) {
            int p = data[i];
            if (p == 0) continue;
            data[i] = ((((p & 0xFF00FF) * factor) >>> 8) & 0xFF00FF) | ((((p & 0xFF00) * factor) >>> 8) & 0xFF00);
        }
    }

    /** Builds a size-entry palette from evenly spaced 0xRRGGBB stops. */
    public static int[] gradient(int size, int... stops) {
        int[] pal = new int[size];
        for (int i = 0; i < size; i++) {
            double p = i / (double) (size - 1) * (stops.length - 1);
            int a = Math.min((int) p, stops.length - 2);
            pal[i] = lerpRgb(stops[a], stops[a + 1], (float) (p - a));
        }
        return pal;
    }

    public static int lerpRgb(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    public static Color hsb(double h, double s, double b) {
        return new Color(Color.HSBtoRGB((float) h, (float) clamp(s), (float) clamp(b)));
    }

    public static Color hsba(double h, double s, double b, double a) {
        int rgb = Color.HSBtoRGB((float) h, (float) clamp(s), (float) clamp(b));
        return new Color((rgb & 0xFFFFFF) | ((int) (clamp(a) * 255) << 24), true);
    }

    public static double clamp(double v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    public static void smooth(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    public static void bilinear(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }
}
