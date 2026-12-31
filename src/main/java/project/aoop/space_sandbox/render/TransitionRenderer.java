package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.config.AnimationConfig;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.platformer.Biome;
import project.aoop.space_sandbox.platformer.BiomeRegistry;

@Component
public class TransitionRenderer {

    private final ShipRenderer shipRenderer;

    public TransitionRenderer(ShipRenderer shipRenderer) {
        this.shipRenderer = shipRenderer;
    }

    public void renderLanding(GraphicsContext gc, Ship ship, Planet planet,
                              double progress, double width, double height) {
        renderBiomeSkyAndGround(gc, planet.getName(), width, height);

        double groundY = height * AnimationConfig.GROUND_LINE_FRACTION;
        double startY = -AnimationConfig.SHIP_HEIGHT;
        double endY = groundY - AnimationConfig.SHIP_HEIGHT * 0.82;
        double eased = 1 - Math.pow(1 - Math.min(1, progress), 3);
        double y = startY + (endY - startY) * eased;
        if (progress > 0.82) {
            y += Math.sin(progress * Math.PI * 5) * (1 - progress) * 5.0;
        }

        boolean engineOn = progress < AnimationConfig.LANDING_DUST_START + 0.12;
        shipRenderer.renderAtScreen(gc, ship, width / 2,
                y + AnimationConfig.SHIP_HEIGHT * 0.28,
                -Math.PI / 2, AnimationConfig.SHIP_WIDTH / 22.0, engineOn);

        if (progress >= AnimationConfig.LANDING_DUST_START) {
            double dustProgress = (progress - AnimationConfig.LANDING_DUST_START)
                    / (AnimationConfig.LANDING_DUST_END
                    - AnimationConfig.LANDING_DUST_START);
            drawDustPuff(gc, width / 2, groundY,
                    Math.clamp(dustProgress, 0, 1));
        }

        String label = progress >= 1
                ? "PREPARING " + planet.getName().toUpperCase() + " SURFACE"
                : "DESCENDING TO " + planet.getName().toUpperCase();
        drawTransitionLabel(gc, label, width / 2, height * 0.10, 0.9);
        drawTransitionFade(gc, progress, width, height);
    }

    public void renderTakeoff(GraphicsContext gc, Ship ship, String planetName,
                              double progress, double width, double height) {
        renderBiomeSkyAndGround(gc, planetName, width, height);

        double groundY = height * AnimationConfig.GROUND_LINE_FRACTION;
        double groundShipY = groundY - AnimationConfig.SHIP_HEIGHT * 0.82;
        double shake = 0;
        if (progress >= AnimationConfig.TAKEOFF_SHAKE_START
                && progress <= AnimationConfig.TAKEOFF_SHAKE_END) {
            shake = Math.sin(progress * 90) * 4.5;
        }

        double scale = 1.0;
        double y = groundShipY;
        if (progress >= AnimationConfig.TAKEOFF_EXIT_START) {
            double exit = (progress - AnimationConfig.TAKEOFF_EXIT_START)
                    / (1 - AnimationConfig.TAKEOFF_EXIT_START);
            y = groundShipY - exit * (groundShipY + 180);
            scale = 1 - exit * 0.78;
        }

        boolean enginesOn = progress >= AnimationConfig.TAKEOFF_SHAKE_START;
        shipRenderer.renderAtScreen(gc, ship, width / 2 + shake,
                y + AnimationConfig.SHIP_HEIGHT * 0.28 * scale,
                -Math.PI / 2, AnimationConfig.SHIP_WIDTH / 22.0 * scale, enginesOn);

        if (progress < 0.38) {
            double dustProgress = progress / 0.38;
            drawDustPuff(gc, width / 2, groundY, 1 - dustProgress);
        }

        drawTransitionLabel(gc, "TAKING OFF FROM " + planetName.toUpperCase(),
                width / 2, height * 0.18, 0.95);
        drawTransitionFade(gc, progress, width, height);
    }

    private void renderBiomeSkyAndGround(GraphicsContext gc, String planetName,
                                         double width, double height) {
        Biome biome = BiomeRegistry.forPlanet(planetName);
        if (biome == null) biome = BiomeRegistry.forPlanet("Earth");

        gc.save();
        LinearGradient sky = new LinearGradient(
                0, 0, 0, height, false, CycleMethod.NO_CYCLE,
                new Stop(0, biome.skyTop()),
                new Stop(1, biome.skyBottom()));
        gc.setFill(sky);
        gc.fillRect(0, 0, width, height);

        double groundY = height * AnimationConfig.GROUND_LINE_FRACTION;
        gc.setFill(biome.ground());
        gc.fillRect(0, groundY, width, height - groundY);
        gc.setFill(biome.platform());
        gc.fillRect(0, groundY, width, 10);
        gc.setStroke(biome.accent());
        gc.setLineWidth(2);
        gc.strokeLine(0, groundY, width, groundY);
        gc.restore();
    }

    private void drawTransitionLabel(GraphicsContext gc, String text, double x,
                                     double y, double opacity) {
        gc.save();
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.color(1, 1, 1, opacity));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 22));
        gc.fillText(text, x, y);
        gc.restore();
    }

    private void drawTransitionFade(GraphicsContext gc, double progress,
                                    double width, double height) {
        if (progress < AnimationConfig.FADE_START) return;
        double fade = (progress - AnimationConfig.FADE_START)
                / (1 - AnimationConfig.FADE_START);
        gc.setFill(Color.web("#ffffff", Math.clamp(fade * 0.85, 0, 0.85)));
        gc.fillRect(0, 0, width, height);
    }

    private void drawDustPuff(GraphicsContext gc, double centerX,
                              double groundY, double strength) {
        gc.save();
        gc.setFill(Color.web("#e3d2b3", Math.max(0, strength * 0.75)));
        for (int i = -3; i <= 3; i++) {
            double size = 10 + Math.abs(i) * 2;
            double rise = (1 - strength) * (8 + Math.abs(i) * 3);
            gc.fillOval(centerX + i * 13 - size / 2,
                    groundY - size - rise, size, size * 0.55);
        }
        gc.restore();
    }
}