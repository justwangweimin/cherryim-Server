package com.cherryim.flex.im.domain.vo.e2ee;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 向当前群成员分发经单聊 E2EE 加密的 Sender Key。
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class E2eeGroupDistributeReq {
    @NotNull
    private Long roomId;
    @NotNull
    private Long epoch;
    @NotEmpty
    private String senderKeyId;
    @NotEmpty
    @Valid
    private List<DistItem> items;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DistItem {
        @NotNull
        private Long targetUid;
        @NotEmpty
        private String envelope;
    }
}
