package com.fitlife;

import com.fitlife.util.JsonUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JsonUtil 解析 / 序列化 / 路径取值自测。
 */
public class JsonUtilTest {

    public static void main(String[] args) {

        // 1. 解析对象、数组、字符串转义、数字、布尔、null
        String text = "{\"name\":\"FitLife\",\"version\":1,\"ratio\":0.75,\"ok\":true,"
                + "\"none\":null,\"escaped\":\"a\\\"b\\n\\u4e2d\\u6587\","
                + "\"list\":[1,2.5,false,{\"id\":\"m1\"}]}";
        Map<String, Object> root = JsonUtil.parseObject(text);
        check("FitLife".equals(root.get("name")), "字符串解析");
        check(Long.valueOf(1).equals(root.get("version")), "整数解析为 Long");
        check(Double.valueOf(0.75).equals(root.get("ratio")), "小数解析为 Double");
        check(Boolean.TRUE.equals(root.get("ok")), "布尔解析");
        check(root.containsKey("none") && root.get("none") == null, "null 解析");
        check("a\"b\n中文".equals(root.get("escaped")), "转义与 Unicode 解析");
        check(root.get("list") instanceof List && ((List<?>) root.get("list")).size() == 4, "数组解析");

        // 2. 按路径取值
        check("m1".equals(JsonUtil.getByPath(root, "list.3.id")), "getByPath 对象+数组");
        check(JsonUtil.getByPath(root, "list.9.id") == null, "getByPath 越界返回 null");
        check(JsonUtil.getByPath(root, "name.length") == null, "getByPath 非容器返回 null");

        String chat = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"你好\"}}]}";
        check("你好".equals(JsonUtil.getByPath(JsonUtil.parse(chat), "choices.0.message.content")),
                "getByPath 取对话内容");

        // 3. 序列化后再次解析应保持一致
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", "deepseek-chat");
        body.put("stream", false);
        body.put("temperature", 0.7);
        List<Object> messages = new ArrayList<>();
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("role", "user");
        msg.put("content", "第一行\n\"引号\"与\\反斜杠");
        messages.add(msg);
        body.put("messages", messages);

        String json = JsonUtil.toJson(body);
        Map<String, Object> parsed = JsonUtil.parseObject(json);
        check("deepseek-chat".equals(parsed.get("model")), "序列化 model");
        check(Boolean.FALSE.equals(parsed.get("stream")), "序列化 boolean");
        check("第一行\n\"引号\"与\\反斜杠".equals(
                JsonUtil.getByPath(parsed, "messages.0.content")), "序列化换行/引号/反斜杠可还原");

        // 4. 非法 JSON 抛中文异常
        expectError("{} 多余", "JSON 格式不正确");
        expectError("{\"a\":}", "JSON 格式不正确");
        expectError("[1,2", "JSON 格式不正确");
        expectError("\"abc", "JSON 格式不正确");
        expectError("", "JSON 格式不正确");

        System.out.println("JsonUtilTest 全部通过");
    }

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError("失败：" + name);
        }
        System.out.println("通过：" + name);
    }

    private static void expectError(String json, String keyword) {
        try {
            JsonUtil.parse(json);
            throw new AssertionError("失败：期望抛异常 " + json);
        } catch (IllegalArgumentException e) {
            check(e.getMessage() != null && e.getMessage().contains(keyword),
                    "非法 JSON 抛异常：" + json + " -> " + e.getMessage());
        }
    }
}
