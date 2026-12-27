package com.cherryim.flex.im.domain.vo.e2ee;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class E2eePreKeyUploadReq {

    @NotBlank
    private String identityKey;

    @NotBlank
    private String signingKey;

    @NotNull
    private Long signedPrekeyId;

    @NotBlank
    private String signedPrekeyPub;

    @NotBlank
    private String signedPrekeySig;

    @Valid
    @NotEmpty
    private List<OneTimePreKeyItem> opks;

    @Data
    public static class OneTimePreKeyItem {
        @NotNull
        private Long id;
        @NotBlank
        private String pubKey;
    }
}
