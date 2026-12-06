package com.cherryim.flex.loginuser.api;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import com.cherryim.basic.base.R;
import com.cherryim.basic.constant.Constants;
import com.cherryim.flex.model.entity.system.SysUser;

/**
 * @author tangyh
 * @version v1.0
 * @date 2022/9/29 11:05 PM
 * @create [2022/9/29 11:05 PM ] [tangyh] [初始创建]
 */
@FeignClient(name = "${" + Constants.PROJECT_PREFIX + ".feign.system-server:cherryim-system-server}")
public interface SystemApi {
    /**
     * 查询用户信息
     *
     * @param id 用户ID
     * @return com.cherryim.basic.base.R<com.cherryim.flex.model.entity.system.SysUser>
     * @author tangyh
     * @date 2022/11/18 2:22 PM
     * @create [2022/11/18 2:22 PM ] [tangyh] [初始创建]
     */
    @GetMapping("/defUser/{id}")
    R<SysUser> getUserById(@PathVariable Long id);
}
