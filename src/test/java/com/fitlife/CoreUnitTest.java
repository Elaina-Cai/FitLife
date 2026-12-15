package com.fitlife;

import com.fitlife.entity.DietRecord;
import com.fitlife.entity.Food;
import com.fitlife.service.AiConfigService;
import com.fitlife.service.DietService;
import com.fitlife.util.CryptoUtil;
import com.fitlife.util.JsonUtil;
import com.fitlife.util.MarkdownUtil;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 核心纯逻辑单元测试（不依赖数据库与界面），可通过 mvn test 直接运行。
 */
public class CoreUnitTest {

    @Test
    public void jsonRoundTripAndPath() {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("name", "FitLife");
        root.put("count", 3L);
        root.put("tags", Arrays.asList("健康", "运动"));
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("content", "建议保持规律作息");
        root.put("choices", Arrays.asList(nested));

        String json = JsonUtil.toJson(root);
        Object parsed = JsonUtil.parse(json);
        assertEquals("FitLife", JsonUtil.getByPath(parsed, "name"));
        assertEquals("健康", JsonUtil.getByPath(parsed, "tags.0"));
        assertEquals("建议保持规律作息", JsonUtil.getByPath(parsed, "choices.0.content"));
        assertNull(JsonUtil.getByPath(parsed, "choices.5.content"));
        assertThrows(IllegalArgumentException.class, () -> JsonUtil.parse("{bad"));
    }

    @Test
    public void cryptoEncryptsAndDecryptsApiKey() {
        String plain = "sk-test-1234567890";
        String encrypted = CryptoUtil.encrypt(plain);
        assertTrue(CryptoUtil.isEncrypted(encrypted));
        assertNotEquals(plain, encrypted);
        assertEquals(plain, CryptoUtil.decrypt(encrypted));
        // 同一明文每次加密使用随机 IV，结果不同
        assertNotEquals(encrypted, CryptoUtil.encrypt(plain));
        // 旧版明文原样返回，便于自动升级
        assertEquals("legacy-key", CryptoUtil.decrypt("legacy-key"));
        assertFalse(CryptoUtil.isEncrypted("legacy-key"));
        assertNull(CryptoUtil.encrypt(null));
    }

    @Test
    public void markdownIsCleanedForTextArea() {
        String markdown = "### 今日建议\n\n- **早餐** 增加蛋白质\n- 晚餐 `少油`\n\n---\n\n1. 保持运动";
        String text = MarkdownUtil.renderForTextArea(markdown);
        assertFalse(text.contains("#"));
        assertFalse(text.contains("**"));
        assertFalse(text.contains("`"));
        assertTrue(text.contains("今日建议"));
        assertTrue(text.contains("• 早餐 增加蛋白质"));
        assertTrue(text.contains("1. 保持运动"));
    }

    @Test
    public void baseUrlIsNormalized() {
        assertEquals("https://api.deepseek.com/v1",
                AiConfigService.normalizeBaseUrl(" https://api.deepseek.com/v1/ "));
        assertEquals("http://localhost:11434/v1",
                AiConfigService.normalizeBaseUrl("http://localhost:11434/v1/chat/completions"));
        assertEquals("https://api.openai.com/v1",
                AiConfigService.normalizeBaseUrl("https://api.openai.com/v1/models"));
        assertThrows(IllegalArgumentException.class,
                () -> AiConfigService.normalizeBaseUrl("ftp://example.com"));
        assertThrows(IllegalArgumentException.class,
                () -> AiConfigService.normalizeBaseUrl("http:"));
        assertThrows(IllegalArgumentException.class,
                () -> AiConfigService.normalizeBaseUrl("http://a b.com"));
    }

    @Test
    public void nutritionIsCalculatedByWeight() {
        Food food = new Food();
        food.setId(1L);
        food.setFoodName("鸡胸肉");
        food.setCalories(new BigDecimal("165"));
        food.setProtein(new BigDecimal("31.0"));
        food.setCarbohydrate(new BigDecimal("0.0"));
        food.setFat(new BigDecimal("3.6"));

        DietRecord record = new DietService().calculateNutrition(food, new BigDecimal("200"));
        assertEquals(0, record.getCalories().compareTo(new BigDecimal("330")));
        assertEquals(0, record.getProtein().compareTo(new BigDecimal("62")));
        assertEquals(0, record.getCarbohydrate().compareTo(BigDecimal.ZERO));
        assertEquals(0, record.getFat().compareTo(new BigDecimal("7.2")));
        assertEquals(1L, record.getFoodId());
        assertEquals(0, record.getFoodWeight().compareTo(new BigDecimal("200")));
    }

    @Test
    public void jsonArrayParse() {
        List<Object> list = JsonUtil.parseArray("[\"a\", 2, true, null]");
        assertEquals(4, list.size());
        assertEquals("a", list.get(0));
        assertEquals(2L, list.get(1));
        assertEquals(Boolean.TRUE, list.get(2));
        assertNull(list.get(3));
    }
}
