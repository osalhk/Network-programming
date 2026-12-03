package com.niochat.client.controller;

// Owner: Member 2, MVC Controller - join-room dialog | Lecture topic: Input Validation in Dialogs
import com.niochat.client.model.AccountRules;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.TextField;

/** Controller for {@code JoinRoomDialog.fxml}: the Join button is enabled only for valid room names. */
public class JoinRoomController {
    @FXML private DialogPane pane;
    @FXML private TextField roomField;
    @FXML private ButtonType joinType;

    @FXML
    private void initialize() {
        pane.lookupButton(joinType).disableProperty().bind(Bindings.createBooleanBinding(
                () -> !AccountRules.roomNameOk(roomField.getText().trim()), roomField.textProperty()));
        Platform.runLater(roomField::requestFocus);
    }

    public DialogPane getPane() {
        return pane;
    }

    /** Dialog result converter: the room name if "Join room" was pressed, otherwise null. */
    public String resultFor(ButtonType pressed) {
        return pressed == joinType ? roomField.getText().trim() : null;
    }
}
