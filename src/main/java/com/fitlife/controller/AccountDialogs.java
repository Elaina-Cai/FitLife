package com.fitlife.controller;

import com.fitlife.FitLifeApplication;
import com.fitlife.service.UserService;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.Optional;

/**
 * 账号相关的通用对话框：设置、修改密码、关于与退出登录。
 * 侧边栏与个人中心共用，避免同一套逻辑写两遍。
 */
public final class AccountDialogs {

    private AccountDialogs() {
    }

    // 修改密码对话框
    public static void showChangePasswordDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("修改密码");
        dialog.setHeaderText("请输入原密码和新密码");
        UiUtil.styleDialog(dialog);

        PasswordField oldField = new PasswordField();
        oldField.setPromptText("原密码");
        PasswordField newField = new PasswordField();
        newField.setPromptText("新密码（至少 6 位）");
        PasswordField confirmField = new PasswordField();
        confirmField.setPromptText("确认新密码");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("原密码"), oldField);
        grid.addRow(1, new Label("新密码"), newField);
        grid.addRow(2, new Label("确认新密码"), confirmField);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }

            if (!newField.getText().equals(confirmField.getText())) {
                showAlert("两次输入的新密码不一致！");
                return;
            }

            try {
                new UserService().changePassword(
                        UiSession.getUserId(),
                        oldField.getText(),
                        newField.getText()
                );
                showAlert("密码修改成功！");
            } catch (IllegalArgumentException e) {
                showAlert(e.getMessage());
            } catch (Exception e) {
                showAlert("修改失败，请检查服务器连接！");
                e.printStackTrace();
            }
        });
    }

    // 关于 FitLife
    public static void showAboutDialog() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("关于 FitLife");
        alert.setHeaderText("FitLife 1.0");
        alert.setContentText("大学生健身打卡与饮食记录管理系统\n记录 · 坚持 · 成长");
        UiUtil.styleDialog(alert);
        alert.showAndWait();
    }

    // 侧边栏「设置」：集中展示当前账号并提供修改密码、关于、退出登录入口
    public static void showSettingsDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("设置");
        dialog.setHeaderText("账号与系统设置");
        UiUtil.styleDialog(dialog);

        Label accountLabel = new Label("当前账号：" + UiSession.getNickname()
                + "（ID: " + UiSession.getDisplayId() + "）");
        accountLabel.getStyleClass().add("legend-name");

        Label hintLabel = new Label("如需修改昵称、身高、体重等资料，请前往「个人中心 - 编辑资料」；\n"
                + "AI 分析建议使用的模型接口可在「AI 模型设置」中配置（支持云端 API 与本地模型端口）");
        hintLabel.getStyleClass().add("card-subtitle");
        hintLabel.setWrapText(true);

        VBox box = new VBox(10, accountLabel, hintLabel);
        box.setPadding(new javafx.geometry.Insets(14));
        dialog.getDialogPane().setContent(box);

        ButtonType aiType = new ButtonType("AI 模型设置", ButtonBar.ButtonData.LEFT);
        ButtonType passwordType = new ButtonType("修改密码", ButtonBar.ButtonData.LEFT);
        ButtonType aboutType = new ButtonType("关于 FitLife", ButtonBar.ButtonData.LEFT);
        ButtonType logoutType = new ButtonType("退出登录", ButtonBar.ButtonData.LEFT);
        ButtonType closeType = new ButtonType("关闭", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(
                aiType, passwordType, aboutType, logoutType, closeType);

        Optional<ButtonType> result = dialog.showAndWait();
        if (!result.isPresent()) {
            return;
        }
        ButtonType button = result.get();
        if (button == aiType) {
            AiConfigDialog.showConfigDialog();
        } else if (button == passwordType) {
            showChangePasswordDialog();
        } else if (button == aboutType) {
            showAboutDialog();
        } else if (button == logoutType) {
            logout();
        }
    }

    // 退出登录（带确认）
    public static void logout() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("退出登录");
        confirm.setHeaderText(null);
        confirm.setContentText("确定要退出登录吗？");
        UiUtil.styleDialog(confirm);
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            // 通知服务端注销 token 并清除本地登录态
            new UserService().logout();
            UiSession.setCurrentUser(null);
            FitLifeApplication.showLogin();
        }
    }

    // 统一的信息提示框
    private static void showAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("提示");
        alert.setHeaderText(null);
        alert.setContentText(message);
        UiUtil.styleDialog(alert);
        alert.showAndWait();
    }
}
