package project.aoop.space_sandbox.engine;

import javafx.animation.AnimationTimer;
import javafx.scene.input.KeyCode;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.camera.GameCamera;
import project.aoop.space_sandbox.config.PhysicsConfig;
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
import project.aoop.space_sandbox.service.DockingService;
import project.aoop.space_sandbox.service.EnemyService;
import project.aoop.space_sandbox.service.GameSession;
import project.aoop.space_sandbox.service.LevelService;
import project.aoop.space_sandbox.service.LevelFlowService;
import project.aoop.space_sandbox.service.ShipService;
import project.aoop.space_sandbox.service.ShipUpgradeService;
import project.aoop.space_sandbox.service.SlingshotService;
import project.aoop.space_sandbox.service.ResearchObjective;
import project.aoop.space_sandbox.service.PickupService;
import project.aoop.space_sandbox.service.WarpService;
import project.aoop.space_sandbox.story.StoryDirector;
import project.aoop.space_sandbox.story.StoryEvents;

import java.util.ArrayList;
import java.util.List;

@Component
public class GameLoop extends AnimationTimer {

    private static final double AIM_DEAD_ZONE = 14.0;   // pixels around the ship where the cursor is ignored

    private long    lastTime      = 0;
    private double autosaveElapsed;
    private boolean levelUpHeld   = false;
    private boolean levelDownHeld = false;
    private boolean escHeld       = false;
    private boolean leaveHeld     = false;
    private boolean mapKeyHeld    = false;
    private boolean evasiveKeyWasHeld;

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
    private final OrbitalMechanics orbitalMechanics;
    private final LevelService     levelService;
    private final SlingshotService slingshotService;
    private final DockingService dockingService;
    private final ResearchObjective researchObjective;
    private final PickupService pickupService;
    private final WarpService warpService;
    private final LevelFlowService levelFlowService;
    private boolean clientWarpVisual;
    private double clientWarpElapsed;
    private final CombatService    combatService;
    private final AsteroidService  asteroidService;
    private final BoostService     boostService;
    private final ShipUpgradeService shipUpgrades;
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
    private final SpaceState       spaceState;
    private final LandingAnimationState landingAnimationState;
    private final PlatformerState platformerState;
    private final TakeoffTransitionState takeoffTransitionState;
    private final CampaignProgression campaignProgression;
    private final StoryDirector storyDirector;
    private final ApplicationEventPublisher eventPublisher;

