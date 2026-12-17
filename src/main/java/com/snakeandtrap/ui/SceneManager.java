package com.snakeandtrap.ui;

import com.snakeandtrap.model.GameState;
import com.snakeandtrap.network.ConnectionManager;
import com.snakeandtrap.network.NetworkMessage;
import com.snakeandtrap.room.Room;
import com.snakeandtrap.util.Constants;
import com.snakeandtrap.util.GameSettings;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.Optional;

/**
 * Single-Stage Scene Manager switching views without opening duplicate windows.
 * Synchronizes screen navigation with authoritative Server messages (Lobby -> Card Selection -> Game -> Victory).
 */
public final class SceneManager {

    private static final SceneManager INSTANCE = new SceneManager();

    private Stage stage;
    private Scene mainScene;
    private StackPane rootContainer;
    private StackPane contentLayer;
    private StackPane toastLayer;

    // Active screen references for live real-time updates
    private LobbyScreen activeLobbyScreen;
    private CardSelectionScreen activeCardSelectionScreen;
    private GameScreen activeGameScreen;
    private VictoryScreen activeVictoryScreen;
    private JoinRoomScreen activeJoinRoomScreen;

    private SceneManager() {}

    public static SceneManager getInstance() {
        return INSTANCE;
    }

    public void initialize(Stage primaryStage) {
        this.stage = primaryStage;
        this.contentLayer = new StackPane();
        this.toastLayer = new StackPane();
        this.toastLayer.setPickOnBounds(false);
        this.toastLayer.setAlignment(Pos.TOP_CENTER);

        this.rootContainer = new StackPane(contentLayer, toastLayer);

        GameSettings settings = GameSettings.getInstance();
        this.mainScene = new Scene(rootContainer, settings.getScreenWidth(), settings.getScreenHeight());
        String css = getClass().getResource("/styles/fantasy-theme.css").toExternalForm();
        this.mainScene.getStylesheets().add(css);

        stage.setTitle(Constants.GAME_TITLE + " — เกมกระดานงูและกับดักแฟนตาซี");
        stage.setScene(mainScene);
        stage.setMinWidth(1024);
        stage.setMinHeight(680);
        stage.centerOnScreen();
        stage.show();

        // Wire global authoritative network event routing
        ConnectionManager cm = ConnectionManager.getInstance();
        cm.addMessageListener(msg -> Platform.runLater(() -> handleNetworkMessage(msg)));
        cm.addDisconnectListener(reason -> Platform.runLater(() -> handleDisconnect(reason)));
    }

    private void handleNetworkMessage(NetworkMessage msg) {
        if (msg == null || msg.getType() == null) return;

        switch (msg.getType()) {
            case ERROR -> showToast(msg.getMessage(), true);
            case INFO -> showToast(msg.getMessage(), false);
            case PLAYER_DISCONNECTED -> showToast(msg.getMessage(), true);
            case PLAYER_RECONNECTED -> showToast(msg.getMessage(), false);

            case ROOM_LIST -> {
                if (activeJoinRoomScreen != null && msg.getRooms() != null) {
                    activeJoinRoomScreen.updatePublicRooms(msg.getRooms());
                }
            }

            case ROOM_UPDATE -> {
                Room room = msg.getRoom();
                if (room == null) return;
                if (!room.isInGame()) {
                    if (activeLobbyScreen == null) {
                        showLobbyScreen(room);
                    } else {
                        activeLobbyScreen.updateRoom(room);
                    }
                }
            }

            case GAME_STATE -> {
                GameState state = msg.getGameState();
                if (state == null) return;
                if (state.getLastSoundCue() != null) {
                    SoundManager.playCue(state.getLastSoundCue());
                }
                switch (state.getPhase()) {
                    case CARD_SELECTION -> {
                        if (activeCardSelectionScreen == null) {
                            showCardSelectionScreen(state);
                        } else {
                            activeCardSelectionScreen.updateGameState(state);
                        }
                    }
                    case PLAYING -> {
                        if (activeGameScreen == null) {
                            showGameScreen(state);
                        } else {
                            activeGameScreen.updateGameState(state);
                        }
                    }
                    case FINISHED -> {
                        if (activeVictoryScreen == null) {
                            showVictoryScreen(state);
                        } else {
                            activeVictoryScreen.updateGameState(state);
                        }
                    }
                    case LOBBY -> {
                        Room r = ConnectionManager.getInstance().getCurrentRoom();
                        if (r != null) showLobbyScreen(r);
                    }
                }
            }
            default -> {}
        }
    }

    private void handleDisconnect(String reason) {
        boolean wasInMatch = activeGameScreen != null || activeCardSelectionScreen != null;
        if (!wasInMatch && activeLobbyScreen == null) {
            return;
        }

        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("ขาดการเชื่อมต่อ");
        alert.setHeaderText("การเชื่อมต่อกับเซิร์ฟเวอร์ SNAKE & TRAP ถูกตัดขาด");
        alert.setContentText(reason + "\n\nคุณต้องการเชื่อมต่อกลับเข้าเกมอีกครั้งหรือไม่?");

        ButtonType reconnectBtn = new ButtonType("เชื่อมต่อใหม่");
        ButtonType mainMenuBtn = new ButtonType("กลับหน้าหลัก");
        alert.getButtonTypes().setAll(reconnectBtn, mainMenuBtn);

        Optional<ButtonType> choice = alert.showAndWait();
        if (choice.isPresent() && choice.get() == reconnectBtn) {
            try {
                ConnectionManager.getInstance().attemptReconnect();
                showToast("กำลังเชื่อมต่อกลับเข้าสู่ห้องเกม...", false);
            } catch (Exception e) {
                showToast("เชื่อมต่อใหม่ไม่สำเร็จ: " + e.getMessage(), true);
                ConnectionManager.getInstance().shutdownAll();
                showMainMenu();
            }
        } else {
            ConnectionManager.getInstance().shutdownAll();
            showMainMenu();
        }
    }

