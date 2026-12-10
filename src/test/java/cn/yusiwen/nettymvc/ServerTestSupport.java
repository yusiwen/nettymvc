package cn.yusiwen.nettymvc;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import cn.yusiwen.nettymvc.codec.MyMessageDecoder;
import cn.yusiwen.nettymvc.codec.MyMessageEncoder;
import cn.yusiwen.nettymvc.core.DefaultHandlerMapping;
import cn.yusiwen.nettymvc.endpoint.MyHandlerInterceptor;
import cn.yusiwen.nettymvc.session.SessionManager;

/**
 * Helpers shared by the integration tests.
 */
final class ServerTestSupport {

    private ServerTestSupport() {
    }

    static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException("cannot allocate a free port", e);
        }
    }

    static AbstractServer tcpServer(int port, String name) {
        return new NettyConfig.Builder().setPort(port).setName(name).setMaxFrameLength(2048)
                .setDelimiters(new byte[][] {"|".getBytes(StandardCharsets.UTF_8)})
                .setDecoder(new MyMessageDecoder()).setEncoder(new MyMessageEncoder())
                .setHandlerMapping(new DefaultHandlerMapping("cn.yusiwen.nettymvc.endpoint"))
                .setHandlerInterceptor(new MyHandlerInterceptor()).setSessionManager(new SessionManager()).build();
    }

    /**
     * Counts live threads whose name starts with {@code prefix}.
     */
    static long threadsNamed(String prefix) {
        return Thread.getAllStackTraces().keySet().stream().filter(Thread::isAlive)
                .filter(thread -> thread.getName().startsWith(prefix)).count();
    }

    static boolean waitFor(BooleanSupplier condition, long timeoutMillis) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return true;
            }
            Thread.sleep(50L);
        }
        return condition.getAsBoolean();
    }
}
