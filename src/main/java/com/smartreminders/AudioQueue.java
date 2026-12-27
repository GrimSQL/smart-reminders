package com.smartreminders;

import java.io.*;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.sound.sampled.*;
import net.runelite.client.RuneLite;

final class AudioQueue implements AutoCloseable
{
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(8), r -> {
            Thread t = new Thread(r, "Smart Reminders sounds");
            t.setDaemon(true);
            return t;
        }, new ThreadPoolExecutor.DiscardOldestPolicy());

    static boolean safe(String name)
    {
        return name.matches("[a-zA-Z0-9 _().-]{1,120}\\.[wW][aA][vV]") && !name.contains("..");
    }

    static Path directory() throws IOException
    {
        return Files.createDirectories(RuneLite.RUNELITE_DIR.toPath().resolve("notifications"));
    }

    void play(String name, int volume, Consumer<String> result)
    {
        if (!safe(name)) { result.accept("Use a WAV filename in .runelite/notifications"); return; }
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        worker.execute(() -> {
            if (System.nanoTime() > deadline) return;
            try
            {
                Path dir = directory();
                Path path = dir.resolve(name);
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > 4000000)
                    throw new IOException();
                try (AudioInputStream input = AudioSystem.getAudioInputStream(path.toFile());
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
            catch (Exception e) { result.accept("Check audio output and WAV file (PCM, 5s, 4 MB max)."); }
        });
    }

    void clear() { worker.getQueue().clear(); }
    @Override public void close() { worker.shutdownNow(); }
}
