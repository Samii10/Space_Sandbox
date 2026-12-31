package project.aoop.space_sandbox.engine;

import javafx.animation.AnimationTimer;
import javafx.scene.input.KeyCode;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.camera.GameCamera;
import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.event.GameEvents;
import project.aoop.space_sandbox.entity.CelestialBody;
import project.aoop.space_sandbox.entity.Moon;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.ShipGeometry;
import project.aoop.space_sandbox.entity.SpaceReturnPoint;
import project.aoop.space_sandbox.entity.Star;
import project.aoop.space_sandbox.input.InputHandler;
import project.aoop.space_sandbox.network.NetworkService;
import project.aoop.space_sandbox.physics.OrbitalMechanics;
import project.aoop.space_sandbox.render.GameRenderer;
import project.aoop.space_sandbox.render.MinimapRenderer;
import project.aoop.space_sandbox.render.SolarSystemMap;
import project.aoop.space_sandbox.render.ShipUpgradeScreen;
import project.aoop.space_sandbox.render.TempMenu;
import project.aoop.space_sandbox.service.AsteroidService;
import project.aoop.space_sandbox.service.BoostService;
import project.aoop.space_sandbox.service.CombatService;
import project.aoop.space_sandbox.service.CombatFeedback;
import project.aoop.space_sandbox.service.EnemyService;
import project.aoop.space_sandbox.service.GameSession;
import project.aoop.space_sandbox.service.LevelService;
import project.aoop.space_sandbox.service.LevelFlowService;
import project.aoop.space_sandbox.service.ShipService;
import project.aoop.space_sandbox.service.SlingshotService;
import project.aoop.space_sandbox.service.ResearchObjective;
import project.aoop.space_sandbox.service.PickupService;
import project.aoop.space_sandbox.service.Reactor;
import project.aoop.space_sandbox.service.WarpService;

import java.util.ArrayList;
import java.util.List;

@Component
public class GameLoop extends AnimationTimer {

    private static final double AIM_DEAD_ZONE = 14.0;   // pixels around the ship where the cursor is ignored
    private static final long MIN_FRAME_INTERVAL_NANOS = 1_000_000_000L / 60;

    private long    lastTime      = 0;
    private boolean escHeld       = false;
    private boolean leaveHeld     = false;
    private boolean mapKeyHeld    = false;
    private static final double CAMERA_AIM_LEAD = 0.12;
    private boolean unlockStateKnown, laserWasUnlocked, rocketsWereUnlocked;

    // Set by JavaFXLauncher after the canvas is created
    private double canvasW = PhysicsConfig.PLATFORMER_VIEWPORT_WIDTH;
    private double canvasH = PhysicsConfig.PLATFORMER_VIEWPORT_HEIGHT;

    private final GameState        gameState;
    private final ShipService      shipService;
    private final InputHandler     inputHandler;
    private final GameRenderer     renderer;
    private final GameCamera       camera;
    private final Star             star;
    private final List<Planet>     planets;
    private final List<CelestialBody> celestialBodies;
    private final OrbitalMechanics orbitalMechanics;
    private final LevelService     levelService;
    private final SlingshotService slingshotService;
    private final ResearchObjective researchObjective;
    private final WarpService warpService;
    private boolean clientWarpVisual;
    private double clientWarpElapsed;
    private final CombatService    combatService;
    private final CombatFeedback combatFeedback;
    private final AsteroidService  asteroidService;
    private final BoostService     boostService;
    private final ShipUpgradeScreen upgradeScreen;
    private final SolarSystemMap   solarSystemMap;
    private final MinimapRenderer  minimapRenderer;
    private final NetworkService   networkService;
    private final GameSession      gameSession;
    private final EnemyService     enemyService;
    private final TempMenu         tempMenu;
    private final GameStateManager stateManager;
    private final MenuState        menuState;
    private final PauseState       pauseState;
    private final LandingAnimationState landingAnimationState;
    private final PlatformerState platformerState;
    private final TakeoffTransitionState takeoffTransitionState;
    private final CampaignProgression campaignProgression;
    private final ApplicationEventPublisher eventPublisher;

