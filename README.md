# JVisualizer

A Winamp-inspired music visualizer written in plain Java: Swing for graphics, `javax.sound` for audio, and no third-party dependencies. It shows whatever your PC is playing, so music from Spotify, YouTube or a game appears on screen live. It has 32 themes, from the classic Winamp spectrum to MilkDrop-style liquid feedback, AVS-style tunnels, northern lights and analog VU meters.

![Synthwave](docs/screenshots/13-synthwave.png)

## Features

- **32 visualizer themes**, switchable live, with optional auto-cycling
- **System audio capture** on Windows (WASAPI loopback, called directly via Java 25's Foreign Function & Memory API). No "Stereo Mix" or drivers needed.
- **Audio files** (WAV / AIFF / AU) via open dialog or drag & drop, **microphone / line-in**, and a **built-in demo synth**
- **Real-time analysis**: 2048-point FFT, 64 log-spaced bands, automatic gain, and beat detection
- **Visuals in sync with the sound**: analysis follows the audio line's actual playback position
- Fullscreen, an on-screen info overlay, and a right-click menu

## Requirements

- **JDK 25** or newer
- **Windows** for system audio capture. Everything else works on any OS; elsewhere, startup falls back to the demo synth.

## Running

```bash
gradlew run                          # visualize whatever your PC is playing
gradlew run --args="song.wav"        # play and visualize a file
gradlew build                        # build the jar, the .exe and the .msi installer
java -jar build/libs/JVisualizer-1.0-SNAPSHOT.jar [song.wav]
```

System audio capture calls native Windows APIs, so the JVM needs `--enable-native-access=ALL-UNNAMED`. It's already set for `gradlew run`, in the jar manifest, and in the packaged `.exe`. If you launch from an IDE, add it to the run configuration's VM options.

## Windows executable and installer

On Windows, `gradlew build` also produces:

| Output | What it is |
| --- | --- |
| `build/jpackage/JVisualizer/JVisualizer.exe` | Native launcher with a bundled, trimmed Java runtime (~76 MB folder). Needs no installed Java. Copy or zip the whole `JVisualizer` folder, because the exe needs its `app` and `runtime` subfolders. |
| `build/jpackage/JVisualizer-1.0.0.msi` | Installer (~22 MB) that installs `JVisualizer.exe` to `Program Files\JVisualizer`. It lets you choose the folder, adds a Start-menu entry and an optional desktop shortcut, and appears in *Apps & features* for uninstalling. Newer MSIs upgrade older installs in place. |

They can also be built on their own with `gradlew packageExe` or `gradlew packageMsi`.

Both use `jpackage`, which ships with the JDK. The MSI also needs the **WiX Toolset** (v4 or later). If WiX is missing, the build skips the MSI with a warning that says how to install it:

```bash
dotnet tool install --global wix --version 5.0.2
wix extension add --global WixToolset.Util.wixext/5.0.2 WixToolset.UI.wixext/5.0.2
```

The installer version comes from `appVersion` in `build.gradle.kts`; jpackage needs a numeric version such as `1.0.0`. Raise it for each release so the MSI upgrades existing installs. The app icon is `packaging/windows/JVisualizer.ico`.

## Themes

| | |
|:---:|:---:|
| ![Classic Spectrum](docs/screenshots/01-classic-spectrum.png) | ![Phosphor Scope](docs/screenshots/02-phosphor-scope.png) |
| **1. Classic Spectrum**<br>Segmented green→red LED bars with falling peak caps, straight out of Winamp | **2. Phosphor Scope**<br>Oscilloscope that stays steady on screen, with glowing phosphor trails |
| ![Liquid Flow](docs/screenshots/03-liquid-flow.png) | ![Hyperspace](docs/screenshots/04-hyperspace.png) |
| **3. Liquid Flow**<br>MilkDrop-style feedback: each frame is zoomed, rotated and warped, with new random motion settings every few seconds | **4. Hyperspace**<br>AVS-style starfield; warp speed follows the bass, each star glows with its own frequency band |
| ![Sunburst](docs/screenshots/05-sunburst.png) | ![Superscope Sphere](docs/screenshots/06-superscope-sphere.png) |
| **5. Sunburst**<br>Radial mirrored spectrum around a beating core, smeared outward by a zoom trail | **6. Superscope Sphere**<br>A nod to AVS SuperScope: a rotating 3D sphere of points shaped by the spectrum |
| ![Spectrogram Waterfall](docs/screenshots/07-spectrogram-waterfall.png) | ![Inferno](docs/screenshots/08-inferno.png) |
| **7. Spectrogram Waterfall**<br>Scrolling log-frequency spectrogram with a live spectrum underneath | **8. Inferno**<br>Demoscene fire: bass burns in the centre, treble at the edges |
| ![Plasma](docs/screenshots/09-plasma.png) | ![Tunnel](docs/screenshots/10-tunnel.png) |
| **9. Plasma**<br>Classic sine plasma whose colours cycle faster with the bass | **10. Tunnel**<br>Texture tunnel; the bass sets your speed, the walls light up with the spectrum |
| ![Kaleidoscope](docs/screenshots/11-kaleidoscope.png) | ![Ridgelines](docs/screenshots/12-ridgelines.png) |
| **11. Kaleidoscope**<br>Spectrum and waveform mirrored 8-fold; beats drop glowing gems | **12. Ridgelines**<br>Stacked spectrum history, in the style of the classic pulsar plot |
| ![Synthwave](docs/screenshots/13-synthwave.png) | ![Fireworks](docs/screenshots/14-fireworks.png) |
| **13. Synthwave**<br>Striped retro sun and neon wireframe terrain built from scrolling spectrum history | **14. Fireworks**<br>Beats launch bursts; a spectral fountain sprays sparks from the bottom |
| ![Analog VU Meters](docs/screenshots/15-analog-vu-meters.png) | ![Digital Rain](docs/screenshots/16-digital-rain.png) |
| **15. Analog VU Meters**<br>Bass / mid / treble needles with spring-damped movement and clip LEDs | **16. Digital Rain**<br>Falling glyph columns; each column's speed follows its frequency band |
| ![Neon Mirror](docs/screenshots/17-neon-mirror.png) | ![Aurora](docs/screenshots/18-aurora.png) |
| **17. Neon Mirror**<br>Modern rounded glowing bars with floating peak dots and a mirror reflection | **18. Aurora**<br>Northern-lights curtains whose height follows the spectrum, over a mountain skyline |
| ![Ripple Pool](docs/screenshots/19-ripple-pool.png) | ![Lava Lamp](docs/screenshots/20-lava-lamp.png) |
| **19. Ripple Pool**<br>Water simulation: beats drop stones, the treble makes it rain, and the tiled floor refracts | **20. Lava Lamp**<br>Seven metaballs drift and swell, each driven by its own slice of the spectrum |
| ![Hex Pulse](docs/screenshots/21-hex-pulse.png) | ![Galaxy](docs/screenshots/22-galaxy.png) |
| **21. Hex Pulse**<br>Honeycomb that lights from the centre (bass) out to the rim (treble); beats send shockwaves out | **22. Galaxy**<br>Tilted spiral galaxy; the bass sets the spin, stars glow with the band matching their distance from the core |
| ![Radar](docs/screenshots/23-radar.png) | ![Vector Geodesic](docs/screenshots/24-vector-geodesic.png) |
| **23. Radar**<br>Green CRT sweep that paints a polar spectrogram, bass at the centre and treble at the rim | **24. Vector Geodesic**<br>Glowing geodesic sphere whose vertices spike with the spectrum, inside a counter-rotating octahedron |
| ![Geiss Haze](docs/screenshots/25-geiss-haze.png) | ![Dot Plane](docs/screenshots/26-dot-plane.png) |
| **25. Geiss Haze**<br>A nod to the Geiss plug-in: the waveform melts through swirling warp maps and slowly morphing palettes | **26. Dot Plane**<br>A nod to AVS Dot Plane: a rotating sheet of dots with the spectrum rolling across it |
| ![Dot Fountain](docs/screenshots/27-dot-fountain.png) | ![Bass Spin](docs/screenshots/28-bass-spin.png) |
| **27. Dot Fountain**<br>A nod to AVS Dot Fountain: rings of dots thrown up by the spectrum, falling back around a spinning bowl | **28. Bass Spin**<br>A nod to AVS Bass Spin: two counter-rotating rotors sweep out glowing blades, driven by the low end |
| ![Roto Zoomer](docs/screenshots/29-roto-zoomer.png) | ![Interference](docs/screenshots/30-interference.png) |
| **29. Roto Zoomer**<br>A live spectrum tile, spun, zoomed and mirrored to infinity | **30. Interference**<br>Two drifting ring patterns beat against each other; beats split the RGB channels |
| ![Julia Morph](docs/screenshots/31-julia-morph.png) | ![Texer Swarm](docs/screenshots/32-texer-swarm.png) |
| **31. Julia Morph**<br>MilkDrop-style fractal: a Julia set pushed around by the music | **32. Texer Swarm**<br>A nod to AVS Texer: hundreds of additive glow sprites strung along a morphing 3D knot |

*Screenshots show the built-in demo synth, rendered at 800×450.*

## Controls

| Key | Action |
| --- | --- |
| Right / Left | next / previous theme |
| 1–9, 0 | jump to themes 1–10 |
| Shift + 1–9, 0 | jump to themes 11–20 |
| Ctrl + 1–9, 0 | jump to themes 21–30 (themes 31–32: arrows or the right-click menu) |
| A | auto-cycle themes every 20 s |
| S | system audio (what you hear) |
| M | microphone / line-in |
| D | built-in demo synth |
| O, or drag & drop | open a WAV / AIFF / AU file |
| Space | pause / resume |
| F, Enter, double-click | toggle fullscreen |
| Tab | pin / hide the info overlay |
| H, F1 | help |
| Right-click | menu with all themes and sources |
| Esc | leave fullscreen / close help / quit |

## Audio sources

| Source | Notes |
| --- | --- |
| **System audio** (default) | WASAPI loopback of the default Windows output device. Follows the device if you switch outputs, for example when you plug in headphones. Shows nothing while nothing is playing. |
| **Files** | WAV, AIFF and AU, played through your speakers and looped. MP3 would need an extra decoder library. |
| **Microphone / line-in** | The default recording device. Automatic gain keeps quiet inputs visible. |
| **Demo synth** | A small procedural techno loop with a breakdown every 16 bars. Useful for testing without any audio. |

If a source fails to open, the app shows the reason on screen and falls back to the demo synth.

## Project layout

```
src/main/java/org/example/
├── Main.java                  entry point
├── audio/
│   ├── AudioSource.java       base class for sources (writes into a SampleBuffer)
│   ├── LoopbackSource.java    Windows system audio via WASAPI + FFM API
│   ├── FileSource.java        WAV / AIFF / AU playback
│   ├── MicSource.java         microphone / line-in capture
│   ├── DemoSource.java        procedural demo synth
│   ├── PlaybackSource.java    shared playback logic (speaker output + position tracking)
│   ├── SampleBuffer.java      thread-safe ring buffer indexed by frame number
│   ├── FFT.java               radix-2 FFT
│   ├── Analyzer.java          spectrum, bands, auto-gain, beat detection
│   └── AudioFrame.java        per-frame analysis snapshot handed to themes
└── viz/
    ├── Visualizer.java        theme interface
    ├── VisualizerPanel.java   frame loop, input, HUD, theme list
    ├── Viz.java               drawing helpers (palettes, fades, resampling)
    └── themes/                the 32 themes
```

## Writing a theme

Implement `Visualizer` and add an instance to `VisualizerPanel.allThemes()`:

```java
public final class MyTheme implements Visualizer {
    @Override public String name() { return "My Theme"; }

    @Override
    public void render(Graphics2D g, int w, int h, AudioFrame f) {
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        int r = (int) (Math.min(w, h) * 0.4 * f.bass);          // 0..1 bass level
        g.setColor(Viz.hsb(f.time * 0.1, 0.8, 0.5 + f.beatPulse * 0.5));
        g.fillOval(w / 2 - r, h / 2 - r, r * 2, r * 2);
    }
}
```

`AudioFrame` provides:
- `wave`: the most recent 2048 samples
- `bands`: 64 smoothed log-spaced levels; `band(u)` interpolates them
- `spectrumAt(hz)`: the level at a given frequency
- `bass`, `mid`, `treble`, `level`: summary levels
- `beat` / `beatPulse`: true on a detected beat / a pulse that decays after it
- `dt` and `time`: seconds since the last frame / since start

Themes that use trails usually keep a `BufferedImage` and darken it each frame with `Viz.fade()`.
