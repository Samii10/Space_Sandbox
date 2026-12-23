package project.aoop.space_sandbox.engine;

import org.springframework.stereotype.Component;
import org.springframework.context.ApplicationEventPublisher;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.SpaceReturnPoint;
import project.aoop.space_sandbox.input.InputHandler;
import project.aoop.space_sandbox.service.ShipService;
import project.aoop.space_sandbox.service.LevelFlowService;
import project.aoop.space_sandbox.service.LevelService;
import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.platformer.PlatformerCamera;
import project.aoop.space_sandbox.platformer.PlatformerPlayer;
import project.aoop.space_sandbox.platformer.PlatformerProjectile;
import project.aoop.space_sandbox.platformer.PlatformerLaser;
import project.aoop.space_sandbox.platformer.LaserPool;
import project.aoop.space_sandbox.platformer.PlatformerEnemy;
import project.aoop.space_sandbox.platformer.PlatformerEnemySpawner;
import project.aoop.space_sandbox.platformer.PlatformerTile;
import project.aoop.space_sandbox.platformer.Biome;
import project.aoop.space_sandbox.platformer.BiomeRegistry;
import project.aoop.space_sandbox.platformer.GeneratedLevel;
import project.aoop.space_sandbox.platformer.LevelGenerator;
import project.aoop.space_sandbox.platformer.LevelCompleted;
import project.aoop.space_sandbox.platformer.PlatformerDecoration;
import project.aoop.space_sandbox.platformer.PlatformerRelay;
import project.aoop.space_sandbox.platformer.PlatformerHealthPickup;
import project.aoop.space_sandbox.render.PlatformerRenderCache;
import project.aoop.space_sandbox.story.StoryEvents;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Runs fixed-step platformer physics, input, rendering state, and portal completion.
 */
@Component
public class PlatformerState {

    private static final System.Logger LOGGER =
            System.getLogger(PlatformerState.class.getName());

    private final GameStateManager stateManager;
    private final ShipService shipService;
    private final InputHandler input;
    private Planet planet;
    private SpaceReturnPoint returnPoint;
    private boolean escapeHeld;
    private boolean testDamageHeld;
    private boolean testLaserHeld;
    private final PlatformerPlayer player = new PlatformerPlayer(
            START_PLAYER_X, 0);
    private final PlatformerCamera camera = new PlatformerCamera(
            PhysicsConfig.PLATFORMER_VIEWPORT_WIDTH,
            PhysicsConfig.PLATFORMER_VIEWPORT_HEIGHT);
    private final List<PlatformerTile> tiles = new ArrayList<>();
    private final List<PlatformerProjectile> projectiles = new ArrayList<>();
    private final LaserPool laserPool = new LaserPool();
    private final List<PlatformerEnemy> enemies = new ArrayList<>();
    private final List<PlatformerHealthPickup> healthPickups = new ArrayList<>();
    private final List<PlatformerEnemy> nearbyEnemies = new ArrayList<>();
    private final List<PlatformerEnemy> nearbyEnemiesView =
            Collections.unmodifiableList(nearbyEnemies);
    private final PlatformerEnemySpawner enemySpawner =
            new PlatformerEnemySpawner();
    private final TakeoffTransitionState takeoffTransition;
    private double accumulator;
    private int enemyTargetCount;
    private int enemiesDefeated;
    private double nightfallElapsed = -1;
    private double healthRegenAccumulator;
    private boolean takeoffRequested;
    private boolean relayCompletionReported;
    private static final double START_PLAYER_X = PhysicsConfig.PLATFORMER_START_X;
    private static final double START_PLAYER_Y = PhysicsConfig.PLATFORMER_START_Y;
    private GeneratedLevel generatedLevel;
    private LevelCompleted completion;
    private PlatformerRelay relay;
    private Biome pendingBiome;
    private CompletableFuture<PreparedPlatformerEntry> pendingEntry;
    private final LevelGenerator levelGenerator;
    private final PlatformerRenderCache renderCache;
    private final LevelCompletedHandler levelCompletedHandler;
    private final LevelFlowService levelFlow;
    private final LevelService levels;
    private final ApplicationEventPublisher events;
    private boolean groundClearReported;

