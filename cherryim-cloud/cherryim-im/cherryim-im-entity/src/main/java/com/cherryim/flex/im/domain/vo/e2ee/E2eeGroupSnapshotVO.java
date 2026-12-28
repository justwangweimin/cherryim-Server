package com.cherryim.flex.im.domain.vo.e2ee;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 群聊 E2EE 快照：权威 epoch 与当前成员列表（仅 uid，不含任何明文）。
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class E2eeGroupSnapshotVO {
    private Long roomId;
    private Long epoch;
    private List<Long> memberUids;
}
