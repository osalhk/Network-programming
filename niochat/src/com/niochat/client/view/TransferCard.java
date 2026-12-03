package com.niochat.client.view;

// Owner: Member 2, MVC View - transfer progress card | Lecture topic: Property Binding to Background Progress
import com.niochat.client.model.FileTransfer;
import com.niochat.client.view.UiKit.Icons;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Compact header card bound to a {@link FileTransfer}'s progress. */
public class TransferCard extends HBox {
    private final FileTransfer transfer;

    public TransferCard(FileTransfer transfer) {
        this.transfer = transfer;
        Label name = new Label(transfer.getLabel());
        name.getStyleClass().add("transfer-name");
        name.setMaxWidth(170);
        Label pct = new Label();
        pct.getStyleClass().add("transfer-pct");
        pct.textProperty().bind(Bindings.format("%.0f%%", transfer.progressProperty().multiply(100)));
        ProgressBar bar = new ProgressBar();
        bar.setPrefWidth(170);
        bar.progressProperty().bind(transfer.progressProperty());

        getChildren().addAll(
                UiKit.icon(transfer.isUpload() ? Icons.UPLOAD : Icons.DOWNLOAD, 16, "icon-accent"),
                new VBox(5, new HBox(name, UiKit.hgrow(), pct), bar));
        getStyleClass().add("transfer-card");
    }

    public FileTransfer getTransfer() {
        return transfer;
    }
}
