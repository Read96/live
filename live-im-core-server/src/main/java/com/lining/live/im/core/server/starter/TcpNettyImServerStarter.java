package com.lining.live.im.core.server.starter;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import jakarta.annotation.Resource;
import com.lining.live.im.core.server.common.ChannelHandlerContextCache;
import com.lining.live.im.core.server.common.TcpImMsgDecoder;
import com.lining.live.im.core.server.common.TcpImMsgEncoder;
import com.lining.live.im.core.server.handler.tcp.TcpImServerCoreHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

@Configuration
public class TcpNettyImServerStarter implements InitializingBean {

    private static Logger LOGGER = LoggerFactory.getLogger(TcpNettyImServerStarter.class);

    //指定监听的端口
    @Value("${live.im.tcp.port}")
    private int port;
    @Resource
    private TcpImServerCoreHandler imServerCoreHandler;
    @Resource
    private Environment environment;

    //基于netty去启动一个java进程，绑定监听的端口
    public void startApplication() throws InterruptedException {
        LOGGER.info("[TcpNettyImServerStarter] 开始启动Tcp服务，监听端口: {}", port);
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
                LOGGER.info("[TcpNettyImServerStarter] 初始化连接渠道开始");
                //设计消息体
                //增加编解码器
                ch.pipeline().addLast(new TcpImMsgDecoder());
                ch.pipeline().addLast(new TcpImMsgEncoder());
                ch.pipeline().addLast(imServerCoreHandler);
                LOGGER.info("[TcpNettyImServerStarter] 初始化连接渠道完成");
            }
        });
        //基于JVM的钩子函数去实现优雅关闭
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            bossGroup.shutdownGracefully();
            workerGroup.shutdownGracefully();
            LOGGER.info("[TcpNettyImServerStarter] Tcp服务优雅关闭");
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
            throw new IllegalArgumentException("[TcpNettyImServerStarter] 启动参数中服务注册ip和port为空 ----------");
        }
        ChannelHandlerContextCache.setServerIpAddress(registryIp + ":" + registryPort);
        ChannelFuture channelFuture = bootstrap.bind("0.0.0.0", port).sync();
        LOGGER.info("[TcpNettyImServerStarter] 启动Tcp服务成功，监听端口: {}", port);
        //这里会阻塞掉主线程，实现服务长期开启的效果
        channelFuture.channel().closeFuture().sync();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        Thread nettyServerThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    LOGGER.info("[TcpNettyImServerStarter] 开始启动");
                    startApplication();
                    LOGGER.info("[TcpNettyImServerStarter] 启动成功");
                } catch (InterruptedException e) {
                    LOGGER.error("[TcpNettyImServerStarter] Tcp服务线程中断错误: {}", e.getMessage());
                    throw new RuntimeException("[TcpNettyImServerStarter] Tcp服务线程中断错误: ", e);
                }
            }
        });
        nettyServerThread.setName("live-im-server-tcp");
        nettyServerThread.start();
        LOGGER.info("[TcpNettyImServerStarter] Tcp服务线程启动成功");
    }
}