    public PlatformerState(GameStateManager stateManager,
                           ShipService shipService,
                           InputHandler input,
                           TakeoffTransitionState takeoffTransition,
                           LevelGenerator levelGenerator,
                           LevelCompletedHandler levelCompletedHandler,
                           PlatformerRenderCache renderCache,
                           LevelFlowService levelFlow,
                           LevelService levels,
                           ApplicationEventPublisher events) {
        this.stateManager = stateManager;
        this.shipService = shipService;
        this.input = input;
        this.takeoffTransition = takeoffTransition;
        this.levelGenerator = levelGenerator;
        this.levelCompletedHandler = levelCompletedHandler;
        this.renderCache = renderCache;
        this.levelFlow = levelFlow;
        this.levels = levels;
        this.events = events;
    }

    public boolean prepareEntry(Planet planet, SpaceReturnPoint returnPoint) {
        this.planet = planet;
        this.returnPoint = returnPoint;
        escapeHeld = false;
        accumulator = 0;
        relay = null;
        completion = null;
        takeoffRequested = false;
        relayCompletionReported = false;
        groundClearReported = false;
        enemyTargetCount = 0;
        enemiesDefeated = 0;
        nightfallElapsed = -1;
        healthRegenAccumulator = 0;
        Biome biome = BiomeRegistry.forPlanet(planet.getName());
        if (planet.getGate() == null || biome == null) {
            stateManager.enterSpace();
            return false;
        }

        pendingBiome = biome;
        int levelNumber = levels.getPlanetLevel(biome.name());
        boolean groundAlreadyCleared = levelFlow.isDone(levelNumber,
                LevelFlowService.Step.GROUND_CLEARED);
        int enemyCount = groundAlreadyCleared ? 0
                : PhysicsConfig.platformerEnemyCountForPlanet(biome.name());
        pendingEntry = CompletableFuture.supplyAsync(() -> {
            GeneratedLevel level = levelGenerator.generate(biome);
            List<PlatformerEnemy> spawned = enemySpawner.spawn(
                    level,
                    START_PLAYER_X,
                    PhysicsConfig.platformerDifficultyForPlanet(biome.name()),
                    enemyCount);
            return new PreparedPlatformerEntry(
                    level,
                    new LevelCompleted(biome.name(), biome.levelSeed()),
                    spawned,
                    enemyCount);
        });
        return true;
    }

    public boolean applyPreparedEntry() {
        CompletableFuture<PreparedPlatformerEntry> task = pendingEntry;
        if (task == null || !task.isDone()) return false;

        Biome biome = pendingBiome;
        pendingEntry = null;
        pendingBiome = null;
        PreparedPlatformerEntry prepared;
        try {
            prepared = task.join();
        } catch (CompletionException failure) {
            LOGGER.log(System.Logger.Level.ERROR,
                    "Failed to prepare " + biome.name() + " surface",
                    failure.getCause());
            stateManager.enterSpace();
            return true;
        }

        generatedLevel = prepared.level();
        tiles.clear();
        tiles.addAll(generatedLevel.tiles());
        completion = prepared.completion();
        enemyTargetCount = prepared.enemyCount();
        enemiesDefeated = 0;
        nightfallElapsed = -1;
        takeoffRequested = false;
        relayCompletionReported = false;
        groundClearReported = enemyTargetCount == 0
                && levelFlow.isDone(levels.getPlanetLevel(biome.name()),
                LevelFlowService.Step.GROUND_CLEARED);
        relay = levelFlow.isRelaySpawned(levels.getPlanetLevel(biome.name()))
                ? new PlatformerRelay(generatedLevel.exitPortal()) : null;
        player.reset(START_PLAYER_X, START_PLAYER_Y);
        camera.reset();
        projectiles.clear();
        laserPool.clear();
        enemies.clear();
        enemies.addAll(prepared.enemies());
        healthPickups.clear();
        for (PlatformerEnemy enemy : enemies) enemy.setActive(false);
        refreshNearbyEnemies();
        stateManager.enterPlatformer();
        return true;
    }

    private record PreparedPlatformerEntry(
            GeneratedLevel level,
            LevelCompleted completion,
            List<PlatformerEnemy> enemies,
            int enemyCount) {}

