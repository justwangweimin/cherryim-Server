package com.cherryim.flex.ws.config;

import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.cherryim.flex.ws.ReactiveContextUtil;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 自定义线程池配置
 *
 * @author nyh
 */
@Configuration("wsThreadPoolConfig")
@EnableAsync
public class ThreadPoolConfig {
    /**
     * 项目共用线程池
     */
    public static final String CHERRYIM_EXECUTOR = "cherryimExecutor";
    /**
     * websocket通信线程池
     */
    public static final String WS_EXECUTOR = "websocketExecutor";

	@Bean(destroyMethod = "shutdown")
	public ScheduledExecutorService scheduler() {
		return Executors.newScheduledThreadPool(4,
				new ThreadFactoryBuilder()
						.setNameFormat("room-timeout-%d")
						.build());
	}

    @Bean(WS_EXECUTOR)
    public Executor websocketExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 线程池优雅停机
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setCorePoolSize(16);
        executor.setMaxPoolSize(16);
        // 支持同时推送1000人
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("websocket-executor-");
        // 满了直接丢弃，默认为不重要消息推送
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.setThreadFactory(new MyThreadFactory(executor));
        executor.initialize();
        return ReactiveContextUtil.getContextAwareExecutor(executor);
    }
}