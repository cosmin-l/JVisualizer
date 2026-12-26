package org.example.viz;

import org.example.audio.AudioFrame;

import java.awt.Graphics2D;

/** A visualizer theme. render() is called on the Swing thread once per frame. */
public interface Visualizer {
    String name();

    /** Draw the whole w x h area for this frame. */
    void render(Graphics2D g, int w, int h, AudioFrame f);
}
