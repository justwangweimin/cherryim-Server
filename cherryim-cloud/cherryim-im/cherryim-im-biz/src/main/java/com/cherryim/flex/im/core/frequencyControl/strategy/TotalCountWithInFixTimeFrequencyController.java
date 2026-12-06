package com.cherryim.flex.im.core.frequencyControl.strategy;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import com.cherryim.basic.cache.repository.CachePlusOps;
import com.cherryim.flex.im.core.frequencyControl.constant.FrequencyControlConstant;
import com.cherryim.flex.im.core.frequencyControl.dto.FixedWindowDTO;
import com.cherryim.flex.im.core.frequencyControl.factory.AbstractFrequencyControlService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 抽象类频控服务 -使用redis实现 固定时间内不超过固定次数的限流类
 * @author nyh
 */
@Slf4j
@Service
public class TotalCountWithInFixTimeFrequencyController extends AbstractFrequencyControlService<FixedWindowDTO> {

	@Resource
	private CachePlusOps cachePlusOps;

	/**
	 * 固定窗口计数由 cachePlusOps.inc() 通过 stringRedisTemplate 的 Lua 脚本写入，
	 * Redis 里的 value 是纯数字字符串（如 "1"），并非 Protostuff 序列化字节。
	 * 因此读取必须走 StringRedisTemplate，不能用 mGet(..., Integer.class) 走
	 * ProtoStuffSerializer，否则纯数字会被当成 protobuf 解析并抛
	 * "Truncated / Index 1 out of bounds for length 1"，导致整个接口返回「系统繁忙」。
	 */
	@Resource
	private StringRedisTemplate stringRedisTemplate;

    /**
     * 是否达到限流阈值 子类实现 每个子类都可以自定义自己的限流逻辑判断
     *
     * @param frequencyControlMap 定义的注解频控 Map中的Key-对应redis的单个频控的Key Map中的Value-对应redis的单个频控的Key限制的Value
     * @return true-方法被限流 false-方法没有被限流
     */
    @Override
    protected boolean reachRateLimit(Map<String, FixedWindowDTO> frequencyControlMap) {
        // 批量读取：计数由 inc() 以纯数字字符串写入，必须用 StringRedisTemplate 读取，
        // 保持读写序列化格式一致（mGet 会走 ProtoStuff 反序列化导致 Truncated）。
        List<String> frequencyKeys = new ArrayList<>(frequencyControlMap.keySet());
        List<String> rawCounts = stringRedisTemplate.opsForValue().multiGet(frequencyKeys);
        for (int i = 0; i < frequencyKeys.size(); i++) {
            String key = frequencyKeys.get(i);
            String raw = (rawCounts == null) ? null : rawCounts.get(i);
            Integer count = null;
            if (raw != null) {
                try {
                    count = Integer.valueOf(raw);
                } catch (NumberFormatException e) {
                    // 历史脏数据：当成未命中，不让单个坏值中断整个频控判断
                    log.warn("frequencyControl invalid count key:{}, value:{}", key, raw);
                }
            }
            int frequencyControlCount = frequencyControlMap.get(key).getCount();
            if (Objects.nonNull(count) && count >= frequencyControlCount) {
                //频率超过了
                log.warn("frequencyControl limit key:{},count:{}", key, count);
                return true;
            }
        }
        return false;
    }

    /**
     * 增加限流统计次数 子类实现 每个子类都可以自定义自己的限流统计信息增加的逻辑
     *
     * @param frequencyControlMap 定义的注解频控 Map中的Key-对应redis的单个频控的Key Map中的Value-对应redis的单个频控的Key限制的Value
     */
    @Override
    protected void addFrequencyControlStatisticsCount(Map<String, FixedWindowDTO> frequencyControlMap) {
        frequencyControlMap.forEach((k, v) -> cachePlusOps.inc(k, v.getTime(), v.getUnit()));
    }

    @Override
    protected String getStrategyName() {
        return FrequencyControlConstant.TOTAL_COUNT_WITH_IN_FIX_TIME;
    }
}
