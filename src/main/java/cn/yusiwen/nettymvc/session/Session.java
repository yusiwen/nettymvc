package cn.yusiwen.nettymvc.session;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import cn.yusiwen.nettymvc.core.model.Message;
import cn.yusiwen.nettymvc.core.model.Response;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

/**
 * @author yusiwen
 */
public class Session {

    /**
     * Logger
     */
    private static final Logger LOG = LoggerFactory.getLogger(Session.class);

    /**
     * Default timeout for {@link #request(Message, Class)}.
     */
    private static final Duration DEFAULT_REQUEST_TIMEOUT = Duration.ofSeconds(30);

    /**
     * Channel
     */
    protected final Channel channel;

    /**
     * Is UDP or not
     */
    private final boolean udp;
    /**
     * Remover
     */
    private final Function<Session, Boolean> remover;
    /**
     * SessionManager
     */
    private final SessionManager sessionManager;
    /**
     * Remote address
     */
    private final InetSocketAddress remoteAddress;
    /**
     * Remote address string
     */
    private final String remoteAddressStr;

    /**
     * Creation time
     */
    private final long creationTime;
    /**
     * Last accessed time
     */
    private volatile long lastAccessedTime;
    /**
     * Attributes
     */
    private final Map<Object, Object> attributes;

    /**
     * Session id
     */
    private volatile String sessionId;
    /**
     * Client id
     */
    private volatile String clientId;
    /**
     * Serial No.
     */
    private final AtomicInteger serialNo = new AtomicInteger(0);

    /**
     * Topic subscribers map
     */
    private final Map<String, Sinks.One<Message>> topicSubscribers = new ConcurrentHashMap<>();

    public Session(SessionManager sessionManager, Channel channel, InetSocketAddress remoteAddress,
            Function<Session, Boolean> remover, boolean udp) {
        this.channel = channel;
        this.creationTime = System.currentTimeMillis();
        this.lastAccessedTime = creationTime;
        this.sessionManager = sessionManager;
        this.remoteAddress = remoteAddress;
        this.remoteAddressStr = remoteAddress.toString();
        this.remover = remover;
        this.udp = udp;

        if (sessionManager != null && sessionManager.getSessionKeyClass() != null) {
            this.attributes = Collections.synchronizedMap(new EnumMap(sessionManager.getSessionKeyClass()));
        } else {
            this.attributes = new ConcurrentHashMap<>();
        }
    }

    /**
     * 注册到SessionManager
     *
     * @param message
     *            Message
     */
    public void register(Message message) {
        register(message.getClientId(), message);
    }

    public void register(String sessionId, Message message) {
        if (sessionId == null) {
            throw new NullPointerException("sessionId not null");
        }
        this.sessionId = sessionId;
        this.clientId = message.getClientId();
        if (sessionManager != null) {
            sessionManager.add(this);
        }
        LOG.info("<<<<<终端注册{}", this);
    }

    public boolean isRegistered() {
        return sessionId != null;
    }

    public String getId() {
        return sessionId;
    }

    public String getClientId() {
        return clientId;
    }

    public long getCreationTime() {
        return creationTime;
    }

    public long getLastAccessedTime() {
        return lastAccessedTime;
    }

    public long access() {
        lastAccessedTime = System.currentTimeMillis();
        return lastAccessedTime;
    }

    public Collection<Object> getAttributeNames() {
        return attributes.keySet();
    }

    public Map<Object, Object> getAttributes() {
        return attributes;
    }

    public Object getAttribute(Object name) {
        return attributes.get(name);
    }

    public void setAttribute(Object name, Object value) {
        attributes.put(name, value);
    }

    public Object removeAttribute(Object name) {
        return attributes.remove(name);
    }

    public Object getOfflineCache(String clientId) {
        if (sessionManager != null) {
            return sessionManager.getOfflineCache(clientId);
        }
        return null;
    }

    public void setOfflineCache(String clientId, Object value) {
        if (sessionManager != null) {
            sessionManager.setOfflineCache(clientId, value);
        }
    }

    public InetSocketAddress remoteAddress() {
        return remoteAddress;
    }

    public int nextSerialNo() {
        int current;
        int next;
        do {
            current = serialNo.get();
            next = current > 0xffff ? 0 : current;
        } while (!serialNo.compareAndSet(current, next + 1));
        return next;
    }

    public void invalidate() {
        if (isRegistered() && sessionManager != null) {
            sessionManager.remove(this);
        }
        remover.apply(this);
    }

