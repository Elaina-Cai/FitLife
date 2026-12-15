package com.fitlife;

import com.fitlife.remote.ApiClient;
import com.fitlife.server.FitLifeServer;
import com.fitlife.server.service.MaintenanceService;
import com.fitlife.util.DBUtil;
import com.sun.net.httpserver.HttpServer;
import javafx.application.Application;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 本地一键启动入口（开发/单机使用）：在同一个进程里先启动内嵌 FitLife 服务端，
 * 再把客户端指向内嵌服务端并打开 JavaFX 界面；关闭窗口后内嵌服务端自动停止。
 * 监听地址默认 127.0.0.1（仅本机可访问），可通过系统属性 fitlife.server.host 或环境变量
 * FITLIFE_SERVER_HOST 改为 0.0.0.0 让同一局域网的其他人访问。
 * 若目标端口已有 FitLife 服务端在运行则直接复用，若被其他程序占用则改用随机空闲端口。
 */
public final class FitLifeLauncher {

    // 默认只监听本机回环地址，局域网内其他机器无法访问
    private static final String LOCAL_HOST = "127.0.0.1";

    private FitLifeLauncher() {
    }

    public static void main(String[] args) {
        String host = resolveHost();
        int port = FitLifeServer.resolvePort(args);
        HttpServer embedded = null;

        try {
            embedded = FitLifeServer.start(host, port);
        } catch (IOException e) {
            String existing = "http://" + LOCAL_HOST + ":" + port;
            if (isFitLifeServer(existing)) {
                System.out.println("检测到本机已有 FitLife 服务端在运行，直接复用：" + existing);
            } else {
                // 端口被其他程序占用，改用系统分配的空闲端口
                try {
                    embedded = FitLifeServer.start(host, 0);
                    port = embedded.getAddress().getPort();
                    System.out.println("端口 " + FitLifeServer.resolvePort(args) + " 已被占用，内嵌服务端改用端口 " + port);
                } catch (IOException ex) {
                    System.err.println("内嵌服务端启动失败：" + ex.getMessage());
                    return;
                }
            }
        }

        // 客户端访问地址：监听 0.0.0.0 时通过回环地址访问
        String clientHost = "0.0.0.0".equals(host) ? LOCAL_HOST : host;
        String baseUrl = "http://" + clientHost + ":" + port;
        // 覆盖客户端服务器地址配置，确保一键启动始终连接本机内嵌服务端
        System.setProperty("fitlife.server.url", baseUrl);

        if (embedded != null) {
            System.out.println("FitLife 服务端已内嵌启动，监听 " + host + ":" + port);
            System.out.println("健康检查地址：" + baseUrl + "/api/health");
            if ("0.0.0.0".equals(host)) {
                List<String> lanIps = lanAddresses();
                if (lanIps.isEmpty()) {
                    System.out.println("已允许局域网访问，但未检测到本机局域网 IP");
                } else {
                    for (String ip : lanIps) {
                        System.out.println("局域网其他电脑可访问：http://" + ip + ":" + port
                                + "（需防火墙放行 TCP " + port + "）");
                    }
                }
            }
            // 清理未被数据库引用的自定义图片（失败不影响启动）
            try {
                int deleted = new MaintenanceService().cleanupOrphanImages();
                if (deleted > 0) {
                    System.out.println("已清理未被引用的图片文件：" + deleted + " 个");
                }
            } catch (Exception e) {
                System.out.println("启动清理图片失败（已跳过）：" + e.getMessage());
            }
            // 检测数据库连通性，仅提示不退出，界面启动时健康检查会给出具体原因
            try (Connection ignored = DBUtil.getConnection()) {
                System.out.println("数据库连接正常");
            } catch (Exception e) {
                System.out.println("警告：当前无法连接数据库：" + e.getMessage());
            }
        }

        try {
            Application.launch(FitLifeApplication.class);
        } finally {
            if (embedded != null) {
                embedded.stop(0);
                System.out.println("客户端已退出，内嵌服务端已停止");
            }
        }
    }

    // 解析内嵌服务端监听地址：系统属性 fitlife.server.host > 环境变量 FITLIFE_SERVER_HOST > 127.0.0.1
    private static String resolveHost() {
        String prop = System.getProperty("fitlife.server.host");
        if (prop != null && !prop.trim().isEmpty()) {
            return prop.trim();
        }
        String env = System.getenv("FITLIFE_SERVER_HOST");
        if (env != null && !env.trim().isEmpty()) {
            return env.trim();
        }
        return LOCAL_HOST;
    }

    // 列出本机所有非回环 IPv4 地址，方便提示局域网访问地址
    private static List<String> lanAddresses() {
        List<String> result = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) {
                    continue;
                }
                for (InetAddress address : Collections.list(ni.getInetAddresses())) {
                    if (address instanceof Inet4Address && address.isSiteLocalAddress()) {
                        result.add(address.getHostAddress());
                    }
                }
            }
        } catch (Exception ignored) {
            // 获取网卡信息失败时忽略，不影响启动
        }
        return result;
    }

    // 探测指定地址上是否运行着 FitLife 服务端
    private static boolean isFitLifeServer(String baseUrl) {
        try {
            Map<String, Object> health = ApiClient.checkHealth(baseUrl);
            return "FitLife".equals(String.valueOf(health.get("app")));
        } catch (Exception e) {
            return false;
        }
    }
}