    public GameLoop(GameState gameState, ShipService shipService,
                    InputHandler inputHandler, GameRenderer renderer,
                    GameCamera camera, Star star, List<Planet> planets,
                    OrbitalMechanics orbitalMechanics, LevelService levelService,
                    SlingshotService slingshotService,
                    ResearchObjective researchObjective,
                    PickupService pickupService,
                    WarpService warpService, LevelFlowService levelFlowService,
                    CombatService combatService, CombatFeedback combatFeedback,
                    AsteroidService asteroidService,
                    EnemyService enemyService, BoostService boostService,
                    ShipUpgradeScreen upgradeScreen,
                    SolarSystemMap solarSystemMap, MinimapRenderer minimapRenderer,
                    NetworkService networkService, GameSession gameSession,
                    TempMenu tempMenu, GameStateManager stateManager,
                    MenuState menuState, PauseState pauseState,
                    LandingAnimationState landingAnimationState,
                    PlatformerState platformerState,
                    TakeoffTransitionState takeoffTransitionState,
                    CampaignProgression campaignProgression,
                    ApplicationEventPublisher eventPublisher) {
        this.gameState        = gameState;
        this.shipService      = shipService;
        this.inputHandler     = inputHandler;
        this.renderer         = renderer;
        this.camera           = camera;
        this.star             = star;
        this.planets          = planets;
        List<CelestialBody> bodies = new ArrayList<>(planets.size() + 1);
        bodies.add(star);
        bodies.addAll(planets);
        this.celestialBodies = List.copyOf(bodies);
        this.orbitalMechanics = orbitalMechanics;
        this.levelService     = levelService;
        this.slingshotService = slingshotService;
        this.researchObjective = researchObjective;
        this.warpService = warpService;
        this.combatService    = combatService;
        this.combatFeedback = combatFeedback;
        this.asteroidService  = asteroidService;
        this.boostService = boostService;
        this.upgradeScreen = upgradeScreen;
        this.solarSystemMap   = solarSystemMap;
        this.minimapRenderer  = minimapRenderer;
        this.networkService   = networkService;
        this.gameSession      = gameSession;
        this.enemyService     = enemyService;
        this.tempMenu         = tempMenu;
        this.stateManager     = stateManager;
        this.menuState        = menuState;
        this.pauseState       = pauseState;
        this.landingAnimationState = landingAnimationState;
        this.platformerState = platformerState;
        this.takeoffTransitionState = takeoffTransitionState;
        this.campaignProgression = campaignProgression;
        this.eventPublisher = eventPublisher;
        networkService.setWarpListener(message -> {
            if (message.started()) {
                clientWarpVisual = true;
                clientWarpElapsed = 0;
            } else {
                clientWarpVisual = false;
                clientWarpElapsed = 0;
            }
        });
        networkService.setFlowListener(message ->
                levelFlowService.applyRemoteEvent(message.event(), message.level()));
        networkService.setPickupListener(pickupService::applyRemotePickup);
    }

    private Planet findPlanet(String name) {
        return planets.stream()
                .filter(p -> p.getName().equalsIgnoreCase(name))
                .findFirst().orElse(null);
    }

    public void setCanvasSize(double w, double h) {
        this.canvasW = w;
        this.canvasH = h;
    }

