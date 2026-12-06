package com.cherryim.flex.msg.controller;

import com.cherryim.basic.annotation.log.WebLog;
import com.cherryim.basic.base.R;
import com.cherryim.basic.base.entity.SuperEntity;
import com.cherryim.basic.tenant.core.aop.TenantIgnore;
import com.cherryim.flex.msg.biz.MsgBiz;
import com.cherryim.flex.msg.vo.update.ExtendMsgSendVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 消息发送（免登录内部接口）
 * <p>
 * 注册、找回密码等未登录场景需要通过模板发送验证码消息。
 * 路径必须以 anyUser 开头，才能命中免登录白名单 lunohuo.ignore.anyUser。
 *
 * @author cherryim
 */
@Slf4j
@RequiredArgsConstructor
@Validated
@RestController
@RequestMapping("/anyUser/extendMsg")
@Tag(name = "消息-免登录发送")
public class ExtendMsgAnyUserController {

	private final MsgBiz msgBiz;

	@Operation(summary = "根据模板发送消息", description = "注册等未登录场景使用")
	@PostMapping("/sendByTemplate")
	@WebLog("发送消息")
	@TenantIgnore
	public R<Boolean> sendByTemplate(@RequestBody @Validated(SuperEntity.Update.class) ExtendMsgSendVO data) {
		return R.success(msgBiz.sendByTemplate(data, null));
	}
}