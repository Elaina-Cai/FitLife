package com.fitlife.remote;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * 客户端服务器地址配置：优先级为系统属性 fitlife.server.url >
 * 本机 ~/.fitlife/client.properties 中的 server.url > classpath application.properties 中的 server.url
 * > 默认 http://localhost:8080。登录页「服务器设置」可修改并保存到本机配置文件。
 */
public final class ServerConfig {

    public static final String DEFAULT_URL = "http://localhost:8080";

    private static volatile String cachedUrl;

    private ServerConfig() {
    }

    // 配置文件位置：~/.fitlife/client.properties
    public static Path configFile() {
        return Paths.get(System.getProperty("user.home"), ".fitlife", "client.properties");
    }

    // 读取当前生效的服务器地址
    public static String getServerUrl() {
        String prop = System.getProperty("fitlife.server.url");
        if (prop != null && !prop.trim().isEmpty()) {
            return normalize(prop);
        }
        String cached = cachedUrl;
        if (cached != null) {
            return cached;
        }
        String url = loadFromFile();
        if (url == null || url.trim().isEmpty()) {
            url = loadFromClasspath();
        }
        if (url == null || url.trim().isEmpty()) {
            url = DEFAULT_URL;
        }
        cachedUrl = normalize(url);
        return cachedUrl;
    }

    // 校验并规范化服务器地址：去掉首尾空格与末尾斜杠，必须以 http:// 或 https:// 开头且不含空格
    public static String normalize(String url) {
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException("请填写服务器地址！");
        }
        String value = url.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        if (!value.startsWith("http://") && !value.startsWith("https://")) {
            throw new IllegalArgumentException("服务器地址需以 http:// 或 https:// 开头！");
        }
        if (value.contains(" ")) {
            throw new IllegalArgumentException("服务器地址不能包含空格！");
        }
        String rest = value.startsWith("https://") ? value.substring(8) : value.substring(7);
        if (rest.isEmpty()) {
            throw new IllegalArgumentException("服务器地址不完整！");
        }
        return value;
    }

    // 保存服务器地址到 ~/.fitlife/client.properties，立即生效
    public static void setServerUrl(String url) throws IOException {
        String normalized = normalize(url);
        Path file = configFile();
        Files.createDirectories(file.getParent());
        Properties properties = new Properties();
        if (Files.isRegularFile(file)) {
            try (InputStream input = Files.newInputStream(file)) {
                properties.load(input);
            }
        }
        properties.setProperty("server.url", normalized);
        try (OutputStream output = Files.newOutputStream(file)) {
            properties.store(output, "FitLife client settings");
        }
        cachedUrl = normalized;
    }

    // 清除缓存，下次读取时重新从配置加载
    public static void reload() {
        cachedUrl = null;
    }

    private static String loadFromFile() {
        Path file = configFile();
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try (InputStream input = Files.newInputStream(file)) {
            Properties properties = new Properties();
            properties.load(input);
            return properties.getProperty("server.url");
        } catch (Exception e) {
            return null;
        }
    }

    private static String loadFromClasspath() {
        try (InputStream input = ServerConfig.class.getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (input == null) {
                return null;
            }
            Properties properties = new Properties();
            properties.load(input);
            return properties.getProperty("server.url");
        } catch (Exception e) {
            return null;
        }
    }
}