    @Override
    public void handle(long now) {
        if (lastTime != 0 && now - lastTime < MIN_FRAME_INTERVAL_NANOS) return;
        if (lastTime == 0) { lastTime = now; return; }
        double dt = Math.min((now - lastTime) / 1_000_000_000.0, 0.05);
        lastTime = now;

        if (upgradeScreen.isOpen()) {
            if (inputHandler.closeMap()) {
                if (!escHeld) {
                    upgradeScreen.close();
                    escHeld = true;
                }
            } else {
                escHeld = false;
            }
            if (inputHandler.isMouseJustReleased()) {
                upgradeScreen.handleClick(inputHandler.getMouseX(), inputHandler.getMouseY(),
                        canvasW, canvasH);
            }
            inputHandler.setCursorHidden(false);
            if (stateManager.isMenu()) {
                menuState.render(canvasW, canvasH);
            } else if (stateManager.isPaused()) {
                pauseState.render(canvasW, canvasH);
            } else if (gameState.getState() == GameState.State.PLATFORMER) {
                renderer.renderPlatformer(platformerState, canvasW, canvasH);
            } else if (gameState.getState() == GameState.State.LANDING_ANIMATION) {
                Planet planet = landingAnimationState.getPlanet();
                renderer.renderLandingAnimation(shipService.getShip(), planet,
                        landingAnimationState.getProgress(), canvasW, canvasH);
            } else if (gameState.getState() == GameState.State.TAKEOFF) {
                renderer.renderTakeoff(shipService.getShip(), platformerState.getPlanetName(),
                        takeoffTransitionState.getProgress(), canvasW, canvasH);
            } else {
                renderer.render(shipService.getShip(), boostService.isActive());
            }
            inputHandler.clearFrameState();
            return;
        }

        // ── Menu: nothing of the game runs ────────────────────────────────
        if (stateManager.isMenu()) {
            boolean escapeDown = inputHandler.closeMap();
            if (escapeDown && !escHeld) {
                if (tempMenu.isOptionsOpen()) tempMenu.closeSettings();
                else if (tempMenu.isDeveloperMenuOpen()) tempMenu.closeDeveloperMenu();
                else tempMenu.openSettings(false);
            }
            escHeld = escapeDown;
            menuState.update(canvasW, canvasH);
            menuState.render(canvasW, canvasH);
            menuState.clearFrameInput();
            return;
        }

        // ── Pause: freeze gameplay and show the pause overlay ─────────────
        if (stateManager.isPaused()) {
            if (inputHandler.closeMap()) {
                if (!escHeld) {
                    if (tempMenu.isOptionsOpen()) {
                        tempMenu.closeSettings();
                    } else if (tempMenu.escapePause()) {
                        stateManager.resume();
                        tempMenu.reset();
                    }
                    inputHandler.clearAllKeyState();
                    escHeld = true;
                }
            } else {
                escHeld = false;
            }
            pauseState.update(canvasW, canvasH);
            pauseState.render(canvasW, canvasH);
            pauseState.clearFrameInput();
            return;
        }

        // ── Destroyed: keep the last rendered frame frozen ────────────────
        if (gameState.getState() == GameState.State.DESTROYED) {
            inputHandler.clearFrameState();
            return;
        }

        if (gameState.getState() == GameState.State.LANDING_ANIMATION) {
            landingAnimationState.update(dt);
            Planet planet = landingAnimationState.getPlanet();
            renderer.renderLandingAnimation(
                    shipService.getShip(),
                    planet,
                    landingAnimationState.getProgress(),
                    canvasW, canvasH);
            inputHandler.clearFrameState();
            return;
        }

        if (gameState.getState() == GameState.State.PLATFORMER) {
            if (handleDeveloperToolsFrame(true)) return;
            if (inputHandler.closeMap()) {
                if (!escHeld) {
                    stateManager.pause();
                    pauseState.enter();
                    inputHandler.clearAllKeyState();
                    escHeld = true;
                    return;
                }
            } else {
                escHeld = false;
            }
            platformerState.update(dt, canvasW, canvasH);
            renderer.renderPlatformer(
                    platformerState,
                    canvasW, canvasH, dt);
            inputHandler.clearFrameState();
            return;
        }

        if (gameState.getState() == GameState.State.TAKEOFF) {
            takeoffTransitionState.update(dt);
            if (stateManager.isRunning()) campaignProgression.advanceAfterTakeoff();
            renderer.renderTakeoff(
                    shipService.getShip(),
                    platformerState.getPlanetName(),
                    takeoffTransitionState.getProgress(),
                    canvasW, canvasH);
            inputHandler.clearFrameState();
            return;
        }

        if (handleDeveloperToolsFrame(false)) return;
        handleRunningFrame(dt);
    }

    private boolean handleDeveloperToolsFrame(boolean platformer) {
        if (networkService.isClient() || !tempMenu.isDeveloperMode()) {
            tempMenu.closeDeveloperTools();
            return false;
        }

        boolean wasOpen = tempMenu.isDeveloperToolsOpen();
        if (inputHandler.developerToolsPressed()) tempMenu.toggleDeveloperTools();
        boolean isOpen = tempMenu.isDeveloperToolsOpen();
        if (!wasOpen && !isOpen) return false;

        if (isOpen && inputHandler.isPressed(KeyCode.ESCAPE)) {
            tempMenu.closeDeveloperTools();
            isOpen = false;
            inputHandler.clearAllKeyState();
        }
        if (isOpen) {
            tempMenu.updateDeveloperTools(canvasW, canvasH, star, planets,
                    campaignProgression::developerIncreaseLevel,
                    campaignProgression::developerDecreaseLevel,
                    body -> teleportBesideCelestialBody(shipService.getShip(), body));
        }
        applyDeveloperSettings();

        Ship ship = shipService.getShip();
        if (platformer) renderer.renderPlatformer(platformerState, canvasW, canvasH);
        else renderer.render(ship, boostService.isActive());
        renderer.renderDeveloperToolsOverlay();
        inputHandler.setCursorHidden(false);
        inputHandler.clearFrameState();
        return true;
    }

