package com.cherryim.flex.im.core.chat.service;

import com.cherryim.flex.im.domain.vo.e2ee.E2eePreKeyBundleVO;
import com.cherryim.flex.im.domain.vo.e2ee.E2eePreKeyUploadReq;

public interface E2eePreKeyService {

    void upload(Long uid, E2eePreKeyUploadReq request);

    E2eePreKeyBundleVO getBundle(Long targetUid);

    void consume(Long uid, Long keyId);
}
