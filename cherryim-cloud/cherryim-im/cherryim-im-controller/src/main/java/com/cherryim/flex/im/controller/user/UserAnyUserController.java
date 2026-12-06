package com.cherryim.flex.im.controller.user;

import com.cherryim.basic.base.R;
import com.cherryim.basic.tenant.core.aop.TenantIgnore;
import com.cherryim.flex.im.api.vo.UserRegisterVo;
import com.cherryim.flex.im.core.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * IM 用户内部接口（免登录）
 * <p>
 * 注册流程中 oauth 服务通过 Feign 调用本接口创建 IM 用户。
 * 此时用户尚未登录，路径必须以 anyUser 开头才能命中免登录白名单。
 *
 * @author cherryim
 */
@RestController
@RequestMapping("/anyUser/user")
@Tag(name = "用户管理-内部接口")
public class UserAnyUserController {

	@Resource
	private UserService userService;

	@PostMapping("/register")
	@TenantIgnore
	@Operation(summary = "注册用户 [仅远程接口调用]")
	public R<Boolean> register(@Valid @RequestBody UserRegisterVo userRegisterVo) {
		return R.success(userService.register(userRegisterVo));
	}
}