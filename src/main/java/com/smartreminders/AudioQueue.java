package com.smartreminders;

import java.io.*;
import java.nio.file.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;
import javax.sound.sampled.*;
import net.runelite.client.RuneLite;

final class AudioQueue implements AutoCloseable
{
    private static final AudioFormat FORMAT = new AudioFormat(44100, 16, 1, true, false);
    private static final Map<String, byte[]> SOUNDS = new LinkedHashMap<>();
    static
    {
        SOUNDS.put("Ping", effect(0.28, t -> wave(1150, t) * Math.exp(-13 * t)));
        SOUNDS.put("Pop", effect(0.12, t -> wave(780 - 2900 * t, t) * Math.exp(-32 * t)));
        SOUNDS.put("Click", effect(0.04, t -> (0.6 * wave(1850, t) + 0.4 * wave(3130, t)) * Math.exp(-90 * t)));
        SOUNDS.put("Bell", effect(0.65, t -> (0.7 * wave(740, t) + 0.3 * wave(1900, t)) * Math.exp(-7 * t)));
        SOUNDS.put("Bubble", effect(0.18, t -> wave(340 + 2600 * t, t) * Math.exp(-14 * t)));
        SOUNDS.put("Buzz", effect(0.24, t -> Math.tanh(3 * wave(210, t)) * (0.7 + 0.3 * wave(32, t))));
        SOUNDS.put("Radar", effect(0.48, t -> wave(1420, t) * (0.55 + 0.45 * wave(4, t)) * Math.exp(-4 * t)));
        SOUNDS.put("Alarm", effect(0.5, t -> wave(930, t) * (0.5 + 0.5 * wave(6, t))));
    }
    static final String[] BUILT_INS = SOUNDS.keySet().toArray(new String[0]);

    private static double wave(double frequency, double seconds)
    {
        return Math.sin(2 * Math.PI * frequency * seconds);
    }

    private static byte[] effect(double duration, DoubleUnaryOperator signal)
    {
        int frames = (int)Math.round(duration * FORMAT.getSampleRate());
        byte[] pcm = new byte[frames * 2];
        for (int i = 0; i < frames; i++)
        {
            double t = i / (double)FORMAT.getSampleRate();
            // Fade both ends to avoid clicks, leaving headroom for the mixer.
            double fade = Math.min(1, Math.min(i / 100.0, (frames - 1 - i) / 400.0));
            int sample = (int)(16000 * fade * signal.applyAsDouble(t));
            pcm[2 * i] = (byte)sample;
            pcm[2 * i + 1] = (byte)(sample >> 8);
        }
        return pcm;
    }

    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(8), r -> {
            Thread t = new Thread(r, "Smart Reminders sounds");
            t.setDaemon(true);
            return t;
        }, new ThreadPoolExecutor.DiscardOldestPolicy());

    static boolean safe(String name)
    {
        return isBuiltIn(name) || safeWav(name);
    }

    static boolean isBuiltIn(String name)
    {
        return SOUNDS.containsKey(name);
    }

    static boolean safeWav(String name)
    {
        return name != null && name.matches("[a-zA-Z0-9 _().-]{1,120}\\.[wW][aA][vV]") && !name.contains("..");
    }

    static AudioInputStream open(String name) throws IOException, UnsupportedAudioFileException
    {
        byte[] pcm = SOUNDS.get(name);
        if (pcm != null)
            return new AudioInputStream(new ByteArrayInputStream(pcm), FORMAT, pcm.length / FORMAT.getFrameSize());
        if (!safeWav(name)) throw new IOException();
        Path path = directory().resolve(name);
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > 4000000)
            throw new IOException();
        return AudioSystem.getAudioInputStream(path.toFile());
    }

    static Path directory() throws IOException
    {
        return Files.createDirectories(RuneLite.RUNELITE_DIR.toPath().resolve("notifications"));
    }

    void play(String name, int volume, Consumer<String> result)
    {
        if (!safe(name)) { result.accept("Choose a built-in sound or a WAV in .runelite/notifications"); return; }
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        worker.execute(() -> {
            if (System.nanoTime() > deadline) return;
            try
            {
                try (AudioInputStream input = open(name);
                     Clip clip = AudioSystem.getClip())
                {
                    if (input.getFrameLength() <= 0 || input.getFormat().getFrameRate() <= 0 ||
                        input.getFrameLength() > input.getFormat().getFrameRate() * 5) throw new IOException();
                    clip.open(input);
                    if (volume == 0) return;
                    if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN))
                    {
                        FloatControl gain = (FloatControl)clip.getControl(FloatControl.Type.MASTER_GAIN);
                        gain.setValue(Math.max(gain.getMinimum(), (float)(20 * Math.log10(volume / 100.0))));
                    }
                    CountDownLatch completed = new CountDownLatch(1);
                    clip.addLineListener(event -> {
                        if (event.getType() == LineEvent.Type.STOP) completed.countDown();
                    });
                    clip.start();
                    completed.await(clip.getMicrosecondLength() / 1000 + 250, TimeUnit.MILLISECONDS);
                    result.accept("Sound played");
                }
            }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            catch (Exception e)
            {
                result.accept(isBuiltIn(name) ? "Check audio output." : "Check audio output and WAV file (PCM, 5s, 4 MB max).");
            }
        });
    }

    void clear() { worker.getQueue().clear(); }
    @Override public void close() { worker.shutdownNow(); }
}
