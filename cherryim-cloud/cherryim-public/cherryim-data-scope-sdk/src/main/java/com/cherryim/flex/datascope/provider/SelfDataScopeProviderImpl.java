package com.cherryim.flex.datascope.provider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.cherryim.basic.base.entity.SuperEntity;
import com.cherryim.basic.context.ContextUtil;
import com.cherryim.flex.datascope.model.DataFieldProperty;

import java.util.Collections;
import java.util.List;

/**
 * 个人的数据
 *
 * @author 乾乾
 * @date 2022/1/9 23:29
 */
@Slf4j
@RequiredArgsConstructor
@Component("DATA_SCOPE_06")
public class SelfDataScopeProviderImpl implements DataScopeProvider {

    @Override
    public List<DataFieldProperty> findDataFieldProperty(List<DataFieldProperty> fsp) {
        List<Long> employeeIdList = Collections.singletonList(ContextUtil.getUserId());
        fsp.forEach(item -> {
            item.setField(SuperEntity.CREATE_BY_FIELD);
            item.setValues(employeeIdList);
        });
        return fsp;
    }
}
