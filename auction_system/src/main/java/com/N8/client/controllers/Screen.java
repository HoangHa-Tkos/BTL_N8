package com.N8.client.controllers;

import com.N8.client.network.ClientSocket;
import com.N8.domain.result.AuctionResult;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

abstract class Screen {
    protected final ClientSocket socket = ClientSessionContext.socket;
    @FXML protected Parent root;
    @FXML protected Label feedback;
    @FXML private SidebarController sidebarController;
    private boolean loggingOut;

    void enter(Object selection) {}
    void leave() {}

    final void show(String name) {
        show(name, null);
    }

    final void show(String name, Object selection) {
        Scene scene = root.getScene();
        if (scene == null) return;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/N8/views/" + name + "view.fxml"));
            Parent page = loader.load();
            Screen next = loader.getController();
            leave();
            scene.setRoot(page);
            if (next.sidebarController != null) next.sidebarController.connect(next, name);
            next.watchWindow();
            next.enter(selection);
        } catch (IOException ex) {
            error("Không mở được màn hình " + name + ".");
            ex.printStackTrace();
        }
    }

    private void watchWindow() {
        if (root.getScene().getWindow() == null) return;
        root.getScene().getWindow().setOnHidden(event -> {
            leave();
            ClientSessionContext.network.execute(socket::closeConnection);
        });
    }

    final void logout() {
        loggingOut = true;
        run(() -> {
            try {
                if (socket.isConnected()) socket.sendLogout();
            } finally {
                socket.closeConnection();
            }
            return null;
        }, ignored -> endSession(), reason -> endSession());
    }

    private void endSession() {
        ClientSessionContext.logout();
        show("login");
    }

    final void run(Callable<?> work, Runnable done) {
        run(work, ignored -> done.run());
    }

    final <T> void run(Callable<T> work, Consumer<T> done) {
        run(work, done, this::error);
    }

    final <T> void run(Callable<T> work, Consumer<T> done, Consumer<String> failure) {
        if (root.isDisabled()) return;
        root.setDisable(true);
        message("Đang xử lý…");
        async(work, result -> {
            root.setDisable(false);
            message("");
            done.accept(result);
        }, reason -> {
            root.setDisable(false);
            failure.accept(reason);
        });
    }

    final <T> void async(Callable<T> work, Consumer<T> done, Consumer<String> failure) {
        ClientSessionContext.network.execute(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> {
                    if (root.getScene() == null) return;
                    try {
                        done.accept(result);
                    } catch (Throwable t) {
                        t.printStackTrace();
                        failure.accept("Không thể xử lý phản hồi của máy chủ. Vui lòng thử lại.");
                    }
                });
            } catch (Throwable t) {
                boolean timeout = t instanceof SocketTimeoutException;
                if (t instanceof IOException && !timeout) socket.closeConnection();
                String reason = failureMessage(t);
                Platform.runLater(() -> {
                    if (root.getScene() == null) return;
                    if (timeout && ClientSessionContext.user() == null) socket.closeConnection();
                    if (!timeout && !loggingOut && ClientSessionContext.user() != null
                            && (!socket.isConnected() || isSessionExpired(t))) {
                        ClientSessionContext.logout();
                        socket.closeConnection();
                        show("login", reason);
                        return;
                    }
                    failure.accept(reason);
                });
            }
        });
    }

    private static boolean isSessionExpired(Throwable t) {
        return t instanceof ServerFeedback && "You must login first".equals(t.getMessage());
    }

    private static final class ServerFeedback extends IllegalStateException {
        ServerFeedback(String message) {
            super(message);
        }
    }

    private static String failureMessage(Throwable t) {
        if (t instanceof ServerFeedback && t.getMessage() != null && !t.getMessage().isBlank()) {
            return t.getMessage();
        }
        if (t instanceof SocketTimeoutException) {
            return "Máy chủ phản hồi quá chậm. Vui lòng kiểm tra kết quả trước khi thử lại.";
        }
        t.printStackTrace();
        if (t instanceof ConnectException) {
            return "Không thể kết nối đến máy chủ. Vui lòng thử lại sau.";
        }
        if (t instanceof IOException) {
            return "Mất kết nối máy chủ. Vui lòng kiểm tra kết nối và thử lại.";
        }
        return "Không thể thực hiện yêu cầu. Vui lòng thử lại.";
    }

    static AuctionResult requireSuccess(AuctionResult result) {
        if (result == null) throw new ServerFeedback("Không nhận được phản hồi từ máy chủ. Vui lòng thử lại.");
        if (!result.isSuccess()) throw new ServerFeedback(result.getMessage());
        return result;
    }

    static <T> T data(AuctionResult result, Class<T> type) {
        Object value = requireSuccess(result).getData();
        if (!type.isInstance(value)) throw new ServerFeedback("Máy chủ trả về dữ liệu không hợp lệ.");
        return type.cast(value);
    }

    static <T> List<T> list(AuctionResult result, Class<T> type) {
        List<?> values = data(result, List.class);
        if (values.stream().anyMatch(value -> !type.isInstance(value))) {
            throw new ServerFeedback("Máy chủ trả về danh sách không hợp lệ.");
        }
        return values.stream().map(type::cast).toList();
    }

    final void message(String text) {
        feedback.setText(text);
        feedback.setStyle("");
        Ui.visible(feedback, text != null && !text.isBlank());
    }

    final void error(String text) {
        message(text == null || text.isBlank() ? "Không thể thực hiện yêu cầu." : text);
        feedback.setStyle("-fx-text-fill: #b42318;");
    }
}