    public void update(double dt, double viewportWidth, double viewportHeight) {
        if (input.takeoffPressed()) startTakeoff();
        if (input.testDamagePressed()) {
            if (!testDamageHeld) {
                player.TakeDamage(10);
                testDamageHeld = true;
            }
        } else {
            testDamageHeld = false;
        }
        if (input.testLaserPressed()) {
            if (!testLaserHeld) {
                spawnTestLaser();
                testLaserHeld = true;
            }
        } else {
            testLaserHeld = false;
        }

        camera.setViewport(viewportWidth, viewportHeight);
        refreshNearbyEnemies();
        renderCache.prepare(this, viewportWidth, viewportHeight);
        accumulator = Math.min(accumulator + dt,
                PhysicsConfig.PLATFORMER_FIXED_STEP * 8);
        while (accumulator >= PhysicsConfig.PLATFORMER_FIXED_STEP) {
            updateFixed(PhysicsConfig.PLATFORMER_FIXED_STEP);
            accumulator -= PhysicsConfig.PLATFORMER_FIXED_STEP;
        }
    }

    private void updateFixed(double dt) {
        player.updateTimers(dt);
        updateSafeHealthRegeneration(dt);
        if (nightfallElapsed >= 0) {
            nightfallElapsed = Math.min(NIGHTFALL_DURATION,
                    nightfallElapsed + dt);
        }

        if (input.jumpPressed()) {
            player.setJumpBufferTimer(PhysicsConfig.PLATFORMER_JUMP_BUFFER);
        }

        if (player.isGrounded()) {
            player.setCoyoteTimer(PhysicsConfig.PLATFORMER_COYOTE_TIME);
        }

        double direction = (input.platformerRight() ? 1 : 0)
                - (input.platformerLeft() ? 1 : 0);
        if (direction != 0) player.setFacing((int) Math.signum(direction));

        boolean crouchInput = input.crouchHeld() && player.isGrounded();
        if (crouchInput) {
            player.setCrouching(true);
        } else if (player.isCrouching() && hasHeadroom()) {
            player.setCrouching(false);
        }
        boolean crouching = player.isCrouching();
        double maxSpeed = crouching
                ? PhysicsConfig.PLATFORMER_CROUCH_MAX_SPEED
                : PhysicsConfig.PLATFORMER_MAX_SPEED;
        double control = player.isGrounded()
                ? 1.0
                : PhysicsConfig.PLATFORMER_AIR_CONTROL;

        double targetVx = direction * maxSpeed;
        double difference = targetVx - player.getVx();
        double acceleration = direction == 0
                ? PhysicsConfig.PLATFORMER_DECEL
                : PhysicsConfig.PLATFORMER_ACCEL * control;
        double step = acceleration * dt;
        if (Math.abs(difference) <= step) {
            player.setVx(targetVx);
        } else {
            player.setVx(player.getVx()
                    + Math.signum(difference) * step);
        }

        if (player.getJumpBufferTimer() > 0
                && player.getCoyoteTimer() > 0) {
            player.setVy(-PhysicsConfig.PLATFORMER_JUMP_SPEED);
            player.setGrounded(false);
            player.setCoyoteTimer(0);
            player.setJumpBufferTimer(0);
            player.setJumping(true);
        }

        boolean jetpacking = player.isJumping()
                && !player.isGrounded()
                && player.getVy() < 0;
        player.setJetpacking(jetpacking);

        double gravity = player.getVy() < 0
                ? PhysicsConfig.PLATFORMER_RISING_GRAVITY
                : PhysicsConfig.PLATFORMER_FALLING_GRAVITY;
        double thrust = jetpacking
                ? -PhysicsConfig.PLATFORMER_JETPACK_THRUST
                : 0.0;
        player.setVy(Math.max(
                -PhysicsConfig.PLATFORMER_JETPACK_MAX_RISE_SPEED,
                Math.min(PhysicsConfig.PLATFORMER_MAX_FALL_SPEED,
                        player.getVy() + (gravity + thrust) * dt)));

        double playerBottomBeforeMove =
                player.getY() + player.getHeight();
        double playerVyBeforeMove = player.getVy();
        player.setGrounded(false);
        movePlayerAxisX(dt);
        movePlayerAxisY(dt);

        if (input.attackPressed()
                && player.getProjectileCooldown() <= 0) {
            double px = player.getFacing() > 0
                    ? player.getX() + player.getWidth() / 2
                            + PhysicsConfig.PLATFORMER_GUN_MUZZLE_OFFSET
                    : player.getX() + player.getWidth() / 2
                            - PhysicsConfig.PLATFORMER_GUN_MUZZLE_OFFSET;
            double py = player.getY() + player.getHeight() * 0.54;
            projectiles.add(new PlatformerProjectile(
                    px,
                    py,
                    player.getFacing() * PhysicsConfig.PLATFORMER_PROJECTILE_SPEED,
                    0));
            player.setProjectileCooldown(
                    PhysicsConfig.PLATFORMER_PROJECTILE_COOLDOWN);
        }

        Iterator<PlatformerProjectile> it = projectiles.iterator();
        while (it.hasNext()) {
            PlatformerProjectile projectile = it.next();
            projectile.update(dt,
                    camera.getX(),
                    camera.getX() + camera.getViewportWidth());
            boolean hitEnemy = false;
            for (PlatformerEnemy enemy : nearbyEnemies) {
                if (!enemy.isAlive()) continue;
                if (projectileCircleHitsRect(
                        projectile.getX(), projectile.getY(),
                        projectile.getRadius(),
                        enemy.getX(), enemy.getY(),
                        enemy.getWidth(), enemy.getHeight())) {
                    enemy.takeDamage(10);
                    countEnemyDefeat(enemy);
                    hitEnemy = true;
                    break;
                }
            }
            if (!hitEnemy && relayUnlocked() && relay != null
                    && !relay.isDestroyed()
                    && laserHitsRectLikeCircle(
                            projectile.getX(), projectile.getY(),
                            projectile.getRadius(),
                            relay.getX(), relay.getY(),
                            PlatformerRelay.WIDTH, PlatformerRelay.HEIGHT)) {
                boolean wasDestroyed = relay.isDestroyed();
                relay.takeDamage(10);
                if (!wasDestroyed && relay.isDestroyed()
                        && !relayCompletionReported) {
                    relayCompletionReported = true;
                    levelCompletedHandler.relayDestroyed(completion);
                }
                hitEnemy = true;
            }
            if (projectile.isExpired() || hitEnemy) it.remove();
        }

        for (PlatformerEnemy enemy : nearbyEnemies) {
            enemy.updateScheduled(dt, player, tiles, this::shootEnemyLaser,
                    nearbyEnemies);
            if (!enemy.isAlive()) continue;

            if (rectanglesOverlap(
                    player.getX(), player.getY(),
                    player.getWidth(), player.getHeight(),
                    enemy.getX(), enemy.getY(),
                    enemy.getWidth(), enemy.getHeight())) {
                boolean stomp = playerVyBeforeMove > 0
                        && playerBottomBeforeMove
                        <= enemy.getY() + 8;
                if (stomp) {
                    enemy.takeDamage(enemy.getHealth());
                    countEnemyDefeat(enemy);
                    player.setVy(-PhysicsConfig.PLATFORMER_JUMP_SPEED * 0.55);
                } else {
                    player.TakeDamage(
                            PhysicsConfig.PLATFORMER_ENEMY_DAMAGE);
                }
            }
        }
        enemies.removeIf(PlatformerEnemy::hasFinishedDeathEffect);
        updateHealthPickups(dt);

        for (PlatformerLaser laser : laserPool.getActive()) {
            laser.update(dt);

            if (laserLeavesScreen(laser)) {
                laserPool.release(laser);
                continue;
            }

            boolean hitWall = false;
            for (PlatformerTile tile : tiles) {
                if (laserHitsRect(laser,
                        tile.x(), tile.y(), tile.width(), tile.height())) {
                    hitWall = true;
                    break;
                }
            }
            if (hitWall) {
                laserPool.release(laser);
                continue;
            }

            if (laserHitsRect(laser,
                    player.getX(), player.getY(),
                    player.getWidth(), player.getHeight())) {
                player.TakeDamage(laser.getDamage());
                laserPool.release(laser);
            }
        }

        camera.follow(player, getLevelWidth(), dt);
        refreshNearbyEnemies();
        if (overlapsPortal()) completeLevel();
    }

