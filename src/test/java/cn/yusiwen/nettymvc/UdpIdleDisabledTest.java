package cn.yusiwen.nettymvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import cn.yusiwen.nettymvc.ServerTestSupport.RecordingSessionListener;
import cn.yusiwen.nettymvc.ServerTestSupport.UdpClient;
import cn.yusiwen.nettymvc.session.SessionManager;

class UdpIdleDisabledTest {

    private static final String NAME = "udp-b";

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
    void disabledIdleKeepsSessionsAndStartsNoReaperThread() throws Exception {
        RecordingSessionListener listener = new RecordingSessionListener();
        int port = ServerTestSupport.freePort();
        server = ServerTestSupport.udpServer(port, NAME, new SessionManager(listener), 0);
        assertTrue(server.start());

        try (UdpClient client = new UdpClient(port)) {
            client.send("|123,1,123;hello|");
            Thread.sleep(1500L);
        }

        assertEquals(1, listener.created.get(), "one sender must map to one session");
        assertEquals(0, listener.destroyed.get(), "idle detection is disabled, so the session must survive");
        assertEquals(0, ServerTestSupport.threadsEndingWith("-c"), "no dedicated reaper thread must exist");
    }
}
