package com.fitlife;

import com.fitlife.server.service.AiService;
import com.fitlife.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * AiService 流式输出自测：用本地 HttpServer 模拟 OpenAI SSE、Ollama NDJSON、
 * 不支持流式时直接返回普通 JSON 的接口以及 401 错误，验证增量回调与完整内容拼接。
 */
public class AiStreamTest {

    public static void main(String[] args) throws Exception {

        testOpenAiSse();
        testOllamaNdjson();
        testNonStreamJsonFallback();
        testStreamUnauthorized();

        System.out.println("AiStreamTest 全部通过");
    }

    // OpenAI 兼容 SSE：data: {...} 逐段返回，最后 data: [DONE]
    private static void testOpenAiSse() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = start(exchange -> {
            String path = exchange.getRequestURI().getPath();
            if ("/v1/chat/completions".equals(path)) {
                requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                exchange.getResponseHeaders().add("Content-Type", "text/event-stream; charset=utf-8");
                exchange.sendResponseHeaders(200, 0);
                try (OutputStream out = exchange.getResponseBody()) {
                    writeChunk(out, "data: {\"choices\":[{\"delta\":{\"role\":\"assistant\"}}]}\n\n");
                    writeChunk(out, "data: {\"choices\":[{\"delta\":{\"content\":\"1. 早餐\"}}]}\n\n");
                    writeChunk(out, "data: {\"choices\":[{\"delta\":{\"content\":\"增加蛋白质\"}}]}\n\n");
                    writeChunk(out, "data: [DONE]\n\n");
                }
            } else {
                respond(exchange, 404, "{\"error\":{\"message\":\"not found\"}}");
            }
        });
        try {
            AiService service = new AiService();
            String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            List<String> deltas = new ArrayList<>();
            String reply = service.chatStream(base, "sk-test", "deepseek-chat",
                    "你是营养师", "请分析今天饮食", deltas::add);
            check("1. 早餐增加蛋白质".equals(reply), "SSE 完整内容拼接正确：" + reply);
            check(deltas.size() == 2 && "1. 早餐".equals(deltas.get(0))
                    && "增加蛋白质".equals(deltas.get(1)), "SSE 增量回调：" + deltas);

            Map<String, Object> body = JsonUtil.parseObject(requestBody.get());
            check(Boolean.TRUE.equals(body.get("stream")), "SSE 请求体 stream=true");
            check("deepseek-chat".equals(body.get("model")), "SSE 请求体 model 正确");
            check("system".equals(JsonUtil.getByPath(body, "messages.0.role"))
                    && "user".equals(JsonUtil.getByPath(body, "messages.1.role")), "SSE 请求体包含 system/user 消息");
        } finally {
            server.stop(0);
        }
    }

    // Ollama 原生 /api/chat：每行一个 JSON（NDJSON），最后 done=true
    private static void testOllamaNdjson() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = start(exchange -> {
            String path = exchange.getRequestURI().getPath();
            if ("/api/chat".equals(path)) {
                requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                exchange.getResponseHeaders().add("Content-Type", "application/x-ndjson; charset=utf-8");
                exchange.sendResponseHeaders(200, 0);
                try (OutputStream out = exchange.getResponseBody()) {
                    writeChunk(out, "{\"model\":\"qwen2.5:7b\",\"message\":{\"role\":\"assistant\",\"content\":\"建议\"},\"done\":false}\n");
                    writeChunk(out, "{\"model\":\"qwen2.5:7b\",\"message\":{\"role\":\"assistant\",\"content\":\"多喝水\"},\"done\":false}\n");
                    writeChunk(out, "{\"model\":\"qwen2.5:7b\",\"message\":{\"role\":\"assistant\",\"content\":\"\"},\"done\":true}\n");
                }
            } else {
                respond(exchange, 404, "{\"error\":{\"message\":\"not found\"}}");
            }
        });
        try {
            AiService service = new AiService();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            List<String> deltas = new ArrayList<>();
            String reply = service.chatStream(base, null, "qwen2.5:7b",
                    "你是教练", "帮我看看运动计划", deltas::add);
            check("建议多喝水".equals(reply), "Ollama 流式内容拼接正确：" + reply);
            check(deltas.size() == 2 && "建议".equals(deltas.get(0)) && "多喝水".equals(deltas.get(1)),
                    "Ollama 增量回调：" + deltas);

            Map<String, Object> body = JsonUtil.parseObject(requestBody.get());
            check(Boolean.TRUE.equals(body.get("stream")), "Ollama 流式请求体 stream=true");
            check(JsonUtil.getByPath(body, "options.temperature") != null, "Ollama 温度放在 options 中");
        } finally {
            server.stop(0);
        }
    }

    // 服务端忽略 stream 参数，直接返回普通 JSON：一次性回调完整内容
    private static void testNonStreamJsonFallback() throws Exception {
        HttpServer server = start(exchange -> {
            if ("/v1/chat/completions".equals(exchange.getRequestURI().getPath())) {
                respond(exchange, 200, "{\"choices\":[{\"message\":{\"role\":\"assistant\","
                        + "\"content\":\"  一次性返回的完整建议  \"}}]}");
            } else {
                respond(exchange, 404, "{\"error\":{\"message\":\"not found\"}}");
            }
        });
        try {
            AiService service = new AiService();
            String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            List<String> deltas = new ArrayList<>();
            String reply = service.chatStream(base, "sk-test", "model-x", "sys", "user", deltas::add);
            check("一次性返回的完整建议".equals(reply), "非流式 JSON 兜底返回完整内容：" + reply);
            check(deltas.size() == 1 && "一次性返回的完整建议".equals(deltas.get(0)),
                    "非流式 JSON 兜底一次性回调：" + deltas);
        } finally {
            server.stop(0);
        }
    }

    private static void testStreamUnauthorized() throws Exception {
        HttpServer server = start(exchange ->
                respond(exchange, 401, "{\"error\":{\"message\":\"Invalid API Key\"}}"));
        try {
            AiService service = new AiService();
            String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            try {
                service.chatStream(base, "bad-key", "deepseek-chat", "sys", "user", delta -> { });
                throw new AssertionError("期望 401 抛异常");
            } catch (IOException e) {
                check(e.getMessage().contains("AI 请求失败") && e.getMessage().contains("API Key 无效")
                        && e.getMessage().contains("Invalid API Key"),
                        "流式 401 中文错误提示：" + e.getMessage());
            }
        } finally {
            server.stop(0);
        }
    }

    private static HttpServer start(com.sun.net.httpserver.HttpHandler handler) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", handler);
        server.start();
        return server;
    }

    private static void writeChunk(OutputStream out, String text) throws IOException {
        out.write(text.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError("失败：" + name);
        }
        System.out.println("通过：" + name);
    }
}