    private void refreshNearbyEnemies() {
        nearbyEnemies.clear();
        for (PlatformerEnemy enemy : enemies) {
            double margin = enemy.isActive()
                    ? PhysicsConfig.PLATFORMER_ENEMY_ACTIVE_EXIT_MARGIN
                    : PhysicsConfig.PLATFORMER_ENEMY_ACTIVE_MARGIN;
            double left = camera.getX() - margin;
            double right = camera.getX() + camera.getViewportWidth() + margin;
            double top = camera.getY() - margin;
            double bottom = camera.getY() + camera.getViewportHeight() + margin;
            boolean nearCamera = enemy.getX() + enemy.getWidth() >= left
                    && enemy.getX() <= right
                    && enemy.getY() + enemy.getHeight() >= top
                    && enemy.getY() <= bottom;
            enemy.setActive(nearCamera);
            if (nearCamera) nearbyEnemies.add(enemy);
        }
    }

    private void countEnemyDefeat(PlatformerEnemy enemy) {
        if (enemy.isAlive()) return;
        enemiesDefeated = Math.min(enemyTargetCount, enemiesDefeated + 1);
        healthPickups.add(new PlatformerHealthPickup(
                enemy.getX() + enemy.getWidth() / 2,
                enemy.getY() + enemy.getHeight() / 2,
                enemy.isBoss() ? 50 : 10));
        if (enemiesDefeated == nightfallThreshold()) nightfallElapsed = 0;
        if (!groundClearReported && enemyTargetCount > 0
                && enemiesDefeated >= enemyTargetCount) {
            groundClearReported = true;
            int level = levels.getPlanetLevel(planet.getName());
            events.publishEvent(new StoryEvents.GroundCleared(level));
            syncRelaySpawn(level);
        }
    }

