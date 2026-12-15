package com.fitlife.server.service;

import com.fitlife.util.JsonUtil;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * AI 接口客户端：基于 OpenAI 兼容协议（/models 检索模型、/chat/completions 对话），
 * 同时兼容本地部署的 Ollama 原生接口（/api/tags、/api/chat）。
 * 只依赖 JDK 自带的 HttpClient，不引入第三方网络库。
 */
public class AiService {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(8);
    private static final Duration MODELS_TIMEOUT = Duration.ofSeconds(20);
    // 本地大模型推理可能较慢，对话超时放宽到 5 分钟
    private static final Duration CHAT_TIMEOUT = Duration.ofSeconds(300);

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();

    /**
     * 检索接口可用的模型列表：先尝试 OpenAI 兼容的 /models，失败时再尝试 /v1/models 与 Ollama 的 /api/tags。
     */
    public List<String> fetchModels(String baseUrl, String apiKey) throws Exception {

        String base = AiConfigService.normalizeBaseUrl(baseUrl);
        List<String> errors = new ArrayList<>();

        for (String endpoint : modelEndpoints(base)) {
            try {
                HttpRequest request = buildRequest(endpoint, apiKey, MODELS_TIMEOUT).GET().build();
                HttpResponse<String> response = client.send(
                        request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int status = response.statusCode();
                if (status < 200 || status >= 300) {
                    errors.add(describeHttpError(status, response.body()));
                    continue;
                }
                List<String> models = parseModels(endpoint, response.body());
                if (!models.isEmpty()) {
                    return models;
                }
                errors.add("接口返回成功但没有解析到模型列表");
            } catch (Exception e) {
                errors.add(friendlyNetworkError(e));
            }
        }

        throw new IOException("检索模型失败：" + String.join("；", new LinkedHashSet<>(errors)));
    }

    /**
     * 发送一次对话请求并返回模型回复文本。
     */
    public String chat(
            String baseUrl,
            String apiKey,
            String model,
            String systemPrompt,
            String userPrompt
    ) throws Exception {

        String base = AiConfigService.normalizeBaseUrl(baseUrl);
        if (model == null || model.trim().isEmpty()) {
            throw new IllegalArgumentException("请先选择或填写模型名称！");
        }

        List<String> errors = new ArrayList<>();

        for (String endpoint : chatEndpoints(base)) {
            try {
                String body = buildChatBody(endpoint, model.trim(), systemPrompt, userPrompt);
                HttpRequest request = buildRequest(endpoint, apiKey, CHAT_TIMEOUT)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> response = client.send(
                        request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int status = response.statusCode();
                if (status < 200 || status >= 300) {
                    errors.add(describeHttpError(status, response.body()));
                    continue;
                }
                String content = parseChatContent(response.body());
                if (content != null && !content.trim().isEmpty()) {
                    return content.trim();
                }
                errors.add("模型返回内容为空");
            } catch (Exception e) {
                errors.add(friendlyNetworkError(e));
            }
        }

        throw new IOException("AI 请求失败：" + String.join("；", new LinkedHashSet<>(errors)));
    }

    /**
     * 流式对话：发送 stream=true 请求，逐段解析模型回复并通过 onDelta 回调增量文本，
     * 返回完整回复内容。兼容 OpenAI SSE（data: {...}）、Ollama NDJSON（/api/chat），
     * 以及不支持流式、直接返回普通 JSON 的接口（此时一次性回调完整内容）。
     */
    public String chatStream(
            String baseUrl,
            String apiKey,
            String model,
            String systemPrompt,
            String userPrompt,
            Consumer<String> onDelta
    ) throws Exception {

        String base = AiConfigService.normalizeBaseUrl(baseUrl);
        if (model == null || model.trim().isEmpty()) {
            throw new IllegalArgumentException("请先选择或填写模型名称！");
        }

        List<String> errors = new ArrayList<>();

        for (String endpoint : chatEndpoints(base)) {
            try {
                String body = buildChatBody(endpoint, model.trim(), systemPrompt, userPrompt, true);
                HttpRequest request = buildRequest(endpoint, apiKey, CHAT_TIMEOUT)
                        .header("Content-Type", "application/json")
                        .header("Accept", "text/event-stream, application/x-ndjson, application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<InputStream> response = client.send(
                        request, HttpResponse.BodyHandlers.ofInputStream());
                int status = response.statusCode();
                try (InputStream input = response.body()) {
                    if (status < 200 || status >= 300) {
                        String errorBody = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                        errors.add(describeHttpError(status, errorBody));
                        continue;
                    }
                    String content = readStreamResponse(input, onDelta);
                    if (content != null && !content.trim().isEmpty()) {
                        return content.trim();
                    }
                    errors.add("模型返回内容为空");
                }
            } catch (Exception e) {
                errors.add(friendlyNetworkError(e));
            }
        }

        throw new IOException("AI 请求失败：" + String.join("；", new LinkedHashSet<>(errors)));
    }

    // 逐行读取流式响应：SSE 的 data: 行、Ollama 的 NDJSON 行或普通 JSON 响应
    private String readStreamResponse(InputStream input, Consumer<String> onDelta)
            throws IOException {

        StringBuilder full = new StringBuilder();
        StringBuilder rawFallback = new StringBuilder();
        BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        String line;

        while ((line = reader.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            // OpenAI 兼容的 SSE 事件
            if (trimmed.startsWith("data:")) {
                String data = trimmed.substring(5).trim();
                if (data.isEmpty()) {
                    continue;
                }
                if ("[DONE]".equals(data)) {
                    break;
                }
                String delta = extractStreamDelta(data);
                if (delta != null && !delta.isEmpty()) {
                    full.append(delta);
                    if (onDelta != null) {
                        onDelta.accept(delta);
                    }
                }
                continue;
            }
            // SSE 注释与事件元数据行
            if (trimmed.startsWith(":") || trimmed.startsWith("event:")
                    || trimmed.startsWith("id:") || trimmed.startsWith("retry:")) {
                continue;
            }
            // Ollama NDJSON 每行是一个 JSON 对象；非流式响应也可能是一行完整 JSON
            if (trimmed.startsWith("{")) {
                try {
                    String delta = extractStreamDelta(trimmed);
                    if (delta != null && !delta.isEmpty()) {
                        // Ollama 流式分片的 message.content 可能自带空格，不能裁剪；
                        // 不带 done 字段的是普通 JSON 整体响应，去掉首尾空白再回调
                        String piece = trimmed.contains("\"done\"") ? delta : delta.trim();
                        if (!piece.isEmpty()) {
                            full.append(piece);
                            if (onDelta != null) {
                                onDelta.accept(piece);
                            }
                        }
                    }
                    continue;
                } catch (IllegalArgumentException ignored) {
                    // 可能是跨多行格式化的 JSON，先累积到兜底缓冲区
                }
            }
            rawFallback.append(line).append('\n');
        }

        // 兜底：不支持流式、返回多行格式化 JSON 的接口，整体解析一次
        if (full.length() == 0 && rawFallback.length() > 0) {
            String raw = rawFallback.toString().trim();
            if (raw.startsWith("{")) {
                try {
                    String content = extractStreamDelta(raw);
                    if (content != null && !content.trim().isEmpty()) {
                        String text = content.trim();
                        full.append(text);
                        if (onDelta != null) {
                            onDelta.accept(text);
                        }
                    }
                } catch (IllegalArgumentException ignored) {
                    // 无法解析时按空内容处理，由上层给出“模型返回内容为空”
                }
            }
        }

        return full.toString();
    }

    // 从单个流式 JSON 片段中提取增量文本：兼容 OpenAI delta / message 与 Ollama message
    private String extractStreamDelta(String json) {
        Object root = JsonUtil.parse(json);
        Object content = JsonUtil.getByPath(root, "choices.0.delta.content");
        if (content == null) {
            content = JsonUtil.getByPath(root, "choices.0.message.content");
        }
        if (content == null) {
            content = JsonUtil.getByPath(root, "message.content");
        }
        if (content == null) {
            content = JsonUtil.getByPath(root, "choices.0.text");
        }
        if (content == null) {
            content = JsonUtil.getByPath(root, "response");
        }
        return content == null ? null : String.valueOf(content);
    }

    // 模型列表接口候选：base 已带 /v1 时只请求 /v1/models；否则依次尝试 /models、/v1/models、Ollama 的 /api/tags
    private List<String> modelEndpoints(String base) {
        List<String> endpoints = new ArrayList<>();
        if (base.endsWith("/v1")) {
            endpoints.add(base + "/models");
        } else {
            endpoints.add(base + "/models");
            endpoints.add(base + "/v1/models");
            endpoints.add(base + "/api/tags");
        }
        return endpoints;
    }

    // 对话接口候选：兼容 OpenAI 风格 /chat/completions、/v1/chat/completions 与 Ollama 原生 /api/chat
    private List<String> chatEndpoints(String base) {
        List<String> endpoints = new ArrayList<>();
        if (base.endsWith("/v1")) {
            endpoints.add(base + "/chat/completions");
        } else {
            endpoints.add(base + "/chat/completions");
            endpoints.add(base + "/v1/chat/completions");
            endpoints.add(base + "/api/chat");
        }
        return endpoints;
    }

    private HttpRequest.Builder buildRequest(String endpoint, String apiKey, Duration timeout) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(timeout)
                .header("Accept", "application/json");
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            builder.header("Authorization", "Bearer " + apiKey.trim());
        }
        return builder;
    }

    // 解析模型列表响应：OpenAI 风格取 data[].id，Ollama 原生取 models[].name
    private List<String> parseModels(String endpoint, String body) {
        Set<String> models = new LinkedHashSet<>();
        Object root = JsonUtil.parse(body);

        if (endpoint.endsWith("/api/tags")) {
            Object list = JsonUtil.getByPath(root, "models");
            if (list instanceof List) {
                for (Object item : (List<?>) list) {
                    if (item instanceof Map) {
                        Object name = ((Map<?, ?>) item).get("name");
                        if (name == null) {
                            name = ((Map<?, ?>) item).get("model");
                        }
                        if (name != null) {
                            models.add(String.valueOf(name).trim());
                        }
                    }
                }
            }
        } else {
            Object list = JsonUtil.getByPath(root, "data");
            if (!(list instanceof List)) {
                list = root;
            }
            if (list instanceof List) {
                for (Object item : (List<?>) list) {
                    if (item instanceof Map) {
                        Object id = ((Map<?, ?>) item).get("id");
                        if (id == null) {
                            id = ((Map<?, ?>) item).get("name");
                        }
                        if (id != null) {
                            models.add(String.valueOf(id).trim());
                        }
                    } else if (item instanceof String) {
                        models.add(((String) item).trim());
                    }
                }
            }
        }

        models.remove("");
        return new ArrayList<>(models);
    }

    // 组装请求体：OpenAI 兼容接口与 Ollama 原生接口的差异只在 temperature 的位置
    private String buildChatBody(String endpoint, String model, String systemPrompt, String userPrompt) {
        return buildChatBody(endpoint, model, systemPrompt, userPrompt, false);
    }

    private String buildChatBody(String endpoint, String model, String systemPrompt, String userPrompt, boolean stream) {
        List<Map<String, Object>> messages = new ArrayList<>();

        if (systemPrompt != null && !systemPrompt.trim().isEmpty()) {
            Map<String, Object> system = new LinkedHashMap<>();
            system.put("role", "system");
            system.put("content", systemPrompt);
            messages.add(system);
        }

        Map<String, Object> user = new LinkedHashMap<>();
        user.put("role", "user");
        user.put("content", userPrompt);
        messages.add(user);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("stream", stream);
        if (endpoint.endsWith("/api/chat")) {
            Map<String, Object> options = new LinkedHashMap<>();
            options.put("temperature", 0.7);
            body.put("options", options);
        } else {
            body.put("temperature", 0.7);
        }
        return JsonUtil.toJson(body);
    }

    // 解析对话响应：OpenAI 风格 choices[0].message.content，Ollama 原生 message.content
    private String parseChatContent(String body) {
        Object root = JsonUtil.parse(body);
        Object content = JsonUtil.getByPath(root, "choices.0.message.content");
        if (content == null) {
            content = JsonUtil.getByPath(root, "message.content");
        }
        if (content == null) {
            content = JsonUtil.getByPath(root, "choices.0.text");
        }
        return content == null ? null : String.valueOf(content);
    }

    // 把 HTTP 状态码翻译成用户能看懂的中文提示，并尽量带出服务端返回的错误信息
    private String describeHttpError(int status, String body) {
        String detail = extractErrorMessage(body);
        String prefix;
        if (status == 401 || status == 403) {
            prefix = "HTTP " + status + "（API Key 无效或无权限）";
        } else if (status == 404) {
            prefix = "HTTP 404（接口地址不正确，请检查 Base URL）";
        } else if (status == 429) {
            prefix = "HTTP 429（请求过于频繁或额度不足）";
        } else if (status >= 500) {
            prefix = "HTTP " + status + "（模型服务内部错误）";
        } else {
            prefix = "HTTP " + status;
        }
        return detail == null || detail.isEmpty() ? prefix : prefix + "：" + detail;
    }

    private String extractErrorMessage(String body) {
        if (body == null || body.trim().isEmpty()) {
            return null;
        }
        try {
            Object root = JsonUtil.parse(body);
            Object message = JsonUtil.getByPath(root, "error.message");
            if (message == null) {
                message = JsonUtil.getByPath(root, "message");
            }
            if (message == null) {
                message = JsonUtil.getByPath(root, "error");
            }
            if (message == null) {
                message = JsonUtil.getByPath(root, "detail");
            }
            String text = message == null ? body.trim() : String.valueOf(message);
            return text.length() > 200 ? text.substring(0, 200) + "…" : text;
        } catch (Exception e) {
            String text = body.trim().replaceAll("\\s+", " ");
            return text.length() > 120 ? text.substring(0, 120) + "…" : text;
        }
    }

    // 把网络异常翻译成中文提示
    private String friendlyNetworkError(Exception e) {
        if (e instanceof HttpTimeoutException) {
            return "请求超时（模型响应过慢或服务不可达）";
        }
        if (e instanceof ConnectException) {
            return "无法连接到服务，请检查地址、端口以及本地模型是否已启动";
        }
        if (e instanceof IOException) {
            String message = e.getMessage() == null ? "" : e.getMessage();
            if (message.contains("Connection refused") || message.contains("refused")) {
                return "连接被拒绝，请确认端口正确且本地模型服务已启动";
            }
            if (message.contains("UnknownHost") || message.contains("Name or service not known")) {
                return "无法解析域名，请检查接口地址";
            }
            return "网络异常：" + message;
        }
        if (e instanceof IllegalArgumentException) {
            return e.getMessage() == null ? "接口地址格式不正确" : e.getMessage();
        }
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }
}
