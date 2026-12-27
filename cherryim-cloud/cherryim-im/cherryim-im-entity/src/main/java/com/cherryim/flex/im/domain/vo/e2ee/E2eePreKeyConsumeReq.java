package com.cherryim.flex.im.domain.vo.e2ee;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class E2eePreKeyConsumeReq {
    @NotNull
    private Long opkId;
}
