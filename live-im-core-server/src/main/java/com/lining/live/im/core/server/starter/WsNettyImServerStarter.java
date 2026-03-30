package com.lining.live.im.core.server.starter;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.stream.ChunkedWriteHandler;
import jakarta.annotation.Resource;
import com.lining.live.im.core.server.common.ChannelHandlerContextCache;
import com.lining.live.im.core.server.common.WebsocketEncoder;
import com.lining.live.im.core.server.handler.ws.WsImServerCoreHandler;
import com.lining.live.im.core.server.handler.ws.WsSharkHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

@Configuration
public class WsNettyImServerStarter implements InitializingBean {

    private static Logger LOGGER = LoggerFactory.getLogger(WsNettyImServerStarter.class);

    //指定监听的端口
    @Value("${live.im.ws.port}")
    private int port;
    @Resource
    private WsSharkHandler wsSharkHandler;
    @Resource
    private WsImServerCoreHandler wsImServerCoreHandler;
    @Resource
    private Environment environment;

    //基于netty去启动一个java进程，绑定监听的端口
    public void startApplication() throws InterruptedException {
        LOGGER.info("[WsNettyImServerStarter] 开始启动WebSocket服务，监听端口: {}", port);
        //处理accept事件
        NioEventLoopGroup bossGroup = new NioEventLoopGroup();
        //处理read&write事件
        NioEventLoopGroup workerGroup = new NioEventLoopGroup();
        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup);
        bootstrap.channel(NioServerSocketChannel.class);
        //netty初始化相关的handler
        bootstrap.childHandler(new ChannelInitializer<>() {
            @Override
            protected void initChannel(Channel ch) throws Exception {
                //打印日志，方便观察
                LOGGER.info("[WsNettyImServerStarter] 初始化连接渠道开始");
                //因为基于http协议 使用http的编码和解码器
                ch.pipeline().addLast(new HttpServerCodec());
                //是以块方式写 添加处理器
                ch.pipeline().addLast(new ChunkedWriteHandler());
                //http数据在传输过程中是分段 就是可以将多个段聚合 这就是为什么当浏览器发生大量数据时 就会发生多次http请求
                ch.pipeline().addLast(new HttpObjectAggregator(8192));
                ch.pipeline().addLast(new WebsocketEncoder());
                ch.pipeline().addLast(wsSharkHandler);
                ch.pipeline().addLast(wsImServerCoreHandler);
                LOGGER.info("[WsNettyImServerStarter] 初始化连接渠道完成");
            }
        });
        //基于JVM的钩子函数去实现优雅关闭
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            bossGroup.shutdownGracefully();
            workerGroup.shutdownGracefully();
            LOGGER.info("[WsNettyImServerStarter] WebSocket服务优雅关闭");
        }));
        //获取im的服务注册ip和dubbo端口号
        /**
         * 【本地】运行项目
         * 在启动项中配置环境变量
         * DUBBO_IP_TO_REGISTRY=192.168.18.1
         * DUBBO_PORT_TO_REGISTRY=9094
         */
//        String registryIp = environment.getProperty("DUBBO_IP_TO_REGISTRY");
//        String registryPort = environment.getProperty("DUBBO_PORT_TO_REGISTRY");

        /**
         * 【云服务器】运行项目
         * 直接给定服务器的内网IP和对应的dubbo服务端口号
         */
        String registryIp = "172.16.0.6";
        String registryPort = "9094";
        if (StringUtils.isEmpty(registryPort) || StringUtils.isEmpty(registryIp)) {
            throw new IllegalArgumentException("[WsNettyImServerStarter] 启动参数中服务注册ip和port为空 ----------");
        }
        ChannelHandlerContextCache.setServerIpAddress(registryIp + ":" + registryPort);
        ChannelFuture channelFuture = bootstrap.bind("0.0.0.0", port).sync();
        LOGGER.info("[WsNettyImServerStarter] 启动WebSocket服务成功，监听端口: {}", port);
        //这里会阻塞掉主线程，实现服务长期开启的效果
        channelFuture.channel().closeFuture().sync();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        Thread nettyServerThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    LOGGER.info("[WsNettyImServerStarter] 开始启动");
                    startApplication();
                    LOGGER.info("[WsNettyImServerStarter] 启动成功");
                } catch (InterruptedException e) {
                    LOGGER.error("[WsNettyImServerStarter] WebSocket服务线程中断错误: {}", e.getMessage());
                    throw new RuntimeException("[WsNettyImServerStarter] WebSocket服务线程中断错误: ", e);
                }
            }
        });
        nettyServerThread.setName("live-im-server-ws");
        nettyServerThread.start();
        LOGGER.info("[WsNettyImServerStarter] WebSocket服务线程启动成功");
    }
}
