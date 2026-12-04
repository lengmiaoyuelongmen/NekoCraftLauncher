package com.example.demo;

import com.example.demo.core.auth.MicrosoftAuth;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 设备码「预填链接」：拼出来的地址要能被验证页直接接受。 */
class MicrosoftLinkTest {

    @Test
    void appendsOtcParameter() {
        String url = MicrosoftAuth.linkWithCode("ABCD-1234",
                "https://www.microsoft.com/link");
        assertEquals("https://www.microsoft.com/link?otc=ABCD-1234", url);
    }

    @Test
    void keepsExistingQueryString() {
        String url = MicrosoftAuth.linkWithCode("XY", "https://example.com/link?x=1");
        assertTrue(url.startsWith("https://example.com/link?x=1&otc=XY"), url);
    }

    @Test
    void fallsBackWhenUriMissing() {
        assertEquals("https://www.microsoft.com/link?otc=Q1",
                MicrosoftAuth.linkWithCode("Q1", ""));
        assertEquals("https://www.microsoft.com/link",
                MicrosoftAuth.linkWithCode("", ""));
    }
}
