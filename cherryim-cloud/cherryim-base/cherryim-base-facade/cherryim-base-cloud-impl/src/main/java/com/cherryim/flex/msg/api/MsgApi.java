package com.cherryim.flex.msg.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.cherryim.basic.base.R;
import com.cherryim.basic.constant.Constants;
import com.cherryim.flex.msg.vo.update.ExtendMsgSendVO;

/**
 * 文件接口
 *
 * @author 乾乾
 * @date 2019/06/21
 */
@FeignClient(name = "${" + Constants.PROJECT_PREFIX + ".feign.base-server:cherryim-base-server}")
public interface MsgApi {

    /**
     * 根据模板发送消息
     *
     * @param data 发送内容
     * @return
     */
    @Operation(summary = "根据模板发送消息", description = "根据模板发送消息")
    @PostMapping("/anyUser/extendMsg/sendByTemplate")
    R<Boolean> sendByTemplate(@RequestBody ExtendMsgSendVO data);
}
