package cn.yusiwen.nettymvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import cn.yusiwen.nettymvc.ServerTestSupport.RecordingSessionListener;
import cn.yusiwen.nettymvc.ServerTestSupport.UdpClient;
import cn.yusiwen.nettymvc.session.SessionManager;

class UdpDelimiterSessionTest {

    private static final String NAME = "udp-a";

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
    void activeDelimitedSessionKeepsItsAccessTime() throws Exception {
        RecordingSessionListener listener = new RecordingSessionListener();
        int port = ServerTestSupport.freePort();
        server = ServerTestSupport.udpServer(port, NAME, new SessionManager(listener), 1);
        assertTrue(server.start());

        try (UdpClient client = new UdpClient(port)) {
            long deadline = System.currentTimeMillis() + 3000L;
            while (System.currentTimeMillis() < deadline) {
                client.send("|123,1,123;hello|");
                Thread.sleep(200L);
            }
        }

        assertEquals(1, listener.created.get(), "one sender must map to one session");
        assertEquals(0, listener.destroyed.get(), "a session that keeps receiving must not be reaped");
    }
}
