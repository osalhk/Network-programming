package com.niochat.client;

// Owner: Member 2, Client Entrypoint | Lecture topic: JavaFX Application Initialization & UI Flow
import javafx.application.Application;

/**
 * Plain launcher class. Keeping {@code main} outside the {@link Application} subclass lets the
 * client start from an IDE or a classpath-only launch without the "JavaFX runtime components
 * are missing" error.
 */
public class ClientMain {
    public static void main(String[] args) {
        Application.launch(NioChatApp.class, args);
    }
}