    public GameLoop(GameState gameState, ShipService shipService,
                    InputHandler inputHandler, GameRenderer renderer,
                    GameCamera camera, Star star, List<Planet> planets,
                    OrbitalMechanics orbitalMechanics, LevelService levelService,
                    SlingshotService slingshotService,
                    DockingService dockingService, ResearchObjective researchObjective,
                    PickupService pickupService,
                    WarpService warpService, LevelFlowService levelFlowService,
                    CombatService combatService, AsteroidService asteroidService,
                    EnemyService enemyService, BoostService boostService,
                    ShipUpgradeService shipUpgrades,
                    ShipUpgradeScreen upgradeScreen,
                    SolarSystemMap solarSystemMap, MinimapRenderer minimapRenderer,
                    NetworkService networkService, GameSession gameSession,
                    TempMenu tempMenu, GameStateManager stateManager,
                    MenuState menuState, PauseState pauseState, SpaceState spaceState,
                    LandingAnimationState landingAnimationState,
                    PlatformerState platformerState,
                    TakeoffTransitionState takeoffTransitionState,
                    CampaignProgression campaignProgression,
                    StoryDirector storyDirector,
                    ApplicationEventPublisher eventPublisher) {
        this.gameState        = gameState;
        this.shipService      = shipService;
        this.inputHandler     = inputHandler;
        this.renderer         = renderer;
        this.camera           = camera;
        this.star             = star;
        this.planets          = planets;
        this.orbitalMechanics = orbitalMechanics;
        this.levelService     = levelService;
        this.slingshotService = slingshotService;
        this.dockingService = dockingService;
        this.researchObjective = researchObjective;
        this.pickupService = pickupService;
        this.warpService = warpService;
        this.levelFlowService = levelFlowService;
        this.combatService    = combatService;
        this.asteroidService  = asteroidService;
        this.boostService = boostService;
        this.shipUpgrades = shipUpgrades;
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
        this.spaceState       = spaceState;
        this.landingAnimationState = landingAnimationState;
        this.platformerState = platformerState;
        this.takeoffTransitionState = takeoffTransitionState;
        this.campaignProgression = campaignProgression;
        this.storyDirector = storyDirector;
        this.eventPublisher = eventPublisher;
        enemyService.setBossDefeatedListener(boss -> publishStoryEvent(
                new StoryEvents.BossDefeated(boss)));
        enemyService.setBossEventListener((boss, event) -> publishStoryEvent(
                new StoryEvents.BossEvent(boss, event)));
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
        if (lastTime == 0) { lastTime = now; return; }
        double dt = Math.min((now - lastTime) / 1_000_000_000.0, 0.05);
        lastTime = now;
        if (gameSession.isGameActive()) {
            autosaveElapsed += dt;
            if (autosaveElapsed >= 2.0) {
                gameSession.save();
                autosaveElapsed = 0;
            }
        }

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

        boolean storyBlocks = storyDirector.blocksGameplay();
        storyDirector.update(dt,
                storyBlocks && inputHandler.storyAdvancePressed(),
                storyBlocks && inputHandler.storySkipPressed());
        if (storyBlocks || storyDirector.blocksGameplay()) {
            if (storyDirector.cutsceneActive()) {
                renderer.renderStoryCutscene(storyDirector, dt);
            } else if (gameState.getState() == GameState.State.PLATFORMER) {
                renderer.renderPlatformer(platformerState, canvasW, canvasH);
                renderer.renderStoryOverlay(storyDirector, dt);
            } else if (gameState.getState() == GameState.State.LANDING_ANIMATION) {
                renderer.renderLandingAnimation(shipService.getShip(),
                        landingAnimationState.getPlanet(), landingAnimationState.getProgress(),
                        canvasW, canvasH);
                renderer.renderStoryOverlay(storyDirector, dt);
            } else if (gameState.getState() == GameState.State.TAKEOFF) {
                renderer.renderTakeoff(shipService.getShip(), platformerState.getPlanetName(),
                        takeoffTransitionState.getProgress(), canvasW, canvasH);
                renderer.renderStoryOverlay(storyDirector, dt);
            } else {
                renderer.render(shipService.getShip(), boostService.isActive());
                renderer.renderStoryOverlay(storyDirector, dt);
            }
            inputHandler.clearAllKeyState();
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
            renderer.renderStoryOverlay(storyDirector, dt);
            inputHandler.clearFrameState();
            return;
        }

        if (gameState.getState() == GameState.State.PLATFORMER) {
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
            renderer.renderStoryOverlay(storyDirector, dt);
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
            renderer.renderStoryOverlay(storyDirector, dt);
            inputHandler.clearFrameState();
            return;
        }

        spaceState.setFrameAction(() -> handleRunningFrame(dt));
        spaceState.update();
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
        Ship ship = shipService.getShip();
        boolean developerMode = !networkService.isClient() && tempMenu.isDeveloperMode();
        if (!networkService.isClient()) {
            enemyService.setDeveloperMode(developerMode);
            if (developerMode) {
                if (inputHandler.isPressed(KeyCode.T)) teleportToTargetPlanet(ship);
                if (inputHandler.isPressed(KeyCode.DIGIT1)
                        || inputHandler.isPressed(KeyCode.NUMPAD1)) {
                    enemyService.showDeveloperEnemies(ship);
                }
                if (inputHandler.isPressed(KeyCode.DIGIT2)
                        || inputHandler.isPressed(KeyCode.NUMPAD2)) {
                    enemyService.hideDeveloperEnemies();
                }
            }
        }
        if (!networkService.isClient() && levelService.getLevel() == 2
                && (dockingService.controlsLocked() || dockingService.isDocked())) {
            updatePlanetMotion(dt);
            Planet mercury = findPlanet("Mercury");
            if (mercury != null) {
                dockingService.update(dt, ship, mercury, inputHandler.forwardAxis() > 0);
            }
            camera.follow(ship.getX(), ship.getY(), dt);
            camera.update(dt);
            renderer.render(ship, false);
            renderer.renderStoryOverlay(storyDirector, dt);
            networkService.update(dt, ship, false);
            inputHandler.clearFrameState();
            return;
        }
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
            renderer.renderStoryOverlay(storyDirector, dt);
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
        boolean evasiveDown = inputHandler.evasiveKey();
        if (evasiveDown && !evasiveKeyWasHeld) {
            double angle = enemyService.getThreatAvoidanceAngle(ship);
            if (Double.isNaN(angle)) angle = ship.getAngle();
            shipService.evasiveDrift(Math.cos(angle), Math.sin(angle));
        }
        evasiveKeyWasHeld = evasiveDown;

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
        shipService.drive(dt, forward, strafe);
        boolean engineOn = forward > 0 || boostService.isActive();

        if (inputHandler.brake()) shipService.brake(dt);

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

        // Q switches the primary weapon; right mouse locks and launches rockets.
        if (inputHandler.weaponSwitchPressed()) {
            combatService.toggleWeaponMode();
        }
        if (inputHandler.dashPressed()) combatService.tryDash();
        if (inputHandler.debugResourcesPressed()) shipUpgrades.debugGrant();
        if (inputHandler.isSecondaryMouseJustPressed() && !overMinimap && !mapOpen) {
            combatService.onSecondaryPressed(ship);
        }
        if (inputHandler.isSecondaryMouseHeld() && !overMinimap && !mapOpen) {
            combatService.onSecondaryHeld(ship, dt);
        }
        if (inputHandler.isSecondaryMouseJustReleased()) {
            combatService.onSecondaryReleased(ship);
        }


        // Development controls: L and P change the level in or out of Developer Mode.
        if (!networkService.isClient()) {
            if (inputHandler.levelUp()) {
                if (!levelUpHeld) {
                    int previousLevel = levelService.getLevel();
                    levelService.levelUp();
                    int newLevel = levelService.getLevel();
                    if (newLevel > previousLevel) {
                        shipUpgrades.grantLevelResources(newLevel);
                        if (newLevel < 2 || newLevel > 3) {
                            publishStoryEvent(new StoryEvents.LevelEntered(newLevel));
                        }
                    }
                    levelUpHeld = true;
                }
            } else { levelUpHeld = false; }

            if (inputHandler.levelDown()) {
                if (!levelDownHeld) {
                    int previousLevel = levelService.getLevel();
                    levelService.levelDown();
                    int newLevel = levelService.getLevel();
                    if (newLevel < previousLevel) {
                        shipUpgrades.removeLevelResources(previousLevel);
                    }
                    levelDownHeld = true;
                }
            } else { levelDownHeld = false; }
        }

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
        List<CelestialBody> bodies = new ArrayList<>();
        bodies.add(star);
        bodies.addAll(planets);
        shipService.update(bodies, dt);
        if (!networkService.isClient() && levelService.getLevel() == 2) {
            Planet mercury = findPlanet("Mercury");
            if (mercury != null) {
                dockingService.update(dt, ship, mercury, false);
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
                publishStoryEvent(new StoryEvents.SectorCleared(level));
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
        camera.follow(ship.getX(), ship.getY(), dt);
        boolean zoomLock = enemyService.hasEnemyWithin(ship, PhysicsConfig.ENEMY_INDICATOR_RANGE)
                || AsteroidService.isInsideBelt(ship.getX(), ship.getY());
        camera.setZoomLock(zoomLock, PhysicsConfig.CAMERA_LOCK_ZOOM);
        camera.update(dt);
        campaignProgression.publishPlanetArrivalWhenVisible();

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
                renderer.renderStoryOverlay(storyDirector, dt);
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
            publishStoryEvent(new StoryEvents.PlanetLanded(nearbyGate.getName()));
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
        renderer.renderStoryOverlay(storyDirector, dt);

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

    private void teleportToTargetPlanet(Ship ship) {
        Planet target = findPlanet(levelService.getTargetPlanet());
        if (target == null) return;

        double gateOffsetX = target.getGate() == null
                ? target.getRadius() + PhysicsConfig.PLANET_GATE_OFFSET
                : target.getGate().getOffsetX();
        double gateOffsetY = target.getGate() == null ? 0 : target.getGate().getOffsetY();
        double gateNudge = target.getGate() == null ? 8
                : target.getGate().getCollisionRadius() + PhysicsConfig.PLANET_GATE_NUDGE_MARGIN;
        ship.setX(target.getX() + gateOffsetX + gateNudge);
        ship.setY(target.getY() + gateOffsetY);
        ship.setVx(0);
        ship.setVy(0);
        ship.setAngle(Math.PI);
        camera.follow(ship.getX(), ship.getY(), 0);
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
        renderer.renderStoryOverlay(storyDirector, dt);
    }


    // One place for every death: tell the partner, pause, draw a last frame with the overlay
    private void destroyShip(Ship ship, String message) {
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

    private void publishStoryEvent(Object event) {
        if (!networkService.isClient()) eventPublisher.publishEvent(event);
    }
}