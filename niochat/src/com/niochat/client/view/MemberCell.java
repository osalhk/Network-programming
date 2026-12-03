package com.niochat.client.view;

// Owner: Member 2, MVC View - online member row | Lecture topic: Custom ListView Cells
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

/** Online-members row for a presence entry "user@host": avatar, name, YOU tag and host. */
public class MemberCell extends ListCell<String> {
    private final String me;

    public MemberCell(String me) {
        this.me = me;
    }

    @Override
    protected void updateItem(String entry, boolean empty) {
        super.updateItem(entry, empty);
        setText(null);
        setTooltip(null);
        if (empty || entry == null) {
            setGraphic(null);
            return;
        }
        int at = entry.indexOf('@');
        String user = at > 0 ? entry.substring(0, at) : entry;
        String host = at > 0 ? entry.substring(at + 1) : "";

        StackPane avatar = UiKit.avatarWithStatus(user, 32, new Circle(5));
        Label name = new Label(user);
        name.getStyleClass().add("member-name");
        HBox nameRow = new HBox(6, name);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        if (user.equals(me)) {
            Label you = new Label("YOU");
            you.getStyleClass().add("you-tag");
            nameRow.getChildren().add(you);
        }
        VBox text = new VBox(1, nameRow);
        if (!host.isEmpty()) {
            Label h = new Label(host);
            h.getStyleClass().add("member-host");
            h.setMaxWidth(140);
            text.getChildren().add(h);
            setTooltip(new Tooltip(entry));
        }
        HBox box = new HBox(avatar, text);
        box.getStyleClass().add("member-item");
        setGraphic(box);
    }
}