    private void applyDeveloperSettings() {
        boolean enabled = !networkService.isClient() && tempMenu.isDeveloperMode();
        boolean noDamage = enabled && tempMenu.isDeveloperNoDamage();
        boolean noEnemies = enabled && tempMenu.isDeveloperNoEnemies();
        shipService.getShip().setInvulnerable(noDamage);
        platformerState.setDeveloperNoDamage(noDamage);
        platformerState.setDeveloperNoEnemies(noEnemies);
        enemyService.setDeveloperNoEnemies(noEnemies);
    }

    private void handleRunningFrame(double dt) {
        // K = back to the menu (this also leaves a co-op session)
        if (inputHandler.leaveCoop()) {
            if (!leaveHeld) {
                leaveHeld = true;
                gameSession.leaveToMenu();
                tempMenu.reset();
                inputHandler.clearFrameState();
                return;
            }
        } else { leaveHeld = false; }

        if (!gameState.isRunning()) return;   // destroyed: the frame stays frozen
        double rawDt = dt;
        if (!networkService.isActive()) dt *= combatFeedback.timeScale();
        combatFeedback.update(rawDt);
        Ship ship = shipService.getShip();
        applyDeveloperSettings();
        if (!networkService.isClient() && slingshotService.controlsLocked()) {
            slingshotService.update(dt, ship);
            String hint = slingshotService.consumeHint();
            if (!hint.isBlank()) renderer.showHint(hint);
            camera.follow(ship.getX(), ship.getY(), dt);
            camera.update(dt);
            renderer.render(ship, true);
            var route = slingshotService.route();
            renderer.renderSlingshotOverlay(route.from(), route.to(),
                    slingshotService.progress(), canvasW, canvasH);
            networkService.update(dt, ship, true);
            inputHandler.clearFrameState();
            return;
        }
        if (!networkService.isClient() && warpService.controlsLocked()) {
            WarpService.UpdateResult transition = warpService.update(dt, ship, camera);
            if (transition.started() || transition.finished()) {
                networkService.sendWarpState(transition.started(),
                        warpService.entryPlanet(), warpService.exitPlanet());
            }
            renderWarpFrame(ship, dt);
            networkService.update(dt, ship, true);
            inputHandler.clearFrameState();
            return;
        }

        if (inputHandler.isChatInputActive()) {
            if (!networkService.isConnected() || inputHandler.consumeChatCancel()) {
                inputHandler.endChatInput();
            } else if (inputHandler.consumeChatSubmit()) {
                String message = inputHandler.getChatDraft();
                inputHandler.endChatInput();
                if (!message.isBlank()) networkService.sendChat(message);
            }
        } else if (networkService.isActive() && networkService.isConnected()
                && inputHandler.isPressed(KeyCode.ENTER)) {
            inputHandler.beginChatInput();
        }

        // ── 1. Input ──────────────────────────────────────────────────────

        double forward = inputHandler.forwardAxis();
        double strafe = inputHandler.strafeAxis();
        boostService.setHeld(inputHandler.boostKey());
        if (inputHandler.evasivePressed()) {
            double dodgeX;
            double dodgeY;
            if (forward != 0 || strafe != 0) {
                double[] direction = directionForControls(forward, strafe, ship.getAngle());
                dodgeX = direction[0];
                dodgeY = direction[1];
            } else {
                double angle = enemyService.getThreatAvoidanceAngle(ship);
                if (Double.isNaN(angle)) angle = ship.getAngle();
                dodgeX = Math.cos(angle);
                dodgeY = Math.sin(angle);
            }
            if (shipService.evasiveDrift(dodgeX, dodgeY)) combatService.onDodge();
        }
        if (inputHandler.fuelCellPressed()) {
            Reactor.Result result = boostService.useCell();
            if (result == Reactor.Result.OK) renderer.showHint("REACTOR CELL USED");
            else if (result == Reactor.Result.NO_CELLS) renderer.showHint("NO REACTOR CELLS");
        }

        // M = open / close the map (clicking the minimap still works too)
        if (inputHandler.mapKey()) {
            if (!mapKeyHeld) { solarSystemMap.toggle(); mapKeyHeld = true; }
        } else { mapKeyHeld = false; }

        double  mx          = inputHandler.getMouseX();
        double  my          = inputHandler.getMouseY();
        boolean overMinimap = minimapRenderer.isClickOnMinimap(mx, my, canvasW, canvasH);
        boolean mapOpen     = solarSystemMap.isOpen();
        inputHandler.setCursorHidden(!mapOpen && !overMinimap);

        // The MOUSE aims the ship. Not while the map is open or the cursor is on the minimap.
        if (inputHandler.hasMouse() && !mapOpen && !overMinimap
                && !inputHandler.isChatInputActive()) {
            double sx = camera.toScreenX(ship.getX());
            double sy = camera.toScreenY(ship.getY());
            double dx = mx - sx;
            double dy = my - sy;
            if (dx * dx + dy * dy > AIM_DEAD_ZONE * AIM_DEAD_ZONE) {
                shipService.aimAt(Math.atan2(dy, dx), dt);
            }
        }

        // W / A / D (and S) move the ship relative to the way it faces.
        // Called every frame, so the ship slows down by itself when no key is held.
        shipService.drive(dt, forward, strafe,
                shipService.isOrbitAssistEngaged(planets));
        boolean engineOn = forward > 0 || boostService.isActive();

        if (inputHandler.brake()) shipService.brake(dt);

        // Right-click cycles unlocked weapons; clicks on the map never change the loadout.
        if (inputHandler.isSecondaryMouseJustPressed() && !overMinimap && !mapOpen) {
            combatService.cycleWeaponMode();
        }

        // Weapons: clicks on the minimap / open map must never fire them
        if (inputHandler.isMouseJustPressed() && !overMinimap && !mapOpen) {
            combatService.onMousePressed(ship);
        }
        if (inputHandler.isMouseHeld() && !overMinimap && !mapOpen) {
            combatService.onMouseHeld(ship, dt);
        }
        if (inputHandler.isMouseJustReleased()) {
            if (mapOpen) {
                renderer.handleClick(mx, my);          // click a planet to track it
            } else if (overMinimap && !combatService.isCharging()) {
                solarSystemMap.open();                 // click the minimap to open the map
            } else {
                combatService.onMouseReleased(ship);
            }
        }

        // Q remains a direct pulse/beam shortcut; right mouse cycles all unlocked weapons.
        if (inputHandler.weaponSwitchPressed()) {
            if (combatService.beamUnlocked()) combatService.toggleWeaponMode();
            else renderer.showHint("LANCE BEAM not installed yet");
        }
        boolean beamNow = combatService.beamUnlocked();
        boolean rocketsNow = combatService.rocketsUnlocked();
        if (unlockStateKnown) {
            if (beamNow && !laserWasUnlocked) {
                combatService.equipBeam();
                renderer.showHint("LANCE BEAM ONLINE - hold LMB to spool and fire, RMB cycles weapons");
            } else if (rocketsNow && !rocketsWereUnlocked) {
                renderer.showHint("ROCKETS ONLINE - RMB cycles weapons, hold LMB to lock and launch");
            }
        }
        laserWasUnlocked = beamNow;
        rocketsWereUnlocked = rocketsNow;
        unlockStateKnown = true;

        if (inputHandler.dashPressed()) {
            double[] direction = directionForControls(forward, strafe, ship.getAngle());
            if (shipService.dash(direction[0], direction[1])) combatService.onDodge();
        }
        engineOn = engineOn || shipService.isDashing();

        if (inputHandler.closeMap()) {
            if (!escHeld) {
                if (solarSystemMap.isOpen()) {
                    solarSystemMap.close();
                } else {
                    stateManager.pause();
                    pauseState.enter();
                }
                escHeld = true;
            }
        } else { escHeld = false; }

        // ── 2. Move planets ───────────────────────────────────────────────
        updatePlanetMotion(dt);

        // ── 3. Ship physics ───────────────────────────────────────────────
        shipService.update(celestialBodies, dt);
        for (Planet planet : planets) {
            boostService.scoopFrom(planet, ship.getX(), ship.getY(), ship.getSpeed(), dt);
        }
        if (!networkService.isClient() && levelService.getLevel() == 2) {
            Planet mercury = findPlanet("Mercury");
            if (mercury != null) {
                researchObjective.update(dt, ship, mercury);
            }
        }

        // ── 4. Co-op: apply what the partner sent, publish where we are ───
        networkService.update(dt, ship, engineOn);

        // ── 5. Weapons, then asteroids (both AFTER the ships moved) ───────
        boolean safeToRegenerate = !enemyService.hasEnemyWithin(
                ship, PhysicsConfig.HEALTH_REGEN_SAFE_RANGE);
        combatService.update(dt, ship, safeToRegenerate);
        // half of the smaller screen side, in world units: bosses use it to stay in frame
        enemyService.update(dt, ship,
                Math.min(camera.getScreenW(), camera.getScreenH()) / (2.0 * camera.getZoom()));
        if (enemyService.consumeSectorCleared()) {
            int level = levelService.getLevel();
            if (level >= 1 && level <= 7 && level != 2) {
                publishGameEvent(new GameEvents.SectorCleared(level));
                renderer.showHint("Sector clear. Land on "
                        + levelService.getTargetPlanet() + " (F at the gate)");
            }
        }
        asteroidService.update(dt, ship,
                !enemyService.hasEnemyWithin(
                        ship, PhysicsConfig.HEALTH_REGEN_SAFE_RANGE));

        if (ship.getHealth() <= 0) {
            destroyShip(ship, enemyService.killedPlayer()
                    ? "💥 DESTROYED — shot down by an enemy ship"
                    : "☄ DESTROYED — hull breached by asteroids");
            return;
        }

        // ── 6. Sun and planet collisions (ship radius included) ───────────
        double shipR = ShipGeometry.COLLISION_RADIUS;

        if (dist(ship, star.getX(), star.getY()) <= star.getRadius() + shipR) {
            destroyShip(ship, "☀ DESTROYED — vaporized by the Sun");
            return;
        }

        for (Planet p : planets) {
            double dx = ship.getX() - p.getX();
            double dy = ship.getY() - p.getY();
            double d  = Math.sqrt(dx * dx + dy * dy);
            double contact = p.getRadius() + shipR;
            if (d > contact) continue;

            if (levelService.isLocked(p.getName())) {
                destroyShip(ship, "💀 DESTROYED — pulled into " + p.getName()
                        + " (locked — reach level "
                        + levelService.getPlanetLevel(p.getName()) + " first)");
                return;
            }
        }

        // ── 7. Camera locks onto the ship ─────────────────────────────────
        double leadX = 0, leadY = 0;
        if (inputHandler.hasMouse() && !mapOpen && !overMinimap) {
            leadX = (mx - canvasW / 2.0) / camera.getZoom() * CAMERA_AIM_LEAD;
            leadY = (my - canvasH / 2.0) / camera.getZoom() * CAMERA_AIM_LEAD;
        }
        camera.follow(ship.getX() + leadX, ship.getY() + leadY, dt);
        boolean zoomLock = enemyService.hasEnemyWithin(ship, PhysicsConfig.ENEMY_INDICATOR_RANGE)
                || AsteroidService.isInsideBelt(ship.getX(), ship.getY());
        camera.setZoomLock(zoomLock, PhysicsConfig.CAMERA_LOCK_ZOOM);
        camera.update(dt);

        if (!networkService.isClient()) {
            slingshotService.update(dt, ship);
            String hint = slingshotService.consumeHint();
            if (!hint.isBlank()) renderer.showHint(hint);
            if (slingshotService.controlsLocked()) {
                inputHandler.clearAllKeyState();
                renderer.render(ship, engineOn);
                var route = slingshotService.route();
                renderer.renderSlingshotOverlay(route.from(), route.to(),
                        slingshotService.progress(), canvasW, canvasH);
                networkService.update(dt, ship, engineOn);
                inputHandler.clearFrameState();
                return;
            }
            WarpService.UpdateResult transition = warpService.update(dt, ship, camera);
            if (transition.started() || transition.finished()) {
                networkService.sendWarpState(transition.started(),
                        warpService.entryPlanet(), warpService.exitPlanet());
            }
            if (warpService.controlsLocked()) {
                inputHandler.clearAllKeyState();
                renderWarpFrame(ship, dt);
                networkService.update(dt, ship, true);
                inputHandler.clearFrameState();
                return;
            }
        }

        Planet nearbyGate = renderer.getNearbyPlanetGate(ship);
        if (nearbyGate != null && inputHandler.landPressed()) {
            landingAnimationState.enter(
                    nearbyGate, SpaceReturnPoint.from(nearbyGate, ship));
            inputHandler.clearFrameState();
            return;
        }

        // ── 8. Render ─────────────────────────────────────────────────────
        if (networkService.isClient() && clientWarpVisual) {
            clientWarpElapsed += dt;
            renderer.renderWarpTunnel(Math.min(1, clientWarpElapsed / 5.6));
            renderer.renderWarpOverlay(WarpService.Phase.TUNNEL,
                    Math.min(1, clientWarpElapsed / 5.6), canvasW, canvasH);
        } else {
            renderer.render(ship, engineOn);
        }

        // ── 9. Clear one-frame input flags ────────────────────────────────
        inputHandler.clearFrameState();
    }

