package com.smartreminders;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.Set;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import org.junit.Test;
import static org.junit.Assert.*;

public class AudioQueueTest
{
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
            try (AudioInputStream input = AudioQueue.open(name);
                 AudioInputStream replay = AudioQueue.open(name))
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
            assertThrows(IOException.class, () -> AudioQueue.open(name));
        }
    }
}
