package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.camera.GameCamera;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.ShipGeometry;
import project.aoop.space_sandbox.service.CombatService;
import project.aoop.space_sandbox.service.LevelService;
import project.aoop.space_sandbox.service.NavigationService;
import project.aoop.space_sandbox.service.ShipStats;
import project.aoop.space_sandbox.service.ShipUpgradeService;
import project.aoop.space_sandbox.service.ResearchObjective;
import project.aoop.space_sandbox.story.StoryState;

import java.util.List;
import java.util.Locale;

@Component
public class HUDRenderer {

    private static final Color ACCENT = Color.web("#4dffc8");

    private final GameCamera       camera;
    private final LevelService     levelService;
    private final NavigationService navigationService;
    private final CombatService combatService;
    private final ShipStats shipStats;
    private final ShipUpgradeService upgrades;
    private final StoryState storyState;
    private final ResearchObjective researchObjective;

    public HUDRenderer(GameCamera camera, LevelService levelService,
                       NavigationService navigationService, CombatService combatService,
                       ShipStats shipStats, ShipUpgradeService upgrades,
                       StoryState storyState, ResearchObjective researchObjective) {
        this.camera            = camera;
        this.levelService      = levelService;
        this.navigationService = navigationService;
        this.combatService = combatService;
        this.shipStats = shipStats;
        this.upgrades = upgrades;
        this.storyState = storyState;
        this.researchObjective = researchObjective;
    }

    public void render(GraphicsContext gc, Ship ship, List<Planet> planets) {
        gc.save();
        drawLevelPanel(gc);
        drawTargetArrow(gc, ship, planets);
        drawShipStatus(gc, ship);
        gc.restore();
    }

    // ── helpers ────────────────────────────────────────────────────────────

    private double textWidth(String s, Font f) {
        Text t = new Text(s);
        t.setFont(f);
        return t.getLayoutBounds().getWidth();
    }

    // ── Level panel (top-left) ─────────────────────────────────────────────

