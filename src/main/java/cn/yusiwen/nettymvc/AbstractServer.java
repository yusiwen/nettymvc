package cn.yusiwen.nettymvc;

import java.util.concurrent.ExecutorService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.netty.bootstrap.AbstractBootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.EventLoopGroup;

/**
 * @author yusiwen
 */
public abstract class AbstractServer {

    /**
     * Logger
     */
    protected static final Logger LOG = LoggerFactory.getLogger(AbstractServer.class);
    /**
     * Running or not
     */
    protected boolean isRunning;
    /**
     * Netty config
     */
    protected final NettyConfig config;
    /**
     * Boss group
     */
    protected EventLoopGroup bossGroup;
    /**
     * Worker group
     */
    protected EventLoopGroup workerGroup;
    /**
     * Business group
     */
    protected ExecutorService businessGroup;

    protected AbstractServer(NettyConfig config) {
        this.config = config;
    }

    protected abstract AbstractBootstrap initialize();

    public synchronized boolean start() {
        if (isRunning) {
            LOG.info("==={}已经启动,port:{}===", config.name, config.port);
            return true;
        }

        AbstractBootstrap bootstrap = initialize();
        ChannelFuture future = bootstrap.bind(config.port).awaitUninterruptibly();
        if (!future.isSuccess()) {
            LOG.error("==={}启动失败,port:{}===", config.name, config.port, future.cause());
            // Release the groups created by initialize(); nothing is listening.
            stop();
            return false;
        }

        isRunning = true;
        future.channel().closeFuture().addListener(f -> {
            if (isRunning) {
                stop();
            }
        });
        LOG.info("==={}启动成功,port:{}===", config.name, config.port);
        return true;
    }

    public synchronized void stop() {
        boolean wasRunning = isRunning;
        isRunning = false;
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
            bossGroup = null;
        }
        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
            workerGroup = null;
        }
        if (businessGroup != null) {
            businessGroup.shutdown();
            businessGroup = null;
        }
        if (wasRunning) {
            LOG.info("==={}已经停止,port:{}===", config.name, config.port);
        }
    }
}
