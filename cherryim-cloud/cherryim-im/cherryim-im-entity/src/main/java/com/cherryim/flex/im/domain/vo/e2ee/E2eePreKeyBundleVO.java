package com.cherryim.flex.im.domain.vo.e2ee;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class E2eePreKeyBundleVO {
    private String identityKey;
    private String signingKey;
    private Long signedPrekeyId;
    private String signedPrekeyPub;
    private String signedPrekeySig;
    private Long oneTimePrekeyId;
    private String oneTimePrekeyPub;
}
