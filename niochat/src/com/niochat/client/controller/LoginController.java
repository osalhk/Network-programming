package com.niochat.client.controller;

// Owner: Member 2, MVC Controller - login screen | Lecture topic: Handling UI Events & Asynchronous Network Results
import com.niochat.client.model.AccountRules;
import com.niochat.client.model.AuthModel;
import com.niochat.client.model.Session;
import com.niochat.client.view.UiKit;
import com.niochat.udp.ServerInfo;
import java.util.function.Consumer;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.util.Duration;

/**
 * Controller for {@code LoginView.fxml}. Reacts to user input, validates it with
 * {@link AccountRules}, and asks {@link AuthModel} to discover servers and log in.
 * The model calls back on the JavaFX Application Thread, so results can update the view directly.
 */
public class LoginController {

    // ---- injected from LoginView.fxml
    @FXML private HBox shell;
    @FXML private VBox hero;
    @FXML private VBox heroFeatures;
    @FXML private VBox heroSteps;
    @FXML private VBox form;
    @FXML private VBox heading;
    @FXML private ToggleGroup modeGroup;
    @FXML private ToggleButton signInTab;
    @FXML private ToggleButton registerTab;
    @FXML private Label title;
    @FXML private Label subtitle;
    @FXML private TextField hostField;
    @FXML private Button discoverBtn;
    @FXML private HBox discoveryChip;
    @FXML private Region discoveryDot;
    @FXML private Label discoveryLabel;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmField;
    @FXML private VBox usernameRules;
    @FXML private VBox passwordRules;
    @FXML private VBox confirmSection;
    @FXML private HBox ruleUserLen;
    @FXML private HBox ruleUserChars;
    @FXML private HBox rulePassLen;
    @FXML private HBox ruleMatch;
    @FXML private Label errorLabel;
    @FXML private Button submitBtn;
    @FXML private ProgressIndicator spinner;
    @FXML private Label switchPrompt;
    @FXML private Hyperlink switchLink;
    @FXML private HBox securedRow;

    private AuthModel authModel;
    private Consumer<Session> onLoggedIn;
    private ServerInfo serverInfo;
    private boolean busy;

    /** Called by FXMLLoader after the @FXML fields are injected. */
    @FXML
    private void initialize() {
        // Clicking anywhere on an input group focuses its text field
        for (Node group : form.lookupAll(".input-group")) {
            if (group instanceof HBox box) {
                box.getChildren().stream().filter(n -> n instanceof TextField).findFirst()
                        .ifPresent(field -> box.setOnMouseClicked(e -> field.requestFocus()));
            }
        }

        modeGroup.selectedToggleProperty().addListener((obs, old, sel) -> {
            if (sel == null) { // keep one tab selected
                old.setSelected(true);
                return;
            }
            updateMode();
        });

        hostField.textProperty().addListener((o, a, b) -> {
            // A manually typed host invalidates the ports learned through discovery
            if (serverInfo != null && !b.trim().equals(serverInfo.getHost())) {
                serverInfo = null;
                setDiscoveryState("Using manual address", "warn");
            }
        });

        usernameField.textProperty().addListener((o, a, b) -> refreshRules());
        passwordField.textProperty().addListener((o, a, b) -> refreshRules());
        confirmField.textProperty().addListener((o, a, b) -> refreshRules());

        // Clip the hero decoration: rounded on the left (card corners), square on the right
        hero.layoutBoundsProperty().addListener((obs, old, b) -> {
            Rectangle rounded = new Rectangle(b.getWidth() + 40, b.getHeight());
            rounded.setArcWidth(44);
            rounded.setArcHeight(44);
            hero.setClip(Shape.intersect(rounded, new Rectangle(b.getWidth(), b.getHeight())));
        });

        applyModeVisibility();
        refreshRules();
        UiKit.fadeSlideIn(shell, 24, 520);
        Platform.runLater(usernameField::requestFocus);
    }

    /** Supplies the model and the navigation callback; starts UDP discovery right away. */
    public void init(AuthModel authModel, Consumer<Session> onLoggedIn) {
        this.authModel = authModel;
        this.onLoggedIn = onLoggedIn;
        Platform.runLater(this::onDiscover);
    }

    // =====================================================================
    // Event handlers (wired in FXML)
    // =====================================================================

    @FXML
    private void onDiscover() {
        setDiscoveryState("Scanning the network via UDP broadcast…", "");
        discoverBtn.setDisable(true);
        RotateTransition spin = new RotateTransition(Duration.millis(900), discoverBtn.getGraphic());
        spin.setByAngle(360);
        spin.setCycleCount(RotateTransition.INDEFINITE);
        spin.setInterpolator(Interpolator.LINEAR);
        spin.play();

        authModel.discover(found -> {
            spin.stop();
            discoverBtn.getGraphic().setRotate(0);
            discoverBtn.setDisable(false);
            if (found != null) {
                hostField.setText(found.getHost());
                serverInfo = found; // after setText so the host listener doesn't clear it
                setDiscoveryState("Found " + found.getServerName() + " at " + found.getHost(), "ok");
            } else {
                setDiscoveryState("No server found automatically — enter its IP address", "warn");
            }
        });
    }

