package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.paint.Color;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.platformer.ParticleSystem;

/** Draws pooled platformer particles. */
@Component
public final class ParticleRenderer {

    private final Color[] palette = new Color[ParticleSystem.PALETTE_SIZE];

    public ParticleRenderer() {
        setDustColor(Color.web("#b9a58a"));
        palette[ParticleSystem.PAL_YELLOW] = Color.web("#ffd24a");
        palette[ParticleSystem.PAL_WHITE] = Color.WHITE;
        palette[ParticleSystem.PAL_RED] = Color.web("#ff4a3a");
        palette[ParticleSystem.PAL_CYAN] = Color.web("#6fe8ff");
        palette[ParticleSystem.PAL_SMOKE] = Color.web("#6d6a66");
        palette[ParticleSystem.PAL_DEBRIS] = Color.web("#3a3a44");
        palette[ParticleSystem.PAL_GREEN] = Color.web("#7dff8a");
        palette[ParticleSystem.PAL_ORANGE] = Color.web("#ff8a2a");
    }

    public void setDustColor(Color color) { palette[ParticleSystem.PAL_DUST] = color; }

    public void render(GraphicsContext gc, ParticleSystem particles, double camX, double camY) {
        int count = particles.liveCount();
        if (count == 0) return;
        gc.save();
        gc.setGlobalBlendMode(BlendMode.SRC_OVER);
        for (int i = 0; i < count; i++) {
            byte kind = particles.kind(i);
            if (kind == ParticleSystem.SPARK || kind == ParticleSystem.RING) continue;
            double age = particles.age(i);
            double alpha = 1 - age;
            double x = particles.x(i) - camX;
            double y = particles.y(i) - camY;
            gc.setFill(palette[particles.palette(i)]);
            if (kind == ParticleSystem.DUST || kind == ParticleSystem.SMOKE) {
                double growth = kind == ParticleSystem.DUST ? 1.4 : 2.2;
                double opacity = kind == ParticleSystem.DUST ? 0.55 : 0.35;
                double radius = particles.size(i) * (1 + growth * age);
                gc.setGlobalAlpha(opacity * alpha);
                gc.fillOval(x - radius, y - radius, radius * 2, radius * 2);
            } else {
                double size = particles.size(i);
                gc.setGlobalAlpha(Math.min(1, alpha * 1.5));
                gc.fillRect(x - size / 2, y - size / 2, size, size);
            }
        }
        gc.setGlobalBlendMode(BlendMode.ADD);
        for (int i = 0; i < count; i++) {
            byte kind = particles.kind(i);
            if (kind != ParticleSystem.SPARK && kind != ParticleSystem.RING) continue;
            double age = particles.age(i);
            double alpha = 1 - age;
            double x = particles.x(i) - camX;
            double y = particles.y(i) - camY;
            gc.setStroke(palette[particles.palette(i)]);
            if (kind == ParticleSystem.SPARK) {
                gc.setGlobalAlpha(alpha);
                gc.setLineWidth(particles.size(i));
                gc.strokeLine(x, y, x - particles.vx(i) * 0.035,
                        y - particles.vy(i) * 0.035);
            } else {
                double radius = particles.size(i) * (0.25 + 1.75 * age);
                gc.setGlobalAlpha(0.8 * alpha);
                gc.setLineWidth(2);
                gc.strokeOval(x - radius, y - radius, radius * 2, radius * 2);
            }
        }
        gc.restore();
    }
}