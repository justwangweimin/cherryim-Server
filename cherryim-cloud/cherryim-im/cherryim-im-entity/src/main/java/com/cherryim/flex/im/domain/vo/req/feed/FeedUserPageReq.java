package com.cherryim.flex.im.domain.vo.req.feed;

import com.cherryim.flex.im.domain.vo.req.CursorPageBaseReq;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 查看指定用户的朋友圈列表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "指定用户朋友圈分页查询请求")
public class FeedUserPageReq extends CursorPageBaseReq {

    @NotNull(message = "请选择要查看的用户")
    @Schema(description = "被查看用户的ID")
    private Long uid;
}
