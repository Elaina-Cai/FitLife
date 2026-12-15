package com.fitlife.controller;

import com.fitlife.entity.AiConfig;
import com.fitlife.entity.AiHistory;
import com.fitlife.service.AiAnalysisService;
import com.fitlife.service.AiConfigService;
import com.fitlife.service.AiHistoryService;
import com.fitlife.util.MarkdownUtil;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;

import java.time.format.DateTimeFormatter;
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
    private final AiHistoryService historyService = new AiHistoryService();

    private List<Button> typeButtons;

    // 当前选中的分析类型
    private String currentType = AiAnalysisService.TYPE_ALL;
    private volatile boolean analyzing = false;

    // 流式输出缓冲：后台线程产生的增量文本先攒起来，再合并刷新到界面，避免每个字都触发一次 UI 更新
    private final StringBuilder streamBuffer = new StringBuilder();
    private volatile boolean flushScheduled = false;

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
            snapshotArea.setText("读取数据失败，请检查服务器连接！");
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

    // 历史记录：查看最近的分析结果，可载入到结果区或删除
    @FXML
    private void openHistory() {
        long userId = UiSession.getUserId();
        List<AiHistory> historyList;
        try {
            historyList = historyService.getRecent(userId, 30);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("读取历史记录失败，请检查服务器连接！");
            return;
        }
        if (historyList.isEmpty()) {
            showAlert("暂无历史分析记录，完成一次分析后会自动保存在这里。");
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("AI 分析历史");
        dialog.setHeaderText("最近 " + historyList.size() + " 条分析记录（双击或点击「载入结果」查看）");
        UiUtil.styleDialog(dialog);

        ListView<AiHistory> listView = new ListView<>(
                FXCollections.observableArrayList(historyList));
        listView.setPrefSize(640, 380);
        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(AiHistory item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    return;
                }
                String time = item.getCreateTime() == null ? ""
                        : item.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                String model = item.getModel() == null ? "未知模型" : item.getModel();
                // 预览前先清理 Markdown 标记，避免列表中显示 ###、** 等符号
                String preview = item.getContent() == null ? ""
                        : MarkdownUtil.renderForTextArea(item.getContent())
                        .replaceAll("\\s+", " ").trim();
                if (preview.length() > 42) {
                    preview = preview.substring(0, 42) + "…";
                }
                setText(time + "  ·  " + item.getAnalysisType() + "  ·  " + model
                        + "\n" + preview);
            }
        });

        dialog.getDialogPane().setContent(listView);
        ButtonType loadType = new ButtonType("载入结果", ButtonBar.ButtonData.OK_DONE);
        ButtonType deleteType = new ButtonType("删除所选", ButtonBar.ButtonData.LEFT);
        ButtonType closeType = new ButtonType("关闭", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(loadType, deleteType, closeType);

        // 双击列表项直接载入结果
        listView.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2 && listView.getSelectionModel().getSelectedItem() != null) {
                dialog.setResult(loadType);
                dialog.close();
            }
        });

        ButtonType result = dialog.showAndWait().orElse(null);
        if (result == loadType) {
            AiHistory selected = listView.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert("请先选择一条历史记录！");
                return;
            }
            resultArea.setText(MarkdownUtil.renderForTextArea(selected.getContent()));
            String time = selected.getCreateTime() == null ? ""
                    : selected.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
            analysisStatus.setText("已载入历史记录 · " + selected.getAnalysisType()
                    + (time.isEmpty() ? "" : " · " + time));
            analysisStatus.setStyle("-fx-font-size: 12px; -fx-text-fill: #35A56B;");
        } else if (result == deleteType) {
            AiHistory selected = listView.getSelectionModel().getSelectedItem();
            if (selected == null) {
                showAlert("请先选择要删除的历史记录！");
                return;
            }
            try {
                historyService.delete(selected.getId(), userId);
                showAlert("已删除该条历史记录。");
            } catch (Exception e) {
                e.printStackTrace();
                showAlert("删除失败，请检查服务器连接！");
            }
        }
    }

    private void showAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("提示");
        alert.setHeaderText(null);
        alert.setContentText(message);
        UiUtil.styleDialog(alert);
        alert.showAndWait();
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

    // 开始分析：后台线程流式请求模型，增量内容实时追加到结果区，完成后做一次 Markdown 清理
    @FXML
    private void analyze() {
        if (analyzing) {
            return;
        }
        long userId = UiSession.getUserId();
        String type = currentType;

        analyzing = true;
        synchronized (streamBuffer) {
            streamBuffer.setLength(0);
        }
        flushScheduled = false;
        analyzeButton.setDisable(true);
        analyzeButton.setText("分析中…");
        analysisStatus.setText("正在请求模型生成建议，流式输出中…");
        analysisStatus.setStyle("-fx-font-size: 12px; -fx-text-fill: #4A5A50;");
        resultArea.setText("");

        Task<String> task = new Task<>() {
            @Override
            protected String call() throws Exception {
                return analysisService.analyzeStream(userId, type, AiController.this::appendStreamDelta);
            }
        };
        task.setOnSucceeded(e -> {
            analyzing = false;
            flushScheduled = false;
            synchronized (streamBuffer) {
                streamBuffer.setLength(0);
            }
            analyzeButton.setDisable(false);
            analyzeButton.setText("开始分析");
            // 模型回复可能带有 Markdown 标记，流式结束后统一清理并展示完整内容
            resultArea.setText(MarkdownUtil.renderForTextArea(task.getValue()));
            resultArea.positionCaret(resultArea.getLength());
            resultArea.setScrollTop(Double.MAX_VALUE);
            analysisStatus.setText("分析完成 · " + type + " · 内容由 AI 生成，仅供参考");
            analysisStatus.setStyle("-fx-font-size: 12px; -fx-text-fill: #35A56B;");
        });
        task.setOnFailed(e -> {
            analyzing = false;
            flushScheduled = false;
            synchronized (streamBuffer) {
                streamBuffer.setLength(0);
            }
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

    // 流式回调（后台线程调用）：把增量文本合并后切回 FX 线程追加到结果区
    private void appendStreamDelta(String delta) {
        if (delta == null || delta.isEmpty()) {
            return;
        }
        synchronized (streamBuffer) {
            streamBuffer.append(delta);
        }
        if (flushScheduled) {
            return;
        }
        flushScheduled = true;
        Platform.runLater(() -> {
            flushScheduled = false;
            if (!analyzing) {
                synchronized (streamBuffer) {
                    streamBuffer.setLength(0);
                }
                return;
            }
            String pending;
            synchronized (streamBuffer) {
                pending = streamBuffer.toString();
                streamBuffer.setLength(0);
            }
            if (!pending.isEmpty()) {
                resultArea.appendText(pending);
                resultArea.positionCaret(resultArea.getLength());
                resultArea.setScrollTop(Double.MAX_VALUE);
            }
        });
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
