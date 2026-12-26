package org.example.viz.themes;

import org.example.audio.AudioFrame;
import org.example.viz.Visualizer;
import org.example.viz.Viz;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Demoscene fire fed by the spectrum: bass burns in the middle, treble at the edges. */
public final class Inferno implements Visualizer {
    private static final int[] PAL = Viz.gradient(256, 0x000000, 0x1A0000, 0x7A0A00, 0xD12A00, 0xFF7A00, 0xFFC830, 0xFFF4C0, 0xFFFFFF);
    private BufferedImage img;
    private int[] heat, pix;
    private int fw, fh, seed = 0x9E3779B9;

    @Override
    public String name() {
        return "Inferno";
    }

    private int rand(int bound) {
        seed ^= seed << 13;
        seed ^= seed >>> 17;
        seed ^= seed << 5;
        return (seed >>> 1) % bound;
    }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        int nfw = Math.max(80, Math.min(480, w / 3)), nfh = Math.max(60, Math.min(320, h / 3));
        if (img == null || nfw != fw || nfh != fh) {
            fw = nfw;
            fh = nfh;
            img = new BufferedImage(fw, fh, BufferedImage.TYPE_INT_RGB);
            pix = Viz.pixels(img);
            heat = new int[fw * fh];
        }

        // seed the two bottom rows: flickering hot spots whose density follows the spectrum,
        // mirrored so the bass burns in the centre and the treble at the edges
        for (int x = 0; x < fw; x++) {
            double u = Math.abs(x / (double) (fw - 1) * 2 - 1);
            float v = Math.min(1f, f.band(u * 0.85) * 1.1f + f.beatPulse * 0.2f);
            int chance = (int) (v * v * 1000);
            for (int r = fh - 2; r < fh; r++) {
                heat[r * fw + x] = rand(1000) < chance ? 190 + rand(66) : rand(40);
            }
        }

        // propagate upward with a little sideways drift so it forms tongues
        int k = Math.min(255, (int) (251 + f.level * 3 + f.bass * 3)); // /4 * k/256 -> flame height
        for (int y = 0; y < fh - 2; y++) {
            int r1 = (y + 1) * fw, r2 = (y + 2) * fw, row = y * fw;
            for (int x = 0; x < fw; x++) {
                int xs = x + rand(3) - 1;
                xs = xs < 0 ? 0 : xs >= fw ? fw - 1 : xs;
                int xl = xs == 0 ? 0 : xs - 1, xr = xs == fw - 1 ? xs : xs + 1;
                int sum = heat[r1 + xl] + heat[r1 + xs] + heat[r1 + xr] + heat[r2 + xs];
                int v = (sum * k >> 10) - rand(3);
                heat[row + x] = v < 0 ? 0 : v;
            }
        }
        for (int i = 0; i < pix.length; i++) pix[i] = PAL[heat[i]];

        Viz.bilinear(g);
        int cut = (int) Math.ceil(3.0 * h / fh);           // hide the raw seed rows below the edge
        g.drawImage(img, 0, 0, w, h + cut, null);
    }
}
