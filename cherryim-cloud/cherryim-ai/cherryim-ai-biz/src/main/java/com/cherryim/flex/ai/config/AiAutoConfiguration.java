package com.cherryim.flex.ai.config;

import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.cherryim.basic.jackson.CherryimJacksonModule;
import com.cherryim.basic.utils.SpringUtils;
import com.cherryim.flex.ai.core.AiModelFactory;
import com.cherryim.flex.ai.core.AiModelFactoryImpl;
import com.cherryim.flex.ai.core.model.BaiChuanChatModel;
import com.cherryim.flex.ai.core.model.DeepSeekChatModel;
import com.cherryim.flex.ai.core.model.DouBaoChatModel;
import com.cherryim.flex.ai.core.model.HunYuanChatModel;
import com.cherryim.flex.ai.core.model.MidjourneyApi;
import com.cherryim.flex.ai.core.model.SunoApi;
import com.cherryim.flex.ai.core.model.XingHuoChatModel;
import com.cherryim.flex.ai.core.model.google.GeminiChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import com.cherryim.flex.ai.core.model.openrouter.OpenRouterApiConstants;
import com.cherryim.flex.ai.core.model.openrouter.OpenRouterChatModel;
import com.cherryim.flex.ai.core.model.silicon.SiliconFlowApiConstants;
import com.cherryim.flex.ai.core.model.silicon.SiliconFlowChatModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.autoconfigure.vectorstore.milvus.MilvusServiceClientProperties;
import org.springframework.ai.autoconfigure.vectorstore.milvus.MilvusVectorStoreProperties;
import org.springframework.ai.autoconfigure.vectorstore.qdrant.QdrantVectorStoreProperties;
import org.springframework.ai.autoconfigure.vectorstore.redis.RedisVectorStoreProperties;
import org.springframework.ai.embedding.BatchingStrategy;
import org.springframework.ai.embedding.TokenCountBatchingStrategy;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.tokenizer.JTokkitTokenCountEstimator;
import org.springframework.ai.tokenizer.TokenCountEstimator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestClient;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import tools.jackson.databind.json.JsonMapper;

import java.text.SimpleDateFormat;
import java.time.ZoneId;
import java.util.Locale;
import java.util.TimeZone;

import static com.cherryim.basic.utils.DateUtils.DEFAULT_DATE_TIME_FORMAT;

@Configuration
@EnableConfigurationProperties({CherryimAiProperties.class,
        QdrantVectorStoreProperties.class, // 解析 Qdrant 配置
        RedisVectorStoreProperties.class, // 解析 Redis 配置
        MilvusVectorStoreProperties.class,
        MilvusServiceClientProperties.class // 解析 Milvus 配置
})
@EnableAsync
@Slf4j
public class AiAutoConfiguration {
    @Bean
    public AiModelFactory aiModelFactory() {
        return new AiModelFactoryImpl();
    }

    @Bean
    @ConditionalOnProperty(value = "cherryim.ai.deepseek.enable", havingValue = "true")
    public DeepSeekChatModel deepSeekChatModel(CherryimAiProperties cherryimAiProperties) {
        CherryimAiProperties.DeepSeekProperties properties = cherryimAiProperties.getDeepseek();
        return buildDeepSeekChatModel(properties);
    }

