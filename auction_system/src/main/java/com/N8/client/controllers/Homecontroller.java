package com.N8.client.controllers;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.enums.AuctionStatus;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.time.LocalDateTime;
import java.util.*;

public class Homecontroller extends Screen {
    @FXML private GridPane grid;
    @FXML private TextField search;
    @FXML private Label empty;
    private List<Auction> running = List.of();
    private final Map<Auction, Label> clocks = new HashMap<>();
    private final Timeline timer = new Timeline(new KeyFrame(Duration.seconds(1), event -> tick()));

    @FXML private void initialize() {
        search.textProperty().addListener((observable, old, value) -> render());
        Ui.setupGrid(grid);
    }

    @Override void enter(Object selection) {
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
            if (auction.getItem().getName().toLowerCase(Locale.ROOT).contains(query)
                    || auction.getSeller().getUserName().toLowerCase(Locale.ROOT).contains(query)) {
                grid.getChildren().add(card(auction));
            }
        }
        Ui.arrange(grid);
        Ui.visible(empty, grid.getChildren().isEmpty());
    }

    private VBox card(Auction auction) {
        Label clock = Ui.label(Ui.remaining(auction.getEndTime()), "clock");
        clocks.put(auction, clock);
        Runnable open = () -> show("auctionroom", auction);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox summary = new HBox(6, Ui.label("Giá hiện tại", "muted"), spacer, clock);
        summary.setAlignment(Pos.CENTER_LEFT);
        VBox card = Ui.card(auction.getItem(), open,
                Ui.label("Người bán: " + auction.getSeller().getUserName(), "muted"),
                new Separator(), summary, Ui.label(Ui.money(auction.getCurrentPrice()), "price"));
        return card;
    }

    @Override void leave() {
        timer.stop();
    }
}