    private void syncRelaySpawn(int level) {
        if (relay == null && levelFlow.isRelaySpawned(level)
                && generatedLevel != null) {
            relay = new PlatformerRelay(generatedLevel.exitPortal());
        }
    }

    private void updateSafeHealthRegeneration(double dt) {
        if (player.getHealth() >= player.getMaxHealth() || hasEnemyWithinSafeRange()) {
            healthRegenAccumulator = 0;
            return;
        }
        healthRegenAccumulator += dt * PhysicsConfig.PLATFORMER_HEALTH_REGEN_RATE;
        int points = (int) healthRegenAccumulator;
        if (points > 0) {
            int restored = player.heal(points);
            healthRegenAccumulator -= restored;
        }
    }

    private boolean hasEnemyWithinSafeRange() {
        double playerX = player.getX() + player.getWidth() / 2;
        double playerY = player.getY() + player.getHeight() / 2;
        double rangeSquared = PhysicsConfig.HEALTH_REGEN_SAFE_RANGE
                * PhysicsConfig.HEALTH_REGEN_SAFE_RANGE;
        for (PlatformerEnemy enemy : enemies) {
            if (!enemy.isAlive()) continue;
            double dx = enemy.getX() + enemy.getWidth() / 2 - playerX;
            double dy = enemy.getY() + enemy.getHeight() / 2 - playerY;
            if (dx * dx + dy * dy < rangeSquared) return true;
        }
        return false;
    }

    private void updateHealthPickups(double dt) {
        Iterator<PlatformerHealthPickup> iterator = healthPickups.iterator();
        while (iterator.hasNext()) {
            PlatformerHealthPickup pickup = iterator.next();
            pickup.update(dt);
            double dx = player.getX() + player.getWidth() / 2 - pickup.getX();
            double dy = player.getY() + player.getHeight() / 2 - pickup.getY();
            double radius = Math.max(player.getWidth(), player.getHeight()) / 2 + 12;
            if (dx * dx + dy * dy <= radius * radius
                    && player.heal(pickup.getAmount()) > 0) {
                iterator.remove();
            } else if (pickup.isExpired()) {
                iterator.remove();
            }
        }
    }

    private int nightfallThreshold() {
        if (planet == null) return -1;
        return switch (planet.getName()) {
            case "Venus" -> 8;
            case "Mars" -> 10;
            default -> -1;
        };
    }

    private static final double NIGHTFALL_DURATION = 12;

