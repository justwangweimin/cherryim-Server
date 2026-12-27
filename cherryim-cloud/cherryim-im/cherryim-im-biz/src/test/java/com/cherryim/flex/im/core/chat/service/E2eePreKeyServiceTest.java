package com.cherryim.flex.im.core.chat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cherryim.flex.im.core.chat.mapper.E2eePreKeyMapper;
import com.cherryim.flex.im.domain.entity.E2eePreKey;
import com.cherryim.flex.im.domain.vo.e2ee.E2eePreKeyBundleVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class E2eePreKeyServiceTest {

    @Mock
    private E2eePreKeyMapper mapper;

    @InjectMocks
    private E2eePreKeyServiceImpl service;

    private E2eePreKey sample(Long uid) {
        E2eePreKey row = new E2eePreKey();
        row.setId(1L);
        row.setUid(uid);
        row.setIdentityKey("IK-PUB");
        row.setSigningKey("SIGN-PUB");
        row.setSignedPrekeyId(10L);
        row.setSignedPrekeyPub("SPK-PUB");
        row.setSignedPrekeySig("SPK-SIG");
        row.setOneTimePrekeyId(100L);
        row.setOneTimePrekeyPub("OPK-PUB");
        row.setConsumed(false);
        return row;
    }

    @Test
    void getBundle_reservesOneTimePreKeyAndReturnsPublicKeysOnly() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(sample(200L));

        E2eePreKeyBundleVO bundle = service.getBundle(200L);

        assertEquals("IK-PUB", bundle.getIdentityKey());
        assertEquals("SPK-PUB", bundle.getSignedPrekeyPub());
        assertEquals(100L, bundle.getOneTimePrekeyId());
        assertEquals("OPK-PUB", bundle.getOneTimePrekeyPub());
        ArgumentCaptor<E2eePreKey> captor = ArgumentCaptor.forClass(E2eePreKey.class);
        verify(mapper, times(1)).updateById(captor.capture());
        assertNotNull(captor.getValue().getReservedUntil());
    }

    @Test
    void getBundle_withoutAvailableOpk_throws() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> service.getBundle(200L));
    }

    @Test
    void consume_marksOpkConsumedForOwner() {
        E2eePreKey row = sample(200L);
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(row);
        service.consume(200L, 100L);
        assertEquals(Boolean.TRUE, row.getConsumed());
        verify(mapper, times(1)).updateById(row);
    }

    @Test
    void consume_withForeignUid_throwsAndDoesNotUpdate() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(sample(999L));
        assertThrows(IllegalArgumentException.class, () -> service.consume(200L, 100L));
        verify(mapper, never()).updateById(any(E2eePreKey.class));
    }
}
