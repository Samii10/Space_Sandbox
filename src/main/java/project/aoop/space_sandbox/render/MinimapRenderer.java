package project.aoop.space_sandbox.render;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.entity.Asteroid;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.service.AsteroidService;
import project.aoop.space_sandbox.service.NavigationService;
import project.aoop.space_sandbox.service.WarpService;

import java.util.ArrayList;
import java.util.List;

@Component
public class MinimapRenderer {

    private static final double WIDTH      = 246;
    private static final double HEIGHT     = 188;
    private static final double PADDING    = 14;
    private static final double MAX_RADIUS = HEIGHT / 2 - 29; // leave room for the header and footer
    private static final double MAX_DIST   = 6500;          // Neptune's orbit

    private static final Color ACCENT = Color.web("#4dffc8");

    private final ProceduralPlanetRenderer proceduralRenderer;
    private final AsteroidService          asteroidService;
    private final NavigationService         navigationService;
    private final WarpService warpService;

    public MinimapRenderer(ProceduralPlanetRenderer proceduralRenderer,
                           AsteroidService asteroidService, NavigationService navigationService,
                           WarpService warpService) {
        this.proceduralRenderer = proceduralRenderer;
        this.asteroidService    = asteroidService;
        this.navigationService  = navigationService;
        this.warpService = warpService;
    }

    private static double c01(double v) { return Math.max(0, Math.min(1, v)); }

    // same grey as AsteroidRenderer.rockColor
    private static Color rockColor(double tint) {
        double g    = 0.60 + 0.22 * tint;
        double warm = (tint - 0.5) * 0.05;
        return Color.color(c01(g + warm), c01(g), c01(g - warm));
    }