    public String getRemoteAddressStr() {
        return remoteAddressStr;
    }

    public boolean isUdp() {
        return udp;
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder(50);
        sb.append(remoteAddressStr);
        sb.append('/').append(sessionId);
        if (!Objects.equals(sessionId, clientId)) {
            sb.append('/').append(clientId);
        }
        return sb.toString();
    }

    /**
     * 异步发送通知类消息<br>
     * 同步发送 mono.block()<br>
     * 订阅回调 mono.doOnSuccess({处理成功}).doOnError({处理异常}).subscribe()开始订阅
     *
     * @param message
     *            Message
     * @return Mono
     */
    public Mono<Void> notify(Message message) {
        return mono(channel.writeAndFlush(AbstractPacket.of(this, message)));
    }

    public Mono<Void> notify(ByteBuf message) {
        return mono(channel.writeAndFlush(AbstractPacket.of(this, message)));
    }

    private static Mono<Void> mono(ChannelFuture channelFuture) {
        Mono<Void> mono = Mono.create(sink -> channelFuture.addListener(future -> {
            if (future.isSuccess()) {
                sink.success();
            } else {
                sink.error(future.cause());
            }
        }));
        return mono;
    }

    /**
     * 异步发送消息，接收响应<br>
     * 同步接收 mono.block()<br>
     * 订阅回调 mono.doOnSuccess({处理成功}).doOnError({处理异常}).subscribe()开始订阅
     *
     * @param <T>
     *            Response class type
     * @param request
     *            Message
     * @param responseClass
     *            Response class
     * @return Mono
     */
    public <T> Mono<T> request(Message request, Class<T> responseClass) {
        return request(request, responseClass, DEFAULT_REQUEST_TIMEOUT);
    }

    /**
     * As {@link #request(Message, Class)} but fails with a timeout when no response
     * arrives within {@code timeout}.
     *
     * @param <T>
     *            Response class type
     * @param request
     *            Message
     * @param responseClass
     *            Response class
     * @param timeout
     *            Maximum time to wait for the response
     * @return Mono
     */
    public <T> Mono<T> request(Message request, Class<T> responseClass, Duration timeout) {
        String key = requestKey(request, responseClass);
        Sinks.One<Message> sink = Sinks.one();
        if (topicSubscribers.putIfAbsent(key, sink) != null) {
            return Mono.error(new RejectedExecutionException("客户端暂未响应，请勿重复发送"));
        }

        // The sink is registered before the write and buffers the value, so a
        // response that arrives before the caller subscribes is not lost.
        ChannelFuture channelFuture = channel.writeAndFlush(AbstractPacket.of(this, request));
        return mono(channelFuture).then(sink.asMono().map(responseClass::cast)).timeout(timeout)
                .doFinally(signal -> unsubscribe(key));
    }

    /**
     * 消息响应
     *
     * @param message
     *            Message
     * @return Boolean
     */
    public boolean response(Message message) {
        int responseSerialNo = message instanceof Response ? ((Response) message).getResponseSerialNo() : -1;
        for (Class<?> type : typeHierarchy(message.getClass())) {
            String key = responseSerialNo >= 0 ? type.getName() + '.' + responseSerialNo : type.getName();
            Sinks.One<Message> sink = topicSubscribers.get(key);
            if (sink != null && sink.tryEmitValue(message).isSuccess()) {
                return true;
            }
        }
        return false;
    }

    private void unsubscribe(String key) {
        topicSubscribers.remove(key);
    }

    private static String requestKey(Message request, Class<?> responseClass) {
        if (Response.class.isAssignableFrom(responseClass)) {
            return responseClass.getName() + '.' + request.getSerialNo();
        }
        return responseClass.getName();
    }

    /**
     * The declared response type may be an interface or a superclass, so a response
     * is matched against every type it implements or extends.
     *
     * @param type
     *            Response class
     * @return All types the response may have been declared as
     */
    private static Set<Class<?>> typeHierarchy(Class<?> type) {
        Set<Class<?>> types = new LinkedHashSet<>();
        collectTypes(type, types);
        return types;
    }

    private static void collectTypes(Class<?> type, Set<Class<?>> types) {
        if (type == null || !types.add(type)) {
            return;
        }
        collectTypes(type.getSuperclass(), types);
        for (Class<?> each : type.getInterfaces()) {
            collectTypes(each, types);
        }
    }
}
