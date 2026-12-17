package com.N8.client.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import java.util.List;

public class SidebarController {
    @FXML private Label username, role;
    @FXML private Button home, pendingitems, myitems, wallet, account, admin, logout;

    void connect(Screen screen, String page) {
        username.setText(ClientSessionContext.user().getUserName());
        role.setText(ClientSessionContext.role());
        Ui.visible(pendingitems, !ClientSessionContext.isAdmin());
        pendingitems.setDisable(!ClientSessionContext.isBidder());
        Ui.visible(myitems, !ClientSessionContext.isAdmin());
        Ui.visible(wallet, !ClientSessionContext.isAdmin());
        Ui.visible(admin, ClientSessionContext.isAdmin());
        for (Button button : List.of(home, pendingitems, myitems, wallet, account, admin)) {
            String target = button.getId();
            if (target.equals(page) || (target.equals("myitems") && page.equals("createauction"))) {
                button.getStyleClass().add("selected");
            }
            button.setOnAction(event -> screen.show(target));
        }
        logout.setOnAction(event -> screen.logout());
    }
}
