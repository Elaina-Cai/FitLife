package com.fitlife;

import com.fitlife.server.service.AiConfigService;
import com.fitlife.server.service.AiService;
import com.fitlife.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * AiService 自测：用 JDK 自带 HttpServer 模拟云端 OpenAI 兼容接口与本地 Ollama 接口，
 * 验证模型检索、对话请求、回退顺序与错误提示，不需要真实网络与 API Key。
 */
public class AiServiceTest {

    public static void main(String[] args) throws Exception {

        testNormalizeBaseUrl();
        testOpenAiModels();
        testOllamaFallback();
        testOpenAiChat();
        testOllamaChatFallback();
        testUnauthorized();
        testConnectionRefused();

        System.out.println("AiServiceTest 全部通过");
    }

    private static void testNormalizeBaseUrl() {
        check("https://api.deepseek.com/v1".equals(
                AiConfigService.normalizeBaseUrl(" https://api.deepseek.com/v1/ ")), "去掉首尾空格");
        check("https://api.deepseek.com".equals(
                AiConfigService.normalizeBaseUrl("https://api.deepseek.com/")), "去掉末尾斜杠");
        check("https://api.deepseek.com/v1".equals(
                AiConfigService.normalizeBaseUrl("https://api.deepseek.com/v1/chat/completions")),
                "去掉误填的 /chat/completions");
        check("http://localhost:11434".equals(
                AiConfigService.normalizeBaseUrl("http://localhost:11434/models")), "去掉误填的 /models");
        check("http://localhost:11434/v1".equals(
                AiConfigService.normalizeBaseUrl("http://localhost:11434/v1/")), "本地地址保留端口与 /v1");

        expectIllegal(() -> AiConfigService.normalizeBaseUrl(""), "请填写 API 请求地址");
        expectIllegal(() -> AiConfigService.normalizeBaseUrl("localhost:11434"), "http:// 或 https://");
        expectIllegal(() -> AiConfigService.normalizeBaseUrl("http://local host:11434"), "不能包含空格");
        expectIllegal(() -> AiConfigService.normalizeBaseUrl("http://"), "不完整");
    }

    private static void testOpenAiModels() throws Exception {
        AtomicReference<String> authHeader = new AtomicReference<>();
        HttpServer server = start(exchange -> {
            authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            if ("/v1/models".equals(exchange.getRequestURI().getPath())) {
                respond(exchange, 200, "{\"object\":\"list\",\"data\":["
                        + "{\"id\":\"deepseek-chat\"},{\"id\":\"deepseek-reasoner\"}]}");
            } else {
                respond(exchange, 404, "{\"error\":{\"message\":\"not found\"}}");
            }
        });
        try {
            AiService service = new AiService();
            String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            List<String> models = service.fetchModels(base, "sk-test-key");
            check(models.size() == 2 && "deepseek-chat".equals(models.get(0))
                    && "deepseek-reasoner".equals(models.get(1)), "OpenAI /v1/models 检索模型：" + models);
            check("Bearer sk-test-key".equals(authHeader.get()), "请求携带 Bearer API Key");

            // 不传 key 时不应带 Authorization 头
            authHeader.set(null);
            service.fetchModels(base, null);
            check(authHeader.get() == null, "未填 API Key 时不发送 Authorization 头");
        } finally {
            server.stop(0);
        }
    }

    private static void testOllamaFallback() throws Exception {
        HttpServer server = start(exchange -> {
            String path = exchange.getRequestURI().getPath();
            if ("/api/tags".equals(path)) {
                respond(exchange, 200, "{\"models\":[{\"name\":\"qwen2.5:7b\"},{\"name\":\"llama3:8b\"}]}");
            } else {
                respond(exchange, 404, "{\"error\":{\"message\":\"not found\"}}");
            }
        });
        try {
            AiService service = new AiService();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            List<String> models = service.fetchModels(base, null);
            check(models.size() == 2 && "qwen2.5:7b".equals(models.get(0)) && "llama3:8b".equals(models.get(1)),
                    "本地 Ollama 自动回退到 /api/tags：" + models);
        } finally {
            server.stop(0);
        }
    }

