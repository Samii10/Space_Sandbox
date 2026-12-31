package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.camera.GameCamera;
import project.aoop.space_sandbox.entity.EnemyShip;
import project.aoop.space_sandbox.service.CombatFeedback;
import project.aoop.space_sandbox.service.CombatService;

@Component
public class CombatHudRenderer {

    private static final Color PULSE = Color.web("#ffb347");
    private static final Color LANCE = Color.web("#5fd8ff");
    private static final Color ROCKET = Color.web("#ff7a45");
    private static final Color DIM = Color.color(1, 1, 1, 0.28);

    private final GameCamera camera;
    private final CombatService combat;
    private final CombatFeedback feedback;

    public CombatHudRenderer(GameCamera camera, CombatService combat, CombatFeedback feedback) {
        this.camera = camera;
        this.combat = combat;
        this.feedback = feedback;
    }

    public double shakeX() { return feedback.getShakeX(); }
    public double shakeY() { return feedback.getShakeY(); }

    public void renderWorld(GraphicsContext gc) {
        double time = System.nanoTime() * 1e-9;
        for (EnemyShip enemy : combat.getLockedTargets()) {
            if (enemy.isAlive()) drawBracket(gc, enemy, 1.0, true, time);
        }
        EnemyShip acquiring = combat.getAcquireTarget();
        if (acquiring != null && acquiring.isAlive()) {
            drawBracket(gc, acquiring, combat.getAcquireProgress(), false, time);
        }

        gc.save();
        gc.setTextAlign(TextAlignment.CENTER);
        for (CombatFeedback.Popup popup : feedback.getPopups()) {
            double life = popup.age / CombatFeedback.POPUP_LIFE;
            double sx = camera.toScreenX(popup.x);
            double sy = camera.toScreenY(popup.y) - 14 - life * 38;
            double alpha = Math.max(0, 1.0 - life * life);
            double size;
            Color color;
            switch (popup.style) {
                case CombatFeedback.STYLE_EXPOSED -> { color = Color.web("#ffe27a"); size = 15; }
                case CombatFeedback.STYLE_COMBO -> { color = Color.web("#7ff4ff"); size = 17; }
                case CombatFeedback.STYLE_PLAYER -> { color = Color.web("#ff6a6a"); size = 15; }
                default -> { color = Color.web("#ffffff"); size = 12; }
            }
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, size));
            gc.setFill(Color.color(0, 0, 0, alpha * 0.7));
            gc.fillText(popup.text, sx + 1, sy + 1);
            gc.setFill(Color.color(color.getRed(), color.getGreen(), color.getBlue(), alpha));
            gc.fillText(popup.text, sx, sy);
        }
        gc.restore();
    }

    private void drawBracket(GraphicsContext gc, EnemyShip enemy, double progress,
                             boolean locked, double time) {
        double sx = camera.toScreenX(enemy.getX());
        double sy = camera.toScreenY(enemy.getY());
        double radius = Math.max(enemy.getRadius() * camera.getZoom() * 1.9, 22);
        Color color = locked ? Color.web("#ff9d3c") : Color.web("#7ff4ff");
        double arm = radius * 0.45;

        gc.save();
        gc.translate(sx, sy);
        gc.rotate(locked ? time * 40 : 0);
        gc.setStroke(color);
        gc.setLineWidth(2.0);
        for (int i = 0; i < 4; i++) {
            gc.save();
            gc.rotate(i * 90);
            gc.strokeLine(-radius, -radius, -radius + arm, -radius);
            gc.strokeLine(-radius, -radius, -radius, -radius + arm);
            gc.restore();
        }
        if (locked) {
            gc.setFill(color);
            gc.fillOval(-2.5, -2.5, 5, 5);
        } else {
            gc.strokeArc(-radius * 0.7, -radius * 0.7, radius * 1.4, radius * 1.4,
                    90, -360 * progress, ArcType.OPEN);
        }
        gc.restore();
    }

    public void render(GraphicsContext gc, double width, double height) {
        gc.save();
        drawDamageFlash(gc, width, height);
        drawWeaponPanel(gc, 18, height - 98);
        drawCombo(gc, width, height);
        gc.restore();
    }

    private void drawWeaponPanel(GraphicsContext gc, double x, double y) {
        CombatService.Primary selected = combat.getPrimary();
        chip(gc, x, y, 76, "PULSE", "RMB", PULSE,
                selected == CombatService.Primary.PULSE, true);
        chip(gc, x + 82, y, 76, "LANCE", "RMB", LANCE,
                selected == CombatService.Primary.BEAM, combat.beamUnlocked());
        rocketChip(gc, x + 164, y, 44 + 15 * combat.getRocketMaxCharges(),
                selected == CombatService.Primary.ROCKET);

        double barY = y + 30;
        if (combat.getShieldMax() > 0) {
            bar(gc, x, barY, 268, 8, combat.getShieldFraction(), Color.web("#4fa8ff"), "SHIELD");
            barY += 16;
        }
        boolean overheated = combat.isOverheated();
        Color energyColor = overheated
                ? (((long) (System.nanoTime() / 1.2e8)) % 2 == 0
                ? Color.web("#ff4a4a") : Color.web("#7a1c1c"))
                : Color.web("#ffc233");
        bar(gc, x, barY, 268, 8, combat.getEnergyFraction(), energyColor,
                overheated ? "OVERHEAT" : "ENERGY");

        if (combat.isBeamFiring()) {
            gc.setFill(LANCE);
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
            gc.setTextAlign(TextAlignment.LEFT);
            gc.fillText("LANCE ONLINE", x, barY + 24);
        }
    }

    private void chip(GraphicsContext gc, double x, double y, double width, String name,
                      String key, Color color, boolean selected, boolean unlocked) {
        double height = 22;
        gc.setFill(Color.color(0.02, 0.04, 0.09, selected ? 0.9 : 0.7));
        gc.fillRoundRect(x, y, width, height, 6, 6);
        Color edge = unlocked ? color : DIM;
        gc.setStroke(selected && unlocked ? edge
                : Color.color(edge.getRed(), edge.getGreen(), edge.getBlue(), 0.45));
        gc.setLineWidth(selected && unlocked ? 2 : 1);
        gc.strokeRoundRect(x, y, width, height, 6, 6);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(unlocked ? (selected ? color : Color.color(1, 1, 1, 0.6)) : DIM);
        gc.fillText(unlocked ? name : "LOCKED", x + 8, y + 15);
        gc.setFill(Color.color(1, 1, 1, unlocked ? 0.45 : 0.2));
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.fillText(key, x + width - 7, y + 15);
        gc.setTextAlign(TextAlignment.LEFT);
    }

    private void rocketChip(GraphicsContext gc, double x, double y, double width,
                            boolean selected) {
        boolean unlocked = combat.rocketsUnlocked();
        boolean active = combat.isLocking();
        double height = 22;
        gc.setFill(Color.color(0.02, 0.04, 0.09, 0.8));
        gc.fillRoundRect(x, y, width, height, 6, 6);
        gc.setStroke(!unlocked ? DIM : active || selected ? ROCKET
                : Color.color(ROCKET.getRed(), ROCKET.getGreen(), ROCKET.getBlue(), 0.5));
        gc.setLineWidth(active || selected ? 2 : 1);
        gc.strokeRoundRect(x, y, width, height, 6, 6);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(unlocked ? ROCKET : DIM);
        gc.fillText(unlocked ? "RKT" : "LOCKED", x + 8, y + 15);
        if (!unlocked) return;

        int charges = combat.getRocketCharges();
        for (int i = 0; i < combat.getRocketMaxCharges(); i++) {
            double px = x + 42 + i * 15;
            double py = y + 6;
            if (i < charges) {
                gc.setFill(ROCKET);
                gc.fillRoundRect(px, py, 9, 11, 3, 3);
            } else {
                double fill = i == charges ? combat.getRocketRechargeFraction() : 0;
                gc.setStroke(Color.color(ROCKET.getRed(), ROCKET.getGreen(), ROCKET.getBlue(), 0.5));
                gc.setLineWidth(1);
                gc.strokeRoundRect(px, py, 9, 11, 3, 3);
                if (fill > 0) {
                    gc.setFill(Color.color(ROCKET.getRed(), ROCKET.getGreen(), ROCKET.getBlue(), 0.55));
                    gc.fillRoundRect(px, py + 11 * (1 - fill), 9, 11 * fill, 3, 3);
                }
            }
        }
    }

    private void bar(GraphicsContext gc, double x, double y, double width, double height,
                     double fraction, Color color, String label) {
        double fill = Math.max(0, Math.min(1, fraction));
        gc.setFill(Color.color(0, 0, 0, 0.6));
        gc.fillRoundRect(x, y, width, height, 4, 4);
        gc.setFill(color);
        gc.fillRoundRect(x, y, width * fill, height, 4, 4);
        gc.setStroke(Color.color(1, 1, 1, 0.3));
        gc.setLineWidth(1);
        gc.strokeRoundRect(x, y, width, height, 4, 4);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 9));
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.color(1, 1, 1, 0.8));
        gc.fillText(label, x + width + 6, y + height - 0.5);
    }

    private void drawCombo(GraphicsContext gc, double width, double height) {
        int combo = feedback.getCombo();
        if (combo < 2) return;
        double x = width - 26;
        double y = height * 0.42;
        double pulse = 1.0 + 0.06 * Math.sin(System.nanoTime() * 1e-9 * 12);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 30 * pulse));
        gc.setFill(Color.web("#7ff4ff"));
        gc.fillText("x" + combo, x, y);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
        gc.setFill(Color.color(1, 1, 1, 0.7));
        gc.fillText("KILL CHAIN", x, y + 16);
        gc.setFill(Color.color(0, 0, 0, 0.55));
        gc.fillRoundRect(x - 90, y + 22, 90, 5, 3, 3);
        gc.setFill(Color.web("#7ff4ff"));
        gc.fillRoundRect(x - 90, y + 22, 90 * feedback.getComboFraction(), 5, 3, 3);
        gc.setTextAlign(TextAlignment.LEFT);
    }

    private void drawDamageFlash(GraphicsContext gc, double width, double height) {
        double flash = combat.getShieldHitFlash();
        if (flash <= 0.02) return;
        gc.setStroke(Color.color(1.0, 0.2, 0.2, 0.45 * flash));
        gc.setLineWidth(14 * flash + 2);
        gc.strokeRect(0, 0, width, height);
    }
}