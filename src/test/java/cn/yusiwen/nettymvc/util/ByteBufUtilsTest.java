package cn.yusiwen.nettymvc.util;

import static java.nio.charset.StandardCharsets.US_ASCII;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

class ByteBufUtilsTest {

    @Test
    void aPartialPrefixIsNotAMatch() {
        ByteBuf tight = Unpooled.buffer(2).writeBytes("ab".getBytes(US_ASCII));
        try {
            assertFalse(ByteBufUtils.startsWith(tight, "abcd".getBytes(US_ASCII)));
        } finally {
            tight.release();
        }

        ByteBuf loose = Unpooled.buffer(64).writeBytes("ab".getBytes(US_ASCII));
        try {
            assertFalse(ByteBufUtils.startsWith(loose, "abcd".getBytes(US_ASCII)));
        } finally {
            loose.release();
        }
    }

    @Test
    void matchesFromTheReaderIndex() {
        ByteBuf buf = Unpooled.copiedBuffer("xxabcd", US_ASCII);
        buf.readerIndex(2);
        try {
            assertTrue(ByteBufUtils.startsWith(buf, "abcd".getBytes(US_ASCII)));
            assertTrue(ByteBufUtils.startsWith(buf, "abc".getBytes(US_ASCII)));
            assertFalse(ByteBufUtils.startsWith(buf, "abce".getBytes(US_ASCII)));
            assertFalse(ByteBufUtils.startsWith(buf, "abcdx".getBytes(US_ASCII)));
        } finally {
            buf.release();
        }
    }

    @Test
    void anEmptyPrefixMatchesEverything() {
        ByteBuf buf = Unpooled.copiedBuffer("abc", US_ASCII);
        try {
            assertTrue(ByteBufUtils.startsWith(buf, new byte[0]));
        } finally {
            buf.release();
        }
    }
}