    public DeepSeekChatModel buildDeepSeekChatModel(CherryimAiProperties.DeepSeekProperties properties) {
        if (StrUtil.isEmpty(properties.getModel())) {
            properties.setModel(DeepSeekChatModel.MODEL_DEFAULT);
        }
        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder()
                        .baseUrl(DeepSeekChatModel.BASE_URL)
                        .apiKey(properties.getApiKey())
                        .build())
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(properties.getModel())
                        .temperature(properties.getTemperature())
                        .maxTokens(properties.getMaxTokens())
                        .topP(properties.getTopP())
                        .build())
                .toolCallingManager(getToolCallingManager())
                .build();
        return new DeepSeekChatModel(openAiChatModel);
    }

    @Bean
    @ConditionalOnProperty(value = "cherryim.ai.doubao.enable", havingValue = "true")
    public DouBaoChatModel douBaoChatClient(CherryimAiProperties cherryimAiProperties) {
        CherryimAiProperties.DouBaoProperties properties = cherryimAiProperties.getDoubao();
        return buildDouBaoChatClient(properties);
    }

    public DouBaoChatModel buildDouBaoChatClient(CherryimAiProperties.DouBaoProperties properties) {
        if (StrUtil.isEmpty(properties.getModel())) {
            properties.setModel(DouBaoChatModel.MODEL_DEFAULT);
        }
        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder()
                        .baseUrl(DouBaoChatModel.BASE_URL)
                        .apiKey(properties.getApiKey())
                        .build())
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(properties.getModel())
                        .temperature(properties.getTemperature())
                        .maxTokens(properties.getMaxTokens())
                        .topP(properties.getTopP())
                        .build())
                .toolCallingManager(getToolCallingManager())
                .build();
        return new DouBaoChatModel(openAiChatModel);
    }

    @Bean
    @ConditionalOnProperty(value = "cherryim.ai.siliconflow.enable", havingValue = "true")
    public SiliconFlowChatModel siliconFlowChatClient(CherryimAiProperties cherryimAiProperties) {
        CherryimAiProperties.SiliconFlowProperties properties = cherryimAiProperties.getSiliconflow();
        return buildSiliconFlowChatClient(properties);
    }

    public SiliconFlowChatModel buildSiliconFlowChatClient(CherryimAiProperties.SiliconFlowProperties properties) {
        if (StrUtil.isEmpty(properties.getModel())) {
            properties.setModel(SiliconFlowApiConstants.MODEL_DEFAULT);
        }
        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder()
                        .baseUrl(SiliconFlowApiConstants.DEFAULT_BASE_URL)
                        .apiKey(properties.getApiKey())
                        .build())
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(properties.getModel())
                        .temperature(properties.getTemperature())
                        .maxTokens(properties.getMaxTokens())
                        .topP(properties.getTopP())
                        .build())
                .toolCallingManager(getToolCallingManager())
                .build();
        TokenCountEstimator tokenCountEstimator = new JTokkitTokenCountEstimator();
        return new SiliconFlowChatModel(openAiChatModel, tokenCountEstimator);
    }

    @Bean("videoTaskExecutor")
    public ThreadPoolTaskExecutor videoTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("video-exec-");
        executor.initialize();
        return executor;
    }

    @Bean("videoTaskScheduler")
    public ThreadPoolTaskScheduler videoTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(4);
        scheduler.setThreadNamePrefix("video-sched-");
        scheduler.initialize();
        return scheduler;
    }

    @Bean
    @ConditionalOnProperty(value = "cherryim.ai.hunyuan.enable", havingValue = "true")
    public HunYuanChatModel hunYuanChatClient(CherryimAiProperties cherryimAiProperties) {
        CherryimAiProperties.HunYuanProperties properties = cherryimAiProperties.getHunyuan();
        return buildHunYuanChatClient(properties);
    }

    public HunYuanChatModel buildHunYuanChatClient(CherryimAiProperties.HunYuanProperties properties) {
        if (StrUtil.isEmpty(properties.getModel())) {
            properties.setModel(HunYuanChatModel.MODEL_DEFAULT);
        }
        // 特殊：由于混元大模型不提供 deepseek，而是通过知识引擎，所以需要区分下 URL
        if (StrUtil.isEmpty(properties.getBaseUrl())) {
            properties.setBaseUrl(
                    StrUtil.startWithIgnoreCase(properties.getModel(), "deepseek") ? HunYuanChatModel.DEEP_SEEK_BASE_URL
                            : HunYuanChatModel.BASE_URL);
        }
        // 创建 OpenAiChatModel、HunYuanChatModel 对象
        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder()
                        .baseUrl(properties.getBaseUrl())
                        .apiKey(properties.getApiKey())
                        .build())
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(properties.getModel())
                        .temperature(properties.getTemperature())
                        .maxTokens(properties.getMaxTokens())
                        .topP(properties.getTopP())
                        .build())
                .toolCallingManager(getToolCallingManager())
                .build();
        return new HunYuanChatModel(openAiChatModel);
    }

    @Bean
    @ConditionalOnProperty(value = "cherryim.ai.xinghuo.enable", havingValue = "true")
    public XingHuoChatModel xingHuoChatClient(CherryimAiProperties cherryimAiProperties) {
        CherryimAiProperties.XingHuoProperties properties = cherryimAiProperties.getXinghuo();
        return buildXingHuoChatClient(properties);
    }

    public XingHuoChatModel buildXingHuoChatClient(CherryimAiProperties.XingHuoProperties properties) {
        if (StrUtil.isEmpty(properties.getModel())) {
            properties.setModel(XingHuoChatModel.MODEL_DEFAULT);
        }
        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder()
                        .baseUrl(XingHuoChatModel.BASE_URL)
                        .apiKey(properties.getAppKey() + ":" + properties.getSecretKey())
                        .build())
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(properties.getModel())
                        .temperature(properties.getTemperature())
                        .maxTokens(properties.getMaxTokens())
                        .topP(properties.getTopP())
                        .build())
                .toolCallingManager(getToolCallingManager())
                .build();
        return new XingHuoChatModel(openAiChatModel);
    }

    @Bean
    @ConditionalOnProperty(value = "cherryim.ai.baichuan.enable", havingValue = "true")
    public BaiChuanChatModel baiChuanChatClient(CherryimAiProperties cherryimAiProperties) {
        CherryimAiProperties.BaiChuanProperties properties = cherryimAiProperties.getBaichuan();
        return buildBaiChuanChatClient(properties);
    }

    public BaiChuanChatModel buildBaiChuanChatClient(CherryimAiProperties.BaiChuanProperties properties) {
        if (StrUtil.isEmpty(properties.getModel())) {
            properties.setModel(BaiChuanChatModel.MODEL_DEFAULT);
        }
        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder()
                        .baseUrl(BaiChuanChatModel.BASE_URL)
                        .apiKey(properties.getApiKey())
                        .build())
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(properties.getModel())
                        .temperature(properties.getTemperature())
                        .maxTokens(properties.getMaxTokens())
                        .topP(properties.getTopP())
                        .build())
                .toolCallingManager(getToolCallingManager())
                .build();
        return new BaiChuanChatModel(openAiChatModel);
    }

    @Bean
    @ConditionalOnProperty(value = "cherryim.ai.openrouter.enable", havingValue = "true")
    public OpenRouterChatModel openRouterChatClient(CherryimAiProperties cherryimAiProperties) {
        CherryimAiProperties.OpenRouterProperties properties = cherryimAiProperties.getOpenrouter();
        return buildOpenRouterChatClient(properties);
    }

    public OpenRouterChatModel buildOpenRouterChatClient(CherryimAiProperties.OpenRouterProperties properties) {
        if (StrUtil.isEmpty(properties.getModel())) {
            properties.setModel(OpenRouterApiConstants.MODEL_DEFAULT);
        }
        // 支持自定义 Base URL（可用于代理）
        String baseUrl = StrUtil.isNotEmpty(properties.getBaseUrl())
                ? properties.getBaseUrl()
                : OpenRouterApiConstants.DEFAULT_BASE_URL;

        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder()
                        .baseUrl(baseUrl)
                        .apiKey(properties.getApiKey())
                        .build())
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(properties.getModel())
                        .temperature(properties.getTemperature())
                        .maxTokens(properties.getMaxTokens())
                        .topP(properties.getTopP())
                        .build())
                .toolCallingManager(getToolCallingManager())
                .build();
        return new OpenRouterChatModel(openAiChatModel);
    }

    @Bean
    @ConditionalOnProperty(value = "cherryim.ai.midjourney.enable", havingValue = "true")
    public MidjourneyApi midjourneyApi(CherryimAiProperties cherryimAiProperties) {
        CherryimAiProperties.MidjourneyProperties config = cherryimAiProperties.getMidjourney();
        return new MidjourneyApi(config.getBaseUrl(), config.getApiKey(), config.getNotifyUrl());
    }

    @Bean
    @ConditionalOnProperty(value = "cherryim.ai.suno.enable", havingValue = "true")
    public SunoApi sunoApi(CherryimAiProperties cherryimAiProperties) {
        return new SunoApi(cherryimAiProperties.getSuno().getBaseUrl());
    }

    @Bean
    @ConditionalOnProperty(value = "cherryim.ai.gemini.enable", havingValue = "true")
    public GeminiChatModel geminiChatClient(CherryimAiProperties cherryimAiProperties) {
        CherryimAiProperties.GeminiProperties properties = cherryimAiProperties.getGemini();
        String baseUrl = StrUtil.isNotEmpty(properties.getBaseUrl()) ? properties.getBaseUrl() : "https://generativelanguage.googleapis.com/v1beta/openai";
        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder().baseUrl(baseUrl).apiKey(properties.getApiKey()).build())
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(properties.getModel())
                        .temperature(properties.getTemperature())
                        .maxTokens(properties.getMaxTokens())
                        .topP(properties.getTopP())
                        .build())
                .toolCallingManager(getToolCallingManager())
                .build();
        return new GeminiChatModel(openAiChatModel);
    }

    // ========== RAG 相关 ==========

    @Bean
    public TokenCountEstimator tokenCountEstimator() {
        return new JTokkitTokenCountEstimator();
    }

    @Bean
    public BatchingStrategy batchingStrategy() {
        return new TokenCountBatchingStrategy();
    }

    private static ToolCallingManager getToolCallingManager() {
        return SpringUtil.getBean(ToolCallingManager.class);
    }

	/**
	 * Spring 工具类
	 *
	 * @param applicationContext 上下文
	 */
	@Bean
	public SpringUtils getSpringUtils(ApplicationContext applicationContext) {
		SpringUtils instance = SpringUtils.getInstance();
		SpringUtils.setApplicationContext(applicationContext);
		return instance;
	}

    @Bean
	@Primary
	@ConditionalOnClass(JsonMapper.class)
	@ConditionalOnMissingBean
	public JsonMapper jsonMapper(CherryimJacksonModule cherryimJacksonModule) {
		return configureJsonMapperBuilder(JsonMapper.builderWithJackson2Defaults(), cherryimJacksonModule).build();
	}

	@Bean
	@ConditionalOnClass(JsonMapper.class)
	public JsonMapperBuilderCustomizer cherryimAiJsonMapperBuilderCustomizer(CherryimJacksonModule cherryimJacksonModule) {
		return builder -> configureJsonMapperBuilder(builder, cherryimJacksonModule);
	}

	@Bean
	@ConditionalOnMissingBean
	public CherryimJacksonModule cherryimJacksonModule() {
		return new CherryimJacksonModule();
	}

	private JsonMapper.Builder configureJsonMapperBuilder(JsonMapper.Builder builder, CherryimJacksonModule cherryimJacksonModule) {
		return builder
				.defaultLocale(Locale.CHINA)
				.defaultTimeZone(TimeZone.getTimeZone(ZoneId.systemDefault()))
				.defaultDateFormat(new SimpleDateFormat(DEFAULT_DATE_TIME_FORMAT, Locale.CHINA))
				.disable(tools.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS)
				.disable(tools.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
				.addModule(cherryimJacksonModule);
	}

	/**
	 * Spring Boot 4 no longer auto-provides RestClient.Builder, but several spring-ai
	 * auto-configurations require it. Provide a default instance for monolith mode.
	 */
	@Bean
	@ConditionalOnMissingBean(RestClient.Builder.class)
	public RestClient.Builder restClientBuilder() {
		return RestClient.builder();
	}
}