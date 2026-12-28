package com.smartreminders;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.Set;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.mockito.ArgumentCaptor;
import static org.mockito.Mockito.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class AudioQueueTest
{
    private static final AudioQueue.SoundDirectory NO_FILES = () -> { throw new AssertionError("Unexpected disk access"); };

    @org.junit.Rule public org.junit.rules.TemporaryFolder temp = new org.junit.rules.TemporaryFolder();

    @Test
    public void importsOnlyValidWavsAndNeverOverwritesExistingSounds() throws Exception
    {
        net.runelite.client.util.Filepath dir = net.runelite.client.util.Filepath.Unchecked.getRooted(temp.newFolder().toPath());
        net.runelite.client.util.Filepath source = net.runelite.client.util.Filepath.Unchecked.getRooted(temp.newFile("magic.wav").toPath());
        source.write(new byte[50]);
        assertThrows(IOException.class, () -> AudioQueue.importWav(source, dir));
        assertFalse(dir.joinSegment("magic.wav").exists());
        byte[] ping = AudioQueue.load("Ping", NO_FILES);
        source.write(ping);
        AudioQueue.importWav(source, dir);
        source.write(AudioQueue.load("Click", NO_FILES));
        assertThrows(java.nio.file.FileAlreadyExistsException.class, () -> AudioQueue.importWav(source, dir));
        AudioQueue.importWav(dir.joinSegment("magic.wav").rooted(), dir);
        assertArrayEquals(ping, AudioQueue.load("magic.wav", () -> dir));
    }

    private static AudioInputStream decode(String name) throws Exception
    {
        byte[] wav = AudioQueue.load(name, NO_FILES);
        assertTrue(AudioQueue.durationMillis(wav) > 0);
        return javax.sound.sampled.AudioSystem.getAudioInputStream(new java.io.ByteArrayInputStream(wav));
    }

    @Test
    public void rejectsTruncatedAndLongClips() throws Exception
    {
        byte[] wav = AudioQueue.load("Ping", NO_FILES).clone();
        assertEquals(280,AudioQueue.durationMillis(wav));
        assertThrows(IOException.class,() -> AudioQueue.durationMillis(java.util.Arrays.copyOf(wav,45)));
        ByteBuffer fields = ByteBuffer.wrap(wav).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        fields.putInt(24,1000).putInt(28,2000);
        assertThrows(IOException.class,() -> AudioQueue.durationMillis(wav));
        fields.putInt(40,Integer.MAX_VALUE);
        assertThrows(IOException.class,() -> AudioQueue.durationMillis(wav));
    }

    @Test
    public void delegatesPlaybackAndVolumeToRuneLite() throws Exception
    {
        net.runelite.client.audio.AudioPlayer player = org.mockito.Mockito.mock(net.runelite.client.audio.AudioPlayer.class);
        java.util.concurrent.LinkedBlockingQueue<String> results = new java.util.concurrent.LinkedBlockingQueue<>();
        ScheduledExecutorService executor = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        try (AudioQueue queue = new AudioQueue(player, executor, NO_FILES))
        {
            queue.play("Click",50,results::add);
            queue.play("Bell",0,results::add);
            assertEquals("Sound played",results.poll(3,java.util.concurrent.TimeUnit.SECONDS));
            assertEquals("Sound muted",results.poll(3,java.util.concurrent.TimeUnit.SECONDS));
            org.mockito.Mockito.verify(player).play(org.mockito.ArgumentMatchers.any(java.io.InputStream.class),
                org.mockito.ArgumentMatchers.floatThat(db -> Math.abs(db + 6.0206f) < 0.001f));
            org.mockito.Mockito.verifyNoMoreInteractions(player);
        }
        finally { executor.shutdownNow(); }
    }

    @Test
    public void waitsForScheduledCompletionAndDiscardsStaleSounds() throws Exception
    {
        ScheduledExecutorService executor = mock(ScheduledExecutorService.class);
        net.runelite.client.audio.AudioPlayer player = mock(net.runelite.client.audio.AudioPlayer.class);
        ArgumentCaptor<Runnable> start = ArgumentCaptor.forClass(Runnable.class);
        ArgumentCaptor<Runnable> finish = ArgumentCaptor.forClass(Runnable.class);
        java.util.List<String> results = new java.util.ArrayList<>();
        try (AudioQueue queue = new AudioQueue(player, executor, NO_FILES))
        {
            queue.play("Ping", 100, results::add);
            queue.play("Bell", 100, results::add);
            verify(executor).execute(start.capture());
            start.getValue().run();
            verify(executor).schedule(finish.capture(), eq(280L), eq(TimeUnit.MILLISECONDS));
            verifyNoMoreInteractions(executor);
            assertTrue(results.isEmpty());
            queue.clear();
            queue.play("Click", 100, results::add);
            finish.getValue().run();
            verify(executor, times(2)).execute(start.capture());
        }
        start.getValue().run();
        assertTrue(results.isEmpty());
        verify(player).play(any(java.io.InputStream.class), eq(0f));
        verifyNoMoreInteractions(player, executor);
    }

    @Test
    public void builtInsAreDistinctReplayablePcmEffects() throws Exception
    {
        Set<ByteBuffer> effects = new HashSet<>();
        assertTrue(AudioQueue.BUILT_INS.length > 0);
        for (String name : AudioQueue.BUILT_INS)
        {
            assertTrue(AudioQueue.safe(name));
            assertTrue(AudioQueue.isBuiltIn(name));
            assertFalse(AudioQueue.safeWav(name));
            try (AudioInputStream input = decode(name);
                 AudioInputStream replay = decode(name))
            {
                AudioFormat format = input.getFormat();
                assertEquals(AudioFormat.Encoding.PCM_SIGNED, format.getEncoding());
                assertEquals(16, format.getSampleSizeInBits());
                assertEquals(1, format.getChannels());
                assertFalse(format.isBigEndian());
                assertTrue(input.getFrameLength() < format.getFrameRate());
                byte[] pcm = input.readAllBytes();
                assertEquals(input.getFrameLength() * format.getFrameSize(), pcm.length);
                assertArrayEquals(pcm, replay.readAllBytes());
                assertTrue(effects.add(ByteBuffer.wrap(pcm)));
                assertEquals(0, pcm[0] | pcm[1] | pcm[pcm.length - 2] | pcm[pcm.length - 1]);
                int peak = 0;
                for (int i = 0; i < pcm.length; i += 2)
                    peak = Math.max(peak, Math.abs((pcm[i] & 255) | (pcm[i + 1] << 8)));
                assertTrue(name, peak > 1000 && peak <= 16000);
            }
        }
    }

    @Test
    public void onlyExactNamesOrSafeWavFilesAreAccepted()
    {
        assertTrue(AudioQueue.safeWav("Ping.WAV"));
        assertFalse(AudioQueue.isBuiltIn("Ping.WAV"));
        for (String name : new String[]{null, "", "ping", "Ping ", "../Ping", "../Ping.wav", "Ping.mp3"})
        {
            assertFalse(AudioQueue.safe(name));
            assertThrows(IOException.class, () -> AudioQueue.load(name, NO_FILES));
        }
    }
}
