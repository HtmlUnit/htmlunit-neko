/*
 * Copyright (c) 2002-2009 Andy Clark, Marc Guillemot
 * Copyright (c) 2017-2026 Ronald Brill
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.htmlunit.cyberneko.io;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

/**
 * Tests for {@link PlaybackInputStream}.
 *
 * @author Ronald Brill
 */
public class PlaybackInputStreamTest {

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingOneByte() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0x20};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertNull(encoding[0]);
            assertNull(encoding[1]);

            assertEquals(32, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingTwoBytes() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0x20, (byte) 0x21};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertNull(encoding[0]);
            assertNull(encoding[1]);

            assertEquals(32, pbis.read());
            assertEquals(33, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingThreeBytes() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0x20, (byte) 0x21, (byte) 0x22};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertNull(encoding[0]);
            assertNull(encoding[1]);

            assertEquals(32, pbis.read());
            assertEquals(33, pbis.read());
            assertEquals(34, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingUtf8() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0xbf, (byte) 0x20};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertEquals("UTF-8", encoding[0]);
            assertEquals("UTF8", encoding[1]);

            assertEquals(32, pbis.read());
            assertEquals(-1, pbis.read());

            // the playback starts behind the BOM
            pbis.playback();
            assertEquals(32, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingUtf8Part() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0x20};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertNull(encoding[0]);
            assertNull(encoding[1]);

            assertEquals(0xEF, pbis.read());
            assertEquals(0xBB, pbis.read());
            assertEquals(32, pbis.read());
            assertEquals(-1, pbis.read());

            pbis.playback();
            assertEquals(0xEF, pbis.read());
            assertEquals(0xBB, pbis.read());
            assertEquals(32, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingUtf8PartBufer() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0x20};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertNull(encoding[0]);
            assertNull(encoding[1]);

            final byte[] read = new byte[1024];
            int count = pbis.read(read);

            assertEquals(3, count);
            assertEquals(-17, read[0]);
            assertEquals(-69, read[1]);
            assertEquals(32, read[2]);
            assertEquals(0, read[3]);
            assertEquals(-1, pbis.read(read));

            pbis.playback();
            count = pbis.read(read);

            assertEquals(3, count);
            assertEquals(-17, read[0]);
            assertEquals(-69, read[1]);
            assertEquals(32, read[2]);
            assertEquals(0, read[3]);

            assertEquals(-1, pbis.read(read));
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingUtf8PartEof() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xef, (byte) 0xbb};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertNull(encoding[0]);
            assertNull(encoding[1]);

            assertEquals(0xEF, pbis.read());
            assertEquals(0xBB, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingUtf8PartEofBuffer() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xef, (byte) 0xbb};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            final byte[] read = new byte[1024];
            assertEquals(2, pbis.read(read));
            assertEquals((byte) 0xEF, read[0]);
            assertEquals((byte) 0xBB, read[1]);
            assertEquals(-1, pbis.read(read));
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingUtf8BomOnlyPlayback() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0xbf};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);
            assertEquals("UTF-8", encoding[0]);

            pbis.playback();
            assertEquals(-1, pbis.read());
            assertEquals(-1, pbis.read(new byte[16]));
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void readUnsigned() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0x80, (byte) 0xff, (byte) 0x41};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            assertEquals(0x80, pbis.read());
            assertEquals(0xFF, pbis.read());
            assertEquals(0x41, pbis.read());
            assertEquals(-1, pbis.read());

            pbis.playback();
            assertEquals(0x80, pbis.read());
            assertEquals(0xFF, pbis.read());
            assertEquals(0x41, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingUtf16LE() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xff, (byte) 0xfe, (byte) 0x20};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertEquals("UTF-16", encoding[0]);
            assertEquals("UnicodeLittleUnmarked", encoding[1]);

            assertEquals(32, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingUtf16LEPart() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xff, (byte) 0x20};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertNull(encoding[0]);
            assertNull(encoding[1]);

            assertEquals(0xFF, pbis.read());
            assertEquals(32, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingUtf16BE() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xfe, (byte) 0xff, (byte) 0x20};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertEquals("UTF-16", encoding[0]);
            assertEquals("UnicodeBigUnmarked", encoding[1]);

            assertEquals(32, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void detectEncodingUtf16BEPart() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xfe, (byte) 0x20};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {

            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);

            assertNull(encoding[0]);
            assertNull(encoding[1]);

            assertEquals(0xFE, pbis.read());
            assertEquals(32, pbis.read());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void limitStopsRecording() throws Exception {
        final byte[] bytes = new byte[20];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (0x41 + i);
        }

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais, 10)) {
            pbis.detectBomEncoding(new String[2]);

            // the first read returns the 2 bytes pushed back by the BOM detection
            assertEquals(10, readFully(pbis, new byte[10]));
            assertTrue(pbis.canPlayback());

            // the 11th byte exceeds the limit, it is still returned
            assertEquals(0x4B, pbis.read());
            assertFalse(pbis.canPlayback());
            assertEquals(9, readFully(pbis, new byte[100]));
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * @throws Exception if the test fails
     */
    @Test
    public void playbackInsideLimit() throws Exception {
        final byte[] bytes = "0123456789".getBytes(StandardCharsets.US_ASCII);

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais, 10)) {
            pbis.detectBomEncoding(new String[2]);

            final byte[] read = new byte[16];
            assertEquals(10, readFully(pbis, read));
            assertTrue(pbis.canPlayback());

            pbis.playback();
            assertEquals(10, readFully(pbis, read));
            assertEquals("0123456789", new String(read, 0, 10, StandardCharsets.US_ASCII));
        }
    }

    /**
     * The bytes read for the BOM detection are pushed back even with a limit of 0.
     * @throws Exception if the test fails
     */
    @Test
    public void bomDetectionWithZeroLimit() throws Exception {
        final byte[] bytes = new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0x41, (byte) 0x42};

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais, 0)) {
            pbis.detectBomEncoding(new String[2]);

            assertEquals(0xEF, pbis.read());
            assertEquals(0xBB, pbis.read());
            assertEquals(0x41, pbis.read());
            assertEquals(0x42, pbis.read());
            assertFalse(pbis.canPlayback());
            assertEquals(-1, pbis.read());
        }
    }

    /**
     * A large input is recorded completely (the buffer grows) and played back unchanged.
     * @throws Exception if the test fails
     */
    @Test
    public void largeInputUnlimited() throws Exception {
        final byte[] bytes = new byte[3_000_000];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) i;
        }

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais, Integer.MAX_VALUE)) {
            pbis.detectBomEncoding(new String[2]);

            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            final byte[] read = new byte[8192];
            int count;
            while ((count = pbis.read(read)) != -1) {
                out.write(read, 0, count);
            }
            assertTrue(pbis.canPlayback());

            pbis.playback();
            out.reset();
            while ((count = pbis.read(read)) != -1) {
                out.write(read, 0, count);
            }
            assertArrayEquals(bytes, out.toByteArray());
        }
    }

    /**
     * A clear() right after the BOM detection keeps the bytes pushed back.
     * @throws Exception if the test fails
     */
    @Test
    public void clearKeepsPushback() throws Exception {
        final byte[] bytes = "<?xml".getBytes(StandardCharsets.US_ASCII);

        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
                PlaybackInputStream pbis = new PlaybackInputStream(bais)) {
            pbis.detectBomEncoding(new String[2]);
            pbis.clear();
            assertFalse(pbis.canPlayback());

            final byte[] read = new byte[16];
            assertEquals(5, readFully(pbis, read));
            assertEquals("<?xml", new String(read, 0, 5, StandardCharsets.US_ASCII));
        }
    }

    // reads until the array is full or the stream ends, returns the number of bytes read
    private static int readFully(final PlaybackInputStream in, final byte[] array) throws Exception {
        int total = 0;
        while (total < array.length) {
            final int count = in.read(array, total, array.length - total);
            if (count == -1) {
                break;
            }
            total += count;
        }
        return total;
    }

    /**
     * With a playback limit of 0 the bytes read for the BOM detection are still pushed back.
     * @throws Exception if the test fails
     */
    @Test
    public void limitZeroNoBom() throws Exception {
        final byte[] bytes = "abcdef".getBytes(StandardCharsets.US_ASCII);
        try (PlaybackInputStream pbis = new PlaybackInputStream(new ByteArrayInputStream(bytes), 0)) {
            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);
            assertNull(encoding[0]);

            assertArrayEquals(bytes, pbis.readAllBytes());
            assertFalse(pbis.canPlayback());
        }
    }

    /**
     * With a playback limit of 0 a BOM is detected and skipped.
     * @throws Exception if the test fails
     */
    @Test
    public void limitZeroUtf8Bom() throws Exception {
        final byte[] bytes = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'a', 'b'};
        try (PlaybackInputStream pbis = new PlaybackInputStream(new ByteArrayInputStream(bytes), 0)) {
            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);
            assertEquals("UTF-8", encoding[0]);

            assertArrayEquals(new byte[] {'a', 'b'}, pbis.readAllBytes());
        }
    }

    /**
     * With a playback limit of 0 the bytes of a partial BOM are content.
     * @throws Exception if the test fails
     */
    @Test
    public void limitZeroPartialBom() throws Exception {
        final byte[] bytes = {(byte) 0xEF, (byte) 0xBB, 'x'};
        try (PlaybackInputStream pbis = new PlaybackInputStream(new ByteArrayInputStream(bytes), 0)) {
            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);
            assertNull(encoding[0]);

            assertArrayEquals(bytes, pbis.readAllBytes());
        }
    }

    /**
     * With a playback limit of 0 the detected bytes survive {@link PlaybackInputStream#clear()}.
     * @throws Exception if the test fails
     */
    @Test
    public void limitZeroClearKeepsPushback() throws Exception {
        final byte[] bytes = "ab".getBytes(StandardCharsets.US_ASCII);
        try (PlaybackInputStream pbis = new PlaybackInputStream(new ByteArrayInputStream(bytes), 0)) {
            final String[] encoding = new String[2];
            pbis.detectBomEncoding(encoding);
            pbis.clear();

            assertArrayEquals(bytes, pbis.readAllBytes());
        }
    }

    /**
     * With a playback limit of 0, inline BOM probe bytes preserve available() and readAllBytes().
     * @throws Exception if the test fails
     */
    @Test
    public void zeroMaxBytesPreservesPartialBomProbesAndAvailable() throws Exception {
        final byte[][] samples = {
            new byte[] {},
            new byte[] {(byte) 0xEF},
            new byte[] {(byte) 0xEF, (byte) 0xBB},
            new byte[] {(byte) 0xEF, (byte) 0xBB, 'A', 'B', 'C'},
            new byte[] {'<', 'p', '>'}
        };
        for (final byte[] sample : samples) {
            try (PlaybackInputStream pbis = new PlaybackInputStream(new ByteArrayInputStream(sample), 0)) {
                final String[] enc = new String[2];
                pbis.detectBomEncoding(enc);
                assertNull(enc[0]);
                assertEquals(sample.length, pbis.available());
                assertArrayEquals(sample, pbis.readAllBytes());
            }
        }
    }

    /**
     * Reading part of the inline BOM probe bytes before playback() replays the read byte then remaining probe bytes.
     * @throws Exception if the test fails
     */
    @Test
    public void partialProbeReadThenPlayback() throws Exception {
        final byte[] bytes = "abcd".getBytes(StandardCharsets.US_ASCII);
        try (PlaybackInputStream pbis = new PlaybackInputStream(new ByteArrayInputStream(bytes))) {
            final String[] enc = new String[2];
            pbis.detectBomEncoding(enc);
            assertNull(enc[0]);

            assertEquals('a', pbis.read());
            pbis.playback();
            assertArrayEquals(bytes, pbis.readAllBytes());
        }
    }
}
