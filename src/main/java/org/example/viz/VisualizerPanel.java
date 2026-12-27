package org.example.viz;

import org.example.audio.Analyzer;
import org.example.audio.AudioFrame;
import org.example.audio.AudioSource;
import org.example.audio.DemoSource;
import org.example.audio.FileSource;
import org.example.audio.LoopbackSource;
import org.example.audio.MicSource;
import org.example.viz.themes.*;

import javax.swing.ButtonGroup;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.TransferHandler;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.List;

/** The visualizer surface: drives the frame loop, owns the audio source and draws the HUD. */
public final class VisualizerPanel extends JPanel {
    public static List<Visualizer> allThemes() {
        return List.of(new ClassicSpectrum(), new Oscilloscope(), new LiquidFlow(), new Hyperspace(),
                new Sunburst(), new Superscope(), new Waterfall(), new Inferno(),
                new Plasma(), new Tunnel(), new Kaleidoscope(), new Ridgelines(),
                new Synthwave(), new Fireworks(), new VuMeters(), new MatrixRain(),
                new NeonMirror(), new Aurora(), new RipplePool(), new LavaLamp(),
                new HexPulse(), new Galaxy(), new Radar(), new Wireframe(),
                new GeissHaze(), new DotPlane(), new DotFountain(), new BassSpin(),
                new RotoZoomer(), new Interference(), new JuliaMorph(), new TexerSwarm());
    }

    private static final Color LCD = new Color(0, 230, 90);
    private static final Font HUD_FONT = new Font(Font.MONOSPACED, Font.BOLD, 13);
    private static final String[] HELP = {
            "Right / Left        switch theme",
            "1-9, 0              jump to theme 1-10",
            "Shift + 1-9, 0      jump to theme 11-20",
            "Ctrl + 1-9, 0       jump to theme 21-30",
            "A                   auto-cycle themes",
            "O / drag & drop     open WAV / AIFF / AU file",
            "S                   system audio (what you hear)",
            "D                   demo synth",
            "M                   line-in / microphone",
            "Space               pause / resume",
            "F or Enter          toggle fullscreen",
            "Tab                 show / hide info",
            "H or F1             this help",
            "Right-click         menu",
            "Esc                 leave fullscreen / quit",
    };

    private final List<Visualizer> themes = allThemes();
    private final Analyzer analyzer = new Analyzer();
    private AudioSource source;
    private int index;
    private long lastNanos;
    private float fps = 60;
    private double hudTimer = 6, cycleTimer;
    private boolean pinHud, showHelp, autoCycle, fullscreen;
    private Rectangle windowedBounds;
    private String message;
    private double messageTimer;
    private File lastDir;

    public VisualizerPanel() {
        setBackground(Color.BLACK);
        setPreferredSize(new Dimension(1024, 576));
        setFocusable(true);
        installInput();
        new Timer(1000 / 75, e -> repaint()).start();
    }

    // ------------------------------------------------------------------ sources

    public void playDemo() { setSource(new DemoSource()); }

    public void playMic() { setSource(new MicSource()); }

    public void playSystem() { setSource(new LoopbackSource()); }

    public void playFile(File file) {
        lastDir = file.getParentFile();
        setSource(new FileSource(file));
    }

    private void setSource(AudioSource next) {
        if (source != null) source.stop();
        source = null;
        try {
            next.start();
            source = next;
            flash(next.name());
        } catch (Exception e) {
            String why = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            flash("Can't open " + next.name().replace("File: ", "") + ": " + why);
            if (!(next instanceof DemoSource)) {
                try { DemoSource d = new DemoSource(); d.start(); source = d; } catch (Exception ignored) {}
            }
        }
    }

    public void shutdown() {
        if (source != null) source.stop();
    }

