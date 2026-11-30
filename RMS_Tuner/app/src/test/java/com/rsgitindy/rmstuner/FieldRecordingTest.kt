package com.rsgitindy.rmstuner

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class FieldRecordingTest {
    @Test fun writesExactlyEightSecondsAndKeepsTheNote() {
        val stream = FieldRecording(48000)
        val hop = ShortArray(1024) { (-1234).toShort() }
        repeat(374) { assertFalse(stream.append(hop, hop.size)) }
        assertTrue(stream.append(hop, hop.size))
        val output = ByteArrayOutputStream()
        stream.write(output, "Gig – room noise")
        val bytes = output.toByteArray()
        val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", bytes.copyOfRange(0, 4).decodeToString())
        assertEquals(bytes.size - 8, header.getInt(4))
        assertEquals(48000, header.getInt(24))
        assertEquals(768000, header.getInt(40))
        assertEquals(-1234, header.getShort(44).toInt())
        assertEquals(-1234, header.getShort(44 + 768000 - 2).toInt())
        assertEquals("LIST", bytes.copyOfRange(768044, 768048).decodeToString())
        assertEquals("ICMT", bytes.copyOfRange(768056, 768060).decodeToString())
        val size = header.getInt(768060)
        assertEquals("Gig – room noise", bytes.copyOfRange(768064, 768064 + size - 1).decodeToString())
    }

    @Test(expected = IllegalStateException::class)
    fun cannotSaveIncompleteRecording() {
        FieldRecording(48000).write(ByteArrayOutputStream(), "Incomplete")
    }
}