    private void clearActiveScreens() {
        if (activeGameScreen != null) {
            activeGameScreen.cleanup();
        }
        activeLobbyScreen = null;
        activeCardSelectionScreen = null;
        activeGameScreen = null;
        activeVictoryScreen = null;
        activeJoinRoomScreen = null;
    }

    private void setView(Parent view) {
        contentLayer.getChildren().setAll(view);
        if (GameSettings.getInstance().isAnimationsEnabled()) {
            FadeTransition ft = new FadeTransition(Duration.millis(200), view);
            ft.setFromValue(0.15);
            ft.setToValue(1.0);
            ft.play();
        }
    }

    public void showMainMenu() {
        clearActiveScreens();
        setView(new MainMenu().getRoot());
    }

    public void showMultiplayerMenu() {
        clearActiveScreens();
        setView(new MultiplayerMenu().getRoot());
    }

    public void showCreateRoomScreen() {
        clearActiveScreens();
        setView(new CreateRoomScreen().getRoot());
    }

    public void showJoinRoomScreen() {
        clearActiveScreens();
        activeJoinRoomScreen = new JoinRoomScreen();
        setView(activeJoinRoomScreen.getRoot());
    }

    public void showLobbyScreen(Room room) {
        clearActiveScreens();
        activeLobbyScreen = new LobbyScreen(room);
        setView(activeLobbyScreen.getRoot());
    }

    public void showCardSelectionScreen(GameState state) {
        clearActiveScreens();
        activeCardSelectionScreen = new CardSelectionScreen(state);
        setView(activeCardSelectionScreen.getRoot());
    }

    public void showGameScreen(GameState state) {
        clearActiveScreens();
        activeGameScreen = new GameScreen(state);
        setView(activeGameScreen.getRoot());
    }

    public void showVictoryScreen(GameState state) {
        clearActiveScreens();
        activeVictoryScreen = new VictoryScreen(state);
        setView(activeVictoryScreen.getRoot());
    }

    public void showSettingsScreen() {
        clearActiveScreens();
        setView(new SettingsScreen().getRoot());
    }

    public void showHowToPlayScreen() {
        clearActiveScreens();
        setView(new HowToPlayScreen().getRoot());
    }

    public void applyResolution(int width, int height) {
        if (stage != null) {
            stage.setWidth(width);
            stage.setHeight(height);
            stage.centerOnScreen();
        }
    }

    /**
     * Adds smooth Fantasy Hover Scale Animation to any button.
     */
    public static void addHoverAnimation(Button btn) {
        btn.setOnMouseEntered(e -> {
            if (!GameSettings.getInstance().isAnimationsEnabled() || btn.isDisabled()) return;
            ScaleTransition st = new ScaleTransition(Duration.millis(110), btn);
            st.setToX(1.04);
            st.setToY(1.04);
            st.play();
        });
        btn.setOnMouseExited(e -> {
            ScaleTransition st = new ScaleTransition(Duration.millis(110), btn);
            st.setToX(1.0);
            st.setToY(1.0);
            st.play();
        });
    }

    /**
     * Displays a sleek floating notification toast at the top of the window.
     */
    public void showToast(String message, boolean isError) {
        if (message == null || message.isBlank()) return;
        Label toast = new Label(message);
        toast.setWrapText(true);
        toast.setMaxWidth(600);
        toast.setStyle(isError
                ? "-fx-background-color: rgba(185, 28, 28, 0.94); -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 10 22; -fx-background-radius: 22; -fx-border-color: #FCA5A5; -fx-border-radius: 22;"
                : "-fx-background-color: rgba(23, 36, 58, 0.95); -fx-text-fill: #F5C542; -fx-font-weight: bold; -fx-font-size: 14px; -fx-padding: 10 22; -fx-background-radius: 22; -fx-border-color: #F5C542; -fx-border-radius: 22;");
        StackPane.setMargin(toast, new javafx.geometry.Insets(18, 0, 0, 0));
        toastLayer.getChildren().setAll(toast);

        PauseTransition pause = new PauseTransition(Duration.seconds(3.2));
        pause.setOnFinished(e -> toastLayer.getChildren().remove(toast));
        pause.play();
    }

    public Stage getStage() {
        return stage;
    }

    public void showModalOverlay(Node overlay) {
        if (overlay != null && !rootContainer.getChildren().contains(overlay)) {
            rootContainer.getChildren().add(overlay);
        }
    }

    public void closeModalOverlay(Node overlay) {
        if (overlay != null) {
            rootContainer.getChildren().remove(overlay);
        }
    }
}
