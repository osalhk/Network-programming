package com.niochat.client;

// Owner: Member 2, Client Entrypoint | Lecture topic: Swing Application Initialization & UI Flow
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class ClientMain {
    public static void main(String[] args) {
        // Set native system look and feel for a clean modern interface
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        SwingUtilities.invokeLater(() -> {
            LoginDialog loginDialog = new LoginDialog(null);
            loginDialog.setVisible(true);

            if (loginDialog.isSucceeded()) {
                String host = loginDialog.getHost();
                String username = loginDialog.getAuthenticatedUser();
                String token = loginDialog.getAuthenticatedToken();

                ChatWindow chatWindow = new ChatWindow(host, loginDialog.getServerInfo(), username, token);
                chatWindow.setVisible(true);
            } else {
                System.exit(0);
            }
        });
    }
}
