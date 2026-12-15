package com.fitlife.remote;

import com.fitlife.util.JsonUtil;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 客户端 HTTP 通信工具：统一拼接服务器地址、附加登录 token、发送 JSON 请求并解析响应。
 * 错误映射：HTTP 400/401 抛出带服务端中文提示的 IllegalArgumentException，
 * 其余错误与网络异常抛出 SQLException（保持与原 DAO/Service 的异常风格一致）。
 */
public final class ApiClient {

    // 普通请求超时
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);
    // AI 分析请求超时（与模型请求 300 秒超时匹配）
    public static final Duration AI_TIMEOUT = Duration.ofSeconds(330);
    // 模型列表检索超时
    public static final Duration MODELS_TIMEOUT = Duration.ofSeconds(60);
    // 健康检查超时
    private static final Duration HEALTH_TIMEOUT = Duration.ofSeconds(6);

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static volatile String token;

    private ApiClient() {
    }

    public static void setToken(String value) {
        token = value;
    }

    public static String getToken() {
        return token;
    }

    public static void clearToken() {
        token = null;
    }

    // ==================== 基础请求方法 ====================

    public static Map<String, Object> get(String path) throws SQLException {
        return get(path, null);
    }

    public static Map<String, Object> get(String path, Map<String, String> query) throws SQLException {
        return request("GET", path, query, null, DEFAULT_TIMEOUT);
    }

    public static Map<String, Object> post(String path, Object body) throws SQLException {
        return post(path, body, DEFAULT_TIMEOUT);
    }

    public static Map<String, Object> post(String path, Object body, Duration timeout) throws SQLException {
        return request("POST", path, null, body == null ? null : JsonUtil.toJson(body), timeout);
    }

    public static Map<String, Object> put(String path, Object body) throws SQLException {
        return request("PUT", path, null, body == null ? null : JsonUtil.toJson(body), DEFAULT_TIMEOUT);
    }

    public static Map<String, Object> delete(String path) throws SQLException {
        return request("DELETE", path, null, null, DEFAULT_TIMEOUT);
    }

    // 直接提交已经序列化好的 JSON 文本（备份导入等场景）
    public static Map<String, Object> postRawJson(String path, String rawJson) throws SQLException {
        return request("POST", path, null, rawJson == null ? "{}" : rawJson, DEFAULT_TIMEOUT);
    }

    // 上传图片原始字节（path 已包含 ?name= 查询参数）
    public static Map<String, Object> uploadImage(String pathWithQuery, File file) throws SQLException {
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri(pathWithQuery, null))
                    .timeout(DEFAULT_TIMEOUT)
                    .header("Content-Type", "application/octet-stream")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes));
            attachToken(builder);
            HttpResponse<byte[]> response = HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
            return handleResponse(response.statusCode(), response.body());
        } catch (IOException e) {
            throw connectionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("请求被中断，请重试！");
        }
    }

    // 下载图片字节（头像、自定义食物图片）
    public static byte[] getBytes(String path) throws SQLException {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path, null))
                    .timeout(DEFAULT_TIMEOUT)
                    .GET();
            attachToken(builder);
            HttpResponse<byte[]> response = HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return response.body();
            }
            throwError(response.statusCode(), response.body());
            return null;
        } catch (IOException e) {
            throw connectionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("请求被中断，请重试！");
        }
    }

    // 流式请求（AI 流式分析）：返回原始输入流，由调用方逐行读取；非 2xx 时读取错误信息并抛出异常
    public static HttpResponse<InputStream> postForStream(String path, Object body, Duration timeout)
            throws SQLException {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path, null))
                    .timeout(timeout)
                    .header("Content-Type", "application/json; charset=utf-8")
                    .header("Accept", "application/x-ndjson, application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            body == null ? "{}" : JsonUtil.toJson(body), StandardCharsets.UTF_8));
            attachToken(builder);
            HttpResponse<InputStream> response = HTTP.send(
                    builder.build(), HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                byte[] errorBytes;
                try (InputStream input = response.body()) {
                    errorBytes = input.readAllBytes();
                }
                throwError(response.statusCode(), errorBytes);
            }
            return response;
        } catch (IOException e) {
            throw connectionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("请求被中断，请重试！");
        }
    }

    // 健康检查（不需要登录），返回服务端 JSON；服务器可达但数据库异常时同样返回解析后的结果
    public static Map<String, Object> checkHealth(String baseUrl) throws IOException {
        String base = baseUrl == null ? ServerConfig.getServerUrl() : ServerConfig.normalize(baseUrl);
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/api/health"))
                .timeout(HEALTH_TIMEOUT)
                .GET()
                .build();
        try {
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            String text = response.body();
            if (text != null && !text.trim().isEmpty()) {
                try {
                    return JsonUtil.parseObject(text);
                } catch (IllegalArgumentException ignored) {
                    // 非 JSON 响应按 HTTP 错误处理
                }
            }
            throw new IOException("HTTP " + response.statusCode());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("连接被中断");
        }
    }

    // ==================== 内部实现 ====================

    private static Map<String, Object> request(String method, String path, Map<String, String> query,
                                               String jsonBody, Duration timeout) throws SQLException {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path, query)).timeout(timeout);
            if (jsonBody != null) {
                builder.header("Content-Type", "application/json; charset=utf-8");
            }
            switch (method) {
                case "POST" -> builder.POST(HttpRequest.BodyPublishers.ofString(
                        jsonBody == null ? "{}" : jsonBody, StandardCharsets.UTF_8));
                case "PUT" -> builder.PUT(HttpRequest.BodyPublishers.ofString(
                        jsonBody == null ? "{}" : jsonBody, StandardCharsets.UTF_8));
                case "DELETE" -> builder.DELETE();
                default -> builder.GET();
            }
            attachToken(builder);
            HttpResponse<byte[]> response = HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
            return handleResponse(response.statusCode(), response.body());
        } catch (IOException e) {
            throw connectionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("请求被中断，请重试！");
        }
    }

    private static Map<String, Object> handleResponse(int status, byte[] body) throws SQLException {
        if (status >= 200 && status < 300) {
            if (body == null || body.length == 0) {
                return new LinkedHashMap<>();
            }
            String text = new String(body, StandardCharsets.UTF_8);
            try {
                return JsonUtil.parseObject(text);
            } catch (IllegalArgumentException e) {
                throw new SQLException("服务器返回内容格式不正确！");
            }
        }
        throwError(status, body);
        return null;
    }

    // 将服务端错误响应映射为客户端异常：400/401 抛出带服务端中文提示的参数异常，其余抛出 SQLException
    private static void throwError(int status, byte[] body) throws SQLException {
        String message = null;
        if (body != null && body.length > 0) {
            String text = new String(body, StandardCharsets.UTF_8);
            try {
                Map<String, Object> map = JsonUtil.parseObject(text);
                Object error = map.get("error");
                if (error != null) {
                    message = String.valueOf(error);
                }
            } catch (IllegalArgumentException ignored) {
                // 非 JSON 错误响应，使用默认提示
            }
        }
        if (status == 401) {
            throw new IllegalArgumentException(message == null || message.isEmpty()
                    ? "登录已失效，请重新登录！" : message);
        }
        if (status == 400) {
            throw new IllegalArgumentException(message == null || message.isEmpty()
                    ? "请求参数不正确！" : message);
        }
        if (message == null || message.isEmpty()) {
            message = "服务器返回错误：HTTP " + status;
        }
        throw new SQLException(message);
    }

    private static SQLException connectionError(IOException e) {
        String base = ServerConfig.getServerUrl();
        return new SQLException("无法连接服务器（" + base + "），请确认服务端已启动、地址正确且网络可达！");
    }

    private static void attachToken(HttpRequest.Builder builder) {
        String value = token;
        if (value != null && !value.isEmpty()) {
            builder.header("Authorization", "Bearer " + value);
        }
    }

    private static URI uri(String path, Map<String, String> query) {
        StringBuilder sb = new StringBuilder(ServerConfig.getServerUrl());
        if (!path.startsWith("/")) {
            sb.append('/');
        }
        sb.append(path);
        if (query != null && !query.isEmpty()) {
            sb.append('?');
            boolean first = true;
            for (Map.Entry<String, String> entry : query.entrySet()) {
                if (entry.getValue() == null) {
                    continue;
                }
                if (!first) {
                    sb.append('&');
                }
                first = false;
                sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8));
                sb.append('=');
                sb.append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
            }
        }
        return URI.create(sb.toString());
    }

    // 构造查询参数的小工具
    public static Map<String, String> query(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (pairs[i + 1] != null) {
                map.put(pairs[i], pairs[i + 1]);
            }
        }
        return map;
    }
}