    private void openFileDialog() {
        JFileChooser fc = new JFileChooser(lastDir);
        fc.setFileFilter(new FileNameExtensionFilter("Audio (wav, aiff, au)", "wav", "aif", "aiff", "au"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) playFile(fc.getSelectedFile());
    }

    private void togglePause() {
        if (source == null) return;
        source.setPaused(!source.isPaused());
        flash(source.isPaused() ? "Paused" : "Playing");
    }

    // ------------------------------------------------------------------ themes

    private void selectTheme(int i) {
        index = Math.floorMod(i, themes.size());
        cycleTimer = 0;
        hudTimer = 3;
        JFrame frame = frame();
        if (frame != null) frame.setTitle("JVisualizer - " + themes.get(index).name());
    }

    private void flash(String text) {
        message = text;
        messageTimer = 3;
        hudTimer = Math.max(hudTimer, 3);
    }

    private JFrame frame() {
        return (JFrame) SwingUtilities.getWindowAncestor(this);
    }

    private void toggleFullscreen() {
        JFrame f = frame();
        if (f == null) return;
        fullscreen = !fullscreen;
        f.dispose();
        f.setUndecorated(fullscreen);
        if (fullscreen) {
            windowedBounds = f.getBounds();
            f.setBounds(f.getGraphicsConfiguration().getBounds());
        } else if (windowedBounds != null) {
            f.setBounds(windowedBounds);
        }
        f.setVisible(true);
        requestFocusInWindow();
    }

    // ------------------------------------------------------------------ input

    private void installInput() {
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int k = e.getKeyCode();
                switch (k) {
                    case KeyEvent.VK_RIGHT, KeyEvent.VK_N -> selectTheme(index + 1);
                    case KeyEvent.VK_LEFT, KeyEvent.VK_P -> selectTheme(index - 1);
                    case KeyEvent.VK_A -> { autoCycle = !autoCycle; flash("Auto-cycle " + (autoCycle ? "on" : "off")); }
                    case KeyEvent.VK_O -> openFileDialog();
                    case KeyEvent.VK_D -> playDemo();
                    case KeyEvent.VK_M -> playMic();
                    case KeyEvent.VK_S -> playSystem();
                    case KeyEvent.VK_SPACE -> togglePause();
                    case KeyEvent.VK_F, KeyEvent.VK_ENTER -> toggleFullscreen();
                    case KeyEvent.VK_TAB -> { pinHud = !pinHud; hudTimer = pinHud ? 1 : 0; }
                    case KeyEvent.VK_H, KeyEvent.VK_F1 -> showHelp = !showHelp;
                    case KeyEvent.VK_ESCAPE -> {
                        if (showHelp) showHelp = false;
                        else if (fullscreen) toggleFullscreen();
                        else { JFrame f = frame(); if (f != null) f.dispatchEvent(new java.awt.event.WindowEvent(f, java.awt.event.WindowEvent.WINDOW_CLOSING)); }
                    }
                    default -> {
                        int digit = k == KeyEvent.VK_0 ? 9 : (k >= KeyEvent.VK_1 && k <= KeyEvent.VK_9 ? k - KeyEvent.VK_1 : -1);
                        int target = digit + (e.isControlDown() ? 20 : e.isShiftDown() ? 10 : 0);
                        if (digit >= 0 && target < themes.size()) selectTheme(target);
                    }
                }
            }
        });
        setFocusTraversalKeysEnabled(false); // let Tab reach the key listener

        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { maybeMenu(e); }
            @Override public void mouseReleased(MouseEvent e) { maybeMenu(e); }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) toggleFullscreen();
            }
        });

        setTransferHandler(new TransferHandler() {
            @Override
            public boolean canImport(TransferSupport s) {
                return s.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }

            @Override
            public boolean importData(TransferSupport s) {
                try {
                    @SuppressWarnings("unchecked")
                    List<File> files = (List<File>) s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    if (files.isEmpty()) return false;
                    playFile(files.getFirst());
                    return true;
                } catch (Exception ex) {
                    return false;
                }
            }
        });
    }

    private void maybeMenu(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        JPopupMenu menu = new JPopupMenu();
        JMenu themeMenu = new JMenu("Theme");
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < themes.size(); i++) {
            int idx = i;
            JRadioButtonMenuItem item = new JRadioButtonMenuItem((i + 1) + ". " + themes.get(i).name(), i == index);
            item.addActionListener(a -> selectTheme(idx));
            group.add(item);
            themeMenu.add(item);
        }
        menu.add(themeMenu);
        JCheckBoxMenuItem cycle = new JCheckBoxMenuItem("Auto-cycle themes", autoCycle);
        cycle.addActionListener(a -> autoCycle = cycle.isSelected());
        menu.add(cycle);
        menu.addSeparator();
        menu.add(item("Open file...", this::openFileDialog));
        menu.add(item("System audio", this::playSystem));
        menu.add(item("Demo synth", this::playDemo));
        menu.add(item("Line-in / microphone", this::playMic));
        menu.add(item(source != null && source.isPaused() ? "Resume" : "Pause", this::togglePause));
        menu.addSeparator();
        menu.add(item(fullscreen ? "Exit fullscreen" : "Fullscreen", this::toggleFullscreen));
        menu.add(item("Help", () -> showHelp = !showHelp));
        menu.show(this, e.getX(), e.getY());
    }

    private static JMenuItem item(String text, Runnable action) {
        JMenuItem it = new JMenuItem(text);
        it.addActionListener(a -> action.run());
        return it;
    }

    // ------------------------------------------------------------------ rendering

    @Override
    protected void paintComponent(Graphics g0) {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 1 / 60f : Math.min(0.1f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        fps += (1 / Math.max(dt, 1e-4f) - fps) * 0.05f;

        if (autoCycle && (cycleTimer += dt) > 20) selectTheme(index + 1);
        hudTimer = pinHud ? 1 : Math.max(0, hudTimer - dt);
        messageTimer = Math.max(0, messageTimer - dt);

        int w = getWidth(), h = getHeight();
        AudioFrame frame = analyzer.update(source, dt);
        Graphics2D g = (Graphics2D) g0.create();
        try {
            themes.get(index).render(g, w, h, frame);
        } finally {
            g.dispose();
        }
        Graphics2D hud = (Graphics2D) g0.create();
        drawHud(hud, w, h);
        hud.dispose();
        Toolkit.getDefaultToolkit().sync();
    }

    private void drawHud(Graphics2D g, int w, int h) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setFont(HUD_FONT);
        FontMetrics fm = g.getFontMetrics();
        int lh = fm.getHeight();

        float alpha = (float) Math.min(1, hudTimer);
        if (alpha > 0.01f) {
            g.setComposite(AlphaComposite.SrcOver.derive(alpha));
            String src = source == null ? "No source" : source.name() + (source.isPaused() ? "  [PAUSED]" : "");
            String[] lines = {
                    "JVISUALIZER  ::  " + (index + 1) + "/" + themes.size() + "  " + themes.get(index).name(),
                    src + (autoCycle ? "  |  auto-cycle" : ""),
                    String.format("%.0f fps  |  H = help", fps),
            };
            int bw = 0;
            for (String s : lines) bw = Math.max(bw, fm.stringWidth(s));
            g.setColor(new Color(0, 0, 0, 170));
            g.fillRoundRect(10, 10, bw + 20, lh * lines.length + 12, 8, 8);
            g.setColor(new Color(0, 160, 60, 200));
            g.drawRoundRect(10, 10, bw + 20, lh * lines.length + 12, 8, 8);
            g.setColor(LCD);
            for (int i = 0; i < lines.length; i++) g.drawString(lines[i], 20, 16 + fm.getAscent() + i * lh);
        }

        if (messageTimer > 0 && message != null) {
            g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, messageTimer)));
            int mw = fm.stringWidth(message);
            int x = (w - mw) / 2, y = h - 30;
            g.setColor(new Color(0, 0, 0, 180));
            g.fillRoundRect(x - 12, y - fm.getAscent() - 6, mw + 24, lh + 10, 8, 8);
            g.setColor(LCD);
            g.drawString(message, x, y);
        }

        if (showHelp) {
            g.setComposite(AlphaComposite.SrcOver);
            int bw = 0;
            for (String s : HELP) bw = Math.max(bw, fm.stringWidth(s));
            int bh = lh * (HELP.length + 2) + 16;
            int x = (w - bw) / 2 - 20, y = (h - bh) / 2;
            g.setColor(new Color(0, 0, 0, 215));
            g.fillRoundRect(x, y, bw + 40, bh, 10, 10);
            g.setColor(new Color(0, 160, 60));
            g.drawRoundRect(x, y, bw + 40, bh, 10, 10);
            g.setColor(Color.WHITE);
            g.drawString("KEYS", x + 20, y + 12 + fm.getAscent());
            g.setColor(LCD);
            for (int i = 0; i < HELP.length; i++) g.drawString(HELP[i], x + 20, y + 12 + fm.getAscent() + (i + 2) * lh);
        }
    }
}