    private boolean relayUnlocked() {
        return relay != null && levelFlow.isRelaySpawned(
                planet == null ? 0 : levels.getPlanetLevel(planet.getName()));
    }

    private void spawnTestLaser() {
        double originX = camera.getX() + 20;
        double targetX = player.getX() + player.getWidth() / 2;
        double targetY = player.getY() + player.getHeight() / 2;
        laserPool.acquire(originX, targetY - 120,
                targetX, targetY);
    }

    private void shootEnemyLaser(PlatformerEnemy enemy) {
        laserPool.acquire(
                enemy.getMuzzleX(),
                enemy.getMuzzleY(),
                enemy.getShotTargetX(),
                enemy.getShotTargetY(),
                enemy.getLaserDamage());
    }

    private boolean projectileCircleHitsRect(double circleX, double circleY,
                                             double radius,
                                             double rectX, double rectY,
                                             double rectWidth, double rectHeight) {
        return laserHitsRectLikeCircle(
                circleX, circleY, radius,
                rectX, rectY, rectWidth, rectHeight);
    }

    private boolean laserHitsRectLikeCircle(double circleX, double circleY,
                                            double radius,
                                            double rectX, double rectY,
                                            double rectWidth, double rectHeight) {
        double closestX = Math.max(rectX,
                Math.min(circleX, rectX + rectWidth));
        double closestY = Math.max(rectY,
                Math.min(circleY, rectY + rectHeight));
        double dx = circleX - closestX;
        double dy = circleY - closestY;
        return dx * dx + dy * dy <= radius * radius;
    }

    private boolean rectanglesOverlap(double ax, double ay,
                                      double aw, double ah,
                                      double bx, double by,
                                      double bw, double bh) {
        return ax < bx + bw
                && ax + aw > bx
                && ay < by + bh
                && ay + ah > by;
    }

    private boolean laserLeavesScreen(PlatformerLaser laser) {
        double left = camera.getX();
        double right = left + camera.getViewportWidth();
        double top = camera.getY();
        double bottom = top + camera.getViewportHeight();
        double radius = laser.getRadius();
        return laser.getX() + radius < left
                || laser.getX() - radius > right
                || laser.getY() + radius < top
                || laser.getY() - radius > bottom;
    }

    private boolean laserHitsRect(PlatformerLaser laser,
                                  double x, double y,
                                  double width, double height) {
        double closestX = Math.max(x, Math.min(laser.getX(), x + width));
        double closestY = Math.max(y, Math.min(laser.getY(), y + height));
        double dx = laser.getX() - closestX;
        double dy = laser.getY() - closestY;
        double radius = laser.getRadius();
        return dx * dx + dy * dy <= radius * radius;
    }

    private void movePlayerAxisX(double dt) {
        player.moveX(player.getVx() * dt);
        for (PlatformerTile tile : tiles) {
            if (!overlaps(player, tile)) continue;
            if (player.getVx() > 0) {
                player.setX(tile.x() - player.getWidth());
            } else if (player.getVx() < 0) {
                player.setX(tile.x() + tile.width());
            }
            player.setVx(0);
        }
        player.setX(Math.max(0, Math.min(
                getLevelWidth() - player.getWidth(), player.getX())));
    }

    private void movePlayerAxisY(double dt) {
        player.moveY(player.getVy() * dt);
        for (PlatformerTile tile : tiles) {
            if (!overlaps(player, tile)) continue;
            if (player.getVy() > 0) {
                player.setY(tile.y() - player.getHeight());
                player.setVy(0);
                player.setGrounded(true);
                player.setJumping(false);
            } else if (player.getVy() < 0) {
                player.setY(tile.y() + tile.height());
                player.setVy(0);
                player.setJumping(false);
            }
        }
        if (player.getY() > getLevelHeight()
                + PhysicsConfig.PLATFORMER_PIT_RESET_MARGIN) {
            player.respawnAtStart();
        }
    }

    private boolean overlaps(PlatformerPlayer player, PlatformerTile tile) {
        return player.getX() < tile.x() + tile.width()
                && player.getX() + player.getWidth() > tile.x()
                && player.getY() < tile.y() + tile.height()
                && player.getY() + player.getHeight() > tile.y();
    }