    private static void testOpenAiChat() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = start(exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if ("/v1/chat/completions".equals(exchange.getRequestURI().getPath())) {
                respond(exchange, 200, "{\"choices\":[{\"message\":{\"role\":\"assistant\","
                        + "\"content\":\"  1. 早餐增加蛋白质\\n2. 晚餐减少油脂  \"}}]}");
            } else {
                respond(exchange, 404, "{\"error\":{\"message\":\"not found\"}}");
            }
        });
        try {
            AiService service = new AiService();
            String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            String reply = service.chat(base, "sk-test", "deepseek-chat", "你是营养师", "请分析今天饮食");
            check("1. 早餐增加蛋白质\n2. 晚餐减少油脂".equals(reply), "OpenAI 对话返回内容并去除首尾空白");

            Map<String, Object> body = JsonUtil.parseObject(requestBody.get());
            check("deepseek-chat".equals(body.get("model")), "请求体 model 正确");
            check(Boolean.FALSE.equals(body.get("stream")), "请求体 stream=false");
            check("system".equals(JsonUtil.getByPath(body, "messages.0.role"))
                    && "你是营养师".equals(JsonUtil.getByPath(body, "messages.0.content")), "请求体含 system 消息");
            check("user".equals(JsonUtil.getByPath(body, "messages.1.role"))
                    && "请分析今天饮食".equals(JsonUtil.getByPath(body, "messages.1.content")), "请求体含 user 消息");
            check(JsonUtil.getByPath(body, "temperature") != null, "OpenAI 风格顶层 temperature");

            // 未填模型时给出中文提示
            try {
                service.chat(base, "sk-test", " ", "sys", "user");
                throw new AssertionError("期望未选模型抛异常");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("请先选择或填写模型名称"), "未选模型提示：" + e.getMessage());
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testOllamaChatFallback() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = start(exchange -> {
            String path = exchange.getRequestURI().getPath();
            if ("/api/chat".equals(path)) {
                requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                respond(exchange, 200, "{\"model\":\"qwen2.5:7b\",\"message\":{\"role\":\"assistant\","
                        + "\"content\":\"本地模型：建议保持每日热量缺口 300 千卡\"}}");
            } else {
                respond(exchange, 404, "{\"error\":{\"message\":\"not found\"}}");
            }
        });
        try {
            AiService service = new AiService();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            String reply = service.chat(base, null, "qwen2.5:7b", "你是教练", "帮我看看运动计划");
            check(reply.startsWith("本地模型：建议保持每日热量缺口"), "Ollama 自动回退到 /api/chat：" + reply);
            Map<String, Object> body = JsonUtil.parseObject(requestBody.get());
            check("qwen2.5:7b".equals(body.get("model")), "Ollama 请求体 model 正确");
            check(JsonUtil.getByPath(body, "options.temperature") != null, "Ollama 温度放在 options 中");
        } finally {
            server.stop(0);
        }
    }

    private static void testUnauthorized() throws Exception {
        HttpServer server = start(exchange ->
                respond(exchange, 401, "{\"error\":{\"message\":\"Invalid API Key\"}}"));
        try {
            AiService service = new AiService();
            String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            try {
                service.fetchModels(base, "bad-key");
                throw new AssertionError("期望 401 抛异常");
            } catch (IOException e) {
                String message = e.getMessage();
                check(message.contains("检索模型失败") && message.contains("API Key 无效或无权限")
                        && message.contains("Invalid API Key"), "401 中文错误提示：" + message);
            }
            try {
                service.chat(base, "bad-key", "deepseek-chat", "sys", "user");
                throw new AssertionError("期望 401 抛异常");
            } catch (IOException e) {
                check(e.getMessage().contains("AI 请求失败") && e.getMessage().contains("API Key 无效"),
                        "对话 401 中文错误提示：" + e.getMessage());
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testConnectionRefused() throws Exception {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        AiService service = new AiService();
        try {
            service.fetchModels("http://127.0.0.1:" + closedPort, null);
            throw new AssertionError("期望连接失败抛异常");
        } catch (IOException e) {
            String message = e.getMessage();
            check(message.contains("检索模型失败")
                    && (message.contains("无法连接到服务") || message.contains("连接被拒绝")),
                    "本地端口未启动时的中文提示：" + message);
        }
    }

    private static HttpServer start(com.sun.net.httpserver.HttpHandler handler) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", handler);
        server.start();
        return server;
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

    private static void expectIllegal(Runnable action, String keyword) {
        try {
            action.run();
            throw new AssertionError("期望抛异常：" + keyword);
        } catch (IllegalArgumentException e) {
            check(e.getMessage() != null && e.getMessage().contains(keyword),
                    "地址校验提示：" + e.getMessage());
        }
    }
}
