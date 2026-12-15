package com.fitlife;

import com.fitlife.remote.ApiClient;
import com.fitlife.server.FitLifeServer;
import com.fitlife.server.service.MaintenanceService;
import com.fitlife.util.DBUtil;
import com.sun.net.httpserver.HttpServer;
import javafx.application.Application;

import java.io.IOException;
import java.sql.Connection;
import java.util.Map;

/**
 * 本地一键启动入口（开发/单机使用）：在同一个进程里先启动内嵌 FitLife 服务端（只监听本机 127.0.0.1），
 * 再把客户端指向内嵌服务端并打开 JavaFX 界面；关闭窗口后内嵌服务端自动停止。
 * 若目标端口已有 FitLife 服务端在运行则直接复用，若被其他程序占用则改用随机空闲端口。
 * 需要跨网络/多人访问时，请分别启动 FitLifeServer 与客户端。
 */
public final class FitLifeLauncher {

    // 内嵌服务端只监听本机回环地址，局域网内其他机器无法访问
    private static final String LOCAL_HOST = "127.0.0.1";

    private FitLifeLauncher() {
    }

    public static void main(String[] args) {
        int port = FitLifeServer.resolvePort(args);
        HttpServer embedded = null;

        try {
            embedded = FitLifeServer.start(LOCAL_HOST, port);
        } catch (IOException e) {
            String existing = "http://" + LOCAL_HOST + ":" + port;
            if (isFitLifeServer(existing)) {
                System.out.println("检测到本机已有 FitLife 服务端在运行，直接复用：" + existing);
            } else {
                // 端口被其他程序占用，改用系统分配的空闲端口
                try {
                    embedded = FitLifeServer.start(LOCAL_HOST, 0);
                    port = embedded.getAddress().getPort();
                    System.out.println("端口 " + FitLifeServer.resolvePort(args) + " 已被占用，内嵌服务端改用端口 " + port);
                } catch (IOException ex) {
                    System.err.println("内嵌服务端启动失败：" + ex.getMessage());
                    return;
                }
            }
        }

        String baseUrl = "http://" + LOCAL_HOST + ":" + port;
        // 覆盖客户端服务器地址配置，确保一键启动始终连接本机内嵌服务端
        System.setProperty("fitlife.server.url", baseUrl);

        if (embedded != null) {
            System.out.println("FitLife 服务端已内嵌启动：" + baseUrl);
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
