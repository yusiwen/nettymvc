package cn.yusiwen.nettymvc.codec;

import static java.nio.charset.StandardCharsets.US_ASCII;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import cn.yusiwen.nettymvc.handler.LengthFieldAndDelimiterFrameDecoder;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

class FrameConfigTest {

    private static final byte[] PREFIX = {'A', 'B'};

    @Test
    void rejectsInvalidLengthFieldConfiguration() {
        assertThrows(NullPointerException.class, () -> new LengthField(null, 1024, 0, 2));
        assertThrows(IllegalArgumentException.class, () -> new LengthField(PREFIX, 1024, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new LengthField(PREFIX, 1024, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new LengthField(PREFIX, 1024, 0, 5));

        assertNotNull(new LengthField(PREFIX, 1024, 2, 2));
        assertNotNull(new LengthField(PREFIX, 1024, 2, 3));
        assertNotNull(new LengthField(PREFIX, 1024, 2, 4));
    }

    @Test
    void rejectsInvalidDelimiters() {
        assertThrows(NullPointerException.class, () -> new Delimiter(null));
        assertThrows(IllegalArgumentException.class, () -> new Delimiter(new byte[0]));
        assertNotNull(new Delimiter("|".getBytes(US_ASCII)));
    }

    @Test
    void decodesAFrameSplitAcrossReads() {
        EmbeddedChannel channel = newChannel();

        // "AB" + 2-byte length (3) + 3-byte payload
        byte[] frame = {'A', 'B', 0x00, 0x03, 'x', 'y', 'z'};
        List<ByteBuf> decoded = new ArrayList<>();
        for (byte b : frame) {
            channel.writeInbound(Unpooled.wrappedBuffer(new byte[] {b}));
            ByteBuf out;
            while ((out = channel.readInbound()) != null) {
                decoded.add(out);
            }
        }

        try {
            assertEquals(1, decoded.size(), "a split prefix must still produce exactly one frame");
            assertEquals(frame.length, decoded.get(0).readableBytes());
        } finally {
            decoded.forEach(ByteBuf::release);
            channel.finishAndReleaseAll();
        }
    }

    @Test
    void decodesTheSameFrameWhenItArrivesAtOnce() {
        EmbeddedChannel channel = newChannel();

        byte[] frame = {'A', 'B', 0x00, 0x03, 'x', 'y', 'z'};
        channel.writeInbound(Unpooled.wrappedBuffer(frame));

        ByteBuf out = channel.readInbound();
        try {
            assertNotNull(out);
            assertEquals(frame.length, out.readableBytes());
        } finally {
            if (out != null) {
                out.release();
            }
            channel.finishAndReleaseAll();
        }
    }

    private static EmbeddedChannel newChannel() {
        LengthField lengthField = new LengthField(PREFIX, 1024, 2, 2);
        return new EmbeddedChannel(
                new LengthFieldAndDelimiterFrameDecoder(1024, lengthField, new Delimiter("|".getBytes(US_ASCII))));
    }
}
