package project.aoop.space_sandbox.render;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.camera.GameCamera;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.Star;
import project.aoop.space_sandbox.input.InputHandler;
import project.aoop.space_sandbox.engine.PlatformerState;
import project.aoop.space_sandbox.platformer.PlatformerPlayer;
import project.aoop.space_sandbox.platformer.PlatformerCamera;
import project.aoop.space_sandbox.platformer.PlatformerProjectile;
import project.aoop.space_sandbox.platformer.PlatformerTile;
import project.aoop.space_sandbox.platformer.Biome;
import project.aoop.space_sandbox.service.CombatService;
import project.aoop.space_sandbox.service.DockingService;
import project.aoop.space_sandbox.service.EnemyService;
import project.aoop.space_sandbox.service.LevelService;
import project.aoop.space_sandbox.service.NavigationService;
import project.aoop.space_sandbox.service.SlingshotRoute;
import project.aoop.space_sandbox.service.SlingshotService;
import project.aoop.space_sandbox.service.ResearchObjective;
import project.aoop.space_sandbox.service.WarpService;
import project.aoop.space_sandbox.config.AnimationConfig;
import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.config.SlingshotProperties;
import project.aoop.space_sandbox.platformer.BiomeRegistry;
import project.aoop.space_sandbox.platformer.PlatformerEnemy;
import project.aoop.space_sandbox.platformer.PlatformerEnemyAnimation;
import project.aoop.space_sandbox.platformer.PlatformerRelay;
import project.aoop.space_sandbox.story.StoryDirector;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class GameRenderer {

    private record PilotPalette(Color outline, Color accent, Color glow, Color glowDim,
                                Color glowHot, Color flameCore, Color deep, Color base,
                                Color mid, Color shadow, Color light) {}

    private static final PilotPalette PILOT_BLUE = new PilotPalette(
            Color.web("#0b0c1d"), Color.web("#ff8a1f"), Color.web("#33e0f0"),
            Color.web("#0b8fa3"), Color.web("#7ff4ff"), Color.web("#8ff6ff"),
            Color.web("#1f2459"), Color.web("#434b96"), Color.web("#2a3068"),
            Color.color(0.05, 0.07, 0.20), Color.color(0.55, 0.62, 1.00));

    private static final PilotPalette PILOT_RED = new PilotPalette(
            Color.web("#1a0709"), Color.web("#ffc233"), Color.web("#ff7a66"),
            Color.web("#8f2a1c"), Color.web("#ffb09e"), Color.web("#ffc9b8"),
            Color.web("#4d141c"), Color.web("#a33445"), Color.web("#62202b"),
            Color.color(0.20, 0.04, 0.05), Color.color(1.00, 0.58, 0.58));

    private Canvas          canvas;
    private GraphicsContext gc;

    private final GameCamera               camera;
    private final StarfieldRenderer        starfieldRenderer;
    private final ShipRenderer             shipRenderer;
    private final PlanetRenderer           planetRenderer;
    private final MinimapRenderer          minimapRenderer;
    private final HUDRenderer              hudRenderer;
    private final SolarSystemMap           solarSystemMap;
    private final ProceduralPlanetRenderer proceduralRenderer;
    private final BulletRenderer           bulletRenderer;
    private final EnemyRenderer            enemyRenderer;
    private final NavigationService        navigationService;
    private final LevelService             levelService;
    private final CombatService            combatService;
    private final EnemyService            enemyService;
    private final SlingshotProperties     slingshotProperties;
    private final SlingshotService        slingshotService;
    private final DockingService           dockingService;
    private final ResearchObjective        researchObjective;
    private final WarpService              warpService;
    private final Star                     star;
    private final List<Planet>             planets;
    private final AsteroidRenderer         asteroidRenderer;
    private final AsteroidWarningRenderer  asteroidWarningRenderer;
    private final RemoteShipRenderer       remoteShipRenderer;
    private final CoopHudRenderer          coopHudRenderer;
    private final TempMenu                 tempMenu;
    private final BoostHudRenderer         boostHudRenderer;
    private final ResourcePickupRenderer   pickupRenderer;
    private final ShipUpgradeScreen        shipUpgradeScreen;
    private final PlatformerRenderCache platformerRenderCache;
    private final InputHandler inputHandler;
    private boolean earthWasActive;
    private boolean marsWasActive;
    private boolean venusWasActive;
    private boolean uranusWasActive;
    private boolean mercuryWasActive;
    private String transientHint = "";
    private long transientHintExpiresAt;
    private record PlatformerActor(PlatformerEnemy enemy, double feetY,
                                   double screenX, double y) {
        private boolean isPlayer() { return enemy == null; }
    }

    private record EnemyPose(double legSwing, double armSwing, double bob,
                             double lean, double recoil) {
        private EnemyPose blendWith(EnemyPose next, double amount) {
            return new EnemyPose(
                    legSwing + (next.legSwing - legSwing) * amount,
                    armSwing + (next.armSwing - armSwing) * amount,
                    bob + (next.bob - bob) * amount,
                    lean + (next.lean - lean) * amount,
                    recoil + (next.recoil - recoil) * amount);
        }
    }

    public GameRenderer(GameCamera camera, StarfieldRenderer starfieldRenderer,
                        ShipRenderer shipRenderer, PlanetRenderer planetRenderer,
                        MinimapRenderer minimapRenderer, HUDRenderer hudRenderer,
                        SolarSystemMap solarSystemMap,
                        ProceduralPlanetRenderer proceduralRenderer,
                        BulletRenderer bulletRenderer,
                        EnemyRenderer enemyRenderer,
                        NavigationService navigationService,
                        LevelService levelService,
                        SlingshotProperties slingshotProperties,
                        SlingshotService slingshotService,
                        DockingService dockingService,
                        ResearchObjective researchObjective,
                        WarpService warpService,
                        CombatService combatService,
                        EnemyService enemyService,
                        AsteroidRenderer asteroidRenderer,
                        AsteroidWarningRenderer asteroidWarningRenderer,
                        RemoteShipRenderer remoteShipRenderer,
                        CoopHudRenderer coopHudRenderer,
                        TempMenu tempMenu,
                        BoostHudRenderer boostHudRenderer,
                        ResourcePickupRenderer pickupRenderer,
                        ShipUpgradeScreen shipUpgradeScreen,
                        PlatformerRenderCache platformerRenderCache,
                        InputHandler inputHandler,
                        Star star, List<Planet> planets) {
        this.camera                  = camera;
        this.starfieldRenderer       = starfieldRenderer;
        this.shipRenderer            = shipRenderer;
        this.planetRenderer          = planetRenderer;
        this.minimapRenderer         = minimapRenderer;
        this.hudRenderer             = hudRenderer;
        this.solarSystemMap          = solarSystemMap;
        this.proceduralRenderer      = proceduralRenderer;
        this.bulletRenderer          = bulletRenderer;
        this.enemyRenderer           = enemyRenderer;
        this.navigationService       = navigationService;
        this.levelService            = levelService;
        this.slingshotProperties     = slingshotProperties;
        this.slingshotService        = slingshotService;
        this.dockingService          = dockingService;
        this.researchObjective       = researchObjective;
        this.warpService             = warpService;
        this.combatService           = combatService;
        this.enemyService            = enemyService;
        this.star                    = star;
        this.asteroidRenderer        = asteroidRenderer;
        this.asteroidWarningRenderer = asteroidWarningRenderer;
        this.remoteShipRenderer      = remoteShipRenderer;
        this.coopHudRenderer         = coopHudRenderer;
        this.tempMenu                = tempMenu;
        this.boostHudRenderer        = boostHudRenderer;
        this.pickupRenderer          = pickupRenderer;
        this.shipUpgradeScreen       = shipUpgradeScreen;
        this.platformerRenderCache   = platformerRenderCache;
        this.inputHandler            = inputHandler;
        this.planets                 = planets;
    }

    public void setCanvas(Canvas canvas) {
        this.canvas = canvas;
        this.gc     = canvas.getGraphicsContext2D();
    }

    // ── Restart ──────────────────────────────────────────────────────────

    private void doRestart() {
        asteroidWarningRenderer.resetAnimation();
        solarSystemMap.close();
        navigationService.clearTarget();
    }

    // Called by JavaFXLauncher on mouse release
    // Handles restart button, map and minimap — shooting is handled by InputHandler
    public void handleClick(double x, double y) {
        if (canvas == null) return;

        // Restart the game when the destroyed-state button is clicked.
        if (asteroidWarningRenderer.isRestartButtonHit(x, y)) {
            doRestart();
            return;
        }

        double w = canvas.getWidth(), h = canvas.getHeight();

        if (solarSystemMap.isOpen()) {
            solarSystemMap.handleClick(x, y, w, h, planets, navigationService);
        } else if (minimapRenderer.isClickOnMinimap(x, y, w, h)) {
            solarSystemMap.open();
        }
    }
    public void render(Ship ship, boolean thrusting) {
        if (gc == null) return;
        double w = canvas.getWidth(), h = canvas.getHeight();

        // World layers — back to front
        starfieldRenderer.render(gc, camera, w, h);
        planetRenderer.drawOrbitRings(gc, planets);
        // Draw ALL gravity zones — color tells the player exactly what each planet is
        for (Planet planet : planets) {
            drawPlanetGravityZone(gc, planet, ship);
        }
        drawSunGravityZone(gc, ship);
        proceduralRenderer.drawSun(gc, star);
        // Kuiper belt
        proceduralRenderer.drawKuiperBelt(gc, star, planets, System.nanoTime() / 1e9);
        planets.forEach(p -> proceduralRenderer.drawPlanet(gc, p));
        drawPlanetGates();
        drawWarpGates(w, h);
        drawMercuryStation(ship, w, h);
        drawResearchCanisters(ship, w, h);
        drawSlingshotEntryArcs(ship);
        asteroidRenderer.render(gc);
        pickupRenderer.renderWorld(gc);
        bulletRenderer.render(gc, combatService.getBullets()); // bullets behind ship
        enemyRenderer.render(gc, ship);
        shipRenderer.render(gc, camera, ship, thrusting);
        remoteShipRenderer.render(gc);

        // HUD — always on top
        minimapRenderer.render(gc, w, h, ship, star, planets);
        hudRenderer.render(gc, ship, planets);
        hudRenderer.drawLockWarnings(gc, ship, planets);
        solarSystemMap.render(gc, w, h, ship, star, planets, navigationService);
        asteroidWarningRenderer.render(gc, ship);
        coopHudRenderer.render(gc, w, h);
        boostHudRenderer.render(gc, w, h);
        pickupRenderer.renderPopups(gc);
        drawTransientHint(w, h);
        Planet nearbyGate = getNearbyPlanetGate(ship);
        if (nearbyGate != null) drawGateLandingHint(nearbyGate);
        drawCrosshair();
        shipUpgradeScreen.render(gc, w, h);
    }

    public void showHint(String text) {
        transientHint = text == null ? "" : text;
        transientHintExpiresAt = System.nanoTime() + 4_000_000_000L;
    }

    private void drawTransientHint(double width, double height) {
        if (transientHint.isBlank() || System.nanoTime() > transientHintExpiresAt) return;
        gc.save();
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 14));
        gc.setFill(Color.web("#b9f8ff", 0.95));
        gc.fillText(transientHint, width / 2, height * 0.88);
        gc.restore();
    }

    private void drawMercuryStation(Ship ship, double width, double height) {
        if (levelService.getLevel() < 2) return;
        Planet mercury = planets.stream()
                .filter(planet -> planet.getName().equalsIgnoreCase("Mercury"))
                .findFirst().orElse(null);
        if (mercury == null) return;
        double worldX = dockingService.stationX(mercury);
        double worldY = dockingService.stationY(mercury);
        double x = camera.toScreenX(worldX);
        double y = camera.toScreenY(worldY);
        double scale = Math.max(0.45, camera.getZoom());

        gc.save();
        gc.setStroke(Color.web("#9ba7b6"));
        gc.setLineWidth(Math.max(1, 3 * scale));
        gc.strokeLine(x - 34 * scale, y, camera.toScreenX(mercury.getX()),
                camera.toScreenY(mercury.getY()));
        gc.setFill(Color.web("#171d2b"));
        gc.fillRoundRect(x - 25 * scale, y - 12 * scale,
                50 * scale, 24 * scale, 8 * scale, 8 * scale);
        gc.setStroke(Color.web("#d0d5df"));
        gc.setLineWidth(Math.max(1, 2 * scale));
        gc.strokeRoundRect(x - 25 * scale, y - 12 * scale,
                50 * scale, 24 * scale, 8 * scale, 8 * scale);
        gc.setFill(Color.web("#38506b"));
        gc.fillRect(x - 43 * scale, y - 3 * scale, 17 * scale, 6 * scale);
        gc.fillRect(x + 26 * scale, y - 3 * scale, 17 * scale, 6 * scale);

        if (Math.hypot(ship.getX() - worldX, ship.getY() - worldY)
                <= dockingService.guideRadius() * 3
                && dockingService.state() == DockingService.State.FREE) {
            double radius = dockingService.guideRadius() * scale;
            double pulse = 0.58 + 0.35 * Math.sin(System.nanoTime() / 1e9 * 4);
            gc.setGlobalAlpha(pulse);
            gc.setStroke(Color.web("#66e9ff"));
            gc.setLineWidth(2);
            gc.strokeOval(x - radius, y - radius, radius * 2, radius * 2);
            gc.setGlobalAlpha(1);
        }
        if (dockingService.state() == DockingService.State.DOCKING) {
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 13));
            gc.setFill(Color.web("#b9f8ff"));
            gc.fillText("DOCKING...", x, y - 31 * scale);
        }
        gc.restore();
    }

    private void drawResearchCanisters(Ship ship, double width, double height) {
        if (levelService.getLevel() != 2) return;
        Planet mercury = planets.stream()
                .filter(planet -> planet.getName().equalsIgnoreCase("Mercury"))
                .findFirst().orElse(null);
        if (mercury == null) return;
        var station = dockingService;
        var collected = researchObjective.collectedIds();
        for (ResearchObjective.Canister canister : researchObjective.canisters()) {
            if (canister.collected(collected)) continue;
            double x = camera.toScreenX(researchObjective.worldX(canister, mercury));
            double y = camera.toScreenY(researchObjective.worldY(canister, mercury));
            if (x < 12 || x > width - 12 || y < 12 || y > height - 12) {
                drawResearchEdgeIndicator(x, y, width, height);
                continue;
            }
            double size = 8;
            gc.save();
            gc.setFill(Color.web("#ffbf4a"));
            gc.setStroke(Color.web("#fff0b0"));
            gc.setLineWidth(1.5);
            gc.fillPolygon(new double[]{x, x + size, x, x - size},
                    new double[]{y - size, y, y + size, y}, 4);
            gc.strokePolygon(new double[]{x, x + size, x, x - size},
                    new double[]{y - size, y, y + size, y}, 4);
            gc.restore();
        }
    }

    private void drawResearchEdgeIndicator(double x, double y,
                                           double width, double height) {
        double centerX = width / 2;
        double centerY = height / 2;
        double dx = x - centerX;
        double dy = y - centerY;
        if (Math.hypot(dx, dy) < 1e-9) return;
        double scale = Math.min((centerX - 24) / Math.max(1, Math.abs(dx)),
                (centerY - 24) / Math.max(1, Math.abs(dy)));
        double edgeX = Math.max(16, Math.min(width - 16, centerX + dx * scale));
        double edgeY = Math.max(16, Math.min(height - 16, centerY + dy * scale));
        gc.save();
        gc.setFill(Color.web("#ffbf4a", 0.9));
        gc.fillOval(edgeX - 5, edgeY - 5, 10, 10);
        gc.restore();
    }

    private void drawWarpGates(double width, double height) {
        double pulse = 0.6 + 0.35 * Math.sin(System.nanoTime() / 1e9 * 3.2);
        for (var gate : warpService.gates()) {
            var position = warpService.position(gate);
            double x = camera.toScreenX(position.x());
            double y = camera.toScreenY(position.y());
            if (x < -gate.ringRadius() || x > width + gate.ringRadius()
                    || y < -gate.ringRadius() || y > height + gate.ringRadius()) {
                drawWarpEdgeIndicator(x, y, width, height, warpService.isUnlocked());
                continue;
            }
            double radius = Math.max(12, gate.ringRadius() * camera.getZoom());
            Color energy = warpService.isUnlocked()
                    ? Color.web("#b69aff") : Color.web("#9b343b");
            gc.save();
            gc.translate(x, y);
            gc.setGlobalAlpha(warpService.isUnlocked() ? pulse : 0.72);
            gc.setFill(warpService.isUnlocked()
                    ? Color.color(0.55, 0.38, 1, 0.22)
                    : Color.color(0.35, 0.05, 0.08, 0.18));
            gc.fillOval(-radius * 0.72, -radius * 0.72,
                    radius * 1.44, radius * 1.44);
            gc.setStroke(Color.web("#17121f"));
            gc.setLineWidth(Math.max(5, radius * 0.18));
            gc.strokeOval(-radius, -radius, radius * 2, radius * 2);
            gc.setStroke(energy);
            gc.setLineWidth(Math.max(2, radius * 0.055));
            gc.strokeOval(-radius, -radius, radius * 2, radius * 2);
            gc.rotate(System.nanoTime() / 1e9 * 22);
            for (int i = 0; i < 6; i++) {
                double angle = i * Math.PI / 3;
                double inner = radius * 0.78;
                double outer = radius * 1.04;
                gc.setStroke(Color.web("#ddcaff"));
                gc.setLineWidth(Math.max(2, radius * 0.045));
                gc.strokeLine(Math.cos(angle) * inner, Math.sin(angle) * inner,
                        Math.cos(angle) * outer, Math.sin(angle) * outer);
            }
            if (warpService.isUnlocked()) {
                gc.setFill(Color.color(0.65, 0.47, 1, 0.44));
                gc.fillOval(-radius * 0.62, -radius * 0.62,
                        radius * 1.24, radius * 1.24);
                gc.setStroke(Color.color(0.9, 0.85, 1, 0.7));
                gc.setLineWidth(2);
                gc.strokeOval(-radius * 0.5, -radius * 0.5,
                        radius, radius);
            }
            gc.setGlobalAlpha(1);
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 10));
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setFill(Color.web(warpService.isUnlocked() ? "#d8caff" : "#d07878"));
            gc.fillText(gate.id().replace('_', ' '), 0, -radius - 8);
            gc.restore();
        }
    }

    private void drawWarpEdgeIndicator(double x, double y, double width,
                                       double height, boolean active) {
        double centerX = width / 2;
        double centerY = height / 2;
        double dx = x - centerX;
        double dy = y - centerY;
        if (Math.hypot(dx, dy) < 1e-9) return;
        double scale = Math.min((centerX - 24) / Math.max(1, Math.abs(dx)),
                (centerY - 24) / Math.max(1, Math.abs(dy)));
        double edgeX = Math.max(16, Math.min(width - 16, centerX + dx * scale));
        double edgeY = Math.max(16, Math.min(height - 16, centerY + dy * scale));
        gc.save();
        gc.setFill(active ? Color.web("#c7a8ff") : Color.web("#a64048"));
        gc.fillOval(edgeX - 6, edgeY - 6, 12, 12);
        gc.restore();
    }

    private void drawCrosshair() {
        if (!inputHandler.hasMouse() || solarSystemMap.isOpen()) return;
        double x = inputHandler.getMouseX();
        double y = inputHandler.getMouseY();
        gc.save();
        gc.setStroke(Color.color(0.35, 1.0, 0.83, 0.9));
        gc.setFill(Color.color(0.35, 1.0, 0.83, 0.9));
        gc.setLineWidth(1.4);
        gc.strokeOval(x - 7, y - 7, 14, 14);
        gc.strokeLine(x - 12, y, x - 4, y);
        gc.strokeLine(x + 4, y, x + 12, y);
        gc.strokeLine(x, y - 12, x, y - 4);
        gc.strokeLine(x, y + 4, x, y + 12);
        gc.fillOval(x - 1.5, y - 1.5, 3, 3);
        gc.restore();
    }

    private void drawSlingshotEntryArcs(Ship ship) {
        double pulse = 0.65 + 0.25 * Math.sin(System.nanoTime() / 1e9 * 4);
        for (SlingshotRoute route : slingshotProperties.routes()) {
            if (levelService.getLevel() < route.minLevel()) continue;
            Planet from = planets.stream()
                    .filter(planet -> planet.getName().equalsIgnoreCase(route.from()))
                    .findFirst().orElse(null);
            Planet to = planets.stream()
                    .filter(planet -> planet.getName().equalsIgnoreCase(route.to()))
                    .findFirst().orElse(null);
            if (from == null || to == null) continue;
            double dx = ship.getX() - from.getX();
            double dy = ship.getY() - from.getY();
            double gateWorldRadius = from.getRadius() * route.gateRadiusFactor();
            if (Math.hypot(dx, dy) > gateWorldRadius * 3) continue;

            double cx = camera.toScreenX(from.getX());
            double cy = camera.toScreenY(from.getY());
            double radius = gateWorldRadius * camera.getZoom();
            double entry = Math.atan2(-(to.getY() - from.getY()),
                    -(to.getX() - from.getX()));
            double centerDeg = -Math.toDegrees(entry);
            double half = route.entryHalfAngleDeg();
            boolean wrongFlash = slingshotService.isWrongFlash(route.id());

            gc.save();
            gc.setGlobalAlpha(pulse);
            gc.setLineWidth(4);
            gc.setStroke(wrongFlash ? Color.web("#ff4a4a")
                    : Color.web("#4fe3f2", 0.8));
            gc.strokeArc(cx - radius, cy - radius, 2 * radius, 2 * radius,
                    centerDeg - half, 2 * half, ArcType.OPEN);
            for (int i = -2; i <= 2; i++) {
                double angle = Math.toRadians(-(centerDeg + i * half / 2.5));
                double x = cx + Math.cos(angle) * radius;
                double y = cy + Math.sin(angle) * radius;
                double innerX = cx + Math.cos(angle) * (radius - 18);
                double innerY = cy + Math.sin(angle) * (radius - 18);
                gc.strokeLine(x, y, innerX, innerY);
            }
            gc.setGlobalAlpha(1);
            gc.setFill(wrongFlash ? Color.web("#ff7777") : Color.web("#b9f8ff"));
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 11));
            gc.setTextAlign(TextAlignment.CENTER);
            gc.fillText(route.from() + " SLINGSHOT → " + route.to(), cx, cy - radius - 12);
            gc.restore();
        }
    }

    public void renderSlingshotOverlay(String from, String to, double progress,
                                       double width, double height) {
        if (gc == null) return;
        gc.save();
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 18));
        gc.setFill(Color.web("#b9f8ff"));
        gc.fillText("SLINGSHOT: " + from + "  →  " + to, width / 2, height * 0.16);
        gc.setFill(Color.color(1, 1, 1, 0.18));
        gc.fillRoundRect(width / 2 - 120, height * 0.19, 240, 6, 6, 6);
        gc.setFill(Color.web("#60eaff"));
        gc.fillRoundRect(width / 2 - 120, height * 0.19,
                240 * Math.max(0, Math.min(1, progress)), 6, 6, 6);
        gc.restore();
    }

    public void renderWarpTunnel(double progress) {
        if (gc == null) return;
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        double centerX = width / 2;
        double centerY = height / 2;
        double maxRadius = Math.hypot(width, height) / 2;
        double intensity = Math.sin(Math.PI * progress);
        double time = System.nanoTime() / 1e9;
        gc.setFill(new RadialGradient(0, 0, centerX, centerY, maxRadius,
                false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#f2e8ff")),
                new Stop(0.15, Color.web("#8a5cff")),
                new Stop(0.6, Color.web("#1b0b3a")),
                new Stop(1, Color.BLACK)));
        gc.fillRect(0, 0, width, height);
        gc.setLineCap(StrokeLineCap.ROUND);
        for (int i = 0; i < 160; i++) {
            double angle = warpHash(i) * Math.PI * 2;
            double speed = 0.35 + warpHash(i + 7);
            double distance = (time * speed * 0.9 + warpHash(i + 3)) % 1.0;
            double start = distance * distance * maxRadius;
            double end = Math.min(maxRadius * 1.2,
                    start + 18 + distance * distance * 300 * intensity);
            gc.setStroke(Color.color(0.85, 0.8, 1, Math.min(1, 0.15 + distance)));
            gc.setLineWidth(1 + 2.5 * distance);
            gc.strokeLine(centerX + Math.cos(angle) * start,
                    centerY + Math.sin(angle) * start,
                    centerX + Math.cos(angle) * end,
                    centerY + Math.sin(angle) * end);
        }
        for (int i = 0; i < 4; i++) {
            double fraction = (time * 0.8 + i / 4.0) % 1.0;
            double radius = fraction * fraction * maxRadius;
            gc.setStroke(Color.color(0.7, 0.5, 1, (1 - fraction) * 0.5));
            gc.setLineWidth(3 + fraction * 10);
            gc.strokeOval(centerX - radius, centerY - radius,
                    radius * 2, radius * 2);
        }
        if (progress < 0.08 || progress > 0.92) {
            double flash = progress < 0.08 ? 1 - progress / 0.08
                    : (progress - 0.92) / 0.08;
            gc.setFill(Color.color(1, 1, 1, flash));
            gc.fillRect(0, 0, width, height);
        }
    }

    public void renderWarpOverlay(WarpService.Phase phase, double progress,
                                  double width, double height) {
        if (gc == null) return;
        String title = switch (phase) {
            case CHARGE -> "WARP GATE CHARGING";
            case TUNNEL -> "WARP TRANSIT";
            case ARRIVE -> "ARRIVAL SEQUENCE";
            case IDLE -> "";
        };
        gc.save();
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 18));
        gc.setFill(Color.web("#dfceff"));
        gc.fillText(title, width / 2, height * 0.16);
        gc.setFill(Color.color(1, 1, 1, 0.2));
        gc.fillRoundRect(width / 2 - 120, height * 0.19, 240, 6, 6, 6);
        gc.setFill(Color.web("#ac86ff"));
        gc.fillRoundRect(width / 2 - 120, height * 0.19,
                240 * Math.max(0, Math.min(1, progress)), 6, 6, 6);
        gc.restore();
    }

    private static double warpHash(double value) {
        double hash = Math.sin(value * 12.9898) * 43758.5453;
        return hash - Math.floor(hash);
    }

    public void renderMenu() {
        if (gc == null) return;
        double w = canvas.getWidth(), h = canvas.getHeight();
        starfieldRenderer.render(gc, camera, w, h);
        tempMenu.render(gc, w, h);
        shipUpgradeScreen.render(gc, w, h);
    }

    public void renderPaused(Ship ship, boolean thrusting, double w, double h) {
        if (gc == null) return;
        render(ship, thrusting);
        tempMenu.render(gc, w, h);
        shipUpgradeScreen.render(gc, w, h);
    }

    public void renderPauseOverlay(double w, double h) {
        if (gc == null) return;
        tempMenu.render(gc, w, h);
        shipUpgradeScreen.render(gc, w, h);
    }

    public void renderStoryCutscene(StoryDirector director, double dt) {
        if (gc == null) return;
        director.render(gc, canvas.getWidth(), canvas.getHeight(), dt);
    }

    public void renderStoryOverlay(StoryDirector director, double dt) {
        if (gc == null) return;
        director.render(gc, canvas.getWidth(), canvas.getHeight(), dt);
    }

    public void drawPlanetGates() {
        if (gc == null) return;
        double time = System.nanoTime() / 1e9;
        for (Planet planet : planets) {
            if (!isLandingGateOpen(planet)) continue;
            double sx = camera.toScreenX(planet.getGate().getCenterX());
            double sy = camera.toScreenY(planet.getGate().getCenterY());
            double radius = Math.max(2,
                    planet.getGate().getCollisionRadius() * camera.getZoom());
            if (sx + radius < 0 || sx - radius > canvas.getWidth()
                    || sy + radius < 0 || sy - radius > canvas.getHeight()) continue;

            double pulse = pulse(time, planet);
            gc.save();
            gc.setLineWidth(1);
            gc.setStroke(Color.color(0.3, 1.0, 0.8,
                    0.35 + pulse * 0.25));
            gc.strokeOval(sx - radius, sy - radius,
                    radius * 2, radius * 2);
            gc.restore();
        }
    }

    public Planet getNearbyPlanetGate(Ship ship) {
        if (solarSystemMap.isOpen()) return null;
        for (Planet planet : planets) {
            if (isLandingGateOpen(planet)
                    && planet.getGate().isWithinInteractionRange(
                    ship.getX(), ship.getY())) {
                return planet;
            }
        }
        return null;
    }

    private boolean isLandingGateOpen(Planet planet) {
        if (levelService.getPlanetLevel(planet.getName()) == LevelService.MAX_LEVEL) {
            return false;
        }
        return planet.getGate() != null
                && levelService.canLandOnPlanet(planet.getName(),
                enemyService.hasLivingEnemiesAt(planet.getName()));
    }

    private void drawGateLandingHint(Planet planet) {
        String text = "press F to land";
        double width = 126;
        double height = 28;
        double gateX = camera.toScreenX(planet.getGate().getCenterX());
        double gateY = camera.toScreenY(planet.getGate().getCenterY());
        double x = gateX - width / 2;
        double y = gateY - height - 12;
        if (x + width > canvas.getWidth()) x = gateX - width / 2;
        if (x < 0) x = 8;
        if (y < 0) y = gateY + 12;
        if (y + height > canvas.getHeight()) y = canvas.getHeight() - height - 8;
        gc.save();
        gc.setFill(Color.color(0.02, 0.04, 0.10, 0.94));
        gc.fillRoundRect(x, y, width, height, 8, 8);
        gc.setStroke(Color.color(0.3, 1.0, 0.8, 0.8));
        gc.setLineWidth(1);
        gc.strokeRoundRect(x, y, width, height, 8, 8);
        gc.setFill(Color.web("#4dffc8"));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 13));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText(text, x + width / 2, y + 18);
        gc.restore();
    }

    private double pulse(double time, Planet planet) {
        return 0.5 + 0.5 * Math.sin(time * 3 + planet.getOrbitalAngle());
    }

    public void renderLandingAnimation(Ship ship, Planet planet, double progress,
                                       double w, double h) {
        if (gc == null) return;
        // the next landing starts a new day
        earthWasActive = false;
        marsWasActive = false;
        venusWasActive = false;
        uranusWasActive = false;
        mercuryWasActive = false;
        renderBiomeSkyAndGround(planet.getName(), w, h);

        double groundY = h * AnimationConfig.GROUND_LINE_FRACTION;
        double startY = -AnimationConfig.SHIP_HEIGHT;
        double endY = groundY - AnimationConfig.SHIP_HEIGHT * 0.82;
        double eased = 1 - Math.pow(1 - Math.min(1, progress), 3);
        double y = startY + (endY - startY) * eased;
        if (progress > 0.82) {
            y += Math.sin(progress * Math.PI * 5)
                    * (1 - progress) * 5.0;
        }

        boolean engineOn = progress < AnimationConfig.LANDING_DUST_START
                + 0.12;
        shipRenderer.renderAtScreen(gc, ship, w / 2,
                y + AnimationConfig.SHIP_HEIGHT * 0.28,
                -Math.PI / 2,
                AnimationConfig.SHIP_WIDTH / 22.0, engineOn);

        if (progress >= AnimationConfig.LANDING_DUST_START) {
            double dustProgress = (progress - AnimationConfig.LANDING_DUST_START)
                    / (AnimationConfig.LANDING_DUST_END
                    - AnimationConfig.LANDING_DUST_START);
            drawDustPuff(w / 2, groundY,
                    Math.clamp(dustProgress, 0, 1));
        }

        String transitionLabel = progress >= 1
                ? "PREPARING " + planet.getName().toUpperCase() + " SURFACE"
                : "DESCENDING TO " + planet.getName().toUpperCase();
        drawTransitionLabel(transitionLabel, w / 2, h * 0.10, 0.9);
        drawTransitionFade(progress, w, h);
    }

    public void renderPlatformer(PlatformerState state, double w, double h) {
        renderPlatformer(state, w, h, 0);
    }

    public void renderPlatformer(
            PlatformerState state, double w, double h, double dt) {
        if (gc == null) return;
        Biome biome = state.getBiome();
        boolean earth = "Earth".equals(biome.name());
        boolean mars = "Mars".equals(biome.name());
        boolean venus = "Venus".equals(biome.name());
        boolean uranus = "Uranus".equals(biome.name());
        boolean mercury = "Mercury".equals(biome.name());

        TerrainPainter.setNightFactorOverride(state.getNightFactorOverride());
        gc.save();
        var camera2d = state.getCamera();
        double interpolationAlpha = state.getInterpolationAlpha();
        platformerRenderCache.prepare(state, w, h);

        if (earth) {
            if (!earthWasActive) TerrainPainter.resetCycle();
            double groundY = earthGroundScreenY(state, camera2d.getX(), w);
            TerrainPainter.paintEarthBackground(
                    gc, camera2d.getX(), w, h, groundY);
        } else if (mars) {
            if (!marsWasActive) TerrainPainter.resetCycle();
            double groundY = earthGroundScreenY(state, camera2d.getX(), w);
            TerrainPainter.paintMarsBackground(
                    gc, camera2d.getX(), w, h, groundY);
        } else if (venus) {
            if (!venusWasActive) TerrainPainter.resetCycle();
            double groundY = earthGroundScreenY(state, camera2d.getX(), w);
            TerrainPainter.paintVenusBackground(
                    gc, camera2d.getX(), w, h, groundY);
        } else if (mercury) {
            if (!mercuryWasActive) TerrainPainter.resetCycle();
            double groundY = earthGroundScreenY(state, camera2d.getX(), w);
            TerrainPainter.paintMercuryBackground(
                    gc, camera2d.getX(), w, h, groundY);
        } else if (uranus) {
            if (!uranusWasActive) TerrainPainter.resetCycle();
            double groundY = earthGroundScreenY(state, camera2d.getX(), w);
            TerrainPainter.paintUranusBackground(
                    gc, camera2d.getX(), w, h, groundY);
        } else {
            platformerRenderCache.drawBackground(
                    gc, biome.name(), camera2d.getX(), w, h);
        }
        earthWasActive = earth;
        marsWasActive = mars;
        venusWasActive = venus;
        uranusWasActive = uranus;
        mercuryWasActive = mercury;
        platformerRenderCache.drawTerrain(
                gc, camera2d.getX(), w, h);

        for (var pickup : state.getHealthPickups()) {
            double pickupX = camera2d.toScreenX(pickup.getX());
            double pickupY = pickup.getY();
            double pulse = 0.75 + 0.25 * Math.sin(
                    System.nanoTime() / 1e9 * 6 + pickup.getAge());
            gc.save();
            gc.setGlobalAlpha(pulse);
            gc.setFill(Color.web("#ff6688"));
            gc.fillRoundRect(pickupX - 4, pickupY - 13, 8, 26, 3, 3);
            gc.fillRoundRect(pickupX - 13, pickupY - 4, 26, 8, 3, 3);
            gc.restore();
        }

        PlatformerPlayer player = state.getPlayer();
        double px = camera2d.toScreenX(player.getX());
        double py = player.getY();
        for (PlatformerProjectile projectile : state.getProjectiles()) {
            double sx = camera2d.toScreenX(projectile.getX());
            gc.setStroke(Color.web("#fff1a8"));
            gc.setLineWidth(4);
            gc.strokeLine(sx - 10 * player.getFacing(),
                    projectile.getY(),
                    sx + 10 * player.getFacing(),
                    projectile.getY());
            gc.setFill(Color.web("#ffd166"));
            gc.fillOval(sx - projectile.getRadius(),
                    projectile.getY() - projectile.getRadius(),
                    projectile.getRadius() * 2,
                    projectile.getRadius() * 2);
        }

        for (var laser : state.getLasers()) {
            double sx = camera2d.toScreenX(laser.getX());
            double sy = laser.getY();
            double vx = laser.getVx();
            double vy = laser.getVy();
            double length = Math.hypot(vx, vy);
            double tailX = length > 0 ? sx - vx / length * 18 : sx - 18;
            double tailY = length > 0 ? sy - vy / length * 18 : sy;

            gc.setStroke(Color.web("#ff4d78", 0.35));
            gc.setLineWidth(8);
            gc.strokeLine(tailX, tailY, sx, sy);
            gc.setStroke(Color.web("#ffb3c2"));
            gc.setLineWidth(3);
            gc.strokeLine(tailX, tailY, sx, sy);
            gc.setFill(Color.WHITE);
            gc.fillOval(sx - 2, sy - 2, 4, 4);
        }

        List<PlatformerActor> actors = new ArrayList<>();
        actors.add(new PlatformerActor(
                null, py + player.getHeight(), px, py));
        for (var enemy : state.getNearbyEnemies()) {
            double enemyX = enemy.getInterpolatedX(interpolationAlpha);
            double enemyY = enemy.getInterpolatedY(interpolationAlpha);
            boolean visible = enemyX + enemy.getWidth() >= camera2d.getX()
                    && enemyX <= camera2d.getX() + w
                    && enemyY + enemy.getHeight() >= camera2d.getY()
                    && enemyY <= camera2d.getY() + h;
            if (!visible) continue;
            actors.add(new PlatformerActor(
                    enemy, enemyY + enemy.getHeight(),
                    camera2d.toScreenX(enemyX), enemyY));
        }
        actors.sort(Comparator.comparingDouble(PlatformerActor::feetY)
                .thenComparingInt(actor -> actor.isPlayer() ? 1 : 0));

        for (PlatformerActor actor : actors) {
            double ey = actor.y();
            double ex = actor.screenX();
            if (actor.isPlayer()) {
                if (!player.isInvincible() || player.isFlashVisible()) {
                    drawHumanPlatformerPlayer(gc, px, py,
                            player.getWidth(), player.getHeight(),
                            player.getFacing(), player.isCrouching(),
                            player.getWalkTimer(), player.isGrounded(), player.getVy(),
                            player.getProjectileCooldown(), player.isJetpacking());
                }
                continue;
            }

            PlatformerEnemy enemy = actor.enemy();
            if (enemy.getState()
                    == project.aoop.space_sandbox.platformer.PlatformerEnemy.State.DEAD) {
                double progress = enemy.getDeathProgress();
                gc.save();
                gc.setGlobalAlpha(1 - progress);
                drawPlatformerEnemy(gc, enemy, ex, ey);
                gc.setStroke(Color.web("#ffb45a"));
                gc.setLineWidth(3);
                gc.strokeOval(ex - 10 * progress,
                        ey - 10 * progress,
                        enemy.getWidth() + 20 * progress,
                        enemy.getHeight() + 20 * progress);
                gc.restore();
                continue;
            }

            drawEnemyLandingEffect(
                    gc, enemy, ex + enemy.getWidth() / 2,
                    ey + enemy.getHeight());
            drawPlatformerEnemy(gc, enemy, ex, ey);

            double barWidth = enemy.getWidth();
            double healthFraction = (double) enemy.getHealth()
                    / enemy.getMaxHealth();
            gc.setFill(Color.color(0, 0, 0, 0.75));
            gc.fillRect(ex, ey - 9, barWidth, 5);
            gc.setFill(healthFraction > 0.5
                    ? Color.web("#43d17a")
                    : healthFraction > 0.25
                            ? Color.web("#f0c84b")
                            : Color.web("#e84b4b"));
            gc.fillRect(ex, ey - 9, barWidth * healthFraction, 5);
            if (PhysicsConfig.DEBUG_DRAW) {
                drawEnemyMovementGizmos(gc, camera2d, enemy);
            }
        }

        var relay = state.getRelay();
        if (relay != null && !relay.isDestroyed()) {
            double relayX = camera2d.toScreenX(relay.getX());
            drawPlatformerRelay(gc, relayX, relay.getY(),
                    relay.getHealth(), state.isRelayUnlocked());
        } else if (relay != null) {
            double portalX = camera2d.toScreenX(state.getPortalX());
            gc.setStroke(Color.web("#4dffc8"));
            gc.setLineWidth(5);
            gc.strokeOval(portalX, state.getPortalY(),
                    state.getPortalWidth(), state.getPortalHeight());
            gc.setLineWidth(1);
            gc.setStroke(Color.color(0.3, 1.0, 0.8, 0.35));
            gc.strokeOval(portalX - 8, state.getPortalY() - 8,
                    state.getPortalWidth() + 16,
                    state.getPortalHeight() + 16);
        }

        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.color(1, 1, 1, 0.95));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 17));
        gc.fillText("HOSTILES " + state.getEnemiesDefeated()
                        + " / " + state.getEnemyTargetCount(),
                w / 2, 34);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 14));
        String objective = relay != null && relay.isDestroyed()
                ? "RELAY DESTROYED - PRESS I TO TAKE OFF"
                : state.isRelayUnlocked()
                        ? "RELAY ACTIVE - ATTACK WITH P"
                        : "RELAY SEALED - CLEAR ALL HOSTILES";
        gc.fillText(objective, w / 2, 58);

        gc.setFont(Font.font("Courier New", 14));
        gc.setFill(Color.color(1, 1, 1, 0.95));
        gc.fillText("A/D Move  W Jump  S Crouch  P Attack  H Test Damage  J Test Laser  I Takeoff",
                w / 2, 86);
        gc.setFill(Color.color(1, 1, 1, 0.65));
        gc.fillText("ESC - Pause", w / 2, h - 28);
        drawPlatformerHealthBar(gc, player);
        gc.restore();
    }

    private void drawPlatformerRelay(GraphicsContext gc, double x, double y,
                                     int health, boolean unlocked) {
        double width = PlatformerRelay.WIDTH;
        double height = PlatformerRelay.HEIGHT;
        gc.save();
        gc.setFill(Color.color(0.02, 0.04, 0.08, 0.9));
        gc.fillRoundRect(x, y, width, height, 12, 12);
        gc.setStroke(unlocked ? Color.web("#63f2d2") : Color.web("#c34a58"));
        gc.setLineWidth(3);
        gc.strokeRoundRect(x, y, width, height, 12, 12);
        gc.setFill(unlocked ? Color.web("#37e3c3") : Color.web("#8f3541"));
        gc.fillOval(x + width * 0.32, y + height * 0.22,
                width * 0.36, width * 0.36);
        gc.setStroke(Color.color(0.8, 0.94, 1, 0.75));
        gc.setLineWidth(2);
        gc.strokeLine(x + width * 0.5, y + 8,
                x + width * 0.5, y + height - 8);
        gc.setFill(Color.color(0, 0, 0, 0.8));
        gc.fillRect(x - 5, y - 16, width + 10, 7);
        gc.setFill(unlocked ? Color.web("#42e3bf") : Color.web("#e95359"));
        gc.fillRect(x - 5, y - 16,
                (width + 10) * Math.max(0, Math.min(1,
                        (double) health / PlatformerRelay.MAX_HEALTH)), 7);
        gc.restore();
    }

    private void drawPlatformerEnemy(
            GraphicsContext gc,
            PlatformerEnemy enemy,
            double x,
            double y) {
        PlatformerEnemyAnimation animation = enemy.getAnimation();
        EnemyPose pose = poseFor(enemy, animation.getFromState())
                .blendWith(poseFor(enemy, animation.getState()),
                        animation.getBlend());

        gc.save();
        gc.translate(x + enemy.getWidth() / 2,
                y + enemy.getHeight());
        gc.scale(enemy.getSpriteFacing(), 1);
        gc.translate(pose.lean(), 0);
        gc.setLineCap(StrokeLineCap.ROUND);

        double feetOffset = -enemy.getHeight();
        double bodyOffset = feetOffset + pose.bob();
        double legSwing = pose.legSwing();
        double armSwing = pose.armSwing();
        gc.setStroke(Color.web("#382331"));
        gc.setLineWidth(4.5);
        gc.strokeLine(-5, feetOffset + 34,
                -5 - legSwing * 0.45, feetOffset + 40);
        gc.strokeLine(-5 - legSwing * 0.45, feetOffset + 40,
                -5 - legSwing, feetOffset + 44);
        gc.strokeLine(5, feetOffset + 34,
                5 + legSwing * 0.45, feetOffset + 40);
        gc.strokeLine(5 + legSwing * 0.45, feetOffset + 40,
                5 + legSwing, feetOffset + 44);

        gc.setStroke(Color.web("#c79c82"));
        gc.setLineWidth(3.2);
        gc.strokeLine(-8, bodyOffset + 22,
                -11, bodyOffset + 25 + armSwing);
        gc.strokeLine(-11, bodyOffset + 25 + armSwing,
                -12, bodyOffset + 29 + armSwing);
        gc.strokeLine(8, bodyOffset + 22,
                10, bodyOffset + 24 - armSwing);
        gc.strokeLine(10, bodyOffset + 24 - armSwing,
                5, bodyOffset + 24 - armSwing);

        gc.setFill(Color.web("#4a2638"));
        gc.fillOval(-8, bodyOffset + 2, 16, 16);
        gc.setFill(Color.web("#c79c82"));
        gc.fillOval(-6, bodyOffset + 4, 12, 12);
        Color torsoColor = animation.getState()
                == PlatformerEnemyAnimation.State.HIT
                ? Color.web("#c94b55") : Color.web("#6f304a");
        gc.setFill(torsoColor);
        gc.fillRoundRect(-10, bodyOffset + 17, 20, 19, 5, 5);
        gc.setFill(Color.web("#ff4d78"));
        gc.fillRect(-9, bodyOffset + 20, 18, 3);
        gc.setFill(Color.web("#251a28"));
        gc.fillRoundRect(-9 - legSwing, feetOffset + 42, 8, 4, 3, 3);
        gc.fillRoundRect(1 + legSwing, feetOffset + 42, 8, 4, 3, 3);
        gc.setFill(Color.web("#302333"));
        gc.fillRoundRect(5, bodyOffset + 22 - pose.recoil(),
                9, 4, 2, 2);
        gc.setFill(Color.web("#ffcf85"));
        gc.fillOval(12, bodyOffset + 23 - pose.recoil(), 2, 2);
        double flashAlpha = animation.getHitFlashAlpha();
        if (flashAlpha > 0) {
            gc.save();
            gc.setGlobalAlpha(flashAlpha);
            gc.setFill(Color.WHITE);
            gc.fillOval(-6, bodyOffset + 4, 12, 12);
            gc.fillRoundRect(-10, bodyOffset + 17, 20, 19, 5, 5);
            gc.setStroke(Color.WHITE);
            gc.setLineWidth(4.5);
            gc.strokeLine(-5, feetOffset + 34,
                    -5 - legSwing * 0.45, feetOffset + 40);
            gc.strokeLine(5, feetOffset + 34,
                    5 + legSwing * 0.45, feetOffset + 40);
            gc.restore();
        }
        gc.restore();
    }

    private void drawEnemyLandingEffect(
            GraphicsContext gc, PlatformerEnemy enemy,
            double centerX, double feetY) {
        PlatformerEnemyAnimation animation = enemy.getAnimation();
        if (!animation.isLandingEffectActive()) return;

        double progress = Math.max(0,
                Math.min(1, animation.getLandingProgress()));
        double alpha = 0.42 * (1 - progress);
        double spread = 4 + progress * 10;
        double lift = progress * 3;
        gc.setFill(Color.color(0.78, 0.84, 0.87, alpha));
        gc.fillOval(centerX - spread - 5, feetY - 3 - lift, 10, 4);
        gc.fillOval(centerX + spread - 5, feetY - 3 - lift, 10, 4);
        gc.fillOval(centerX - 2, feetY - 2 - lift, 4, 3);
    }

    private EnemyPose poseFor(
            PlatformerEnemy enemy, PlatformerEnemyAnimation.State state) {
        double phase = enemy.getAnimation().getGaitPhase();
        double speedAmount = Math.min(1,
                Math.abs(enemy.getHorizontalVelocity())
                        / PhysicsConfig.PLATFORMER_ENEMY_RUN_SPEED);
        double legSwing = 0;
        double armSwing = 0;
        double bob = 0;
        double lean = 0;
        double recoil = 0;
        switch (state) {
            case WALK -> {
                legSwing = Math.sin(phase) * 4.5 * speedAmount;
                armSwing = Math.sin(phase + Math.PI) * 2.5 * speedAmount;
                bob = Math.abs(Math.cos(phase)) * speedAmount;
            }
            case RUN -> {
                legSwing = Math.sin(phase) * 6.5 * speedAmount;
                armSwing = Math.sin(phase + Math.PI) * 3.5 * speedAmount;
                bob = Math.abs(Math.cos(phase)) * 1.6 * speedAmount;
                lean = 1.2;
            }
            case JUMP_RISE -> {
                legSwing = -2;
                armSwing = -2;
                bob = -1;
            }
            case FALL -> {
                legSwing = 2.5;
                armSwing = 2;
            }
            case LAND -> {
                legSwing = 2;
                armSwing = 1.5;
                bob = 1;
            }
            case SHOOT -> {
                PlatformerEnemyAnimation.State locomotion =
                        enemy.getAnimation().getLocomotionState();
                if (locomotion == PlatformerEnemyAnimation.State.WALK
                        || locomotion == PlatformerEnemyAnimation.State.RUN) {
                    legSwing = Math.sin(phase)
                            * (locomotion == PlatformerEnemyAnimation.State.RUN
                                    ? 6.5 : 4.5) * speedAmount;
                }
                recoil = enemy.getAnimation().getShootRecoil();
            }
            case HIT -> lean = -1.5;
            case DEATH -> lean = -3;
            case IDLE -> { }
        }
        return new EnemyPose(legSwing, armSwing, bob, lean, recoil);
    }

    private void drawEnemyMovementGizmos(
            GraphicsContext gc, PlatformerCamera camera2d,
            PlatformerEnemy enemy) {
        double feetY = enemy.getY() + enemy.getHeight();
        double groundX = camera2d.toScreenX(
                enemy.getDebugGroundProbeX());
        gc.setLineWidth(2);
        gc.setStroke(enemy.isDebugGroundCheckHit()
                ? Color.LIMEGREEN : Color.RED);
        gc.strokeLine(groundX, feetY, groundX,
                feetY + PhysicsConfig.PLATFORMER_ENEMY_GROUND_CHECK_DEPTH);

        gc.setStroke(enemy.isDebugWallCheckHit()
                ? Color.ORANGERED : Color.DEEPSKYBLUE);
        gc.strokeLine(
                camera2d.toScreenX(enemy.getDebugWallStartX()),
                enemy.getDebugWallY(),
                camera2d.toScreenX(enemy.getDebugWallEndX()),
                enemy.getDebugWallY());

        Color gapColor = enemy.isDebugGapLandingFound()
                ? Color.LIMEGREEN
                : enemy.isDebugGapDetected() ? Color.ORANGERED
                        : Color.DEEPSKYBLUE;
        gc.setStroke(gapColor);
        gc.strokeLine(
                camera2d.toScreenX(enemy.getDebugGapStartX()),
                enemy.getDebugGapY() + 2,
                camera2d.toScreenX(enemy.getDebugGapEndX()),
                enemy.getDebugGapY() + 2);
        gc.setFill(gapColor);
        gc.fillOval(camera2d.toScreenX(enemy.getDebugGapEndX()) - 3,
                enemy.getDebugGapY() - 1, 6, 6);
    }

    private void drawPlatformerHealthBar(GraphicsContext gc,
                                         PlatformerPlayer player) {
        double x = 14;
        double y = 14;
        double width = 220;
        double height = 26;
        double fraction = Math.max(0, Math.min(1,
                player.getHealthFraction()));

        gc.setFill(Color.color(0, 0, 0, 0.72));
        gc.fillRoundRect(x, y, width, height, 8, 8);
        gc.setStroke(Color.color(1, 1, 1, 0.35));
        gc.strokeRoundRect(x, y, width, height, 8, 8);

        Color barColor;
        if (fraction > 0.60) {
            barColor = Color.web("#43d17a");
        } else if (fraction > 0.30) {
            barColor = Color.web("#f0c84b");
        } else {
            barColor = Color.web("#e84b4b");
        }
        gc.setFill(barColor);
        gc.fillRoundRect(x + 3, y + 3,
                (width - 6) * fraction, height - 6, 6, 6);

        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 12));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText(player.getHealth() + " / " + player.getMaxHealth(),
                x + width / 2, y + 18);
        gc.setTextAlign(TextAlignment.LEFT);
    }

    /** Screen Y of the main ground surface under the middle of the view. */
    private double earthGroundScreenY(PlatformerState state,
                                      double cameraX, double w) {
        double probe = cameraX + w * 0.5;
        for (PlatformerTile tile : state.getTiles()) {
            if (tile.kind() == PlatformerTile.Kind.GROUND
                    && probe >= tile.x()
                    && probe <= tile.x() + tile.width()) {
                return tile.y();
            }
        }
        return 584.0;
    }

    private void drawHumanPlatformerPlayer(GraphicsContext gc,
                                           double px, double py,
                                           double width, double height,
                                           int facing, boolean crouching,
                                           double walkTimer, boolean grounded, double vy,
                                           double projectileCooldown, boolean jetpacking) {
        gc.save();
        gc.translate(px + width / 2, py);
        gc.scale(facing, 1);
        gc.setLineJoin(StrokeLineJoin.ROUND);
        gc.setLineCap(StrokeLineCap.ROUND);

        double baseHeight = crouching ? 30.0 : 44.0;
        double scale = height / baseHeight;
        double t = System.nanoTime() * 1e-9;

        boolean isMoving = grounded && walkTimer > 0;
        double stride = isMoving ? Math.sin(walkTimer) : 0.0;
        double bob = isMoving ? Math.abs(Math.cos(walkTimer)) * 1.4 * scale : 0.0;
        if (!grounded) stride = vy < 0 ? 0.65 : -0.45;

        double headRadius = 8.5 * scale;
        double headY = (crouching ? 8.5 : 9.5) * scale + bob;
        double torsoTop = (crouching ? 16.0 : 18.0) * scale + bob;
        double torsoBottom = (crouching ? 24.0 : 32.0) * scale + bob;
        double gunX = 4 * scale;
        double gunY = torsoTop + (crouching ? 4.5 : 6.5) * scale;

        PilotPalette p = pilotPalette();
        double outlineW = 0.9 * scale;
        double flash = pClamp(projectileCooldown
                / Math.max(1e-6, PhysicsConfig.PLATFORMER_PROJECTILE_COOLDOWN));
        flash *= flash;

        // 1. LIFE-SUPPORT JETPACK (Back Layer)
        double packW = 7.5 * scale;
        double packH = (crouching ? 11.0 : 14.5) * scale;
        double packX = -14.5 * scale;
        double packY = torsoTop - 1.5 * scale;
        double nozzleX = packX + packW / 2;
        double nozzleY = packY + packH;

        if (jetpacking) {
            double flameLength = ((13.0 + Math.min(Math.abs(vy) / 520.0, 1.0) * 14.0)
                    + 1.6 * Math.sin(t * 38) + Math.sin(t * 61)) * scale;
            gc.setFill(pRad(0, 0,
                    pSt(0, pRgba(1, 0.65, 0.2, 0.32)),
                    pSt(1, pRgba(1, 0.4, 0, 0))));
            gc.fillOval(nozzleX - 4.8 * scale, nozzleY - 2.4 * scale,
                    9.6 * scale, flameLength + 4.8 * scale);
            pFlame(gc, nozzleX, nozzleY, 2.6 * scale, flameLength,
                    pLin(0, 0, 0, 1,
                            pSt(0, p.flameCore()),
                            pSt(0.12, Color.web("#fff6b0")),
                            pSt(0.45, Color.web("#ffb02e")),
                            pSt(0.80, pRgba(1, 0.35, 0.05, 0.55)),
                            pSt(1, pRgba(1, 0.2, 0, 0))));
            pFlame(gc, nozzleX, nozzleY, 1.3 * scale, flameLength * 0.55,
                    pLin(0, 0, 0, 1,
                            pSt(0, Color.WHITE),
                            pSt(0.6, Color.web("#fff3a0")),
                            pSt(1, pRgba(1, 0.9, 0.4, 0))));
        } else {
            gc.setFill(pRad(0, 0,
                    pSt(0, pTint(p.glow(), 0.35)),
                    pSt(1, pTint(p.glow(), 0))));
            gc.fillOval(nozzleX - 2.2 * scale, nozzleY - 1.2 * scale,
                    4.4 * scale, 4.4 * scale);
        }

        pRoundRect(gc, packX, packY, packW, packH, 2.2 * scale);
        gc.setFill(pLin(0, 0, 1, 0,
                pSt(0, pShade(p.deep(), 0.62)), pSt(0.5, p.mid()),
                pSt(1, pShade(p.deep(), 0.62))));
        gc.fill();
        gc.setStroke(p.outline());
        gc.setLineWidth(outlineW);
        gc.stroke();

        gc.setFill(pLin(0, 0, 0, 1,
                pSt(0, Color.web("#ff9a2e")), pSt(1, Color.web("#b8321a"))));
        gc.fillRoundRect(packX + scale, nozzleY - 5.4 * scale,
                packW - 2 * scale, 2.6 * scale, scale, scale);
        gc.setStroke(pRgba(0.27, 0.08, 0.04, 0.55));
        gc.setLineWidth(0.4 * scale);
        for (int i = -1; i <= 1; i++) {
            gc.strokeLine(nozzleX + i * 1.6 * scale, nozzleY - 5.2 * scale,
                    nozzleX + i * 1.6 * scale, nozzleY - 3.0 * scale);
        }
        gc.setFill(Color.web("#06070f"));
        gc.fillOval(nozzleX - 2.0 * scale, nozzleY - 0.6 * scale,
                4 * scale, 1.5 * scale);
        gc.setStroke(jetpacking ? p.glowHot() : p.glowDim());
        gc.setLineWidth(0.9 * scale);
        gc.strokeOval(nozzleX - 2.6 * scale, nozzleY - 0.9 * scale,
                5.2 * scale, 2.1 * scale);
        gc.setFill(p.glow());
        gc.fillOval(packX + 1.3 * scale, packY + 1.6 * scale,
                1.8 * scale, 1.8 * scale);

        // 2. BACK ARM (Supports barrel)
        pLimb(gc, 5 * scale, torsoTop + 3.5 * scale, 15 * scale,
                gunY + 2 * scale, 4.2 * scale, scale,
                pShade(p.base(), 0.7), p.outline());

        // 3. BACK LEG & BOOT
        double backHipX = -2.5 * scale;
        double backFootX = backHipX - stride * 7.5 * scale;
        double backFootY = height - 4.5 * scale - Math.max(0, -stride) * 2.5 * scale;
        pLimb(gc, backHipX, torsoBottom - 1 * scale, backFootX, backFootY,
                5.5 * scale, scale, pShade(p.deep(), 1.1), p.outline());
        pBoot(gc, p, backFootX, backFootY, scale, 0.8);

        // 4. TORSO (Space Suit Chestpiece)
        double torsoH = torsoBottom - torsoTop;
        pRoundRect(gc, -8.5 * scale, torsoTop, 17 * scale, torsoH, 4.5 * scale);
        gc.setFill(pLin(0, 0, 1, 0,
                pSt(0, p.deep()), pSt(0.5, p.base()), pSt(1, p.deep())));
        gc.fill();
        gc.save();
        pRoundRect(gc, -8.5 * scale, torsoTop, 17 * scale, torsoH, 4.5 * scale);
        gc.clip();
        gc.setFill(pLin(0, 0, 0, 1,
                pSt(0, pRgba(1, 1, 1, 0.16)),
                pSt(0.5, pRgba(1, 1, 1, 0)),
                pSt(1, pRgba(0, 0, 0, 0.35))));
        gc.fillRect(-9 * scale, torsoTop - scale, 18 * scale, torsoH + 2 * scale);
        gc.restore();
        pRoundRect(gc, -8.5 * scale, torsoTop, 17 * scale, torsoH, 4.5 * scale);
        gc.setStroke(p.outline());
        gc.setLineWidth(outlineW);
        gc.stroke();

        double panelH = torsoH - 5.5 * scale;
        gc.setFill(pTint(p.shadow(), 0.38));
        gc.fillRoundRect(-5.5 * scale, torsoTop + 1.8 * scale,
                11 * scale, panelH, 2.2 * scale, 2.2 * scale);
        gc.setStroke(pTint(p.light(), 0.3));
        gc.setLineWidth(0.4 * scale);
        gc.strokeRoundRect(-5.5 * scale, torsoTop + 1.8 * scale,
                11 * scale, panelH, 2.2 * scale, 2.2 * scale);
        gc.setFill(p.accent());
        int bars = crouching ? 1 : 3;
        for (int i = 0; i < bars; i++) {
            gc.fillRoundRect(-3.6 * scale, torsoTop + (3.0 + i * 2.0) * scale,
                    7.2 * scale, 1.1 * scale, 0.55 * scale, 0.55 * scale);
        }
        gc.setFill(p.mid());
        gc.fillRoundRect(3.6 * scale, torsoTop + 0.6 * scale,
                3.6 * scale, 2.6 * scale, scale, scale);
        gc.setFill(p.accent());
        gc.fillOval(4.8 * scale, torsoTop + 1.2 * scale,
                1.4 * scale, 1.4 * scale);
        gc.setFill(pShade(p.deep(), 0.5));
        gc.fillRect(-8.5 * scale, torsoBottom - 3.4 * scale,
                17 * scale, 3.4 * scale);
        gc.setStroke(p.outline());
        gc.setLineWidth(0.6 * scale);
        gc.strokeRect(-8.5 * scale, torsoBottom - 3.4 * scale,
                17 * scale, 3.4 * scale);
        gc.setFill(p.glow());
        gc.fillRoundRect(-1.4 * scale, torsoBottom - 2.6 * scale,
                2.8 * scale, 1.8 * scale, 0.6 * scale, 0.6 * scale);

        // 5. ASTRONAUT HELMET & CYAN VISOR
        gc.setFill(pRad(-135, 0.45,
                pSt(0, pShade(p.base(), 1.55)),
                pSt(0.5, p.base()), pSt(1, p.deep())));
        gc.fillOval(-headRadius, headY - headRadius, headRadius * 2, headRadius * 2);
        gc.setStroke(p.outline());
        gc.setLineWidth(outlineW);
        gc.strokeOval(-headRadius, headY - headRadius,
                headRadius * 2, headRadius * 2);
        gc.setStroke(p.accent());
        gc.setLineWidth(1.3 * scale);
        gc.strokeArc(-headRadius + 1.3 * scale, headY - headRadius + 1.3 * scale,
                (headRadius - 1.3 * scale) * 2,
                (headRadius - 1.3 * scale) * 2, 105, 60, ArcType.OPEN);

        double vcx = 2.8 * scale;
        double vcy = headY - 0.3 * scale;
        double collarX = 5.9 * scale;
        double collarY = 5.2 * scale;
        double glassX = 4.8 * scale;
        double glassY = 4.2 * scale;
        gc.setFill(pShade(p.deep(), 0.62));
        gc.fillOval(vcx - collarX, vcy - collarY, collarX * 2, collarY * 2);
        gc.setStroke(p.outline());
        gc.setLineWidth(0.8 * scale);
        gc.strokeOval(vcx - collarX, vcy - collarY,
                collarX * 2, collarY * 2);
        gc.setFill(pRad(-135, 0.5,
                pSt(0, Color.web("#e6ffff")),
                pSt(0.22, Color.web("#5fe8f5")),
                pSt(0.60, Color.web("#1aa5bd")),
                pSt(1, Color.web("#0a566e"))));
        gc.fillOval(vcx - glassX, vcy - glassY, glassX * 2, glassY * 2);
        gc.setFill(pRgba(1, 1, 1, 0.45));
        gc.fillOval(vcx - glassX * 0.62, vcy - glassY * 0.78,
                glassX * 0.85, glassY * 0.5);
        gc.setFill(pRgba(1, 1, 1, 0.12));
        gc.fillOval(vcx - glassX * 0.3, vcy + glassY * 0.25,
                glassX * 1.2, glassY * 0.5);
        gc.setStroke(pRgba(0.5, 0.94, 1.0, 0.6));
        gc.setLineWidth(0.4 * scale);
        gc.strokeOval(vcx - glassX, vcy - glassY, glassX * 2, glassY * 2);
        gc.setFill(pShade(p.deep(), 0.62));
        gc.fillRoundRect(-6 * scale, headY + headRadius - 2.4 * scale,
                12 * scale, 2.8 * scale, scale, scale);
        gc.setStroke(p.outline());
        gc.setLineWidth(0.6 * scale);
        gc.strokeRoundRect(-6 * scale, headY + headRadius - 2.4 * scale,
                12 * scale, 2.8 * scale, scale, scale);

        // 6. FRONT LEG & BOOT
        double frontHipX = 2.5 * scale;
        double frontFootX = frontHipX + stride * 7.5 * scale;
        double frontFootY = height - 4.5 * scale - Math.max(0, stride) * 2.5 * scale;
        pLimb(gc, frontHipX, torsoBottom - scale, frontFootX, frontFootY,
                5.8 * scale, scale, p.base(), p.outline());
        double kx = (frontHipX + frontFootX) / 2;
        double ky = (torsoBottom + frontFootY) / 2;
        gc.setFill(pShade(p.deep(), 0.62));
        gc.fillOval(kx - 2.1 * scale, ky - 2.1 * scale,
                4.2 * scale, 4.2 * scale);
        gc.setStroke(p.outline());
        gc.setLineWidth(0.6 * scale);
        gc.strokeOval(kx - 2.1 * scale, ky - 2.1 * scale,
                4.2 * scale, 4.2 * scale);
        gc.setFill(p.accent());
        gc.fillOval(kx - 0.8 * scale, ky - 0.8 * scale,
                1.6 * scale, 1.6 * scale);
        pBoot(gc, p, frontFootX, frontFootY, scale, 1.0);

        // 7. SCI-FI PULSE RIFLE
        gc.setFill(pLin(0, 0, 0, 1,
                pSt(0, pShade(p.base(), 0.9)),
                pSt(1, pShade(p.deep(), 0.6))));
        gc.fillRoundRect(gunX, gunY, 17 * scale, 5.5 * scale,
                1.8 * scale, 1.8 * scale);
        gc.setStroke(p.outline());
        gc.setLineWidth(0.7 * scale);
        gc.strokeRoundRect(gunX, gunY, 17 * scale, 5.5 * scale,
                1.8 * scale, 1.8 * scale);
        gc.setFill(pLin(0, 0, 0, 1,
                pSt(0, Color.web("#3c455c")),
                pSt(0.45, Color.web("#a9b6cc")),
                pSt(1, Color.web("#3c455c"))));
        gc.fillRoundRect(gunX + 17 * scale, gunY + 1.2 * scale,
                13 * scale, 2.8 * scale, 0.8 * scale, 0.8 * scale);
        gc.strokeRoundRect(gunX + 17 * scale, gunY + 1.2 * scale,
                13 * scale, 2.8 * scale, 0.8 * scale, 0.8 * scale);
        gc.setFill(p.accent());
        gc.fillRoundRect(gunX + 22 * scale, gunY + 0.7 * scale,
                1.3 * scale, 3.8 * scale, 0.5 * scale, 0.5 * scale);
        gc.setFill(Color.web("#06070f"));
        gc.fillRoundRect(gunX + 29 * scale, gunY + 0.9 * scale,
                2 * scale, 3.4 * scale, 0.7 * scale, 0.7 * scale);
        gc.setFill(pLin(0, 0, 0, 1,
                pSt(0, Color.web("#0d3a4a")),
                pSt(0.5, Color.web("#1fa6c4")),
                pSt(1, Color.web("#0d3a4a"))));
        gc.fillRoundRect(gunX + 5 * scale, gunY - 2.2 * scale,
                12 * scale, 2.4 * scale, 0.9 * scale, 0.9 * scale);
        gc.setStroke(p.outline());
        gc.setLineWidth(0.5 * scale);
        gc.strokeRoundRect(gunX + 5 * scale, gunY - 2.2 * scale,
                12 * scale, 2.4 * scale, 0.9 * scale, 0.9 * scale);
        gc.setStroke(pRgba(0.45, 0.95, 1, 0.85));
        for (int i = 0; i < 3; i++) {
            gc.strokeLine(gunX + (7 + i * 3.2) * scale, gunY - 2 * scale,
                    gunX + (7 + i * 3.2) * scale, gunY);
        }
        gc.setFill(pRad(0, 0,
                pSt(0, pRgba(0.85, 1, 1, 0.9)),
                pSt(0.35, pRgba(0.25, 0.75, 1, 0.55)),
                pSt(1, pRgba(0.1, 0.4, 1, 0))));
        gc.fillOval(gunX + 15.7 * scale, gunY - 3.5 * scale,
                3.6 * scale, 3.6 * scale);
        gc.setFill(p.glow());
        gc.fillRect(gunX + 3 * scale, gunY + 2.2 * scale,
                8 * scale, 1.1 * scale);

        if (flash > 0.02) {
            double mx = gunX + 31 * scale;
            double my = gunY + 2.6 * scale;
            double fr = (3 + flash * 5) * scale;
            gc.setFill(pRad(0, 0,
                    pSt(0, pRgba(1, 1, 0.85, flash)),
                    pSt(0.35, pRgba(1, 0.75, 0.2, 0.7 * flash)),
                    pSt(1, pRgba(1, 0.4, 0, 0))));
            gc.fillOval(mx - fr + 1.5 * scale, my - fr, fr * 2, fr * 2);
            gc.setFill(pRgba(1, 0.95, 0.7, flash * 0.9));
            gc.beginPath();
            gc.moveTo(mx, my - 0.9 * scale);
            gc.lineTo(mx + (2 + 6 * flash) * scale, my);
            gc.lineTo(mx, my + 0.9 * scale);
            gc.closePath();
            gc.fill();
        }

        // 8. FRONT ARM (Grips trigger/receiver)
        double armRecoil = projectileCooldown > 0 ? -1.5 * scale : 0;
        pLimb(gc, -3.5 * scale, torsoTop + 4 * scale,
                7 * scale + armRecoil, gunY + 3 * scale,
                4.5 * scale, scale, p.base(), p.outline());
        double spx = -3.5 * scale;
        double spy = torsoTop + 3.2 * scale;
        gc.setFill(pLin(0, 0, 1, 0,
                pSt(0, p.mid()), pSt(1, p.deep())));
        gc.fillRoundRect(spx - 3.4 * scale, spy - 2.6 * scale,
                6.8 * scale, 5.2 * scale, 2.2 * scale, 2.2 * scale);
        gc.setStroke(p.outline());
        gc.setLineWidth(0.7 * scale);
        gc.strokeRoundRect(spx - 3.4 * scale, spy - 2.6 * scale,
                6.8 * scale, 5.2 * scale, 2.2 * scale, 2.2 * scale);
        gc.setStroke(p.accent());
        gc.strokeLine(spx - 2.2 * scale, spy + 0.4 * scale,
                spx - 0.4 * scale, spy + 0.4 * scale);
        gc.strokeLine(spx + 0.6 * scale, spy + 0.4 * scale,
                spx + 2.2 * scale, spy + 0.4 * scale);
        gc.setStroke(pTint(p.light(), 0.45));
        gc.setLineWidth(0.4 * scale);
        gc.strokeLine(spx - 2.4 * scale, spy - 1.7 * scale,
                spx + 2.4 * scale, spy - 1.7 * scale);
        gc.setFill(pShade(p.deep(), 0.62));
        gc.fillOval(5.5 * scale + armRecoil, gunY + scale,
                4 * scale, 4 * scale);
        gc.setStroke(p.outline());
        gc.setLineWidth(0.6 * scale);
        gc.strokeOval(5.5 * scale + armRecoil, gunY + scale,
                4 * scale, 4 * scale);

        gc.restore();
    }

    private PilotPalette pilotPalette() {
        return PILOT_BLUE;
    }

    private static void pLimb(GraphicsContext gc, double x0, double y0,
                              double x1, double y1, double width, double scale,
                              Color fill, Color outline) {
        gc.setStroke(outline);
        gc.setLineWidth(width + 1.4 * scale);
        gc.strokeLine(x0, y0, x1, y1);
        gc.setStroke(fill);
        gc.setLineWidth(width);
        gc.strokeLine(x0, y0, x1, y1);
    }

    private static void pBoot(GraphicsContext gc, PilotPalette p,
                              double fx, double fy, double scale, double lum) {
        gc.setFill(pLin(0, 0, 0, 1,
                pSt(0, pShade(p.base(), 0.8 * lum)),
                pSt(1, pShade(p.deep(), 0.6))));
        gc.fillRoundRect(fx - 4 * scale, fy - 1.5 * scale,
                10 * scale, 5.5 * scale, 2.5 * scale, 2.5 * scale);
        gc.setStroke(p.outline());
        gc.setLineWidth(0.7 * scale);
        gc.strokeRoundRect(fx - 4 * scale, fy - 1.5 * scale,
                10 * scale, 5.5 * scale, 2.5 * scale, 2.5 * scale);
        gc.setFill(p.accent());
        gc.fillRoundRect(fx - 3.2 * scale, fy - 1.1 * scale,
                4 * scale, scale, 0.5 * scale, 0.5 * scale);
        gc.setFill(pTint(p.glowDim(), 0.9));
        gc.fillRect(fx - 3.2 * scale, fy + 3 * scale,
                8.4 * scale, 0.7 * scale);
    }

    private static void pFlame(GraphicsContext gc, double cx, double ny,
                               double halfW, double length, Paint paint) {
        gc.setFill(paint);
        gc.beginPath();
        gc.moveTo(cx - halfW, ny);
        gc.quadraticCurveTo(cx - halfW * 1.15, ny + length * 0.55,
                cx, ny + length);
        gc.quadraticCurveTo(cx + halfW * 1.15, ny + length * 0.55,
                cx + halfW, ny);
        gc.closePath();
        gc.fill();
    }

    private static void pRoundRect(GraphicsContext gc, double x, double y,
                                   double width, double height, double radius) {
        gc.beginPath();
        gc.moveTo(x + radius, y);
        gc.lineTo(x + width - radius, y);
        gc.arcTo(x + width, y, x + width, y + radius, radius);
        gc.lineTo(x + width, y + height - radius);
        gc.arcTo(x + width, y + height, x + width - radius, y + height, radius);
        gc.lineTo(x + radius, y + height);
        gc.arcTo(x, y + height, x, y + height - radius, radius);
        gc.lineTo(x, y + radius);
        gc.arcTo(x, y, x + radius, y, radius);
        gc.closePath();
    }

    private static LinearGradient pLin(double x0, double y0, double x1, double y1,
                                       Stop... stops) {
        return new LinearGradient(x0, y0, x1, y1, true,
                CycleMethod.NO_CYCLE, stops);
    }

    private static RadialGradient pRad(double focusAngle, double focusDistance,
                                       Stop... stops) {
        return new RadialGradient(focusAngle, focusDistance,
                0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE, stops);
    }

    private static Stop pSt(double offset, Color color) {
        return new Stop(offset, color);
    }

    private static Color pRgba(double red, double green, double blue, double alpha) {
        return Color.color(pClamp(red), pClamp(green),
                pClamp(blue), pClamp(alpha));
    }

    private static Color pTint(Color color, double alpha) {
        return Color.color(color.getRed(), color.getGreen(),
                color.getBlue(), pClamp(alpha));
    }

    private static Color pShade(Color color, double factor) {
        return Color.color(pClamp(color.getRed() * factor),
                pClamp(color.getGreen() * factor),
                pClamp(color.getBlue() * factor));
    }

    private static double pClamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    public void renderTakeoff(Ship ship, String planetName, double progress,
                              double w, double h) {
        if (gc == null) return;
        renderBiomeSkyAndGround(planetName, w, h);

        double groundY = h * AnimationConfig.GROUND_LINE_FRACTION;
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
        shipRenderer.renderAtScreen(gc, ship, w / 2 + shake,
                y + AnimationConfig.SHIP_HEIGHT * 0.28 * scale,
                -Math.PI / 2,
                AnimationConfig.SHIP_WIDTH / 22.0 * scale, enginesOn);

        if (progress < 0.38) {
            double dustProgress = progress / 0.38;
            drawDustPuff(w / 2, groundY,
                    1 - dustProgress);
        }

        drawTransitionLabel("TAKING OFF FROM " + planetName.toUpperCase(),
                w / 2, h * 0.18, 0.95);
        drawTransitionFade(progress, w, h);
    }

    private void drawTransitionLabel(String text, double x, double y,
                                     double opacity) {
        gc.save();
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.color(1, 1, 1, opacity));
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 22));
        gc.fillText(text, x, y);
        gc.restore();
    }

    private void drawTransitionFade(double progress, double w, double h) {
        if (progress < AnimationConfig.FADE_START) return;
        double fade = (progress - AnimationConfig.FADE_START)
                / (1 - AnimationConfig.FADE_START);
        gc.setFill(Color.web("#ffffff",
                Math.clamp(fade * 0.85, 0, 0.85)));
        gc.fillRect(0, 0, w, h);
    }

    private void renderBiomeSkyAndGround(String planetName, double w, double h) {
        Biome biome = BiomeRegistry.forPlanet(planetName);
        if (biome == null) {
            biome = BiomeRegistry.forPlanet("Earth");
        }

        gc.save();
        LinearGradient sky = new LinearGradient(
                0, 0, 0, h, false, CycleMethod.NO_CYCLE,
                new Stop(0, biome.skyTop()),
                new Stop(1, biome.skyBottom()));
        gc.setFill(sky);
        gc.fillRect(0, 0, w, h);

        double groundY = h * AnimationConfig.GROUND_LINE_FRACTION;
        gc.setFill(biome.ground());
        gc.fillRect(0, groundY, w, h - groundY);
        gc.setFill(biome.platform());
        gc.fillRect(0, groundY, w, 10);
        gc.setStroke(biome.accent());
        gc.setLineWidth(2);
        gc.strokeLine(0, groundY, w, groundY);
        gc.restore();
    }

    private void drawDustPuff(double cx, double groundY, double strength) {
        gc.save();
        gc.setFill(Color.web("#e3d2b3",
                Math.max(0, strength * 0.75)));
        for (int i = -3; i <= 3; i++) {
            double size = 10 + Math.abs(i) * 2;
            double rise = (1 - strength) * (8 + Math.abs(i) * 3);
            gc.fillOval(cx + i * 13 - size / 2,
                    groundY - size - rise,
                    size, size * 0.55);
        }
        gc.restore();
    }

    private void drawPlanetGravityZone(GraphicsContext gc, Planet p, Ship ship) {
        double sx = camera.toScreenX(p.getX());
        double sy = camera.toScreenY(p.getY());
        double r  = p.getGravityRadius() * camera.getZoom();

        double dx      = ship.getX() - p.getX();
        double dy      = ship.getY() - p.getY();
        double dist    = Math.sqrt(dx*dx + dy*dy);
        boolean inside = dist < p.getGravityRadius();

        String name = p.getName();

        if (levelService.isMastered(name)) {
            gc.setStroke(Color.color(1, 1, 1, inside ? 0.35 : 0.08));
            gc.setLineWidth(1.0);
            gc.setLineDashes(4);
            gc.strokeOval(sx - r, sy - r, r*2, r*2);
            gc.setLineDashes(0);

        } else if (levelService.isGravityActive(name)) {
            gc.setStroke(inside
                    ? Color.color(0.3, 0.7, 1.0, 0.85)
                    : Color.color(0.3, 0.7, 1.0, 0.25));
            gc.setLineWidth(inside ? 2.0 : 1.0);
            gc.setLineDashes(inside ? 0 : 5);
            gc.strokeOval(sx - r, sy - r, r*2, r*2);
            gc.setLineDashes(0);

            if (inside) {
                gc.setStroke(Color.color(0.3, 0.7, 1.0, 0.12));
                gc.setLineWidth(6);
                gc.strokeOval(sx - r, sy - r, r*2, r*2);
            }

        } else if (levelService.isLocked(name)) {
            if (inside) {
                double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() * 0.008);

                gc.setStroke(Color.color(1, 0.1, 0.1, 0.15 + pulse * 0.3));
                gc.setLineWidth(10);
                gc.strokeOval(sx - r, sy - r, r*2, r*2);

                gc.setStroke(Color.color(1, 0.2, 0.2, 0.8));
                gc.setLineWidth(2);
                gc.strokeOval(sx - r, sy - r, r*2, r*2);

                double labelY = sy
                        - p.getRadius() * camera.getZoom() - 18;
                gc.setFill(Color.color(1, 0.2, 0.2, 0.85));
                gc.setFont(javafx.scene.text.Font.font(
                        "Courier New", javafx.scene.text.FontWeight.BOLD, 11));
                gc.setTextAlign(javafx.scene.text.TextAlignment.CENTER);
                gc.fillText("DANGER — LOCKED", sx, labelY);
                gc.setTextAlign(javafx.scene.text.TextAlignment.LEFT);

            } else {
                gc.setStroke(Color.color(1, 0.2, 0.2, 0.18));
                gc.setLineWidth(1.0);
                gc.setLineDashes(5);
                gc.strokeOval(sx - r, sy - r, r*2, r*2);
                gc.setLineDashes(0);
            }
        }
    }

    private void drawSunGravityZone(GraphicsContext gc, Ship ship) {
        double sx = camera.toScreenX(star.getX());
        double sy = camera.toScreenY(star.getY());
        double r  = star.getGravityRadius() * camera.getZoom();

        double dx      = ship.getX() - star.getX();
        double dy      = ship.getY() - star.getY();
        boolean inside = Math.sqrt(dx*dx + dy*dy) < star.getGravityRadius();

        gc.setStroke(inside
                ? Color.color(1, 0.4, 0.0, 0.8)
                : Color.color(1, 0.5, 0.1, 0.12));
        gc.setLineWidth(inside ? 2.0 : 1.0);
        gc.setLineDashes(inside ? 0 : 6);
        gc.strokeOval(sx - r, sy - r, r*2, r*2);
        gc.setLineDashes(0);
    }
}