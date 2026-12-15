package com.fitlife.controller;

import com.fitlife.entity.AiConfig;
import com.fitlife.service.AiConfigService;
import com.fitlife.service.AiService;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * AI 模型设置对话框：填写 API 请求地址与 API Key，一键检索可用模型并选择保存。
 * 支持 OpenAI 兼容的云端接口，也支持本机部署的模型端口（Ollama / LM Studio / vLLM 等）。
 */
public final class AiConfigDialog {

    private AiConfigDialog() {
    }

    public static void showConfigDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("AI 模型设置");
        dialog.setHeaderText("配置 OpenAI 兼容接口（支持云端 API 与本地模型端口）");
        UiUtil.styleDialog(dialog);
        dialog.getDialogPane().setPrefWidth(560);

        AiConfigService configService = new AiConfigService();
        AiService aiService = new AiService();

        AiConfig existing = null;
        try {
            existing = configService.getConfig(UiSession.getUserId());
        } catch (Exception e) {
            e.printStackTrace();
        }

        TextField baseUrlField = new TextField(
                existing == null || existing.getBaseUrl() == null ? "" : existing.getBaseUrl());
        baseUrlField.setId("aiBaseUrl");
        baseUrlField.setPromptText("例如 https://api.deepseek.com/v1 或 http://localhost:11434/v1");
        baseUrlField.setPrefWidth(360);

        PasswordField apiKeyField = new PasswordField();
        apiKeyField.setId("aiApiKey");
        apiKeyField.setPromptText("本地模型可留空");
        apiKeyField.setPrefWidth(360);
        apiKeyField.setText(existing == null || existing.getApiKey() == null ? "" : existing.getApiKey());

        ComboBox<String> modelBox = new ComboBox<>();
        modelBox.setId("aiModelBox");
        modelBox.setEditable(true);
        modelBox.setMaxWidth(Double.MAX_VALUE);
        modelBox.setPromptText("点击右侧「检索可用模型」或手动输入模型名");
        if (existing != null && existing.getModel() != null && !existing.getModel().trim().isEmpty()) {
            modelBox.getItems().add(existing.getModel());
            modelBox.setValue(existing.getModel());
        }
        HBox.setHgrow(modelBox, Priority.ALWAYS);

        Button fetchButton = new Button("检索可用模型");
        fetchButton.setId("aiFetchModels");
        fetchButton.getStyleClass().add("btn-outline");
        fetchButton.setFocusTraversable(false);

        Label statusLabel = new Label("填写接口地址与 API Key 后，点击「检索可用模型」获取模型列表");
        statusLabel.setId("aiFetchStatus");
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(420);
        setStatus(statusLabel, statusLabel.getText(), false);

        Label hintLabel = new Label("常见地址：DeepSeek https://api.deepseek.com/v1 ；OpenAI https://api.openai.com/v1\n"
                + "本地模型：Ollama http://localhost:11434/v1 ；LM Studio http://localhost:1234/v1 ；vLLM http://localhost:8000/v1");
        hintLabel.getStyleClass().add("card-subtitle");
        hintLabel.setWrapText(true);
        hintLabel.setMaxWidth(420);

        // 一键检索可用模型：后台线程请求，避免界面卡住
        fetchButton.setOnAction(e -> {
            String normalized;
            try {
                normalized = AiConfigService.normalizeBaseUrl(baseUrlField.getText());
            } catch (IllegalArgumentException ex) {
                setStatus(statusLabel, ex.getMessage(), true);
                return;
            }
            String apiKey = apiKeyField.getText();

            fetchButton.setDisable(true);
            setStatus(statusLabel, "正在检索模型，请稍候…", false);

            Task<List<String>> task = new Task<>() {
                @Override
                protected List<String> call() throws Exception {
                    return aiService.fetchModels(normalized, apiKey);
                }
            };
            task.setOnSucceeded(ev -> {
                fetchButton.setDisable(false);
                List<String> models = task.getValue();
                String current = modelBox.getEditor() == null
                        ? "" : modelBox.getEditor().getText().trim();
                modelBox.getItems().setAll(models);
                if (!current.isEmpty() && models.contains(current)) {
                    modelBox.setValue(current);
                } else {
                    modelBox.setValue(models.get(0));
                }
                setStatus(statusLabel, "已找到 " + models.size() + " 个可用模型，请在下方选择后点击「保存」", false);
            });
            task.setOnFailed(ev -> {
                fetchButton.setDisable(false);
                Throwable ex = task.getException();
                String message = ex == null || ex.getMessage() == null
                        ? "检索失败，请检查接口地址与网络" : ex.getMessage();
                setStatus(statusLabel, message, true);
            });
            Thread thread = new Thread(task, "ai-fetch-models");
            thread.setDaemon(true);
            thread.start();
        });

        HBox modelRow = new HBox(8, modelBox, fetchButton);
        modelRow.setAlignment(Pos.CENTER_LEFT);
        modelRow.setMaxWidth(Double.MAX_VALUE);

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("API 请求地址"), baseUrlField);
        grid.addRow(1, new Label("API Key"), apiKeyField);
        grid.addRow(2, new Label("模型"), modelRow);
        GridPane.setHgrow(modelRow, Priority.ALWAYS);

        VBox box = new VBox(10, grid, statusLabel, hintLabel);
        box.setPadding(new Insets(14));
        dialog.getDialogPane().setContent(box);

        ButtonType saveType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        ButtonType clearType = new ButtonType("清除配置", ButtonBar.ButtonData.LEFT);
        ButtonType cancelType = new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveType, clearType, cancelType);

        // 校验通过才允许关闭对话框
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                String editorText = modelBox.getEditor() == null
                        ? "" : modelBox.getEditor().getText().trim();
                String valueText = modelBox.getValue() == null ? "" : modelBox.getValue().trim();
                String modelText = editorText.isEmpty() ? valueText : editorText;

                configService.saveConfig(
                        UiSession.getUserId(),
                        baseUrlField.getText(),
                        apiKeyField.getText(),
                        modelText
                );
            } catch (IllegalArgumentException ex) {
                showAlert(ex.getMessage());
                event.consume();
            } catch (Exception ex) {
                showAlert("保存失败，请检查数据库连接！");
                ex.printStackTrace();
                event.consume();
            }
        });

        // 清除当前账号的 AI 配置
        Button clearButton = (Button) dialog.getDialogPane().lookupButton(clearType);
        clearButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                configService.clearConfig(UiSession.getUserId());
            } catch (Exception ex) {
                showAlert("清除失败，请检查数据库连接！");
                ex.printStackTrace();
            }
        });

        dialog.showAndWait();
    }

    private static void setStatus(Label label, String message, boolean error) {
        label.setText(message);
        label.setStyle(error
                ? "-fx-font-size: 12px; -fx-text-fill: #D9534F;"
                : "-fx-font-size: 12px; -fx-text-fill: #35A56B;");
    }

    private static void showAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("提示");
        alert.setHeaderText(null);
        alert.setContentText(message);
        UiUtil.styleDialog(alert);
        alert.showAndWait();
    }
}
