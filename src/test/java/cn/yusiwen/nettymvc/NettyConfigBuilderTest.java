package cn.yusiwen.nettymvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import cn.yusiwen.nettymvc.codec.MyMessageDecoder;
import cn.yusiwen.nettymvc.codec.MyMessageEncoder;
import cn.yusiwen.nettymvc.core.DefaultHandlerMapping;

class NettyConfigBuilderTest {

    private static final String NAME = "cfg";

    private static NettyConfig.Builder builder(int port) {
        return new NettyConfig.Builder().setPort(port).setName(NAME).setMaxFrameLength(2048)
                .setDelimiterBytes(new byte[][] {"|".getBytes(StandardCharsets.UTF_8)})
                .setDecoder(new MyMessageDecoder()).setEncoder(new MyMessageEncoder())
                .setHandlerMapping(new DefaultHandlerMapping("cn.yusiwen.nettymvc.endpoint"));
    }

    @Test
    void builderReturnsAConfigThatExposesItsValues() {
        NettyConfig config = builder(12345).build();

        assertEquals(12345, config.getPort().intValue());
        assertEquals(NAME, config.getName());
        assertEquals(2048, config.getMaxFrameLength().intValue());
        assertEquals(1, config.getDelimiters().length);
        assertSame(config.getServer(), config.getServer());
    }

    @Test
    void startsWithoutACustomInterceptor() throws Exception {
        int port = ServerTestSupport.freePort();
        NettyConfig config = builder(port).build();
        assertTrue(config.start());

        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
            socket.setSoTimeout(5000);
            OutputStream out = socket.getOutputStream();
            out.write("|123,1,123;hi|".getBytes(StandardCharsets.UTF_8));
            out.flush();

            InputStream in = socket.getInputStream();
            assertEquals("|123,2,2;ack|", ServerTestSupport.readDelimited(in, '|', 256));
        } finally {
            config.getServer().stop();
        }

        assertTrue(ServerTestSupport.waitFor(() -> ServerTestSupport.threadsNamed(NAME + "-") == 0, 10_000L),
                "event loop threads of " + NAME + " are still alive");
    }
}
