package com.fitlife;

import com.fitlife.entity.AiConfig;
import com.fitlife.entity.AiHistory;
import com.fitlife.server.service.AiAnalysisService;
import com.fitlife.server.service.AiConfigService;
import com.fitlife.server.service.AiHistoryService;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * AI 配置存取（ai_config 表）与分析服务自测：使用 testuser（id=1）与本地模拟模型服务。
 */
public class AiIntegrationTest {

    private static final Long USER_ID = 1L;

    public static void main(String[] args) throws Exception {

        AiConfigService configService = new AiConfigService();
        AiAnalysisService analysisService = new AiAnalysisService();

        // 保证从干净状态开始
        configService.clearConfig(USER_ID);
        check(configService.getConfig(USER_ID) == null, "清除后查询配置为 null");

        // 1. 未配置时分析给出中文引导
        try {
            analysisService.analyze(USER_ID, AiAnalysisService.TYPE_ALL);
            throw new AssertionError("期望未配置时抛异常");
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains("请先在「AI 模型设置」中填写接口地址"),
                    "未配置模型提示：" + e.getMessage());
        }

        // 2. 数据快照包含各模块真实数据
        String summary = analysisService.buildDataSummary(USER_ID);
        check(summary.contains("【用户资料】") && summary.contains("【健身目标】")
                && summary.contains("【今日饮食（") && summary.contains("【今日运动（")
                && summary.contains("【今日净热量】") && summary.contains("【本周运动】")
                && summary.contains("【近 7 天体重记录】"), "数据快照包含 7 个业务板块");
        check(summary.contains("BMI") && summary.contains("kg"), "数据快照包含 BMI 与体重数据");

        // 3. 保存 / 覆盖 / 读取配置
        check(configService.saveConfig(USER_ID, " http://127.0.0.1:18080/v1/ ", " sk-first ", "model-a "),
                "首次保存配置成功");
        AiConfig saved = configService.getConfig(USER_ID);
        check(saved != null && "http://127.0.0.1:18080/v1".equals(saved.getBaseUrl())
                && "sk-first".equals(saved.getApiKey()) && "model-a".equals(saved.getModel()),
                "读取到的配置已规范化：" + saved.getBaseUrl() + " / " + saved.getModel());

        check(configService.saveConfig(USER_ID, "http://127.0.0.1:18080/v1", "", "model-b"),
                "重复保存覆盖成功");
        AiConfig updated = configService.getConfig(USER_ID);
        check(updated != null && updated.getApiKey() == null && "model-b".equals(updated.getModel()),
                "覆盖后空 API Key 存为 null，模型已更新");

        // 4. 只填地址不填模型时分析给出提示
        configService.saveConfig(USER_ID, "http://127.0.0.1:18080/v1", "sk-x", "");
        try {
            analysisService.analyze(USER_ID, AiAnalysisService.TYPE_DIET);
            throw new AssertionError("期望未选模型时抛异常");
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains("请先在「AI 模型设置」中选择或填写模型名称"),
                    "未选模型提示：" + e.getMessage());
        }

        // 5. 配置指向本地模拟服务，验证分析全链路
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if ("/v1/chat/completions".equals(path)) {
                requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String reply = "{\"choices\":[{\"message\":{\"role\":\"assistant\","
                        + "\"content\":\"1. 今日热量控制良好\\n2. 建议增加蛋白质摄入\"}}]}";
                byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            } else {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
            }
        });
        server.start();

        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            configService.saveConfig(USER_ID, base, "sk-mock", "mock-model");

            String result = analysisService.analyze(USER_ID, AiAnalysisService.TYPE_DIET);
            check(result.contains("建议增加蛋白质摄入"), "分析返回模型内容：" + result.replace("\n", " / "));
            check(requestBody.get() != null && requestBody.get().contains("mock-model")
                    && requestBody.get().contains("数据快照") == false
                    && requestBody.get().contains("我的 FitLife 数据"), "请求体包含模型名与用户数据提示词");
            check(requestBody.get().contains("饮食摄入是否合理"), "饮食优化类型带入对应任务指令");

            // 流式分析（服务端返回非流式 JSON 时自动兜底为一次性回调）
            List<String> deltas = new ArrayList<>();
            String streamResult = analysisService.analyzeStream(USER_ID, AiAnalysisService.TYPE_EXERCISE, deltas::add);
            check(streamResult.contains("建议增加蛋白质摄入"), "流式分析返回完整内容");
            check(!deltas.isEmpty() && String.join("", deltas).contains("建议增加蛋白质摄入"),
                    "流式分析增量回调拼接正确：" + deltas.size() + " 段");
        } finally {
            server.stop(0);
            configService.clearConfig(USER_ID);
            // 清理测试产生的 AI 历史记录
            AiHistoryService historyService = new AiHistoryService();
            for (AiHistory history : historyService.getRecent(USER_ID, 50)) {
                if ("mock-model".equals(history.getModel())) {
                    historyService.delete(history.getId(), USER_ID);
                }
            }
        }

        check(configService.getConfig(USER_ID) == null, "测试结束后已清除配置");

        try {
            configService.saveConfig(USER_ID, "ftp://x", null, null);
            throw new AssertionError("期望非法地址抛异常");
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains("http:// 或 https://"), "保存时校验地址：" + e.getMessage());
        }

        System.out.println("AiIntegrationTest 全部通过");
    }

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError("失败：" + name);
        }
        System.out.println("通过：" + name);
    }
}