    @FXML
    private void onSwitchMode() {
        (isRegisterMode() ? signInTab : registerTab).setSelected(true);
    }

    @FXML
    private void onSubmit() {
        if (busy) return;
        String host = hostField.getText().trim();
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        boolean register = isRegisterMode();

        if (host.isEmpty() || username.isEmpty() || password.isEmpty()) {
            showError("Please fill in the server, username and password.");
            return;
        }
        if (register) {
            String problem = AccountRules.registrationProblem(username, password, confirmField.getText());
            if (problem != null) {
                showError(problem);
                return;
            }
        }
        hideError();
        setBusy(true);
        authModel.authenticate(host, serverInfo, username, password, register,
                session -> {
                    setBusy(false);
                    onLoggedIn.accept(session);
                },
                error -> {
                    setBusy(false);
                    showError(error);
                    passwordField.requestFocus();
                    passwordField.selectAll();
                });
    }

    // =====================================================================
    // View state
    // =====================================================================

    private boolean isRegisterMode() {
        return registerTab.isSelected();
    }

    private void updateMode() {
        boolean reg = isRegisterMode();
        title.setText(reg ? "Create your account" : "Welcome back");
        subtitle.setText(reg ? "Pick a username and password to join the server." : "Sign in to continue to your rooms.");
        submitBtn.setText(reg ? "Create account" : "Sign in");
        hideError();
        applyModeVisibility();
        fadeIn(heading, 220);
        fadeIn(reg ? heroSteps : heroFeatures, 260);
        if (reg) usernameField.requestFocus();
    }

    private static void fadeIn(Node node, int millis) {
        FadeTransition f = new FadeTransition(Duration.millis(millis), node);
        f.setFromValue(0.2);
        f.setToValue(1);
        f.play();
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    private void applyModeVisibility() {
        boolean reg = isRegisterMode();
        show(usernameRules, reg);
        show(passwordRules, reg);
        show(confirmSection, reg);
        // Save vertical space in register mode: the hero panel already explains the steps
        show(subtitle, !reg);
        show(securedRow, !reg);
        heroFeatures.setVisible(!reg);
        heroSteps.setVisible(reg);
        form.setStyle(reg ? "-fx-padding: 34 48 30 48;" : "");
        usernameField.setPromptText(reg ? "e.g. night_owl42" : "Your username");
        passwordField.setPromptText(reg ? "Choose a password" : "Your password");
        switchPrompt.setText(reg ? "Already have an account?" : "New here?");
        switchLink.setText(reg ? "Sign in" : "Create an account");
        if (!reg) confirmField.clear();
    }

    /** Live checklist: each rule turns green once it is met. */
    private void refreshRules() {
        String u = usernameField.getText().trim();
        String p = passwordField.getText();
        setRule(ruleUserLen, AccountRules.usernameLengthOk(u));
        setRule(ruleUserChars, AccountRules.usernameCharsOk(u));
        setRule(rulePassLen, AccountRules.passwordOk(p));
        setRule(ruleMatch, AccountRules.passwordsMatch(p, confirmField.getText()));
    }

    private static void setRule(HBox rule, boolean ok) {
        rule.getStyleClass().remove("ok");
        if (ok) rule.getStyleClass().add("ok");
    }

    private void setDiscoveryState(String text, String state) {
        discoveryLabel.setText(text);
        discoveryChip.getStyleClass().removeAll("ok", "warn");
        discoveryDot.getStyleClass().removeAll("ok", "warn", "bad");
        if (!state.isEmpty()) {
            discoveryChip.getStyleClass().add(state);
            discoveryDot.getStyleClass().add(state);
        }
    }

    private void showError(String message) {
        errorLabel.setText(message == null || message.isBlank() ? "Something went wrong." : message);
        show(errorLabel, true);
        UiKit.shake(shell);
    }

    private void hideError() {
        show(errorLabel, false);
    }

    private void setBusy(boolean value) {
        busy = value;
        show(spinner, value);
        for (Node n : new Node[]{submitBtn, hostField, usernameField, passwordField, confirmField,
                switchLink, signInTab, registerTab}) {
            n.setDisable(value);
        }
        if (value) {
            submitBtn.setText(isRegisterMode() ? "Creating account…" : "Signing in securely…");
        } else {
            submitBtn.setText(isRegisterMode() ? "Create account" : "Sign in");
        }
    }
}
