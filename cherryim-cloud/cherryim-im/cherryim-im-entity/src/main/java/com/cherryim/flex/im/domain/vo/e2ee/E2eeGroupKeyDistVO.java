package com.cherryim.flex.im.domain.vo.e2ee;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 下发指定成员的一条 Sender Key 密文分发包。
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class E2eeGroupKeyDistVO {
    private Long roomId;
    private Long epoch;
    private Long senderUid;
    private String senderKeyId;
    private String envelope;
}
