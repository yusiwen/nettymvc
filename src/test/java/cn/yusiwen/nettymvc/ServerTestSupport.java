package cn.yusiwen.nettymvc;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import cn.yusiwen.nettymvc.codec.MyMessageDecoder;
import cn.yusiwen.nettymvc.codec.MyMessageEncoder;
import cn.yusiwen.nettymvc.core.DefaultHandlerMapping;
import cn.yusiwen.nettymvc.endpoint.MyHandlerInterceptor;
import cn.yusiwen.nettymvc.session.Session;
import cn.yusiwen.nettymvc.session.SessionListener;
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

    static NettyConfig tcpConfig(int port, String name) {
        return new NettyConfig.Builder().setPort(port).setName(name).setMaxFrameLength(2048)
                .setDelimiterBytes(new byte[][] {"|".getBytes(StandardCharsets.UTF_8)})
                .setDecoder(new MyMessageDecoder()).setEncoder(new MyMessageEncoder())
                .setHandlerMapping(new DefaultHandlerMapping("cn.yusiwen.nettymvc.endpoint"))
                .setHandlerInterceptor(new MyHandlerInterceptor()).setSessionManager(new SessionManager()).build();
    }

    static AbstractServer tcpServer(int port, String name) {
        return tcpConfig(port, name).getServer();
    }

    static NettyConfig udpConfig(int port, String name, SessionManager sessionManager, int readerIdleSeconds) {
        return new NettyConfig.Builder().setPort(port).setName(name).setEnableUDP(true)
                .setIdleStateTime(readerIdleSeconds, 0, 0)
                .setDelimiterBytes(new byte[][] {"|".getBytes(StandardCharsets.UTF_8)})
                .setDecoder(new MyMessageDecoder()).setEncoder(new MyMessageEncoder())
                .setHandlerMapping(new DefaultHandlerMapping("cn.yusiwen.nettymvc.endpoint"))
                .setHandlerInterceptor(new MyHandlerInterceptor()).setSessionManager(sessionManager).build();
    }

    static AbstractServer udpServer(int port, String name, SessionManager sessionManager, int readerIdleSeconds) {
        return udpConfig(port, name, sessionManager, readerIdleSeconds).getServer();
    }

    /**
     * Counts session lifecycle events so a test can assert that a session was kept or reaped.
     */
    static final class RecordingSessionListener implements SessionListener {

        final AtomicInteger created = new AtomicInteger();
        final AtomicInteger destroyed = new AtomicInteger();

        @Override
        public void sessionCreated(Session session) {
            created.incrementAndGet();
        }

        @Override
        public void sessionDestroyed(Session session) {
            destroyed.incrementAndGet();
        }
    }

    /**
     * A UDP client that keeps one source port, so the server sees a single sender.
     */
    static final class UdpClient implements AutoCloseable {

        private final DatagramSocket socket;
        private final InetSocketAddress target;

        UdpClient(int port) throws IOException {
            this.socket = new DatagramSocket();
            this.target = new InetSocketAddress(InetAddress.getLoopbackAddress(), port);
        }

        void send(String payload) throws IOException {
            byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(bytes, bytes.length, target));
        }

        @Override
        public void close() {
            socket.close();
        }
    }

    /**
     * Counts live threads whose name starts with {@code prefix}.
     */
    static long threadsNamed(String prefix) {
        return Thread.getAllStackTraces().keySet().stream().filter(Thread::isAlive)
                .filter(thread -> thread.getName().startsWith(prefix)).count();
    }

    static long threadsEndingWith(String suffix) {
        return Thread.getAllStackTraces().keySet().stream().filter(Thread::isAlive)
                .filter(thread -> thread.getName().endsWith(suffix)).count();
    }

    /**
     * Reads until the closing delimiter (the first byte is the opening one) or the
     * size limit, so a split response cannot truncate the assertion.
     */
    static String readDelimited(InputStream in, char delimiter, int maxChars) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int current;
        while ((current = in.read()) != -1) {
            out.write(current);
            if (current == delimiter && out.size() > 1) {
                break;
            }
            if (out.size() >= maxChars) {
                break;
            }
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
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
