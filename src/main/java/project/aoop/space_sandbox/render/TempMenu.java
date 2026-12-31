package project.aoop.space_sandbox.render;

import javafx.application.Platform;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.TextInputDialog;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.entity.CelestialBody;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Star;
import project.aoop.space_sandbox.engine.PlatformerState;
import project.aoop.space_sandbox.input.InputHandler;
import project.aoop.space_sandbox.service.CombatService;
import project.aoop.space_sandbox.service.DifficultySettings;
import project.aoop.space_sandbox.service.GameSession;
import project.aoop.space_sandbox.service.ShipUpgradeService;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** TEMPORARY menu: New Game / Co-op (Host, Join). Mouse only. Replaced by the real menu later. */
@Component
public class TempMenu {

    private enum Screen { MAIN, COOP, OPTIONS, DEVELOPER, HOSTING, JOINING, PAUSE, PLAYER, SHIP, INVENTORY }
    private enum Action {
        NEW_GAME, COOP, OPTIONS, EASY, MEDIUM, HARD, HOST, JOIN, BACK, CANCEL, RESUME,
        MAIN_MENU, PLAYER, SHIP, INVENTORY, UPGRADES, DEVELOPER_MENU, DEVELOPER_MODE
    }

    private static final List<String> OPTION_CONTROLS_LEFT = List.of(
            "Mouse move — aim ship",
            "Left click — fire / charge laser",
            "Right click — lock / launch rockets",
            "Q — switch pulse / laser",
            "W / ↑ — thrust; W jumps on surface",
            "A/D, ←/→ — strafe; A/D move on surface",
            "S / ↓ — reverse; S crouches on surface",
            "Shift — boost",
            "Space — brake",
            "V — evasive drift");
    private static final List<String> OPTION_CONTROLS_RIGHT = List.of(
            "E — dash",
            "M — map; click planet to track",
            "Scroll wheel — zoom",
            "F — land at an unlocked planet gate",
            "I — take off after relay",
            "P — attack surface relay",
            "Enter — co-op chat",
            "Esc — pause / close map",
            "K — leave co-op session");

    private record Button(Action action, String label, double x, double y, double w, double h, boolean enabled) {
        boolean contains(double px, double py) {
            return enabled && px >= x && px <= x + w && py >= y && py <= y + h;
        }
    }

    private final GameSession  session;
    private final InputHandler input;
    private final DifficultySettings difficultySettings;
    private final ShipUpgradeService shipUpgrades;
    private final ShipUpgradeScreen upgradeScreen;
    private final CombatService combat;
    private final PlatformerState platformerState;

    private Screen  screen   = Screen.MAIN;
    private Screen  optionsReturnScreen = Screen.MAIN;
    private String  roomCode = "";
    private String  message  = "";
    private boolean error    = false;
    private boolean optionsForGame;
    private boolean developerMode;
    private boolean developerToolsOpen;
    private boolean developerNoDamage;
    private boolean developerNoEnemies;
    private boolean developerStorySuppressed;
    private boolean developerLevelIncreaseFlash;
    private boolean developerLevelDecreaseFlash;
    private boolean developerTeleportExpanded;
    private String selectedTeleportPlanet = "";

    public TempMenu(GameSession session, InputHandler input, DifficultySettings difficultySettings,
                    ShipUpgradeService shipUpgrades, ShipUpgradeScreen upgradeScreen,
                    CombatService combat, PlatformerState platformerState) {
        this.session = session;
        this.input = input;
        this.difficultySettings = difficultySettings;
        this.shipUpgrades = shipUpgrades;
        this.upgradeScreen = upgradeScreen;
        this.combat = combat;
        this.platformerState = platformerState;
    }

    public void reset() {
        screen = Screen.MAIN;
        message = "";
        error = false;
        optionsForGame = false;
        closeDeveloperTools();
    }

    public void openSettings(boolean fromGame) {
        if (screen != Screen.OPTIONS) optionsReturnScreen = screen;
        screen = Screen.OPTIONS;
        optionsForGame = fromGame;
    }

    public void openSettingsFromPause() {
        optionsReturnScreen = Screen.PAUSE;
        screen = Screen.OPTIONS;
        optionsForGame = false;
    }

    public void closeSettings() {
        if (screen == Screen.OPTIONS) screen = optionsReturnScreen;
    }