    private void drawLevelPanel(GraphicsContext gc) {
        double x = 14, y = 14;
        double width = 264;
        boolean researching = levelService.getLevel() == 2;
        double height = researching ? 146 : 112;

        drawPanel(gc, x, y, width, height);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 15));
        gc.setFill(ACCENT);
        gc.fillText(String.format(Locale.ROOT, "LEVEL %02d", levelService.getLevel()), x + 14, y + 27);

        gc.setStroke(Color.color(1, 1, 1, 0.18));
        gc.strokeLine(x + 14, y + 38, x + width - 14, y + 38);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 12));
        gc.setFill(Color.web("#ffca65"));
        gc.fillText("SCRAP  " + upgrades.getScrap(), x + 14, y + 59);
        gc.setFill(Color.web("#65e5ff"));
        gc.fillText("CORES  " + upgrades.getAlienCores(), x + 146, y + 59);

        drawEarthShield(gc, x + 14, y + 80, width - 28);
        if (researching) {
            int total = researchObjective.totalCount();
            int collected = researchObjective.collectedCount();
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
            gc.setFill(Color.web("#ffbf4a"));
            gc.fillText("RESEARCH", x + 14, y + 117);
            gc.setTextAlign(TextAlignment.RIGHT);
            gc.setFill(Color.WHITE);
            gc.fillText(collected + " / " + total, x + width - 14, y + 117);
            gc.setTextAlign(TextAlignment.LEFT);
            drawMeter(gc, x + 14, y + 126, width - 28, 7,
                    total == 0 ? 0 : (double) collected / total,
                    Color.web("#ffbf4a"));
        }
    }

    private void drawEarthShield(GraphicsContext gc, double x, double y, double width) {
        int shield = storyState.earthShield();
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
        gc.setFill(Color.WHITE);
        gc.fillText("EARTH SHIELD", x, y);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFill(Color.web(shield > 0 ? "#ff6376" : "#a8b7cc"));
        gc.fillText(shield + "%", x + width, y);
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.color(1, 1, 1, 0.22));
        gc.fillRoundRect(x, y + 7, width, 7, 7, 7);
        gc.setFill(Color.web("#ff536b"));
        gc.fillRoundRect(x, y + 7, width * Math.clamp(shield / 100.0, 0, 1), 7, 7, 7);
    }

    // ── Target arrow ───────────────────────────────────────────────────────

    private void drawTargetArrow(GraphicsContext gc, Ship ship, List<Planet> planets) {
        String targetName = navigationService.getTarget();
        Planet target = planets.stream()
                .filter(p -> p.getName().equals(targetName))
                .findFirst().orElse(null);
        if (target == null) return;

        double W = camera.getScreenW(), H = camera.getScreenH();

        // Anchor to where the ship is actually drawn
        double cx = camera.toScreenX(ship.getX());
        double cy = camera.toScreenY(ship.getY());

        double dx    = target.getX() - ship.getX();
        double dy    = target.getY() - ship.getY();
        double dist  = Math.sqrt(dx * dx + dy * dy);
        double angle = Math.atan2(dy, dx);

        double tsx = camera.toScreenX(target.getX());
        double tsy = camera.toScreenY(target.getY());
        double tr  = target.getRadius() * camera.getZoom();
        boolean visible = tsx + tr > 0 && tsx - tr < W && tsy + tr > 0 && tsy - tr < H;

        if (visible) {
            // planet is on screen: pulsing ring around it
            double pulse = 0.5 + 0.5 * Math.sin(System.nanoTime() / 1e9 * 3);
            double pr = tr + 12 + pulse * 3;
            gc.setStroke(Color.color(0.3, 1, 0.8, 0.2));
            gc.setLineWidth(6);
            gc.strokeOval(tsx - pr, tsy - pr, pr * 2, pr * 2);
            gc.setStroke(Color.color(0.3, 1, 0.8, 0.6));
            gc.setLineWidth(1.5);
            gc.strokeOval(tsx - pr, tsy - pr, pr * 2, pr * 2);
            return;
        }

        // off screen: arrow sits just outside the ship's wings, scaled to ship size
        double shipRadiusPx = ShipGeometry.WORLD_PER_UNIT * camera.getZoom() * 10.5;
        double ringDist = Math.min(shipRadiusPx + 44, Math.min(W, H) * 0.5 - 60);
        ringDist = Math.max(ringDist, 60);

        double ax = cx + Math.cos(angle) * ringDist;
        double ay = cy + Math.sin(angle) * ringDist;

        // arrow glow
        RadialGradient aGlow = new RadialGradient(0, 0, ax, ay, 22, false, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.color(0.3, 1, 0.8, 0.35)),
                new Stop(1.0, Color.color(0.3, 1, 0.8, 0)));
        gc.setFill(aGlow);
        gc.fillOval(ax - 22, ay - 22, 44, 44);

        gc.save();
        gc.translate(ax, ay);
        gc.rotate(Math.toDegrees(angle));
        gc.setFill(Color.color(0.3, 1, 0.8, 0.95));
        gc.fillPolygon(new double[]{14, -6, -6}, new double[]{0, -5, 5}, 3);
        gc.setStroke(Color.color(0.3, 1, 0.8, 0.4));
        gc.setLineWidth(2);
        gc.strokeLine(-6, 0, -16, 0);
        gc.restore();

        // label pill
        double lx = ax + Math.cos(angle) * 40;
        double ly = ay + Math.sin(angle) * 40;
        Font nameFont = Font.font("Courier New", FontWeight.BOLD, 12);
        String name = "→ " + target.getName();
        double nw = textWidth(name, nameFont);

        gc.setFill(Color.color(0, 0, 0.06, 0.55));
        gc.fillRoundRect(lx - nw / 2 - 8, ly - 17, nw + 16, 32, 10, 10);
        gc.setStroke(Color.color(0.3, 1, 0.8, 0.3));
        gc.setLineWidth(1);
        gc.strokeRoundRect(lx - nw / 2 - 8, ly - 17, nw + 16, 32, 10, 10);

        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.color(0.3, 1, 0.8, 0.95));
        gc.setFont(nameFont);
        gc.fillText(name, lx, ly - 3);
        gc.setFill(Color.color(0.6, 0.85, 1, 0.6));
        gc.setFont(Font.font("Courier New", 10));
        gc.fillText((int) dist + " u", lx, ly + 10);
        gc.setTextAlign(TextAlignment.LEFT);
    }

    // ── Lock warnings (same as before) ─────────────────────────────────────

    public void drawLockWarnings(GraphicsContext gc, Ship ship, List<Planet> planets) {
        for (Planet p : planets) {
            if (!levelService.isLocked(p.getName())) continue;

            double dx   = ship.getX() - p.getX();
            double dy   = ship.getY() - p.getY();
            double dist = Math.sqrt(dx*dx + dy*dy);

            double zone    = p.getGravityRadius();
            boolean inside = dist < zone;
            boolean close  = dist < zone * 1.8;

            if (!close) continue;

            double cx = camera.getScreenW() / 2;
            double cy = camera.getScreenH() / 2;

            double severity = 1.0 - ((dist - zone) / (zone * 0.8));
            severity = Math.max(0, Math.min(1, severity));

            double pulse = 0.6 + 0.4 * Math.sin(
                    System.currentTimeMillis() * (0.004 + severity * 0.012));

            if (inside) {
                for (int i = 0; i < 3; i++) {
                    double margin = i * 12.0;
                    gc.setStroke(Color.color(1, 0.1, 0.1,
                            0.08 * pulse * (3 - i)));
                    gc.setLineWidth(20 - i * 6);
                    gc.strokeRect(margin, margin,
                            camera.getScreenW() - margin*2,
                            camera.getScreenH() - margin*2);
                }

                double bw = 420, bh = 52;
                double bx = cx - bw/2, by = 60;

                gc.setFill(Color.color(0.6, 0, 0, 0.75 * pulse));
                gc.fillRoundRect(bx, by, bw, bh, 6, 6);

                gc.setStroke(Color.color(1, 0.2, 0.2, pulse));
                gc.setLineWidth(1.5);
                gc.strokeRoundRect(bx, by, bw, bh, 6, 6);

                gc.setFill(Color.color(1, 1, 1, pulse));
                gc.setFont(Font.font("Courier New", FontWeight.BOLD, 18));
                gc.setTextAlign(TextAlignment.CENTER);
                gc.fillText("⚠  LOCKED ZONE — " + p.getName().toUpperCase()
                        + "  ⚠", cx, by + 33);
                gc.setTextAlign(TextAlignment.LEFT);

                double surface = dist - p.getRadius();
                gc.setFill(Color.color(1, 0.5, 0.5, 0.85));
                gc.setFont(Font.font("Courier New", 11));
                gc.setTextAlign(TextAlignment.CENTER);
                gc.fillText(String.format("%.0f u to surface — THRUST AWAY NOW",
                        Math.max(0, surface)), cx, by + bh + 16);
                gc.setTextAlign(TextAlignment.LEFT);
            } else {
                double angle = Math.atan2(dy, dx);
                double ww = 260, wh = 44;

                double wx, wy;
                if (Math.abs(Math.cos(angle)) > Math.abs(Math.sin(angle))) {
                    wx = Math.cos(angle) > 0
                            ? camera.getScreenW() - ww - 12
                            : 12;
                    wy = cy - wh / 2;
                } else {
                    wx = cx - ww / 2;
                    wy = Math.sin(angle) > 0
                            ? camera.getScreenH() - wh - 50
                            : 115;
                }

                gc.setFill(Color.color(0.3, 0, 0, 0.70 * pulse));
                gc.fillRoundRect(wx, wy, ww, wh, 6, 6);

                gc.setStroke(Color.color(1, 0.2, 0.2, 0.5 * pulse));
                gc.setLineWidth(1);
                gc.strokeRoundRect(wx, wy, ww, wh, 6, 6);

                gc.setFill(Color.color(1, 0.4, 0.4, pulse));
                gc.setFont(Font.font("Courier New", FontWeight.BOLD, 12));
                gc.setTextAlign(TextAlignment.CENTER);
                gc.fillText("⚠  " + p.getName().toUpperCase() + " — LOCKED",
                        wx + ww/2, wy + 17);

                double toZone = dist - zone;
                gc.setFill(Color.color(1, 0.7, 0.7, 0.8 * pulse));
                gc.setFont(Font.font("Courier New", 10));
                gc.fillText(String.format("%.0f u to danger zone", toZone),
                        wx + ww/2, wy + 32);
                gc.setTextAlign(TextAlignment.LEFT);
            }
        }
    }

    // ── Ship systems panel (bottom-right) ──────────────────────────────────

    private void drawShipStatus(GraphicsContext gc, Ship ship) {
        double width = Math.min(264, Math.max(220, camera.getScreenW() * 0.34));
        double height = 140;
        double x = camera.getScreenW() - width - 14;
        double y = camera.getScreenH() - height - 14;
        drawPanel(gc, x, y, width, height);

        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 13));
        gc.setFill(Color.WHITE);
        gc.fillText("SHIP", x + 14, y + 23);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFill(Color.web("#75c9ff"));
        gc.fillText(String.format(Locale.ROOT, "ARMOR %d%%",
                (int) Math.round(shipStats.getDamageReduction() * 100)),
                x + width - 14, y + 23);

        double barX = x + 14;
        double barW = width - 28;
        double limit = shipStats.getTopSpeed();
        double speed = ship.getSpeed();
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
        gc.setFill(Color.color(1, 1, 1, 0.92));
        gc.fillText("SPEED", barX, y + 47);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFill(ACCENT);
        gc.fillText(String.format(Locale.ROOT, "%.0f / %.0f u/s", speed, limit),
                x + width - 14, y + 47);
        drawMeter(gc, barX, y + 53, barW, 7, speed / Math.max(1, limit), ACCENT);

        double maxShield = combatService.getShieldMax();
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.color(1, 1, 1, 0.92));
        gc.fillText("SHIELD", barX, y + 77);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFill(maxShield > 0 ? Color.web("#55d8ff") : Color.web("#7f8a9b"));
        gc.fillText(maxShield > 0
                        ? String.format(Locale.ROOT, "%.0f / %.0f",
                                combatService.getShield(), maxShield)
                        : "OFFLINE",
                x + width - 14, y + 77);
        drawMeter(gc, barX, y + 83, barW, 7,
                maxShield <= 0 ? 0 : combatService.getShieldFraction(),
                Color.web("#55d8ff"));

        double health = Math.clamp(ship.getHealth() / (double) shipStats.getMaxHull(), 0, 1);
        Color hullColor = health > 0.5 ? Color.web("#72f0a4")
                : health > 0.25 ? Color.web("#ffd166") : Color.web("#ff6258");
        if (health <= 0.25) {
            hullColor = Color.color(1.0, 0.32, 0.28,
                    0.72 + 0.28 * Math.sin(System.nanoTime() / 1e9 * 7));
        }
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
        gc.setFill(Color.WHITE);
        gc.fillText("HULL", barX, y + 107);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFill(hullColor);
        gc.fillText(ship.getHealth() + " / " + shipStats.getMaxHull(), x + width - 14, y + 107);
        drawMeter(gc, barX, y + 114, barW, 8, health, hullColor);
    }

    private void drawPanel(GraphicsContext gc, double x, double y, double width, double height) {
        gc.setFill(Color.color(0.015, 0.025, 0.045, 0.94));
        gc.fillRoundRect(x, y, width, height, 8, 8);
        gc.setStroke(Color.color(0.68, 0.82, 0.96, 0.38));
        gc.setLineWidth(1);
        gc.strokeRoundRect(x, y, width, height, 8, 8);
        gc.setFill(ACCENT);
        gc.fillRect(x, y + 10, 3, 24);
    }

    private void drawMeter(GraphicsContext gc, double x, double y, double w, double h,
                           double ratio, Color color) {
        gc.setFill(Color.color(1, 1, 1, 0.14));
        gc.fillRoundRect(x, y, w, h, h, h);
        gc.setFill(color);
        gc.fillRoundRect(x, y, w * Math.clamp(ratio, 0, 1), h, h, h);
    }
}