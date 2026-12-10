package cn.yusiwen.nettymvc.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import cn.yusiwen.nettymvc.core.HandlerInterceptor;
import cn.yusiwen.nettymvc.core.model.Message;
import cn.yusiwen.nettymvc.core.model.Response;
import cn.yusiwen.nettymvc.handler.DispatcherHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import reactor.core.publisher.Mono;

class SessionRequestTest {

    private static final InetSocketAddress ADDRESS = new InetSocketAddress("127.0.0.1", 1);

    interface Ack extends Message, Response {
    }

    static class AckMessage implements Ack {

        final int serialNo;
        final String body;

        AckMessage(int serialNo, String body) {
            this.serialNo = serialNo;
            this.body = body;
        }

        @Override
        public String getClientId() {
            return "client";
        }

        @Override
        public int getMessageId() {
            return 2;
        }

        @Override
        public int getSerialNo() {
            return serialNo;
        }

        @Override
        public int getResponseSerialNo() {
            return serialNo;
        }
    }

    static class PlainMessage implements Message {

        final int serialNo;
        final String body;

        PlainMessage(int serialNo, String body) {
            this.serialNo = serialNo;
            this.body = body;
        }

        @Override
        public String getClientId() {
            return "client";
        }

        @Override
        public int getMessageId() {
            return 1;
        }

        @Override
        public int getSerialNo() {
            return serialNo;
        }
    }

    private static Session newSession(EmbeddedChannel channel) {
        return new Session(null, channel, ADDRESS, session -> true, false);
    }

    @Test
    void aResponseIsMatchedToTheDeclaredInterface() {
        Session session = newSession(new EmbeddedChannel());
        Mono<Ack> mono = session.request(new AckMessage(7, "req"), Ack.class);

        assertTrue(session.response(new AckMessage(7, "resp")));
        assertEquals("resp", ((AckMessage) mono.block(Duration.ofSeconds(2))).body);
    }

    @Test
    void requestTimesOutWithoutAResponse() throws Exception {
        Session session = newSession(new EmbeddedChannel());
        Mono<PlainMessage> mono = session.request(new PlainMessage(1, "req"), PlainMessage.class,
                Duration.ofMillis(100));

        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        mono.subscribe(value -> fail("unexpected value"), e -> {
            error.set(e);
            done.countDown();
        });

        assertTrue(done.await(3L, TimeUnit.SECONDS));
        assertTrue(error.get() instanceof TimeoutException, "expected TimeoutException, got " + error.get());
    }

    @Test
    void duplicatesAreRejected() {
        Session session = newSession(new EmbeddedChannel());
        session.request(new PlainMessage(1, "req"), PlainMessage.class, Duration.ofSeconds(1));

        Mono<PlainMessage> duplicate = session.request(new PlainMessage(1, "req"), PlainMessage.class,
                Duration.ofSeconds(1));
        assertThrows(RejectedExecutionException.class, () -> duplicate.block(Duration.ofSeconds(1)));
    }

    @Test
    void anUnmatchedResponseIsNotSwallowed() {
        Session session = newSession(new EmbeddedChannel());

        assertFalse(session.response(new PlainMessage(99, "resp")));
    }

    @Test
    void anInboundResponseCompletesTheWaitingRequestInsteadOfDispatching() {
        Session session = newSession(new EmbeddedChannel());
        Mono<Ack> mono = session.request(new AckMessage(7, "req"), Ack.class);

        AtomicInteger dispatched = new AtomicInteger();
        HandlerInterceptor<Ack> interceptor = new HandlerInterceptor<Ack>() {
            @Override
            public Ack notSupported(Ack request, Session target) {
                dispatched.incrementAndGet();
                return null;
            }
        };
        DispatcherHandler<Ack> dispatcher = new DispatcherHandler<>(messageId -> null, interceptor, null, false);
        EmbeddedChannel pipeline = new EmbeddedChannel(dispatcher);

        pipeline.writeInbound(AbstractPacket.of(session, new AckMessage(7, "resp")));

        assertEquals(0, dispatched.get(), "a correlated response must not be dispatched");
        assertEquals("resp", ((AckMessage) mono.block(Duration.ofSeconds(2))).body);
    }
}
