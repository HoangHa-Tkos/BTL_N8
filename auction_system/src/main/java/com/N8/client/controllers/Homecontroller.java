package com.N8.client.controllers;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.enums.AuctionStatus;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.util.*;

public class Homecontroller extends Screen {
    @FXML private FlowPane grid;
    @FXML private TextField search;
    @FXML private Label empty;
    private List<Auction> running = List.of();
    private final Map<Auction, Label> clocks = new HashMap<>();
    private final Timeline timer = new Timeline(new KeyFrame(Duration.seconds(1), event -> tick()));

    @Override void enter(Object selection) {
        search.textProperty().addListener((observable, old, value) -> render());
        grid.widthProperty().addListener((observable, old, value) -> resize());
        timer.setCycleCount(Timeline.INDEFINITE);
        timer.play();
        refresh();
    }

    @FXML private void refresh() {
        Ui.visible(empty, false);
        run(() -> list(socket.getAuctions(), Auction.class), auctions -> {
            running = auctions.stream()
                    .filter(a -> a.getEndTime().isAfter(LocalDateTime.now()))
                    .filter(a -> a.getStatus() == AuctionStatus.RUNNING).toList();
            render();
        });
    }

    private void tick() {
        LocalDateTime now = LocalDateTime.now();
        if (running.stream().anyMatch(a -> !a.getEndTime().isAfter(now))) {
            running = running.stream().filter(a -> a.getEndTime().isAfter(now)).toList();
            render();
        }
        clocks.forEach((auction, label) -> label.setText(Ui.remaining(auction.getEndTime())));
    }

    private void render() {
        grid.getChildren().clear();
        clocks.clear();
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        for (Auction auction : running) {
            if (auction.getItem().getName().toLowerCase(Locale.ROOT).contains(query)) {
                grid.getChildren().add(card(auction));
            }
        }
        resize();
        Ui.visible(empty, grid.getChildren().isEmpty());
    }

    private void resize() {
        double width = grid.getWidth();
        int columns = width >= 840 ? 3 : width >= 540 ? 2 : 1;
        double cardWidth = Math.floor((width - grid.getHgap() * (columns - 1)) / columns);
        grid.getChildren().forEach(card -> ((Region) card).setPrefWidth(Math.max(220, cardWidth)));
    }

    private Button card(Auction auction) {
        StackPane image = new StackPane();
        image.getStyleClass().add("photo");
        image.setMinSize(0, 174);
        image.setPrefSize(240, 174);
        image.setMaxHeight(174);
        Ui.photo(image, auction.getItem());
        Label clock = Ui.label(Ui.remaining(auction.getEndTime()), "clock");
        clocks.put(auction, clock);
        Label title = Ui.label(auction.getItem().getName(), "heading");
        title.setWrapText(true);
        title.setMinHeight(50);
        title.setMaxHeight(50);
        Label seller = Ui.label("Người bán: " + auction.getSeller().getUserName(), "muted");
        VBox info = new VBox(7, title, seller, new Separator(), Ui.label("Giá hiện tại", "muted"),
                Ui.label(Ui.money(auction.getCurrentPrice()), "price"), clock);
        info.getStyleClass().add("card-info");
        VBox body = new VBox(image, info);
        Button card = Ui.button("", "auction-card", () -> show("auctionroom", auction));
        card.setGraphic(body);
        card.setAccessibleText("Xem phiên " + title.getText());
        card.setMinWidth(0);
        card.maxWidthProperty().bind(card.prefWidthProperty());
        body.setMinWidth(0);
        body.prefWidthProperty().bind(card.prefWidthProperty().subtract(2));
        return card;
    }

    @Override void leave() {
        timer.stop();
    }
}
