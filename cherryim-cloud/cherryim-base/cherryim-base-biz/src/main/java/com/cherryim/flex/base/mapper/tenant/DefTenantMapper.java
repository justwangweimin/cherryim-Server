package com.cherryim.flex.base.mapper.tenant;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.cherryim.basic.base.mapper.SuperMapper;
import com.cherryim.flex.base.entity.tenant.DefTenant;
import org.springframework.stereotype.Repository;


/**
 * <p>
 * Mapper 接口
 * 企业租户
 * </p>
 *
 */
@Repository
@InterceptorIgnore(tenantLine = "true", dynamicTableName = "true")
public interface DefTenantMapper extends SuperMapper<DefTenant> {
}
