package io.el12stu.relamind.privacy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PiiRedactorTest {

    @Test
    void masksCommonIdentifiersAndRestoresThemOnlyInsideTheLocalSession() {
        PiiRedactor.Session session = new PiiRedactor("张三").newSession();
        String original = "姓名：张三，手机 13800138000，身份证 11010519491231002X，"
                + "邮箱 zhangsan@example.com，银行卡 4111 1111 1111 1111。";

        var result = session.redact(original);

        assertFalse(result.text().contains("张三"));
        assertFalse(result.text().contains("13800138000"));
        assertFalse(result.text().contains("11010519491231002X"));
        assertFalse(result.text().contains("zhangsan@example.com"));
        assertFalse(result.text().contains("4111 1111 1111 1111"));
        assertTrue(result.text().contains("PERSON_1"));
        assertTrue(result.text().contains("MOBILE_1"));
        assertTrue(result.text().contains("CHINESE_ID_1"));
        assertTrue(result.text().contains("EMAIL_1"));
        assertTrue(result.text().contains("BANK_CARD_1"));
        assertEquals(original, session.restore(result.text()));
    }

    @Test
    void reusesTokensWithinOneCallAndDoesNotMaskPartialChineseNameMatches() {
        PiiRedactor.Session session = new PiiRedactor("张三").newSession();

        var result = session.redact("张三，今天和张三一起散步，张三丰也来了。");

        String personToken = session.placeholderTokens().iterator().next();
        assertEquals(personToken + "，今天和" + personToken + "一起散步，张三丰也来了。",
                result.text());
        assertEquals(2, result.replacements());
        assertEquals(java.util.Set.of(PiiRedactor.Category.PERSON), result.categories());
    }

    @Test
    void onlyMasksChineseIdsWithAValidChecksum() {
        var result = new PiiRedactor("").redact("有效 11010519491231002X，疑似 110105194912310021。");

        assertTrue(result.text().contains("CHINESE_ID_1"));
        assertTrue(result.text().contains("110105194912310021"));
    }

    @Test
    void masksNamesMentionedWithACommonChineseParticle() {
        PiiRedactor.Session session = new PiiRedactor("张三").newSession();
        var result = session.redact("张三的电话需要脱敏。");

        String personToken = session.placeholderTokens().iterator().next();
        assertEquals(personToken + "的电话需要脱敏。", result.text());
    }
}