    public boolean isOptionsOpen() { return screen == Screen.OPTIONS; }
    public boolean isDeveloperMenuOpen() { return screen == Screen.DEVELOPER; }
    public boolean isDeveloperMode() { return developerMode; }
    public boolean isDeveloperToolsOpen() { return developerToolsOpen; }
    public boolean isDeveloperNoDamage() { return developerNoDamage; }
    public boolean isDeveloperNoEnemies() { return developerNoEnemies; }
    public boolean isDeveloperStorySuppressed() { return developerStorySuppressed; }

    public void toggleDeveloperTools() {
        if (developerMode) developerToolsOpen = !developerToolsOpen;
        if (!developerToolsOpen) developerTeleportExpanded = false;
    }

    public void closeDeveloperTools() {
        developerToolsOpen = false;
        developerTeleportExpanded = false;
    }

    public void updateDeveloperTools(double W, double H, Star star, List<Planet> planets,
                                     Runnable increaseLevel, Runnable decreaseLevel,
                                     Consumer<CelestialBody> teleport) {
        if (!developerToolsOpen || !input.isMouseJustReleased()) return;
        DeveloperToolsLayout layout = developerToolsLayout(W, H, developerTeleportExpanded);
        double mx = input.getMouseX(), my = input.getMouseY();
        if (mx >= layout.leftX() && mx <= layout.leftX() + layout.leftWidth()) {
            int row = (int) Math.floor((my - (layout.firstRowY() - layout.rowHeight() / 2))
                    / layout.rowHeight());
            if (row >= 0 && row < 6) {
                switch (row) {
                    case 0 -> developerNoDamage = !developerNoDamage;
                    case 1 -> developerNoEnemies = !developerNoEnemies;
                    case 2 -> developerTeleportExpanded = !developerTeleportExpanded;
                    case 3 -> {
                        developerLevelIncreaseFlash = true;
                        increaseLevel.run();
                    }
                    case 4 -> {
                        developerLevelDecreaseFlash = true;
                        decreaseLevel.run();
                    }
                    case 5 -> developerStorySuppressed = !developerStorySuppressed;
                    default -> { }
                }
                return;
            }
        }

        if (developerTeleportExpanded) {
            int destination = developerDestinationAt(layout, planets.size() + 1, mx, my);
            if (destination == 0) {
                selectedTeleportPlanet = star.getName();
                teleport.accept(star);
                developerTeleportExpanded = false;
            } else if (destination > 0) {
                CelestialBody selected = planets.get(destination - 1);
                selectedTeleportPlanet = selected.getName();
                teleport.accept(selected);
                developerTeleportExpanded = false;
            }
        }
    }

    public void renderDeveloperTools(GraphicsContext gc, double W, double H, Star star,
                                     List<Planet> planets) {
        if (!developerToolsOpen) return;
        DeveloperToolsLayout layout = developerToolsLayout(W, H, developerTeleportExpanded);
        gc.save();
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.color(0, 0, 0, 0.72));
        gc.fillRect(0, 0, W, H);
        gc.setFill(Color.color(0.025, 0.055, 0.09, 0.96));
        gc.fillRoundRect(layout.x(), layout.y(), layout.width(), layout.height(), 18, 18);
        gc.setStroke(Color.color(0.30, 1.0, 0.80, 0.72));
        gc.setLineWidth(1.5);
        gc.strokeRoundRect(layout.x(), layout.y(), layout.width(), layout.height(), 18, 18);

