package com.fitlife.server;

import com.fitlife.server.service.MaintenanceService;
import com.fitlife.util.DBUtil;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.sql.Connection;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

/**
 * FitLife 服务端入口：启动基于 JDK HttpServer 的轻量 REST 服务，
 * 所有业务逻辑、数据库访问、AI 调用、图片存储都集中在服务端，客户端只通过 HTTP 访问。
 * 端口优先级：命令行参数 > 环境变量 FITLIFE_SERVER_PORT > 系统属性 fitlife.server.port
 * > application.properties 的 server.port > 默认 8080。
 */
public final class FitLifeServer {

    public static final int DEFAULT_PORT = 8080;

    private FitLifeServer() {
    }

    public static void main(String[] args) {
        int port = resolvePort(args);
        try {
            HttpServer server = start(port);
            // 启动时清理服务端未被数据库引用的自定义图片（失败不影响启动）
            try {
                int deleted = new MaintenanceService().cleanupOrphanImages();
                if (deleted > 0) {
                    System.out.println("已清理未被引用的图片文件：" + deleted + " 个");
                }
            } catch (Exception e) {
                System.out.println("启动清理图片失败（已跳过）：" + e.getMessage());
            }

            // 启动时检测数据库连通性，仅提示不退出，客户端可通过健康检查看到具体原因
            try (Connection ignored = DBUtil.getConnection()) {
                System.out.println("数据库连接正常");
            } catch (Exception e) {
                System.out.println("警告：当前无法连接数据库：" + e.getMessage());
            }

            System.out.println("FitLife 服务端已启动，监听端口 " + server.getAddress().getPort());
            System.out.println("健康检查地址：http://127.0.0.1:" + server.getAddress().getPort() + "/api/health");
            System.out.println("客户端请在登录页「服务器设置」中填写：http://<本机或服务器 IP>:" + server.getAddress().getPort());
            // 阻塞主线程，保持服务运行
            new CountDownLatch(1).await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            System.err.println("服务端启动失败：" + e.getMessage());
            System.exit(1);
        }
    }

    // 启动服务并返回 HttpServer（port 传 0 表示随机可用端口，便于测试）
    public static HttpServer start(int port) throws IOException {
        return start("0.0.0.0", port);
    }

    // 指定监听地址启动服务（本地一键启动时传 127.0.0.1，只允许本机访问）
    public static HttpServer start(String host, int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.createContext("/", new ApiServer());
        // 虚拟线程：流式 AI 请求长时间占用连接时不影响其他请求
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        return server;
    }

    // 解析监听端口
    public static int resolvePort(String[] args) {
        if (args != null && args.length > 0 && !args[0].trim().isEmpty()) {
            try {
                return Integer.parseInt(args[0].trim());
            } catch (NumberFormatException ignored) {
                System.err.println("命令行端口参数无效，已忽略：" + args[0]);
            }
        }
        String env = System.getenv("FITLIFE_SERVER_PORT");
        if (env != null && !env.trim().isEmpty()) {
            try {
                return Integer.parseInt(env.trim());
            } catch (NumberFormatException ignored) {
                // 忽略无效环境变量
            }
        }
        String prop = System.getProperty("fitlife.server.port");
        if (prop != null && !prop.trim().isEmpty()) {
            try {
                return Integer.parseInt(prop.trim());
            } catch (NumberFormatException ignored) {
                // 忽略无效系统属性
            }
        }
        try (InputStream input = FitLifeServer.class.getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (input != null) {
                Properties properties = new Properties();
                properties.load(input);
                String value = properties.getProperty("server.port");
                if (value != null && !value.trim().isEmpty()) {
                    return Integer.parseInt(value.trim());
                }
            }
        } catch (Exception ignored) {
            // 读取配置失败时使用默认端口
        }
        return DEFAULT_PORT;
    }
}
