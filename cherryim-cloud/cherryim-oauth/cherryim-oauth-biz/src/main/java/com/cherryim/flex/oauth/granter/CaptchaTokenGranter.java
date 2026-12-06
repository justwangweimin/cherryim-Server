package com.cherryim.flex.oauth.granter;

import cn.dev33.satoken.config.SaTokenConfig;
import com.cherryim.flex.base.service.system.DefClientService;
import com.cherryim.flex.base.service.tenant.DefUserService;
import com.cherryim.flex.base.service.user.BaseEmployeeService;
import com.cherryim.flex.base.service.user.BaseOrgService;
import com.cherryim.flex.common.properties.SystemProperties;
import com.cherryim.flex.im.api.ImUserApi;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.cherryim.basic.base.R;
import com.cherryim.basic.exception.BizException;
import com.cherryim.basic.utils.SpringUtils;
import com.cherryim.basic.utils.StrHelper;
import com.cherryim.flex.oauth.event.LoginEvent;
import com.cherryim.flex.oauth.event.model.LoginStatusDTO;
import com.cherryim.flex.oauth.service.CaptchaService;
import com.cherryim.flex.oauth.vo.param.LoginParamVO;
import com.cherryim.flex.oauth.vo.result.LoginResultVO;
import com.cherryim.flex.oauth.enumeration.system.LoginStatusEnum;

import static com.cherryim.flex.oauth.granter.CaptchaTokenGranter.GRANT_TYPE;

/**
 * 验证码TokenGranter
 *
 * @author 乾乾
 */
@Component(GRANT_TYPE)
@Slf4j
public class CaptchaTokenGranter extends PasswordTokenGranter implements TokenGranter {

    public static final String GRANT_TYPE = "CAPTCHA";
	@Resource
    private CaptchaService captchaService;

	public CaptchaTokenGranter(SystemProperties systemProperties, DefClientService defClientService, DefUserService defUserService, BaseEmployeeService baseEmployeeService, BaseOrgService baseOrgService, SaTokenConfig saTokenConfig, ImUserApi userApi, com.cherryim.flex.oauth.biz.StpInterfaceBiz stpInterfaceBiz) {
		super(systemProperties, defClientService, defUserService, baseEmployeeService, baseOrgService, saTokenConfig, userApi, stpInterfaceBiz);
	}

	@Override
    protected R<LoginResultVO> checkCaptcha(LoginParamVO loginParam) {
        if (systemProperties.getVerifyCaptcha()) {
            R<Boolean> check = captchaService.checkCaptcha(loginParam.getKey(), GRANT_TYPE, loginParam.getCode());
            if (!check.getsuccess()) {
                String msg = check.getMsg();
                SpringUtils.publishEvent(new LoginEvent(LoginStatusDTO.fail(loginParam.getAccount(), LoginStatusEnum.CAPTCHA_ERROR, msg)));
                throw BizException.validFail(check.getMsg());
            }
        }
        return R.success(null);
    }

    @Override
    public R<LoginResultVO> checkParam(LoginParamVO loginParam) {
        String account = loginParam.getAccount();
        String password = loginParam.getPassword();
        if (StrHelper.isAnyBlank(account, password)) {
            return R.fail("请输入用户名或密码");
        }
        if (StrHelper.isAnyBlank(loginParam.getCode(), loginParam.getKey())) {
            return R.fail("请输入验证码");
        }

        return R.success(null);
    }

}
