package cn.yusiwen.nettymvc.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

class SessionConcurrencyTest {

    private static final InetSocketAddress ADDRESS = new InetSocketAddress("127.0.0.1", 1);

    enum Key {
        A,
        B
    }

    private static Session newSession(SessionManager manager) {
        return new Session(manager, null, ADDRESS, session -> true, false);
    }

    @Test
    void attributesAcceptKeysOfDifferentTypes() {
        Session session = newSession(null);

        session.setAttribute(1, "one");
        session.setAttribute("1", "string");
        session.setAttribute(new Object(), "object");

        assertEquals("one", session.getAttribute(1));
        assertEquals("string", session.getAttribute("1"));
        assertEquals(3, session.getAttributes().size());
    }

    @Test
    void concurrentWritersDoNotCorruptAttributes() throws Exception {
        Session session = newSession(null);
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                final int id = t;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    for (int i = 0; i < 5_000; i++) {
                        session.setAttribute("key-" + id, i);
                        session.getAttribute("key-" + id);
                        session.nextSerialNo();
                        session.access();
                    }
                    return null;
                }));
            }

            assertTrue(ready.await(5L, TimeUnit.SECONDS));
            start.countDown();
            for (Future<?> future : futures) {
                future.get(30L, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(threads, session.getAttributes().size());
        assertTrue(session.getLastAccessedTime() > 0L);
    }

    @Test
    void enumKeyedAttributesStillRejectForeignKeys() {
        SessionManager manager = new SessionManager(Key.class, null);
        Session session = newSession(manager);

        session.setAttribute(Key.A, "a");
        assertEquals("a", session.getAttribute(Key.A));
        assertThrows(ClassCastException.class, () -> session.setAttribute("not-an-enum", "x"));
    }
}
