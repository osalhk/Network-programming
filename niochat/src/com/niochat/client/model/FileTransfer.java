package com.niochat.client.model;

// Owner: Member 2, MVC Model - running file transfer | Lecture topic: Background Transfers with Progress Reporting
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;

/** An upload or download in progress; the view shows one progress card per instance. */
public class FileTransfer {
    private final String label;
    private final boolean upload;
    private final DoubleProperty progress = new SimpleDoubleProperty(0);

    public FileTransfer(String label, boolean upload) {
        this.label = label;
        this.upload = upload;
    }

    public String getLabel() { return label; }
    public boolean isUpload() { return upload; }

    /** 0.0 - 1.0 */
    public ReadOnlyDoubleProperty progressProperty() { return progress; }

    void setPercent(int percent) {
        progress.set(percent / 100.0);
    }
}