    private List<Asteroid> snapshotAsteroids() {
        try {
            return new ArrayList<>(asteroidService.getAsteroids());
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public void render(GraphicsContext gc, double canvasW,
                       Ship ship, List<Planet> planets) {

        double t   = System.nanoTime() / 1e9;
        double mx  = canvasW - WIDTH - PADDING;
        double my  = PADDING;
        double mcx = mx + WIDTH / 2;
        double mcy = my + HEIGHT / 2 + 5;

        // ── Background and border ──────────────────────────────────────────
        gc.setFill(Color.color(0.015, 0.025, 0.045, 0.94));
        gc.fillRoundRect(mx, my, WIDTH, HEIGHT, 10, 10);
        gc.setStroke(Color.color(0.68, 0.82, 0.96, 0.38));
        gc.setLineWidth(1);
        gc.strokeRoundRect(mx, my, WIDTH, HEIGHT, 10, 10);

        // Clip to minimap box
        gc.save();
        gc.beginPath();
        gc.rect(mx + 1, my + 1, WIDTH - 2, HEIGHT - 2);
        gc.clip();

        // ── Orbit rings (dotted, log scaled) ───────────────────────────────
        gc.setLineWidth(0.6);
        gc.setLineDashes(2, 4);
        for (Planet p : planets) {
            double logR = logScale(p.getSemiMajorAxis());
            gc.setStroke(Color.color(1, 1, 1, 0.10));
            gc.strokeOval(mcx - logR, mcy - logR, logR * 2, logR * 2);
        }
        gc.setLineDashes((double[]) null);

        // ── Sun ───────────────────────────────────────────────────────────
        gc.setFill(Color.web("#ffe066"));
        gc.fillOval(mcx - 4, mcy - 4, 8, 8);

        // ── Ship position (needed for incoming warning lines) ──────────────
        double[] sm     = worldToMinimap(ship.getX(), ship.getY(), mcx, mcy);
        double rawSx    = sm[0];
        double rawSy    = sm[1];
        double sx       = Math.max(mx + 5, Math.min(mx + WIDTH - 5, rawSx));
        double sy       = Math.max(my + 5, Math.min(my + HEIGHT - 5, rawSy));
        boolean offEdge = rawSx < mx || rawSx > mx + WIDTH || rawSy < my || rawSy > my + HEIGHT;
        String targetName = navigationService.getTarget();
        Planet trackedPlanet = planets.stream()
                .filter(planet -> planet.getName().equals(targetName))
                .findFirst().orElse(null);

        // ── Asteroids: normal rocks (under the planets) ────────────────────
        List<Asteroid> asteroids = snapshotAsteroids();
        int incomingCount = 0;

        for (Asteroid a : asteroids) {
            if (a.getKind() == Asteroid.Kind.INCOMING) { incomingCount++; continue; }
            double[] ap = worldToMinimap(a.getX(), a.getY(), mcx, mcy);
            double ax = Math.max(mx + 4, Math.min(mx + WIDTH - 4, ap[0]));
            double ay = Math.max(my + 4, Math.min(my + HEIGHT - 4, ap[1]));

            Color rc = rockColor(a.getTint());
            gc.setFill(Color.color(rc.getRed(), rc.getGreen(), rc.getBlue(), 0.8));
            gc.fillOval(ax - 1, ay - 1, 2, 2);
        }

        if (trackedPlanet != null) {
            double[] targetPoint = worldToMinimap(
                    trackedPlanet.getX(), trackedPlanet.getY(), mcx, mcy);
            gc.setStroke(Color.color(0.30, 1.0, 0.78, 0.44));
            gc.setLineWidth(1);
            gc.setLineDashes(4, 4);
            gc.strokeLine(sx, sy, targetPoint[0], targetPoint[1]);
            gc.setLineDashes((double[]) null);
        }

        // ── Planets (same procedural renderer as the big map) ──────────────
        for (Planet p : planets) {
            double[] mp = worldToMinimap(p.getX(), p.getY(), mcx, mcy);

            // Skip if outside bounds
            if (mp[0] < mx || mp[0] > mx + WIDTH || mp[1] < my || mp[1] > my + HEIGHT) continue;

            double dotR = Math.max(4, Math.min(7, p.getRadius() * 0.18));

            proceduralRenderer.drawAt(gc, p.getName(), mp[0], mp[1], dotR, p.getColor());

            if (p == trackedPlanet) {
                double ring = dotR + 4;
                gc.setStroke(ACCENT);
                gc.setLineWidth(2);
                gc.strokeOval(mp[0] - ring, mp[1] - ring, ring * 2, ring * 2);
            }

            // drawAt may change font/alignment, so reset before label
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 9));
            gc.setTextAlign(TextAlignment.LEFT);

            double lx = mp[0] + dotR + 3;
            double ly = mp[1] + 3;
            gc.setFill(Color.color(0, 0, 0, 0.95));
            gc.fillText(p.getName(), lx + 1, ly + 1);
            gc.setFill(Color.WHITE);
            gc.fillText(p.getName(), lx, ly);
        }

        for (var gate : warpService.gates()) {
            var position = warpService.position(gate);
            double[] point = worldToMinimap(position.x(), position.y(), mcx, mcy);
            if (point[0] < mx || point[0] > mx + WIDTH
                    || point[1] < my || point[1] > my + HEIGHT) continue;
            gc.setFill(warpService.isUnlocked()
                    ? Color.web("#c7a8ff") : Color.web("#a64048"));
            gc.fillOval(point[0] - 3.5, point[1] - 3.5, 7, 7);
            gc.setStroke(Color.WHITE);
            gc.setLineWidth(1);
            gc.strokeOval(point[0] - 4.5, point[1] - 4.5, 9, 9);
        }

        // ── Asteroids: incoming (on top of everything) ─────────────────────
        for (Asteroid a : asteroids) {
            if (a.getKind() != Asteroid.Kind.INCOMING) continue;

            double[] ap = worldToMinimap(a.getX(), a.getY(), mcx, mcy);
            double ax = Math.max(mx + 5, Math.min(mx + WIDTH - 5, ap[0]));
            double ay = Math.max(my + 5, Math.min(my + HEIGHT - 5, ap[1]));

            // dashed warning line to the ship
            gc.setStroke(Color.color(1, 0.3, 0.25, 0.72));
            gc.setLineWidth(1.2);
            gc.setLineDashes(2, 3);
            gc.setLineDashOffset(-t * 15);
            gc.strokeLine(ax, ay, sx, sy);
            gc.setLineDashes((double[]) null);
            gc.setLineDashOffset(0);

            gc.setFill(Color.web("#ff6258"));
            gc.fillOval(ax - 3, ay - 3, 6, 6);
        }

        // ── Ship marker ────────────────────────────────────────────────────
        gc.save();
        gc.translate(sx, sy);
        gc.rotate(Math.toDegrees(ship.getAngle()));
        gc.setFill(ACCENT);
        gc.fillPolygon(new double[]{6, -4, -4}, new double[]{0, -3, 3}, 3);
        gc.restore();

        // Pulsing ring indicator when ship is at edge
        if (offEdge) {
            gc.setStroke(ACCENT);
            gc.setLineWidth(2);
            gc.strokeOval(sx - 6, sy - 6, 12, 12);
        }

        gc.restore(); // end clip

        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
        gc.setFill(Color.WHITE);
        gc.fillText("SYSTEM MAP", mx + 12, my + 23);
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFill(Color.color(1, 1, 1, 0.82));
        gc.fillText("M: OPEN", mx + WIDTH - 12, my + 23);
        if (incomingCount > 0) {
            gc.setTextAlign(TextAlignment.LEFT);
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 9));
            gc.setFill(Color.web("#ff6258"));
            gc.fillText("INCOMING " + incomingCount, mx + 12, my + 39);
        }
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 10));
        gc.setFill(ACCENT);
        gc.fillText(trackedPlanet == null ? "NO TARGET" : "TARGET: " + targetName,
                mx + 12, my + HEIGHT - 10);
        gc.setTextAlign(TextAlignment.LEFT);
    }

    // Log scale: converts world distance to minimap pixels
    // Inner planets spread out, outer planets compressed
    private double logScale(double worldDist) {
        if (worldDist <= 0) return 0;
        return (Math.log(worldDist) / Math.log(MAX_DIST)) * MAX_RADIUS;
    }

    // Converts any world (x, y) to minimap screen position using log scale
    private double[] worldToMinimap(double wx, double wy, double mcx, double mcy) {
        double dist = Math.sqrt(wx * wx + wy * wy);
        if (dist < 0.001) return new double[]{mcx, mcy};

        double scaledDist = logScale(dist);
        double mx = mcx + (wx / dist) * scaledDist;
        double my = mcy + (wy / dist) * scaledDist;
        return new double[]{mx, my};
    }

    public boolean isClickOnMinimap(double mouseX, double mouseY,
                                    double canvasW, double canvasH) {
        double mx = canvasW - WIDTH - PADDING;
        double my = PADDING;
        return mouseX >= mx && mouseX <= mx + WIDTH && mouseY >= my && mouseY <= my + HEIGHT;
    }
}