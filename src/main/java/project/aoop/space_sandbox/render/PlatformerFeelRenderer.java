package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import project.aoop.space_sandbox.platformer.GhostTrail;

/** Screen-space and dash-afterimage helpers for the surface game. */
public final class PlatformerFeelRenderer {

    private PlatformerFeelRenderer() {}

    @FunctionalInterface
    public interface GhostPainter {
        void paint(GraphicsContext gc, double screenX, double screenY, int facing);
    }

    public static void drawGhosts(GraphicsContext gc, GhostTrail ghosts,
                                  double camX, double camY, GhostPainter painter) {
        for (int i = 0; i < ghosts.size(); i++) {
            gc.setGlobalAlpha(0.45 * ghosts.getAlpha(i));
            painter.paint(gc, ghosts.getX(i) - camX, ghosts.getY(i) - camY,
                    ghosts.getFacing(i));
        }
        gc.setGlobalAlpha(1);
    }

    public static void drawDamageVignette(GraphicsContext gc, double width, double height,
                                          double flash) {
        if (flash <= 0.01) return;
        gc.setFill(new RadialGradient(0, 0, width / 2, height / 2,
                Math.hypot(width, height) / 2, false, CycleMethod.NO_CYCLE,
                new Stop(0.55, Color.color(0.85, 0.05, 0.05, 0)),
                new Stop(1, Color.color(0.85, 0.05, 0.05, Math.min(0.6, 0.6 * flash)))));
        gc.fillRect(0, 0, width, height);
    }

    public static void drawCheckpointBanner(GraphicsContext gc, double width, double height,
                                            double secondsLeft, int index, int total) {
        if (secondsLeft <= 0 || total <= 0) return;
        double alpha = Math.min(1, secondsLeft / 0.5)
                * Math.min(1, (2.2 - secondsLeft) / 0.25);
        gc.save();
        gc.setGlobalAlpha(Math.max(0, alpha));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 24));
        gc.setFill(Color.web("#6fe8ff"));
        gc.fillText("CHECKPOINT " + (index + 1) + " / " + total, width / 2, height * 0.18);
        gc.setStroke(Color.web("#6fe8ff"));
        gc.setLineWidth(2);
        gc.strokeLine(width / 2 - 120, height * 0.18 + 10,
                width / 2 + 120, height * 0.18 + 10);
        gc.restore();
    }

    public static void drawEnemyTelegraph(GraphicsContext gc, double camX, double camY,
                                          double muzzleX, double muzzleY,
                                          double targetX, double targetY, double progress) {
        if (progress <= 0) return;
        gc.save();
        gc.setGlobalAlpha(0.15 + 0.55 * progress);
        gc.setStroke(Color.web("#ff4a3a"));
        gc.setLineWidth(1.5);
        gc.setLineDashes(6, 6);
        gc.strokeLine(muzzleX - camX, muzzleY - camY,
                targetX - camX, targetY - camY);
        gc.restore();
    }
}