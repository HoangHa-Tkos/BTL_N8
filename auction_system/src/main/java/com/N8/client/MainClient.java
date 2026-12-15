package com.N8.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.fxml.LoadException;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.util.Objects;

public class MainClient extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(
                getClass().getResource("/com/N8/views/loginview.fxml"), "Thiếu loginview.fxml"));
        Parent root;
        try {
            root = loader.load();
        } catch (LoadException e) {
            e.printStackTrace();
            throw e;
        }

        Scene scene = new Scene(root, 1150, 720);
        if (root.getStylesheets().isEmpty()) {
            var theme = getClass().getResource("/com/N8/views/theme.css");
            if (theme == null) {
                theme = getClass().getResource("/com/N8/css/theme.css");
            }
            scene.getStylesheets().add(Objects.requireNonNull(theme, "Thiếu theme.css").toExternalForm());
        }
        try (var icon = getClass().getResourceAsStream("/com/N8/views/images/LogoUET.png")) {
            primaryStage.getIcons().setAll(new Image(Objects.requireNonNull(icon, "Thiếu LogoUET.png")));
        }
        primaryStage.setTitle("8XBID - Hệ Thống Đấu Giá Trực Tuyến");
        primaryStage.setScene(scene);
        primaryStage.setResizable(true);
        primaryStage.setMinWidth(1000);
        primaryStage.setMinHeight(680);
        primaryStage.centerOnScreen();
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
