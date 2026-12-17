package com.N8.client.controllers;

import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.User;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class AccountController extends Screen {
    @FXML private Label initials, name, role, email, phone, address, dob;
    @FXML private VBox autoPanel;
    @FXML private ToggleButton enabled;
    @FXML private TextField limit;

    @Override void enter(Object selection) {
        User user = ClientSessionContext.user();
        String displayName = Ui.displayName(user);
        name.setText(displayName);
        initials.setText(displayName.substring(0, 1).toUpperCase(Locale.ROOT));
        email.setText(user.getEmail());
        phone.setText(user.getPhoneNumber());
        address.setText(user.getAddress());
        role.setText(ClientSessionContext.role());
        if (user.getBirthDate() != null) {
            dob.setText(user.getBirthDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        }
        if (user instanceof Bidder bidder) {
            Ui.visible(autoPanel, true);
            enabled.textProperty().bind(Bindings.when(enabled.selectedProperty()).then("ON").otherwise("OFF"));
            enabled.setSelected(bidder.getIsBidAuto());
            Ui.numeric(limit);
            limit.setText(String.valueOf(bidder.getMaxBidLimit()));
            limit.disableProperty().bind(enabled.selectedProperty().not());
        }
    }

    @FXML private void save() {
        if (!(ClientSessionContext.user() instanceof Bidder bidder)) return;
        boolean active = enabled.isSelected();
        long max = active ? Ui.amount(limit) : bidder.getMaxBidLimit();
        if (active && max <= 0) {
            error("Mức giá tối đa phải là số nguyên dương hợp lệ.");
            return;
        }
        run(() -> requireSuccess(socket.sendUpdateAutoBidSetting(active, max)), result -> {
            if (active) bidder.enableAutoBid(max);
            else bidder.disableAutoBid();
            limit.setText(String.valueOf(bidder.getMaxBidLimit()));
            message(result.getMessage());
        });
    }
}
