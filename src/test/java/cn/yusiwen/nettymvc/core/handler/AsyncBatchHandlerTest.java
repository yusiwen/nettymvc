package cn.yusiwen.nettymvc.core.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import cn.yusiwen.nettymvc.core.annotation.AsyncBatch;
import cn.yusiwen.nettymvc.model.MyHeader;
import cn.yusiwen.nettymvc.model.MyMessage;

class AsyncBatchHandlerTest {

    static class Target {

        final List<MyMessage> received = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch latch = new CountDownLatch(3);

        @AsyncBatch(poolSize = 1, maxElements = 10, maxWait = 20)
        public void batch(List<MyMessage> messages) {
            for (MyMessage message : messages) {
                received.add(message);
                latch.countDown();
            }
        }

        @AsyncBatch
        public void noArgs() {
        }

        @AsyncBatch
        public void notAList(MyMessage message) {
        }
    }

    private static MyMessage message(int serialNo) {
        return new MyMessage(new MyHeader(1, "client", serialNo), "body");
    }

    @Test
    void genericListParameterIsAcceptedAndDelivered() throws Exception {
        Target target = new Target();
        Method method = Target.class.getMethod("batch", List.class);
        AsyncBatchHandler handler = new AsyncBatchHandler(target, method, "batch", 1, 10, 20);

        assertNull(handler.invoke(message(1), null));
        handler.invoke(message(2), null);
        handler.invoke(message(3), null);

        assertTrue(target.latch.await(5L, TimeUnit.SECONDS), "the batch method was not invoked");
        assertEquals(3, target.received.size());
    }

    @Test
    void rejectsMethodsThatCannotReceiveABatch() throws Exception {
        Target target = new Target();

        assertThrows(IllegalArgumentException.class,
                () -> new AsyncBatchHandler(target, Target.class.getMethod("noArgs"), "noArgs", 1, 10, 20));
        assertThrows(IllegalArgumentException.class, () -> new AsyncBatchHandler(target,
                Target.class.getMethod("notAList", MyMessage.class), "notAList", 1, 10, 20));
    }

    @Test
    void rejectsNonPositiveBatchSettings() throws Exception {
        Target target = new Target();
        Method method = Target.class.getMethod("batch", List.class);

        assertThrows(IllegalArgumentException.class,
                () -> new AsyncBatchHandler(target, method, "batch", 0, 10, 20));
        assertThrows(IllegalArgumentException.class,
                () -> new AsyncBatchHandler(target, method, "batch", 1, 0, 20));
        assertThrows(IllegalArgumentException.class,
                () -> new AsyncBatchHandler(target, method, "batch", 1, 10, 0));
    }
}