    private void updatePlanetMotion(double dt) {
        for (Planet p : planets) {
            if (p instanceof Moon m) {
                m.updateAroundEarth(dt);
            } else if (!levelService.hasJupiterRouteUnlocked()
                    || !(p.getName().equalsIgnoreCase("Jupiter")
                    || p.getName().equalsIgnoreCase("Saturn"))) {
                orbitalMechanics.update(p, dt);
            }
            if (p.getGate() != null) {
                p.getGate().update(
                        p.getX(), p.getY(),
                        shipService.getShip().getX(),
                        shipService.getShip().getY());
            }
        }
    }

    private void teleportBesideCelestialBody(Ship ship, CelestialBody target) {
        double dx = ship.getX() - target.getX();
        double dy = ship.getY() - target.getY();
        double angle = Math.hypot(dx, dy) < 1e-6 ? 0 : Math.atan2(dy, dx);
        double orbitRadius = target.getRadius() + ShipGeometry.COLLISION_RADIUS + 18.0;
        double orbitalSpeed = Math.sqrt(PhysicsConfig.G * target.getMass() / orbitRadius);
        ship.setX(target.getX() + Math.cos(angle) * orbitRadius);
        ship.setY(target.getY() + Math.sin(angle) * orbitRadius);
        ship.setVx(-Math.sin(angle) * orbitalSpeed);
        ship.setVy(Math.cos(angle) * orbitalSpeed);
        camera.follow(ship.getX(), ship.getY(), 0);
        ship.setAngle(angle + Math.PI / 2);
        renderer.showHint("TELEPORTED BESIDE " + target.getName().toUpperCase());
    }

