package com.rsgitindy.rmstuner

import java.io.OutputStream

internal class FieldRecording(val sampleRate: Int) {
    private val pcm = ByteArray(sampleRate * 8 * 2)
    private var offset = 0

    fun append(samples: ShortArray, count: Int): Boolean {
        val remaining = minOf(count, (pcm.size - offset) / 2)
        repeat(remaining) { i ->
            val sample = samples[i].toInt()
            pcm[offset++] = sample.toByte()
            pcm[offset++] = (sample shr 8).toByte()
        }
        return offset == pcm.size
    }

    fun write(output: OutputStream, note: String) {
        check(offset == pcm.size)
        val comment = note.toByteArray(Charsets.UTF_8)
        val commentSize = comment.size + 1
        val metadataSize = 4 + 8 + commentSize + commentSize % 2
        fun tag(text: String) = output.write(text.toByteArray(Charsets.US_ASCII))
        fun le(value: Int, bytes: Int) {
            repeat(bytes) { i -> output.write(value shr (i * 8) and 255) }
        }
        tag("RIFF")
        le(36 + pcm.size + 8 + metadataSize, 4)
        tag("WAVE")
        tag("fmt ")
        le(16, 4)
        le(1, 2)
        le(1, 2)
        le(sampleRate, 4)
        le(sampleRate * 2, 4)
        le(2, 2)
        le(16, 2)
        tag("data")
        le(pcm.size, 4)
        output.write(pcm)
        tag("LIST")
        le(metadataSize, 4)
        tag("INFO")
        tag("ICMT")
        le(commentSize, 4)
        output.write(comment)
        output.write(0)
        if (commentSize % 2 != 0) output.write(0)
    }
}
