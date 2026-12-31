package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.service.BoostService;

/** Afterburner fuel and control status panel. */
@Component
public class BoostHudRenderer {

    private final BoostService boost;

    public BoostHudRenderer(BoostService boost) {
        this.boost = boost;
    }

    public void render(GraphicsContext gc, double width, double height) {
        double panelWidth = Math.min(224, Math.max(180, width * 0.27));
        double panelHeight = 68;
        double x = (width - panelWidth) / 2;
        double y = height - panelHeight - 14;
        double barX = x + 12, barWidth = panelWidth - 24, barHeight = 8;
        double barY = y + 29;
        boolean active = boost.isActive();
        boolean ready = boost.isReady();
        double fuel = boost.getFuelFraction();

        Color main = active ? Color.web("#ff9f43")
                : ready ? Color.web("#4dffc8")
                : Color.web("#7f8a9b");

        gc.save();
        gc.setFill(Color.color(0.015, 0.025, 0.045, 0.94));
        gc.fillRoundRect(x, y, panelWidth, panelHeight, 8, 8);
        gc.setStroke(Color.color(0.68, 0.82, 0.96, 0.38));
        gc.setLineWidth(1);
        gc.strokeRoundRect(x, y, panelWidth, panelHeight, 8, 8);
        gc.setFill(main);
        gc.fillRect(x, y + 10, 3, 24);

        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
        gc.setFill(Color.WHITE);
        gc.fillText("BOOST", x + 14, y + 22);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFill(main);
        gc.fillText(active ? "ACTIVE" : ready ? "READY" : "LOW",
                x + panelWidth - 12, y + 22);
        gc.setFill(Color.color(1, 1, 1, 0.22));
        gc.fillRoundRect(barX, barY, barWidth, barHeight, 4, 4);
        gc.setFill(main);
        gc.fillRoundRect(barX, barY, barWidth * fuel, barHeight, 4, 4);
        gc.setFont(Font.font("Courier New", 10));
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFill(Color.color(1, 1, 1, 0.88));
        gc.fillText("SHIFT BOOST · V DODGE", x + 12, y + 59);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFill(Color.WHITE);
        gc.fillText((int) boost.getFuel() + " / " + (int) boost.getFuelCapacity(),
                x + panelWidth - 12, y + 59);
        gc.restore();
    }
}
