package com.N8.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.Objects;

public class MainClient extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        // Nạp màn hình đầu tiên là loginview.fxml
        Parent root = FXMLLoader.load(
            Objects.requireNonNull(getClass().getResource("/com/N8/views/loginview.fxml"))
        );

        Scene scene = new Scene(root);
        primaryStage.setTitle("8BID PRESTIGE - Hệ Thống Đấu Giá Trực Tuyến");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(1000);
        primaryStage.setMinHeight(680);
        primaryStage.centerOnScreen();
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}