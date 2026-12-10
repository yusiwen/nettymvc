package cn.yusiwen.nettymvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TcpRoundTripTest {

    private static final String NAME = "tcp-rt";

    private AbstractServer server;

    @AfterEach
    void tearDown() throws InterruptedException {
        if (server != null) {
            server.stop();
        }
        assertTrue(ServerTestSupport.waitFor(() -> ServerTestSupport.threadsNamed(NAME + "-") == 0, 10_000L),
                "event loop threads of " + NAME + " are still alive");
    }

    @Test
    void delimitedRequestGetsADelimitedResponse() throws Exception {
        int port = ServerTestSupport.freePort();
        server = ServerTestSupport.tcpServer(port, NAME);
        assertTrue(server.start());

        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
            socket.setSoTimeout(5000);
            OutputStream out = socket.getOutputStream();
            out.write("|123,1,123;hello|".getBytes(StandardCharsets.UTF_8));
            out.flush();

            InputStream in = socket.getInputStream();
            assertEquals("|123,2,2;ack|", ServerTestSupport.readDelimited(in, '|', 256));
        }
    }
}