    private boolean hasHeadroom() {
        double standingHeight = PhysicsConfig.PLATFORMER_PLAYER_HEIGHT;
        double standingTop = player.getY()
                - (standingHeight - player.getHeight());
        for (PlatformerTile tile : tiles) {
            boolean overlapsHead = player.getX() < tile.x() + tile.width()
                    && player.getX() + player.getWidth() > tile.x()
                    && standingTop < tile.y() + tile.height()
                    && standingTop + standingHeight > tile.y();
            if (overlapsHead) return false;
        }
        return true;
    }

    private boolean overlapsPortal() {
        var portal = generatedLevel.exitPortal();
        return portal.contains(
                player.getX(), player.getY(),
                player.getWidth(), player.getHeight());
    }

    private void completeLevel() {
        startTakeoff();
    }

    private void startTakeoff() {
        if (takeoffRequested || returnPoint == null || completion == null
                || relay == null || !relayUnlocked() || !relay.isDestroyed()) return;
        takeoffRequested = true;
        levelCompletedHandler.handle(completion, returnPoint);
        input.clearAllKeyState();
    }

    public boolean consumeCompletedTakeoff() {
        if (!takeoffRequested) return false;
        takeoffRequested = false;
        return true;
    }

    public int getEnemiesDefeated() { return enemiesDefeated; }
    public int getEnemyTargetCount() { return enemyTargetCount; }
    public int getEnemiesRemaining() {
        return Math.max(0, enemyTargetCount - enemiesDefeated);
    }
    public PlatformerRelay getRelay() { return relay; }
    public List<PlatformerHealthPickup> getHealthPickups() {
        return List.copyOf(healthPickups);
    }
    public boolean isRelayUnlocked() { return relayUnlocked(); }

    public Double getNightFactorOverride() {
        if (planet == null) return null;
        return switch (planet.getName()) {
            case "Venus", "Mars" -> {
                if (nightfallElapsed < 0) yield 0.0;
                double progress = nightfallElapsed / NIGHTFALL_DURATION;
                yield progress * progress * (3 - 2 * progress);
            }
            default -> null;
        };
    }

    public void returnToSpace() {
        Ship ship = shipService.getShip();
        if (returnPoint != null) returnPoint.restore(ship);
        stateManager.enterSpace();
        planet = null;
    }

    public String getPlanetName() {
        return planet == null ? "" : planet.getName();
    }

    public PlatformerPlayer getPlayer() { return player; }
    public PlatformerCamera getCamera() { return camera; }
    public List<PlatformerProjectile> getProjectiles() {
        return List.copyOf(projectiles);
    }
    public List<PlatformerLaser> getLasers() {
        return laserPool.getActive();
    }
    public List<PlatformerEnemy> getEnemies() {
        return List.copyOf(enemies);
    }
    public List<PlatformerEnemy> getNearbyEnemies() {
        return nearbyEnemiesView;
    }
    public double getInterpolationAlpha() {
        return Math.max(0, Math.min(1,
                accumulator / PhysicsConfig.PLATFORMER_FIXED_STEP));
    }
    public double getLevelWidth() {
        return generatedLevel == null ? PhysicsConfig.LEVEL_LENGTH
                : generatedLevel.width();
    }
    public double getLevelHeight() {
        return generatedLevel == null
                ? PhysicsConfig.PLATFORMER_LEVEL_HEIGHT
                : generatedLevel.height();
    }
    public double getPortalX() {
        return generatedLevel == null ? 0 : generatedLevel.exitPortal().x();
    }
    public double getPortalY() {
        return generatedLevel == null ? 0 : generatedLevel.exitPortal().y();
    }
    public double getPortalWidth() {
        return generatedLevel == null ? 52 : generatedLevel.exitPortal().width();
    }
    public double getPortalHeight() {
        return generatedLevel == null ? 104 : generatedLevel.exitPortal().height();
    }
    public List<PlatformerTile> getTiles() {
        return List.copyOf(tiles);
    }
    public List<PlatformerDecoration> getDecorations() {
        return generatedLevel == null
                ? List.of()
                : generatedLevel.decorations();
    }
    public Biome getBiome() {
        return planet == null
                ? BiomeRegistry.forPlanet("Earth")
                : BiomeRegistry.forPlanet(planet.getName());
    }
}