        gc.setFill(Color.web("#ffd166"));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 20));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText("DEVELOPER TOOLS", W / 2, layout.y() + 32);
        gc.setFill(Color.color(1, 1, 1, 0.62));
        gc.setFont(Font.font("Courier New", 11));
        gc.fillText("Click a box to toggle. Press 0 or Esc to close.",
                W / 2, layout.y() + 50);

        drawDeveloperCheckbox(gc, layout, 0, "No Damage", developerNoDamage);
        drawDeveloperCheckbox(gc, layout, 1, "No Enemy", developerNoEnemies);
        drawDeveloperAction(gc, layout, 2, "Teleport to", developerTeleportExpanded, false);
        drawDeveloperAction(gc, layout, 3, "Increase level", false,
                developerLevelIncreaseFlash);
        drawDeveloperAction(gc, layout, 4, "Decrease level", false,
                developerLevelDecreaseFlash);
        drawDeveloperCheckbox(gc, layout, 5, "Remove story showing", developerStorySuppressed);

        if (developerTeleportExpanded) {
            gc.setStroke(Color.color(0.30, 1.0, 0.80, 0.36));
            gc.setLineWidth(1);
            gc.strokeLine(layout.destinationX() - 12, layout.y() + 70,
                    layout.destinationX() - 12, layout.y() + layout.height() - 18);
            drawDeveloperDestinations(gc, layout, star, planets);
        }
        developerLevelIncreaseFlash = false;
        developerLevelDecreaseFlash = false;
        gc.restore();
    }

    private void drawDeveloperCheckbox(GraphicsContext gc, DeveloperToolsLayout layout,
                                       int row, String label, boolean checked) {
        double centerY = layout.rowCenter(row);
        double boxX = layout.leftX() + 8;
        gc.setStroke(checked ? Color.web("#4dffc8") : Color.color(1, 1, 1, 0.55));
        gc.setLineWidth(1.5);
        gc.strokeRoundRect(boxX, centerY - 7, 14, 14, 3, 3);
        if (checked) {
            gc.setStroke(Color.web("#4dffc8"));
            gc.setLineWidth(2.2);
            gc.strokeLine(boxX + 3, centerY, boxX + 6, centerY + 3);
            gc.strokeLine(boxX + 6, centerY + 3, boxX + 12, centerY - 4);
        }
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.color(1, 1, 1, 0.9));
        gc.setFont(Font.font("Courier New", Math.max(11, Math.min(15, layout.rowHeight() * 0.55))));
        gc.fillText(label, boxX + 23, centerY + 5);
    }

    private void drawDeveloperAction(GraphicsContext gc, DeveloperToolsLayout layout,
                                     int row, String label, boolean expanded, boolean flash) {
        double centerY = layout.rowCenter(row);
        double x = layout.leftX() + 1;
        double width = layout.leftWidth() - 2;
        double height = Math.min(28, layout.rowHeight() * 0.76);
        gc.setFill(flash ? Color.color(0.12, 0.48, 0.38, 0.8)
                : Color.color(0.12, 0.22, 0.30, 0.9));
        gc.fillRoundRect(x, centerY - height / 2, width, height, 8, 8);
        gc.setStroke(Color.color(0.30, 1.0, 0.80, 0.52));
        gc.setLineWidth(1);
        gc.strokeRoundRect(x, centerY - height / 2, width, height, 8, 8);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(flash ? Color.web("#4dffc8") : Color.color(1, 1, 1, 0.92));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD,
                Math.max(10, Math.min(14, layout.rowHeight() * 0.48))));
        gc.fillText(label, x + 10, centerY + 5);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.fillText(row == 2 ? (expanded ? "▾" : "▸") : (row == 3 ? "+" : "−"),
                x + width - 10, centerY + 5);
    }

    private void drawDeveloperDestinations(GraphicsContext gc, DeveloperToolsLayout layout,
                                           Star star, List<Planet> planets) {
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.web("#ffd166"));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 13));
        gc.fillText("TELEPORT DESTINATION", layout.destinationX(), layout.y() + 83);

        int count = planets.size() + 1;
        int rows = (count + 1) / 2;
        double cellWidth = layout.destinationWidth() / 2;
        double cellHeight = layout.destinationCellHeight(rows);
        for (int i = 0; i < count; i++) {
            CelestialBody body = i == 0 ? star : planets.get(i - 1);
            double x = layout.destinationX() + (i % 2) * cellWidth + 3;
            double y = layout.destinationTop() + (i / 2) * cellHeight + 3;
            double width = cellWidth - 6;
            double height = cellHeight - 6;
            boolean selected = body.getName().equals(selectedTeleportPlanet);
            gc.setFill(selected ? Color.color(0.12, 0.48, 0.38, 0.86)
                    : Color.color(0.08, 0.15, 0.22, 0.94));
            gc.fillRoundRect(x, y, width, height, 9, 9);
            gc.setStroke(selected ? Color.web("#4dffc8") : Color.color(1, 1, 1, 0.34));
            gc.setLineWidth(selected ? 1.5 : 1);
            gc.strokeRoundRect(x, y, width, height, 9, 9);
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setFill(Color.color(1, 1, 1, 0.92));
            gc.setFont(Font.font("Courier New", FontWeight.BOLD,
                    Math.max(10, Math.min(14, cellHeight * 0.28))));
            gc.fillText(body.getName(), x + width / 2, y + height / 2 + 5);
        }
    }

    private int developerDestinationAt(DeveloperToolsLayout layout, int count,
                                       double mouseX, double mouseY) {
        int rows = (count + 1) / 2;
        double cellWidth = layout.destinationWidth() / 2;
        double cellHeight = layout.destinationCellHeight(rows);
        for (int i = 0; i < count; i++) {
            double x = layout.destinationX() + (i % 2) * cellWidth;
            double y = layout.destinationTop() + (i / 2) * cellHeight;
            if (mouseX >= x && mouseX <= x + cellWidth
                    && mouseY >= y && mouseY <= y + cellHeight) return i;
        }
        return -1;
    }

    private DeveloperToolsLayout developerToolsLayout(double W, double H, boolean expanded) {
        double height = Math.min(H * 0.90, 390);
        double width = Math.min(expanded ? 780 : 520, W * 0.94);
        double x = (W - width) / 2;
        double y = (H - height) / 2;
        double rowHeight = Math.max(20, Math.min(38, (height - 95) / 6));
        return new DeveloperToolsLayout(x, y, width, height, rowHeight, y + 78, expanded);
    }

    private record DeveloperToolsLayout(double x, double y, double width, double height,
                                        double rowHeight, double firstRowY, boolean expanded) {
        double rowCenter(int row) { return firstRowY + row * rowHeight; }
        double leftX() { return x + 18; }
        double leftWidth() { return expanded ? width * 0.42 : width - 36; }
        double destinationX() { return x + leftWidth() + 28; }
        double destinationWidth() { return x + width - 18 - destinationX(); }
        double destinationTop() { return y + 98; }
        double destinationCellHeight(int rows) {
            return (height - (destinationTop() - y) - 18) / rows;
        }
    }

    public void closeDeveloperMenu() {
        if (screen == Screen.DEVELOPER) screen = Screen.MAIN;
    }

    public void openPause() {
        screen = Screen.PAUSE;
        message = "";
        error = false;
    }

    /** Returns true when Escape should resume gameplay from the pause root. */
    public boolean escapePause() {
        switch (screen) {
            case PLAYER -> screen = Screen.PAUSE;
            case SHIP, INVENTORY -> screen = Screen.PLAYER;
            case PAUSE -> { return true; }
            default -> { return true; }
        }
        return false;
    }

    // ── input ────────────────────────────────────────────────────────────

    public void update(double W, double H) {
        if (screen == Screen.OPTIONS && (input.isMouseHeld() || input.isMouseJustReleased())) {
            double mx = input.getMouseX(), my = input.getMouseY();
            double sliderY = H * 0.60;
            double sliderLeft = W * 0.10;
            double sliderRight = W * 0.44;
            if (my >= sliderY - 16 && my <= sliderY + 16
                    && mx >= sliderLeft - 8 && mx <= sliderRight + 8) {
                double intensity = (mx - sliderLeft) / (sliderRight - sliderLeft);
                platformerState.getFeel().setIntensity(Math.max(0, Math.min(1, intensity)));
                return;
            }
        }
        if (!input.isMouseJustReleased()) return;
        double mx = input.getMouseX(), my = input.getMouseY();
        for (Button b : buttons(W, H)) {
            if (b.contains(mx, my)) {
                click(b.action());
                return;
            }
        }
    }

    public void updatePause(double W, double H, Runnable resume, Runnable mainMenu) {
        if (!input.isMouseJustReleased()) return;
        double mx = input.getMouseX(), my = input.getMouseY();
        for (Button b : pauseButtons(W, H)) {
            if (!b.contains(mx, my)) continue;
            switch (b.action()) {
                case RESUME -> resume.run();
                case MAIN_MENU -> mainMenu.run();
                case OPTIONS -> openSettingsFromPause();
                case PLAYER -> screen = Screen.PLAYER;
                case SHIP -> screen = Screen.SHIP;
                case INVENTORY -> screen = Screen.INVENTORY;
                case UPGRADES -> upgradeScreen.open();
                case BACK -> goBack();
                default -> { }
            }
            return;
        }
    }

    private void goBack() {
        switch (screen) {
            case PLAYER -> screen = Screen.PAUSE;
            case SHIP, INVENTORY -> screen = Screen.PLAYER;
            default -> screen = Screen.PAUSE;
        }
    }

    private void click(Action action) {
        switch (action) {
            case NEW_GAME -> { message = ""; session.startNewGame(); }
            case COOP     -> { screen = Screen.COOP; message = ""; }
            case OPTIONS  -> openSettings(false);
            case EASY     -> difficultySettings.setDifficulty(DifficultySettings.Difficulty.EASY);
            case MEDIUM   -> difficultySettings.setDifficulty(DifficultySettings.Difficulty.MEDIUM);
            case HARD     -> difficultySettings.setDifficulty(DifficultySettings.Difficulty.HARD);
            case DEVELOPER_MENU -> screen = Screen.DEVELOPER;
            case DEVELOPER_MODE -> {
                developerMode = !developerMode;
                if (!developerMode) closeDeveloperTools();
            }
            case BACK     -> {
                if (screen == Screen.OPTIONS) {
                    screen = optionsReturnScreen;
                } else {
                    screen = Screen.MAIN;
                }
                message = "";
            }
            case HOST     -> hostGame();
            case JOIN     -> joinGame();
            case CANCEL   -> { session.cancelCoop(); screen = Screen.COOP; message = ""; }
            case RESUME, MAIN_MENU, PLAYER, SHIP, INVENTORY, UPGRADES -> { }
        }
    }

    private void hostGame() {
        message = "";
        session.hostCoop(
                code -> { roomCode = code; screen = Screen.HOSTING; },
                ()   -> { screen = Screen.MAIN; },                         // the game starts by itself
                err  -> { screen = Screen.COOP; message = err; error = true; });
    }

    private void joinGame() {
        // a dialog can't be opened from inside the animation timer, so schedule it
        Platform.runLater(() -> {
            TextInputDialog dialog = new TextInputDialog();
            dialog.setTitle("Join co-op");
            dialog.setHeaderText("Enter the room code shown on the host's screen");
            dialog.setContentText("Room code:");
            dialog.showAndWait().ifPresent(code -> {
                screen = Screen.JOINING;
                message = "";
                session.joinCoop(code,
                        () -> { screen = Screen.MAIN; },
                        err -> { screen = Screen.COOP; message = err; error = true; });
            });
        });
    }

    // ── layout ───────────────────────────────────────────────────────────

    private List<Button> buttons(double W, double H) {
        double bw = 320, bh = 54, gap = 16;
        double x = W / 2 - bw / 2;
        double y = H * 0.46;
        List<Button> list = new ArrayList<>();

        switch (screen) {
            case MAIN -> {
                double count = 4;
                double startY = H * 0.58 - (count * bh + (count - 1) * gap) / 2;
                double buttonY = startY;
                list.add(new Button(Action.NEW_GAME, "New Game", x, buttonY, bw, bh, true));
                buttonY += bh + gap;
                list.add(new Button(Action.COOP, "Co-op", x, buttonY, bw, bh, true));
                buttonY += bh + gap;
                list.add(new Button(Action.OPTIONS, "Options", x, buttonY, bw, bh, true));
                buttonY += bh + gap;
                list.add(new Button(Action.DEVELOPER_MENU, "Developer Menu", x, buttonY, bw, bh, true));
            }
            case COOP -> {
                list.add(new Button(Action.HOST, "Host Game", x, y, bw, bh, true));
                list.add(new Button(Action.JOIN, "Join Game", x, y + (bh + gap), bw, bh, true));
                list.add(new Button(Action.BACK, "Back", x, y + 2 * (bh + gap), bw, bh, true));
            }
            case OPTIONS -> {
                double optionW = Math.min(132, W * 0.12);
                double optionGap = 12;
                double optionsX = W * 0.27 - (optionW * 3 + optionGap * 2) / 2;
                double optionsY = H * 0.68;
                list.add(new Button(Action.EASY, "Easy", optionsX, optionsY, optionW, bh, true));
                list.add(new Button(Action.MEDIUM, "Medium", optionsX + optionW + optionGap,
                        optionsY, optionW, bh, true));
                list.add(new Button(Action.HARD, "Hard", optionsX + (optionW + optionGap) * 2,
                        optionsY, optionW, bh, true));
                list.add(new Button(Action.BACK, optionsForGame ? "Resume" : "Back",
                        x, H * 0.86, bw, bh, true));
            }
            case DEVELOPER -> {
                list.add(new Button(Action.DEVELOPER_MODE,
                        developerMode ? "Developer Mode: ON" : "Developer Mode: OFF",
                        x, H * 0.60, bw, bh, true));
                list.add(new Button(Action.BACK, "Back", x, H * 0.72, bw, bh, true));
            }
            case PAUSE, PLAYER, SHIP, INVENTORY -> { }
            case HOSTING, JOINING ->
                    list.add(new Button(Action.CANCEL, "Cancel", x, H * 0.64, bw, bh, true));
        }
        return list;
    }

    private List<Button> pauseButtons(double W, double H) {
        double bw = 320, bh = 54, gap = 16;
        double x = W / 2 - bw / 2;
        double y = H * 0.38;
        if (screen == Screen.PLAYER) {
            return List.of(
                    new Button(Action.SHIP, "Ship", x, y, bw, bh, true),
                    new Button(Action.INVENTORY, "Inventory", x, y + bh + gap, bw, bh, true),
                    new Button(Action.BACK, "Back", x, y + 2 * (bh + gap), bw, bh, true));
        }
        if (screen == Screen.SHIP) {
            return List.of(
                    new Button(Action.UPGRADES, "Upgrade Ship", x, H * 0.56, bw, bh, true),
                    new Button(Action.BACK, "Back", x, H * 0.68, bw, bh, true));
        }
        if (screen == Screen.INVENTORY) {
            return List.of(new Button(Action.BACK, "Back", x, H * 0.88, bw, bh, true));
        }
        if (screen == Screen.PAUSE && session.isGameActive()) {
            return List.of(
                    new Button(Action.RESUME, "Resume", x, y, bw, bh, true),
                    new Button(Action.PLAYER, "Player", x, y + bh + gap, bw, bh, true),
                    new Button(Action.OPTIONS, "Options", x, y + 2 * (bh + gap), bw, bh, true),
                    new Button(Action.MAIN_MENU, "Main Menu", x, y + 3 * (bh + gap), bw, bh, true));
        }
        return List.of(
                new Button(Action.RESUME, "Resume", x, y, bw, bh, true),
                new Button(Action.OPTIONS, "Options", x, y + bh + gap, bw, bh, true),
                new Button(Action.MAIN_MENU, "Main Menu", x, y + 2 * (bh + gap), bw, bh, true));
    }

    private void renderPause(GraphicsContext gc, double W, double H) {
        gc.save();
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.color(0, 0, 0.04, 0.82));
        gc.fillRect(0, 0, W, H);

        gc.setFill(Color.color(1, 1, 1, 0.95));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 56));
        String title = switch (screen) {
            case PLAYER -> "PLAYER";
            case SHIP -> "SHIP SYSTEMS";
            case INVENTORY -> "INVENTORY";
            default -> "PAUSED";
        };
        gc.fillText(title, W / 2, H * 0.25);

        if (screen == Screen.SHIP) {
            gc.setFont(Font.font("Courier New", 14));
            gc.setFill(Color.web("#ffd166"));
            gc.fillText("SCRAP  " + shipUpgrades.getScrap()
                    + "     ALIEN CORES  " + shipUpgrades.getAlienCores(), W / 2, H * 0.34);
            gc.setFont(Font.font("Courier New", 11));
            gc.setFill(Color.color(1, 1, 1, 0.62));
            gc.fillText("Spend both resources to improve your ship.", W / 2, H * 0.38);
        } else if (screen == Screen.INVENTORY) {
            renderInventory(gc, W, H);
        }

        double mx = input.getMouseX(), my = input.getMouseY();
        for (Button b : pauseButtons(W, H)) {
            boolean hover = b.contains(mx, my);
            gc.setFill(hover ? Color.color(0.30, 1.0, 0.80, 0.18)
                    : Color.color(1, 1, 1, 0.06));
            gc.fillRoundRect(b.x(), b.y(), b.w(), b.h(), 12, 12);
            gc.setStroke(hover ? Color.color(0.30, 1.0, 0.80, 0.8)
                    : Color.color(1, 1, 1, 0.18));
            gc.setLineWidth(1.5);
            gc.strokeRoundRect(b.x(), b.y(), b.w(), b.h(), 12, 12);
            gc.setFill(hover ? Color.web("#4dffc8") : Color.color(1, 1, 1, 0.9));
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 18));
            gc.fillText(b.label(), b.x() + b.w() / 2, b.y() + b.h() / 2 + 6);
        }
        gc.restore();
    }

    private void renderInventory(GraphicsContext gc, double W, double H) {
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 16));
        gc.setFill(Color.web("#ffd166"));
        gc.fillText("CARGO", W * 0.32, H * 0.38);
        gc.setFont(Font.font("Courier New", 14));
        gc.setFill(Color.color(1, 1, 1, 0.85));
        gc.fillText("Scrap", W * 0.34, H * 0.44);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.fillText(Integer.toString(shipUpgrades.getScrap()), W * 0.66, H * 0.44);

        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.color(1, 1, 1, 0.85));
        gc.setFont(Font.font("Courier New", 14));
        gc.fillText("Alien Cores", W * 0.34, H * 0.49);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.fillText(Integer.toString(shipUpgrades.getAlienCores()), W * 0.66, H * 0.49);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.web("#ffd166"));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 16));
        gc.fillText("LOADOUT", W * 0.32, H * 0.58);
        gc.setFont(Font.font("Courier New", 13));
        gc.setFill(Color.color(1, 1, 1, 0.78));
        gc.fillText("Primary  ·  " + (combat.isLaserMode() ? "Lance" : "Pulse"),
                W * 0.34, H * 0.64);
        gc.fillText("Rockets  ·  " + combat.getRocketCharges() + " / "
                        + CombatService.ROCKET_MAX_CHARGES,
                W * 0.34, H * 0.69);
        gc.fillText("Laser unlocked  ·  " + (shipUpgrades.isLaserUnlocked() ? "Yes" : "No"),
                W * 0.34, H * 0.74);
        gc.setTextAlign(TextAlignment.CENTER);
    }

    // ── drawing ──────────────────────────────────────────────────────────

    public void render(GraphicsContext gc, double W, double H) {
        if (screen == Screen.PAUSE || screen == Screen.PLAYER
                || screen == Screen.SHIP || screen == Screen.INVENTORY) {
            renderPause(gc, W, H);
            return;
        }
        gc.save();
        gc.setTextAlign(TextAlignment.CENTER);

        gc.setFill(Color.color(1, 1, 1, 0.95));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 56));
        gc.fillText("SPACE SANDBOX", W / 2, H * 0.26);
        gc.setFill(Color.color(1, 1, 1, 0.35));
        gc.setFont(Font.font("Courier New", 12));
        gc.fillText("temporary menu", W / 2, H * 0.26 + 26);

        if (screen == Screen.OPTIONS) {
            drawOptionsContent(gc, W, H);
        } else if (screen == Screen.DEVELOPER) {
            drawDeveloperContent(gc, W, H);
        }
        drawButtons(gc, W, H);

        if (screen == Screen.HOSTING) {
            gc.setFill(Color.color(1, 1, 1, 0.55));
            gc.setFont(Font.font("Courier New", 13));
            gc.fillText("ROOM CODE", W / 2, H * 0.40);
            gc.setFill(Color.web("#ffd166"));
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 52));
            gc.fillText(roomCode, W / 2, H * 0.50);
            gc.setFill(Color.color(1, 1, 1, 0.55));
            gc.setFont(Font.font("Courier New", 14));
            gc.fillText("Waiting for your partner to join...", W / 2, H * 0.57);
        } else if (screen == Screen.JOINING) {
            gc.setFill(Color.color(1, 1, 1, 0.7));
            gc.setFont(Font.font("Courier New", 16));
            gc.fillText("Connecting...", W / 2, H * 0.52);
        }

        if (!message.isEmpty()) {
            gc.setFill(error ? Color.web("#ff6b6b") : Color.web("#4dffc8"));
            gc.setFont(Font.font("Courier New", 14));
            gc.fillText(message, W / 2, H * 0.82);
        }

        gc.setFill(Color.color(1, 1, 1, 0.30));
        gc.setFont(Font.font("Courier New", 12));
        gc.fillText("Co-op needs both players on the same Wi-Fi / network", W / 2, H - 24);
        gc.restore();
    }

    private void drawOptionsContent(GraphicsContext gc, double W, double H) {
        gc.setFill(Color.color(1, 1, 1, 0.72));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 16));
        gc.fillText("DIFFICULTY", W * 0.27, H * 0.42);
        gc.setFont(Font.font("Courier New", 11));
        gc.fillText("Changes enemy health and damage", W * 0.27, H * 0.46);

        double sliderLeft = W * 0.10;
        double sliderRight = W * 0.44;
        double sliderY = H * 0.60;
        double intensity = platformerState.getFeel().getIntensity();
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.color(1, 1, 1, 0.8));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 14));
        gc.fillText("SCREEN SHAKE  " + Math.round(intensity * 100) + "%",
                (sliderLeft + sliderRight) / 2, H * 0.54);
        gc.setStroke(Color.color(1, 1, 1, 0.35));
        gc.setLineWidth(6);
        gc.strokeLine(sliderLeft, sliderY, sliderRight, sliderY);
        gc.setStroke(Color.web("#4dffc8"));
        gc.strokeLine(sliderLeft, sliderY,
                sliderLeft + (sliderRight - sliderLeft) * intensity, sliderY);
        gc.setFill(Color.web("#4dffc8"));
        double knobX = sliderLeft + (sliderRight - sliderLeft) * intensity;
        gc.fillOval(knobX - 8, sliderY - 8, 16, 16);

        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 16));
        gc.fillText("CONTROLS", W * 0.53, H * 0.42);
        gc.setFont(Font.font("Courier New", Math.max(9, Math.min(11, W / 110.0))));
        gc.setFill(Color.color(1, 1, 1, 0.76));
        double rowHeight = Math.max(14, Math.min(20, H * 0.027));
        double startY = H * 0.47;
        for (int i = 0; i < OPTION_CONTROLS_LEFT.size(); i++) {
            gc.fillText(OPTION_CONTROLS_LEFT.get(i), W * 0.53, startY + i * rowHeight);
        }
        for (int i = 0; i < OPTION_CONTROLS_RIGHT.size(); i++) {
            gc.fillText(OPTION_CONTROLS_RIGHT.get(i), W * 0.76, startY + i * rowHeight);
        }
        gc.setTextAlign(TextAlignment.CENTER);
    }

    private void drawDeveloperContent(GraphicsContext gc, double W, double H) {
        gc.setFill(Color.web("#ffd166"));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 20));
        gc.fillText("DEVELOPER MENU", W / 2, H * 0.40);
        gc.setFill(Color.color(1, 1, 1, 0.78));
        gc.setFont(Font.font("Courier New", 14));
        gc.fillText("Enable developer mode, then press 0 during play for tools.",
                W / 2, H * 0.46);
    }

    private void drawButtons(GraphicsContext gc, double W, double H) {
        double mx = input.getMouseX(), my = input.getMouseY();
        for (Button b : buttons(W, H)) {
            boolean hover = b.contains(mx, my);
            boolean selected = isSelected(b.action());
            gc.setFill(!b.enabled() ? Color.color(1, 1, 1, 0.03)
                    : selected ? Color.color(0.30, 1.0, 0.80, 0.22)
                    : hover ? Color.color(0.30, 1.0, 0.80, 0.18) : Color.color(1, 1, 1, 0.06));
            gc.fillRoundRect(b.x(), b.y(), b.w(), b.h(), 12, 12);
            gc.setStroke(!b.enabled() ? Color.color(1, 1, 1, 0.08)
                    : selected || hover ? Color.color(0.30, 1.0, 0.80, 0.8)
                    : Color.color(1, 1, 1, 0.18));
            gc.setLineWidth(1.5);
            gc.strokeRoundRect(b.x(), b.y(), b.w(), b.h(), 12, 12);
            gc.setFill(!b.enabled() ? Color.color(1, 1, 1, 0.35)
                    : selected || hover ? Color.web("#4dffc8") : Color.color(1, 1, 1, 0.9));
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 18));
            gc.fillText(b.label(), b.x() + b.w() / 2, b.y() + b.h() / 2 + 6);
        }
    }

    private boolean isSelected(Action action) {
        DifficultySettings.Difficulty selected = difficultySettings.getDifficulty();
        return switch (action) {
            case EASY -> selected == DifficultySettings.Difficulty.EASY;
            case MEDIUM -> selected == DifficultySettings.Difficulty.MEDIUM;
            case HARD -> selected == DifficultySettings.Difficulty.HARD;
            case DEVELOPER_MODE -> developerMode;
            default -> false;
        };
    }
}