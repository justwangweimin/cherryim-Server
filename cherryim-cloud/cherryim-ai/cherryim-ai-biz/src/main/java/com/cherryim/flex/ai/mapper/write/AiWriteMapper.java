package com.cherryim.flex.ai.mapper.write;

import com.cherryim.flex.ai.common.pojo.PageResult;
import com.cherryim.flex.ai.controller.write.vo.AiWritePageReqVO;
import com.cherryim.flex.ai.dal.write.AiWriteDO;
import com.cherryim.flex.ai.mapper.BaseMapperX;
import com.cherryim.flex.ai.mapper.LambdaQueryWrapperX;
import org.springframework.stereotype.Repository;

/**
 * AI 写作 Mapper
 *
 * @author xiaoxin
 */
@Repository
public interface AiWriteMapper extends BaseMapperX<AiWriteDO> {

    default PageResult<AiWriteDO> selectPage(AiWritePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AiWriteDO>()
                .eqIfPresent(AiWriteDO::getUserId, reqVO.getUserId())
                .eqIfPresent(AiWriteDO::getType, reqVO.getType())
                .eqIfPresent(AiWriteDO::getPlatform, reqVO.getPlatform())
                .betweenIfPresent(AiWriteDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(AiWriteDO::getId));
    }

}
