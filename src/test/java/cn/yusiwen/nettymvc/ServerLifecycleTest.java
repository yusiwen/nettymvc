package cn.yusiwen.nettymvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ServerLifecycleTest {

    private static final String NAME = "lc-a";
    private static final String NAME_CONFLICT = "lc-b";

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
    void startReturnsTrueAndSecondStartIsANoOp() throws Exception {
        server = ServerTestSupport.tcpServer(ServerTestSupport.freePort(), NAME);

        assertTrue(server.start(), "a bind on a free port must report success");
        long threads = ServerTestSupport.threadsNamed(NAME + "-");
        assertTrue(threads > 0, "the server must have started its event loops");

        assertTrue(server.start(), "a second start must keep reporting success");
        Thread.sleep(200L);
        assertEquals(threads, ServerTestSupport.threadsNamed(NAME + "-"),
                "a second start must not replace the running event loops");
    }

    @Test
    void failedBindReturnsFalseAndReleasesItsOwnGroups() throws Exception {
        int port = ServerTestSupport.freePort();
        server = ServerTestSupport.tcpServer(port, NAME);
        assertTrue(server.start());

        AbstractServer conflicting = ServerTestSupport.tcpServer(port, NAME_CONFLICT);
        assertFalse(conflicting.start(), "a bind on a taken port must report failure");
        assertTrue(ServerTestSupport.waitFor(() -> ServerTestSupport.threadsNamed(NAME_CONFLICT + "-") == 0, 10_000L),
                "a failed start must shut down the groups it created");

        assertTrue(server.start(), "the first server must still be running");
    }
}
