package com.smartreminders;

import java.io.*;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.runelite.client.audio.AudioPlayer;
import net.runelite.client.util.Filepath;

final class AudioQueue implements AutoCloseable
{
    private static final int RATE = 44100;
    private static final int MAX_BYTES = 4_000_000;
    private final AudioPlayer player;

    private final ScheduledExecutorService executor;
    private final ArrayDeque<Runnable> pending = new ArrayDeque<>();
    private boolean active;
    private boolean closed;
    private long generation;

    interface SoundDirectory
    {
        Filepath get() throws IOException;
    }

    private final SoundDirectory directory;

    AudioQueue(AudioPlayer player, ScheduledExecutorService executor, SoundDirectory directory)
    {
        this.player = player;
        this.directory = directory;
        this.executor = executor;
    }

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
        int frames = (int)Math.round(duration * RATE);
        byte[] pcm = new byte[frames * 2];
        for (int i = 0; i < frames; i++)
        {
            double t = i / (double)RATE;
            // Fade both ends to avoid clicks, leaving headroom for the mixer.
            double fade = Math.min(1, Math.min(i / 100.0, (frames - 1 - i) / 400.0));
            int sample = (int)(16000 * fade * signal.applyAsDouble(t));
            pcm[2 * i] = (byte)sample;
            pcm[2 * i + 1] = (byte)(sample >> 8);
        }
        // RIFF/WAVE, mono signed 16-bit little-endian PCM.
        ByteBuffer wav = ByteBuffer.allocate(44 + pcm.length).order(ByteOrder.LITTLE_ENDIAN);
        wav.putInt(0x46464952).putInt(36 + pcm.length).putInt(0x45564157);
        wav.putInt(0x20746d66).putInt(16).putShort((short)1).putShort((short)1);
        wav.putInt(RATE).putInt(RATE * 2).putShort((short)2).putShort((short)16);
        wav.putInt(0x61746164).putInt(pcm.length).put(pcm);
        return wav.array();
    }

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

    static byte[] load(String name, SoundDirectory directory) throws IOException
    {
        if (isBuiltIn(name)) return SOUNDS.get(name);
        if (!safeWav(name)) throw new IOException();
        return readWav(directory.get().joinSegment(name));
    }

    private static byte[] readWav(Filepath path) throws IOException
    {
        if (!path.isFile()) throw new IOException();
        try (InputStream stream = path.openInputStream(LinkOption.NOFOLLOW_LINKS))
        {
            byte[] wav = stream.readNBytes(MAX_BYTES + 1);
            if (wav.length > MAX_BYTES) throw new IOException();
            return wav;
        }
    }

    // AudioPlayer starts playback asynchronously. Pace the queue from the PCM frame count.
    static long durationMillis(byte[] wav) throws IOException
    {
        ByteBuffer in = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
        if (wav.length < 44 || in.getInt() != 0x46464952 || in.getInt() != wav.length - 8
            || in.getInt() != 0x45564157) throw new IOException();
        int rate = 0, stride = 0;
        while (in.remaining() >= 8)
        {
            int id = in.getInt(), length = in.getInt();
            if (length < 0 || length > in.remaining()) throw new IOException();
            int end = in.position() + length;
            if (id == 0x20746d66)
            {
                if (rate != 0 || length < 16 || in.getShort() != 1) throw new IOException();
                int channels = in.getShort();
                rate = in.getInt();
                int bytesPerSecond = in.getInt();
                stride = in.getShort();
                int bits = in.getShort();
                if (channels < 1 || channels > 2 || rate < 1 || rate > 384000 ||
                    bits < 8 || bits > 32 || bits % 8 != 0 || stride != channels * bits / 8 ||
                    bytesPerSecond != rate * stride) throw new IOException();
            }
            else if (id == 0x61746164)
            {
                if (rate == 0 || length == 0 || length % stride != 0 || length / stride > 5 * rate)
                    throw new IOException();
                return (1000L * (length / stride) + rate - 1) / rate;
            }
            if ((length & 1) != 0 && end == wav.length) throw new IOException();
            in.position(end + (length & 1));
        }
        throw new IOException();
    }

    static void importWav(Filepath source, Filepath dir) throws IOException
    {
        String name = source.getFileName();
        if (!safeWav(name)) throw new IOException();
        Filepath target = dir.joinSegment(name);
        byte[] wav = readWav(source);
        durationMillis(wav);
        if (!target.equals(source))
        {
            target.write(wav, StandardOpenOption.CREATE_NEW);
        }
    }

    synchronized void play(String name, int volume, Consumer<String> result)
    {
        if (!safe(name)) { result.accept("Choose a built-in sound or a WAV in the sounds folder"); return; }
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        if (closed) return;
        long ticket = generation;
        if (pending.size() == 8) pending.removeFirst();
        pending.addLast(() -> start(name, volume, result, deadline, ticket));
        if (!active) advance();
    }

    private synchronized void advance()
    {
        active = !pending.isEmpty();
        if (active) executor.execute(pending.removeFirst());
    }

    private void start(String name, int volume, Consumer<String> result, long deadline, long ticket)
    {
        boolean scheduled = false;
        try
        {
            if (System.nanoTime() - deadline > 0) return;
            if (volume <= 0) { report(ticket, result, "Sound muted"); return; }
            byte[] wav = load(name, directory);
            long millis = durationMillis(wav);
            float gain = (float)(20 * Math.log10(Math.min(volume,100) / 100.0));
            synchronized (this)
            {
                if (ticket != generation) return;
                player.play(new ByteArrayInputStream(wav), gain);
            }
            executor.schedule(() -> {
                try { report(ticket, result, "Sound played"); }
                finally { advance(); }
            }, millis, TimeUnit.MILLISECONDS);
            scheduled = true;
        }
        catch (Exception e)
        {
            report(ticket, result, isBuiltIn(name) ? "Check audio output." : "Check audio output and WAV file (PCM, 5s, 4 MB max).");
        }
        finally
        {
            if (!scheduled) advance();
        }
    }

    private synchronized void report(long ticket, Consumer<String> result, String message)
    {
        if (ticket == generation) result.accept(message);
    }

    synchronized void clear()
    {
        generation++;
        pending.clear();
    }

    @Override public synchronized void close()
    {
        closed = true;
        clear();
    }
}