    private void renderWarpFrame(Ship ship, double dt) {
        camera.follow(ship.getX(), ship.getY(), dt);
        camera.update(dt);
        if (warpService.phase() == WarpService.Phase.TUNNEL) {
            renderer.renderWarpTunnel(warpService.tunnelProgress());
        } else {
            renderer.render(ship, true);
        }
        renderer.renderWarpOverlay(warpService.phase(), warpService.progress(),
                canvasW, canvasH);
    }

    private static double[] directionForControls(double forward, double strafe, double heading) {
        if (forward == 0 && strafe == 0) {
            return new double[]{Math.cos(heading), Math.sin(heading)};
        }
        if (PhysicsConfig.MOVE_RELATIVE_TO_SHIP) {
            return new double[]{forward * Math.cos(heading) - strafe * Math.sin(heading),
                    forward * Math.sin(heading) + strafe * Math.cos(heading)};
        }
        return new double[]{strafe, -forward};
    }


    // One place for every death: tell the partner, pause, draw a last frame with the overlay
    private void destroyShip(Ship ship, String message) {
        if (ship.isInvulnerable()) return;
        ship.crash();
        inputHandler.setCursorHidden(false);
        networkService.publishLocal(ship, false);
        gameState.setState(GameState.State.DESTROYED);
        System.out.println(message);
        renderer.render(ship, false);
    }

    private double dist(Ship ship, double tx, double ty) {
        double dx = ship.getX() - tx;
        double dy = ship.getY() - ty;
        return Math.sqrt(dx * dx + dy * dy);
    }

    private void publishGameEvent(Object event) {
        if (!networkService.isClient()) eventPublisher.publishEvent(event);
    }
}