package com.fitlife.controller;

import com.fitlife.entity.AiConfig;
import com.fitlife.service.AiAnalysisService;
import com.fitlife.service.AiConfigService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

import java.util.Arrays;
import java.util.List;

/**
 * AI 分析建议页控制器：展示本次分析使用的数据快照，调用用户配置的模型生成建议。
 */
public class AiController {

    @FXML
    private Label configStatusLabel;

    @FXML
    private Button typeAll;

    @FXML
    private Button typeDiet;

    @FXML
    private Button typeExercise;

    @FXML
    private TextArea snapshotArea;

    @FXML
    private TextArea resultArea;

    @FXML
    private Button analyzeButton;

    @FXML
    private Button copyButton;

    @FXML
    private Label analysisStatus;

    private final AiConfigService configService = new AiConfigService();
    private final AiAnalysisService analysisService = new AiAnalysisService();

    private List<Button> typeButtons;

    // 当前选中的分析类型
    private String currentType = AiAnalysisService.TYPE_ALL;
    private boolean analyzing = false;

    @FXML
    private void initialize() {
        typeButtons = Arrays.asList(typeAll, typeDiet, typeExercise);
        refresh();
    }

    // 刷新模型配置状态与数据快照
    public void refresh() {
        long userId = UiSession.getUserId();

        AiConfig config = null;
        try {
            config = configService.getConfig(userId);
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (config == null || config.getBaseUrl() == null || config.getBaseUrl().trim().isEmpty()) {
            configStatusLabel.setText("未配置模型，请点击「模型设置」");
            configStatusLabel.setStyle(
                    "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #E8734A;");
        } else if (config.getModel() == null || config.getModel().trim().isEmpty()) {
            configStatusLabel.setText("已填写地址但未选择模型");
            configStatusLabel.setStyle(
                    "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #E8734A;");
        } else {
            configStatusLabel.setText("当前模型：" + config.getModel());
            configStatusLabel.setStyle(
                    "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #35A56B;");
        }

        try {
            snapshotArea.setText(analysisService.buildDataSummary(userId));
        } catch (Exception e) {
            snapshotArea.setText("读取数据失败，请检查数据库连接！");
            e.printStackTrace();
        }

        boolean ready = config != null
                && config.getBaseUrl() != null && !config.getBaseUrl().trim().isEmpty()
                && config.getModel() != null && !config.getModel().trim().isEmpty();

        if (config == null) {
            resultArea.setText("尚未配置 AI 模型。\n\n"
                    + "请点击右上角「模型设置」：填写 API 请求地址与 API Key，点击「检索可用模型」选择模型并保存，"
                    + "然后回到本页点击「开始分析」。\n\n"
                    + "支持 OpenAI 兼容的云端 API，也支持本机部署的模型端口：\n"
                    + "· Ollama：http://localhost:11434/v1\n"
                    + "· LM Studio：http://localhost:1234/v1\n"
                    + "· vLLM：http://localhost:8000/v1");
        } else if (ready && (resultArea.getText() == null || resultArea.getText().trim().isEmpty()
                || resultArea.getText().startsWith("尚未配置 AI 模型"))) {
            resultArea.setText("点击「开始分析」，AI 将根据左侧数据快照生成个性化建议。");
        }
    }

    // 模型设置入口：配置完成后刷新页面状态
    @FXML
    private void openSettings() {
        AiConfigDialog.showConfigDialog();
        refresh();
    }

    @FXML
    private void selectAll() {
        selectType(typeAll, AiAnalysisService.TYPE_ALL);
    }

    @FXML
    private void selectDiet() {
        selectType(typeDiet, AiAnalysisService.TYPE_DIET);
    }

    @FXML
    private void selectExercise() {
        selectType(typeExercise, AiAnalysisService.TYPE_EXERCISE);
    }

    private void selectType(Button activeButton, String type) {
        if (analyzing) {
            return;
        }
        for (Button button : typeButtons) {
            button.getStyleClass().remove("active");
        }
        if (!activeButton.getStyleClass().contains("active")) {
            activeButton.getStyleClass().add("active");
        }
        currentType = type;
    }

    // 开始分析：后台线程请求模型，完成后回到 FX 线程更新界面
    @FXML
    private void analyze() {
        if (analyzing) {
            return;
        }
        long userId = UiSession.getUserId();
        String type = currentType;

        analyzing = true;
        analyzeButton.setDisable(true);
        analyzeButton.setText("分析中…");
        analysisStatus.setText("正在请求模型生成建议，请稍候（本地模型可能需要几十秒）…");
        analysisStatus.setStyle("-fx-font-size: 12px; -fx-text-fill: #4A5A50;");
        resultArea.setText("");

        Task<String> task = new Task<>() {
            @Override
            protected String call() throws Exception {
                return analysisService.analyze(userId, type);
            }
        };
        task.setOnSucceeded(e -> {
            analyzing = false;
            analyzeButton.setDisable(false);
            analyzeButton.setText("开始分析");
            resultArea.setText(task.getValue());
            analysisStatus.setText("分析完成 · " + type + " · 内容由 AI 生成，仅供参考");
            analysisStatus.setStyle("-fx-font-size: 12px; -fx-text-fill: #35A56B;");
        });
        task.setOnFailed(e -> {
            analyzing = false;
            analyzeButton.setDisable(false);
            analyzeButton.setText("开始分析");
            Throwable ex = task.getException();
            String message = ex == null
                    ? "未知错误" : (ex.getMessage() == null ? ex.toString() : ex.getMessage());
            analysisStatus.setText("生成失败：" + message);
            analysisStatus.setStyle("-fx-font-size: 12px; -fx-text-fill: #D9534F;");
            resultArea.setText("未能生成建议：\n" + message
                    + "\n\n请检查「模型设置」中的接口地址、API Key、模型名称，以及本地模型服务是否已启动。");
        });

        Thread thread = new Thread(task, "ai-analysis");
        thread.setDaemon(true);
        thread.start();
    }

    // 复制分析结果到剪贴板
    @FXML
    private void copyResult() {
        String text = resultArea.getText();
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
        analysisStatus.setText("已复制到剪贴板");
        analysisStatus.setStyle("-fx-font-size: 12px; -fx-text-fill: #35A56B;");
    }
}
