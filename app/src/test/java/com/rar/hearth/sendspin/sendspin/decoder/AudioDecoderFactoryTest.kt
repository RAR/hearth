package com.rar.hearth.sendspin.sendspin.decoder

import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plain JVM: the stubbed MediaCodecList finds no decoder, i.e. a device without FLAC/Opus. */
class AudioDecoderFactoryTest {

    @Test
    fun pcmIsAlwaysAvailable() {
        assertTrue(AudioDecoderFactory.create("PCM") is PcmDecoder)
    }

    @Test
    fun aCodecWeCannotDecodeIsRefusedNotPlayedRaw() {
        // Passing FLAC/Opus bytes through as PCM is full-scale noise on the speaker.
        for (codec in listOf("flac", "opus", "vorbis")) {
            assertThrows(codec, IllegalArgumentException::class.java) { AudioDecoderFactory.create(codec) }
        }
    }
}
