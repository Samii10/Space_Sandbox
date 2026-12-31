package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.camera.GameCamera;
import project.aoop.space_sandbox.entity.CelestialBody;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Star;

import java.util.List;
import java.util.Random;

@Component
public class StarfieldRenderer {
    private static final double[] ALPHAS = {0.35, 0.60, 0.90};
    private static final double[] SIZES  = {0.8,  1.2,  1.8};
    private static final double[] SPEEDS = {0.02, 0.05, 0.10};
    private static final int[] COUNTS   = {120,  80,   50};
    private static final int MILKY_WAY_STAR_COUNT = 72;
    private static final double MILKY_WAY_PARALLAX = 0.009;
    private static final LinearGradient MILKY_WAY_GLOW = new LinearGradient(
            0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
            new Stop(0.0, Color.color(0.48, 0.52, 0.82, 0.0)),
            new Stop(0.22, Color.color(0.42, 0.45, 0.76, 0.08)),
            new Stop(0.48, Color.color(0.72, 0.66, 0.86, 0.18)),
            new Stop(0.63, Color.color(0.57, 0.59, 0.82, 0.15)),
            new Stop(0.82, Color.color(0.35, 0.39, 0.70, 0.06)),
            new Stop(1.0, Color.color(0.35, 0.39, 0.70, 0.0)));
    private static final LinearGradient MILKY_WAY_DUST = new LinearGradient(
            0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
            new Stop(0.0, Color.color(0.01, 0.01, 0.03, 0.0)),
            new Stop(0.42, Color.color(0.01, 0.01, 0.03, 0.0)),
            new Stop(0.50, Color.color(0.01, 0.01, 0.03, 0.25)),
            new Stop(0.58, Color.color(0.01, 0.01, 0.03, 0.0)),
            new Stop(1.0, Color.color(0.01, 0.01, 0.03, 0.0)));

    private final double[][] stars = new double[250][2];
    private final double[][] milkyWayStars = new double[MILKY_WAY_STAR_COUNT][3];

    public StarfieldRenderer() {
        for (int i = 0; i < stars.length; i++) {
            stars[i][0] = Math.random();
            stars[i][1] = Math.random();
        }
        Random random = new Random(0x4d494c4b59574159L);
        for (double[] star : milkyWayStars) {
            star[0] = random.nextDouble() * 2 - 1;
            star[1] = random.nextGaussian() * 0.22;
            star[2] = 0.65 + random.nextDouble() * 1.1;
        }
    }

    public void render(GraphicsContext gc, GameCamera camera, double w, double h) {
        render(gc, camera, w, h, 0);
    }

    public void render(GraphicsContext gc, GameCamera camera, double w, double h,
                       Star sun, List<Planet> planets) {
        render(gc, camera, w, h, interstellarVisibility(camera.getX(), camera.getY(), sun, planets));
    }

    private void render(GraphicsContext gc, GameCamera camera, double w, double h,
                        double milkyWayVisibility) {
        // Black background first
        gc.setFill(Color.web("#000008"));
        gc.fillRect(0, 0, w, h);

        if (milkyWayVisibility > 0.01) {
            drawMilkyWay(gc, camera, w, h, milkyWayVisibility);
        }

        int offset = 0;
        for (int layer = 0; layer < 3; layer++) {
            gc.setFill(Color.color(1, 1, 1, ALPHAS[layer]));
            for (int i = offset; i < offset + COUNTS[layer]; i++) {
                double sx = mod(stars[i][0] * w - camera.getX() * SPEEDS[layer], w);
                double sy = mod(stars[i][1] * h - camera.getY() * SPEEDS[layer], h);
                gc.fillOval(sx, sy, SIZES[layer], SIZES[layer]);
            }
            offset += COUNTS[layer];
        }
    }

    static double interstellarVisibility(double x, double y, Star sun, List<Planet> planets) {
        if (sun == null) return 0;
        double visibility = bodyVisibility(x, y, sun);
        if (planets != null) {
            for (Planet planet : planets) {
                visibility = Math.min(visibility, bodyVisibility(x, y, planet));
                if (visibility == 0) return 0;
            }
        }
        return visibility;
    }

    private static double bodyVisibility(double x, double y, CelestialBody body) {
        double distance = Math.hypot(x - body.getX(), y - body.getY());
        double influenceRadius = Math.max(body.getGravityRadius(), body.getRadius() * 2.5);
        double fadeStart = influenceRadius * 1.25;
        double fadeEnd = influenceRadius * 3.0;
        double progress = Math.clamp((distance - fadeStart) / (fadeEnd - fadeStart), 0, 1);
        return progress * progress * (3 - 2 * progress);
    }

    private void drawMilkyWay(GraphicsContext gc, GameCamera camera,
                              double width, double height, double visibility) {
        double bandWidth = Math.hypot(width, height) * 1.7;
        double bandHeight = Math.min(width, height) * 0.34;
        gc.save();
        gc.translate(width / 2 - camera.getX() * MILKY_WAY_PARALLAX,
                height / 2 - camera.getY() * MILKY_WAY_PARALLAX);
        gc.rotate(-22);
        gc.setGlobalAlpha(visibility);
        gc.setFill(MILKY_WAY_GLOW);
        gc.fillRect(-bandWidth / 2, -bandHeight / 2, bandWidth, bandHeight);
        gc.setFill(MILKY_WAY_DUST);
        gc.fillRect(-bandWidth / 2, -bandHeight * 0.42, bandWidth, bandHeight * 0.84);
        gc.setFill(Color.WHITE);
        gc.setGlobalAlpha(visibility * 0.38);
        for (double[] star : milkyWayStars) {
            double size = star[2];
            gc.fillOval(star[0] * bandWidth * 0.48,
                    star[1] * bandHeight, size, size);
        }
        gc.restore();
    }

    private double mod(double v, double range) {
        return ((v % range) + range) % range;
    }
}