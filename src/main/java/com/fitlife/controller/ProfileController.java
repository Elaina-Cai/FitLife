package com.fitlife.controller;

import com.fitlife.FitLifeApplication;
import com.fitlife.entity.User;
import com.fitlife.service.UserService;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;

import java.util.Optional;

/**
 * 个人中心页控制器：展示用户资料，支持编辑资料、修改密码与退出登录。
 */
public class ProfileController {

    @FXML
    private ImageView profileAvatar;

    @FXML
    private Label profileName;

    @FXML
    private Label profileId;

    @FXML
    private Label heightValue;

    @FXML
    private Label weightValue;

    @FXML
    private Label ageValue;

    @FXML
    private Label genderValue;

    private final UserService userService = new UserService();

    @FXML
    private void initialize() {
        UiUtil.setCircle(profileAvatar, "avatar-elaina.png");
        refresh();
    }

    private void refresh() {
        profileName.setText(UiSession.getNickname());
        profileId.setText("ID: " + UiSession.getDisplayId());
        heightValue.setText(formatNumber(UiSession.getHeight()) + " cm");
        weightValue.setText(UiSession.getWeight() + " kg");
        ageValue.setText(UiSession.getAge() + " 岁");
        genderValue.setText(UiSession.getGender());
    }

    private String formatNumber(double value) {
        if (value == Math.floor(value)) {
            return String.valueOf((int) value);
        }
        return String.valueOf(value);
    }

    @FXML
    private void editProfile() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("编辑资料");
        dialog.setHeaderText("修改个人资料");
        UiUtil.styleDialog(dialog);

        TextField nicknameField = new TextField(UiSession.getNickname());
        TextField heightField = new TextField(formatNumber(UiSession.getHeight()));
        TextField weightField = new TextField(String.valueOf(UiSession.getWeight()));
        TextField ageField = new TextField(String.valueOf(UiSession.getAge()));
        TextField genderField = new TextField(UiSession.getGender());

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("昵称"), nicknameField);
        grid.addRow(1, new Label("身高（cm）"), heightField);
        grid.addRow(2, new Label("体重（kg）"), weightField);
        grid.addRow(3, new Label("年龄"), ageField);
        grid.addRow(4, new Label("性别"), genderField);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }

            try {
                String nickname = nicknameField.getText() == null ? "" : nicknameField.getText().trim();
                userService.updateNickname(UiSession.getUserId(), nickname);

                User currentUser = UiSession.getCurrentUser();
                if (currentUser != null) {
                    currentUser.setNickname(nickname);
                }

                UiSession.setHeight(Double.parseDouble(heightField.getText().trim()));
                UiSession.setWeight(Double.parseDouble(weightField.getText().trim()));
                UiSession.setAge(Integer.parseInt(ageField.getText().trim()));
                UiSession.setGender(genderField.getText().trim());

                refresh();
            } catch (NumberFormatException e) {
                showAlert("身高、体重、年龄请输入数字！");
            } catch (IllegalArgumentException e) {
                showAlert(e.getMessage());
            } catch (Exception e) {
                showAlert("保存失败，请检查数据库连接！");
                e.printStackTrace();
            }
        });
    }

    @FXML
    private void changePassword() {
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
                userService.changePassword(
                        UiSession.getUserId(),
                        oldField.getText(),
                        newField.getText()
                );
                showAlert("密码修改成功！");
            } catch (IllegalArgumentException e) {
                showAlert(e.getMessage());
            } catch (Exception e) {
                showAlert("修改失败，请检查数据库连接！");
                e.printStackTrace();
            }
        });
    }

    @FXML
    private void about() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("关于 FitLife");
        alert.setHeaderText("FitLife 1.0");
        alert.setContentText("大学生健身打卡与饮食记录管理系统\n记录 · 坚持 · 成长");
        UiUtil.styleDialog(alert);
        alert.showAndWait();
    }

    @FXML
    private void logout() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("退出登录");
        confirm.setHeaderText(null);
        confirm.setContentText("确定要退出登录吗？");
        UiUtil.styleDialog(confirm);
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            UiSession.setCurrentUser(null);
            FitLifeApplication.showLogin();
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
}
