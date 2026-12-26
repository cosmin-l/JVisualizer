package org.example;

import org.example.viz.VisualizerPanel;

import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Image;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * JVisualizer - a Winamp-inspired audio visualizer.
 * Usage: java org.example.Main [file.wav]   (without a file it visualizes the system audio output)
 */
public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("JVisualizer");
            VisualizerPanel panel = new VisualizerPanel();
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    panel.shutdown();
                    System.exit(0);
                }
            });
            List<Image> icons = new ArrayList<>();
            for (String res : new String[]{"/icon-64.png", "/icon-256.png"}) {
                URL url = Main.class.getResource(res);
                if (url != null) icons.add(new ImageIcon(url).getImage());
            }
            frame.setIconImages(icons);
            frame.setContentPane(panel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            panel.requestFocusInWindow();

            if (args.length > 0) panel.playFile(new File(args[0]));
            else panel.playSystem();   // falls back to the demo synth if capture is unavailable
        });
    }
}
