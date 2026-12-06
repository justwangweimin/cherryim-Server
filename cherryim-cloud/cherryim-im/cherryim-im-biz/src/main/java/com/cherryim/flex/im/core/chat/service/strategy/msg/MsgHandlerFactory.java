package com.cherryim.flex.im.core.chat.service.strategy.msg;

import com.cherryim.basic.exception.code.GroupErrorEnum;
import com.cherryim.basic.validator.utils.AssertUtil;

import java.util.HashMap;
import java.util.Map;


/**
 * @author nyh
 */
public class MsgHandlerFactory {
    private static final Map<Integer, AbstractMsgHandler> STRATEGY_MAP = new HashMap<>();

    public static void register(Integer code, AbstractMsgHandler strategy) {
        STRATEGY_MAP.put(code, strategy);
    }

    public static AbstractMsgHandler getStrategyNoNull(Integer code) {
        AbstractMsgHandler strategy = STRATEGY_MAP.get(code);
        AssertUtil.isNotEmpty(strategy, GroupErrorEnum.PARAM_VALID.getMsg());
        return strategy;
    }
}
