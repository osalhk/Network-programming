package com.niochat.client;

// Owner: Member 2, Login Dialog | Lecture topic: Graphical User Interfaces & Interactive Network Setup
import com.niochat.common.Config;
import com.niochat.security.SecureLoginClient;
import com.niochat.udp.DiscoveryClient;
import com.niochat.udp.ServerInfo;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

public class LoginDialog extends JDialog {
    private final JTextField hostField = new JTextField("127.0.0.1", 15);
    private final JTextField usernameField = new JTextField(15);
    private final JPasswordField passwordField = new JPasswordField(15);
    private final JCheckBox registerCheckBox = new JCheckBox("Register new account");
    private final JLabel statusLabel = new JLabel("Enter your credentials or find a server");
    private final JButton findServerBtn = new JButton("Find Server (UDP)");
    private final JButton loginBtn = new JButton("Login");
    private final JButton cancelBtn = new JButton("Cancel");

    private ServerInfo serverInfo;
    private String authenticatedToken;
    private String authenticatedUser;
    private boolean succeeded = false;

    public LoginDialog(Frame parent) {
        super(parent, "NIO Chat - Authentication", true);
        setLayout(new BorderLayout());

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(new EmptyBorder(15, 15, 15, 15));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 5, 5, 5);

        // Host row
        gbc.gridx = 0; gbc.gridy = 0;
        panel.add(new JLabel("Server Host:"), gbc);
        gbc.gridx = 1;
        panel.add(hostField, gbc);
        gbc.gridx = 2;
        panel.add(findServerBtn, gbc);

        // Username row
        gbc.gridx = 0; gbc.gridy = 1;
        panel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        panel.add(usernameField, gbc);

        // Password row
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 1;
        panel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        panel.add(passwordField, gbc);

        // Register check
        gbc.gridx = 1; gbc.gridy = 3; gbc.gridwidth = 2;
        panel.add(registerCheckBox, gbc);

        // Status row
        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 3;
        statusLabel.setForeground(Color.BLUE);
        panel.add(statusLabel, gbc);

        add(panel, BorderLayout.CENTER);

        // Buttons
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.add(loginBtn);
        buttonPanel.add(cancelBtn);
        add(buttonPanel, BorderLayout.SOUTH);

        // Actions
        findServerBtn.addActionListener(e -> performDiscovery());
        loginBtn.addActionListener(e -> performLogin());
        cancelBtn.addActionListener(e -> dispose());
        registerCheckBox.addActionListener(e -> {
            loginBtn.setText(registerCheckBox.isSelected() ? "Register & Login" : "Login");
        });

        pack();
        setLocationRelativeTo(parent);
        setResizable(false);

        // Try automatic UDP discovery on startup
        SwingUtilities.invokeLater(this::performDiscovery);
    }

    private void performDiscovery() {
        statusLabel.setText("Scanning network via UDP discovery...");
        statusLabel.setForeground(Color.BLUE);
        findServerBtn.setEnabled(false);

        new Thread(() -> {
            int udpPort = Config.getInt("udp.port", 5002);
            ServerInfo found = DiscoveryClient.discoverServer(udpPort);
            SwingUtilities.invokeLater(() -> {
                findServerBtn.setEnabled(true);
                if (found != null) {
                    this.serverInfo = found;
                    hostField.setText(found.getHost());
                    statusLabel.setText("Found: " + found.getServerName() + " (" + found.getHost() + ")");
                    statusLabel.setForeground(new Color(0, 128, 0));
                } else {
                    statusLabel.setText("No server discovered automatically. Type IP manually.");
                    statusLabel.setForeground(Color.DARK_GRAY);
                }
            });
        }, "discovery-thread").start();
    }

    private void performLogin() {
        String host = hostField.getText().trim();
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());
        boolean isRegister = registerCheckBox.isSelected();

        if (host.isEmpty() || username.isEmpty() || password.isEmpty()) {
            statusLabel.setText("Please fill all fields.");
            statusLabel.setForeground(Color.RED);
            return;
        }

        loginBtn.setEnabled(false);
        statusLabel.setText("Connecting securely via TLS...");
        statusLabel.setForeground(Color.BLUE);

        new Thread(() -> {
            try {
                int loginPort = (serverInfo != null) ? serverInfo.getLoginPort() : Config.getInt("login.port", 5001);
                SecureLoginClient loginClient = new SecureLoginClient(host, loginPort);
                String token;
                if (isRegister) {
                    token = loginClient.register(username, password);
                } else {
                    token = loginClient.login(username, password);
                }

                SwingUtilities.invokeLater(() -> {
                    this.authenticatedToken = token;
                    this.authenticatedUser = username;
                    this.succeeded = true;
                    dispose();
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    loginBtn.setEnabled(true);
                    statusLabel.setText(ex.getMessage());
                    statusLabel.setForeground(Color.RED);
                });
            }
        }, "login-worker").start();
    }

    public boolean isSucceeded() {
        return succeeded;
    }

    public String getHost() {
        return hostField.getText().trim();
    }

    public ServerInfo getServerInfo() {
        return serverInfo;
    }

    public String getAuthenticatedToken() {
        return authenticatedToken;
    }

    public String getAuthenticatedUser() {
        return authenticatedUser;
    }
}
