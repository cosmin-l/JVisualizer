package org.example.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.File;
import java.io.IOException;

/** Plays (and loops) an audio file supported by javax.sound: WAV, AIFF, AU. */
public final class FileSource extends PlaybackSource {
    private final File file;
    private AudioInputStream stream;

    public FileSource(File file) {
        this.file = file;
    }

    @Override
    public String name() {
        return "File: " + file.getName();
    }

    @Override
    protected AudioFormat openFormat() throws Exception {
        stream = openStream();
        return stream.getFormat();
    }

    private AudioInputStream openStream() throws Exception {
        AudioInputStream in = AudioSystem.getAudioInputStream(file);
        AudioFormat f = in.getFormat();
        int ch = f.getChannels();
        AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, f.getSampleRate(), 16, ch, ch * 2,
                f.getSampleRate(), false);
        return f.matches(pcm) ? in : AudioSystem.getAudioInputStream(pcm, in);
    }

    @Override
    protected int render(byte[] buf) throws Exception {
        return stream.read(buf, 0, buf.length);
    }

    @Override
    protected void rewind() throws Exception {
        stream.close();
        stream = openStream();
    }

    @Override
    protected void close() {
        try { if (stream != null) stream.close(); } catch (IOException ignored) {}
    }
}
