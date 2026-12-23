package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.camera.GameCamera;
import project.aoop.space_sandbox.config.UpgradeConfig;
import project.aoop.space_sandbox.entity.ResourcePickup;
import project.aoop.space_sandbox.entity.FloatingPickup;
import project.aoop.space_sandbox.service.PickupService;

@Component
public class ResourcePickupRenderer {

    private static final Color SCRAP = Color.web("#ffc45c");
    private static final Color SCRAP_EDGE = Color.web("#fff0b0");
    private static final Color CORE = Color.web("#a77bff");
    private static final Color CORE_LIGHT = Color.web("#66edff");
    private static final Color HEALTH = Color.web("#ff6688");

    private final GameCamera camera;
    private final PickupService pickups;

    public ResourcePickupRenderer(GameCamera camera, PickupService pickups) {
        this.camera = camera;
        this.pickups = pickups;
    }

    public void renderWorld(GraphicsContext gc) {
        for (int i = 0; i < pickups.getPickups().size(); i++) {
            ResourcePickup pickup = pickups.getPickups().get(i);
            double x = camera.toScreenX(pickup.getX());
            double y = camera.toScreenY(pickup.getY());
            double radius = Math.max(2.5,
                    UpgradeConfig.CORE_PICKUP_RADIUS * camera.getZoom());
            if (pickup.getKind() == ResourcePickup.Kind.SCRAP) {
                gc.save();
                gc.translate(x, y);
                gc.rotate(45);
                gc.setFill(SCRAP);
                gc.fillRect(-radius * 0.65, -radius * 0.65, radius * 1.3, radius * 1.3);
                gc.restore();
                gc.setStroke(SCRAP_EDGE);
                gc.setLineWidth(1);
                gc.strokeOval(x - radius, y - radius, radius * 2, radius * 2);
            } else if (pickup.getKind() == ResourcePickup.Kind.ALIEN_CORE) {
                double pulse = 0.72 + 0.28 * Math.sin(System.nanoTime() / 1e9 * 5 + i);
                gc.setGlobalAlpha(pulse * 0.35);
                gc.setFill(CORE);
                gc.fillOval(x - radius * 2.2, y - radius * 2.2, radius * 4.4, radius * 4.4);
                gc.setGlobalAlpha(1.0);
                gc.setFill(CORE);
                gc.fillOval(x - radius, y - radius, radius * 2, radius * 2);
                gc.setStroke(CORE_LIGHT);
                gc.setLineWidth(1.5);
                gc.strokeOval(x - radius, y - radius, radius * 2, radius * 2);
                gc.setFill(CORE_LIGHT);
                gc.fillOval(x - radius * 0.32, y - radius * 0.32,
                        radius * 0.64, radius * 0.64);
            } else {
                double pulse = 0.75 + 0.25 * Math.sin(System.nanoTime() / 1e9 * 6 + i);
                gc.setGlobalAlpha(pulse * 0.35);
                gc.setFill(HEALTH);
                gc.fillOval(x - radius * 2, y - radius * 2,
                        radius * 4, radius * 4);
                gc.setGlobalAlpha(1.0);
                gc.setFill(HEALTH);
                gc.fillRoundRect(x - radius * 0.35, y - radius,
                        radius * 0.7, radius * 2, 2, 2);
                gc.fillRoundRect(x - radius, y - radius * 0.35,
                        radius * 2, radius * 0.7, 2, 2);
            }
        }
        renderLaserCore(gc);
    }

    private void renderLaserCore(GraphicsContext gc) {
        for (FloatingPickup pickup : pickups.getFloatingPickups()) {
            if (!"LASER_CORE".equals(pickup.id())) continue;
            double x = camera.toScreenX(pickup.x());
            double y = camera.toScreenY(pickup.y() + pickup.bob());
            double width = gc.getCanvas().getWidth();
            double height = gc.getCanvas().getHeight();
            if (x < 14 || x > width - 14 || y < 14 || y > height - 14) {
                drawCoreEdgeIndicator(gc, x, y, width, height);
                continue;
            }
            double radius = Math.max(8, 12 * camera.getZoom());
            double pulse = 0.72 + 0.28 * Math.sin(System.nanoTime() / 1e9 * 5);
            gc.save();
            gc.translate(x, y);
            gc.setGlobalAlpha(pulse * 0.25);
            gc.setFill(CORE_LIGHT);
            gc.fillOval(-radius * 2.4, -radius * 2.4, radius * 4.8, radius * 4.8);
            gc.setGlobalAlpha(1);
            gc.rotate(Math.toDegrees(pickup.spin()));
            gc.setStroke(CORE_LIGHT);
            gc.setLineWidth(2);
            gc.strokeOval(-radius * 1.65, -radius * 1.65,
                    radius * 3.3, radius * 3.3);
            gc.setFill(CORE);
            gc.fillPolygon(new double[]{0, radius, 0, -radius},
                    new double[]{-radius, 0, radius, 0}, 4);
            gc.setStroke(Color.WHITE);
            gc.setLineWidth(1.5);
            gc.strokePolygon(new double[]{0, radius, 0, -radius},
                    new double[]{-radius, 0, radius, 0}, 4);
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
            gc.setFill(CORE_LIGHT);
            gc.fillText("LASER CORE", 0, -radius * 2.2);
            gc.restore();
        }
    }

    private void drawCoreEdgeIndicator(GraphicsContext gc, double x, double y,
                                       double width, double height) {
        double centerX = width / 2;
        double centerY = height / 2;
        double dx = x - centerX;
        double dy = y - centerY;
        if (Math.hypot(dx, dy) < 1e-9) return;
        double scale = Math.min((centerX - 28) / Math.max(1, Math.abs(dx)),
                (centerY - 28) / Math.max(1, Math.abs(dy)));
        double edgeX = Math.max(18, Math.min(width - 18, centerX + dx * scale));
        double edgeY = Math.max(18, Math.min(height - 18, centerY + dy * scale));
        gc.save();
        gc.setFill(CORE_LIGHT);
        gc.fillOval(edgeX - 6, edgeY - 6, 12, 12);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 10));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText("LASER CORE", edgeX, edgeY - 10);
        gc.restore();
    }

    public void renderPopups(GraphicsContext gc) {
        gc.save();
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 12));
        for (int i = 0; i < pickups.getPopups().size(); i++) {
            PickupService.Popup popup = pickups.getPopups().get(i);
            double fade = Math.max(0, 1.0 - popup.getAge() / UpgradeConfig.PICKUP_POPUP_SECONDS);
            gc.setGlobalAlpha(fade);
            gc.setFill(popup.getText().contains("Core") ? CORE_LIGHT
                    : popup.getText().contains("health") ? HEALTH : SCRAP);
            gc.fillText(popup.getText(), camera.toScreenX(popup.getX()),
                    camera.toScreenY(popup.getY()) - 14 - popup.getAge() * 18);
        }
        gc.restore();
    }
}
