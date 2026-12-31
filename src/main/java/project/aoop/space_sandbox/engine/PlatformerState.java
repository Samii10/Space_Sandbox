package project.aoop.space_sandbox.engine;

import org.springframework.stereotype.Component;
import org.springframework.context.ApplicationEventPublisher;
import project.aoop.space_sandbox.event.GameEvents;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.SpaceReturnPoint;
import project.aoop.space_sandbox.input.InputHandler;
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
import project.aoop.space_sandbox.platformer.CheckpointTracker;
import project.aoop.space_sandbox.platformer.GameFeel;
import project.aoop.space_sandbox.platformer.GhostTrail;
import project.aoop.space_sandbox.platformer.ParticleSystem;
import project.aoop.space_sandbox.platformer.PlayerController;
import project.aoop.space_sandbox.platformer.SquashSpring;
import project.aoop.space_sandbox.platformer.TileWindow;
import project.aoop.space_sandbox.render.PlatformerRenderCache;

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
    private final InputHandler input;
    private Planet planet;
    private SpaceReturnPoint returnPoint;
    private boolean developerNoDamage;
    private boolean developerNoEnemies;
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
    private final List<PlatformerTile> tilesView = Collections.unmodifiableList(tiles);
    private final List<PlatformerProjectile> projectilesView = Collections.unmodifiableList(projectiles);
    private final List<PlatformerHealthPickup> healthPickupsView =
            Collections.unmodifiableList(healthPickups);
    private final PlatformerEntryPreparer entryPreparer;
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
    private CompletableFuture<PlatformerEntryPreparer.PreparedPlatformerEntry> pendingEntry;
    private final PlatformerRenderCache renderCache;
    private final LevelCompletedHandler levelCompletedHandler;
    private final LevelFlowService levelFlow;
    private final LevelService levels;
    private final ApplicationEventPublisher events;
    private boolean groundClearReported;
    private final PlayerController controller = new PlayerController();
    private final GameFeel feel = new GameFeel();
    private final ParticleSystem particles = new ParticleSystem(1200);
    private final SquashSpring squash = new SquashSpring();
    private final GhostTrail ghosts = new GhostTrail();
    private TileWindow tileWindow;
    private final List<PlatformerTile> localTiles = new ArrayList<>();
    private CheckpointTracker checkpoints;
    private double deathTimer;
    private double lastSafeX = START_PLAYER_X;
    private double lastSafeY = START_PLAYER_Y;
    private double safeTimer;
    private double ghostTimer;
    private final PlayerController.Events playerEvents = new PlayerController.Events() {
        @Override public void jumped(PlatformerPlayer value) {
            squash.punch(0.8, 1.25);
            particles.landDust(feetX(), feetY(), 0.2);
        }

        @Override public void landed(PlatformerPlayer value, double impact) {
            double strength = Math.min(1, impact / PhysicsConfig.PLATFORMER_MAX_FALL_SPEED);
            if (impact > 250) {
                squash.punch(1 + 0.35 * strength, 1 - 0.28 * strength);
                particles.landDust(feetX(), feetY(), strength);
                feel.addTrauma(0.12 * strength);
            }
        }

        @Override public void dashStarted(PlatformerPlayer value) {
            particles.dashBurst(feetX(), value.getY() + value.getHeight() * 0.5,
                    value.getDashDir());
            feel.addTrauma(0.1);
            ghostTimer = 0;
        }

        @Override public void headBonk(PlatformerPlayer value) {
            particles.sparks(value.getX() + value.getWidth() / 2, value.getY(),
                    0, 1, 0.8, 4, ParticleSystem.PAL_WHITE);
        }

        @Override public void fellIntoPit(PlatformerPlayer value) { onPitFall(); }

        @Override public void footstep(PlatformerPlayer value) {
            particles.dust(feetX(), feetY(), value.getFacing(), 1);
        }
    };

    public PlatformerState(GameStateManager stateManager,
                           InputHandler input,
                           LevelGenerator levelGenerator,
                           LevelCompletedHandler levelCompletedHandler,
                           PlatformerRenderCache renderCache,
                           LevelFlowService levelFlow,
                           LevelService levels,
                           ApplicationEventPublisher events) {
        this.stateManager = stateManager;
        this.input = input;
        this.entryPreparer = new PlatformerEntryPreparer(
                levelGenerator, new PlatformerEnemySpawner());
        this.levelCompletedHandler = levelCompletedHandler;
        this.renderCache = renderCache;
        this.levelFlow = levelFlow;
        this.levels = levels;
        this.events = events;
    }

    public boolean prepareEntry(Planet planet, SpaceReturnPoint returnPoint) {
        this.planet = planet;
        this.returnPoint = returnPoint;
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
        int enemyCount = groundAlreadyCleared || developerNoEnemies ? 0
                : PhysicsConfig.platformerEnemyCountForPlanet(biome.name());
        pendingEntry = entryPreparer.prepare(biome, enemyCount);
        return true;
    }

    public boolean applyPreparedEntry() {
        CompletableFuture<PlatformerEntryPreparer.PreparedPlatformerEntry> task = pendingEntry;
        if (task == null || !task.isDone()) return false;

        Biome biome = pendingBiome;
        pendingEntry = null;
        pendingBiome = null;
        PlatformerEntryPreparer.PreparedPlatformerEntry prepared;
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
        tileWindow = new TileWindow(tiles);
        checkpoints = CheckpointTracker.build(tiles, generatedLevel.width(),
                PhysicsConfig.PLATFORMER_CHECKPOINT_SPACING, player.getWidth(),
                PhysicsConfig.PLATFORMER_PLAYER_HEIGHT, START_PLAYER_X, START_PLAYER_Y);
        completion = prepared.completion();
        enemyTargetCount = prepared.enemyCount();
        enemiesDefeated = 0;
        nightfallElapsed = -1;
        takeoffRequested = false;
        relayCompletionReported = false;
        groundClearReported = enemyTargetCount == 0
                && levelFlow.isDone(levels.getPlanetLevel(biome.name()),
                LevelFlowService.Step.GROUND_CLEARED);
        relay = levelFlow.hasActiveRelay(levels.getPlanetLevel(biome.name()))
                ? new PlatformerRelay(generatedLevel.exitPortal()) : null;
        player.reset(START_PLAYER_X, START_PLAYER_Y);
        camera.reset();
        resetJuice();
        projectiles.clear();
        laserPool.clear();
        enemies.clear();
        enemies.addAll(prepared.enemies());
        healthPickups.clear();
        for (PlatformerEnemy enemy : enemies) enemy.setActive(false);
        refreshNearbyEnemies();
        if (developerNoEnemies && !groundClearReported) reportGroundCleared();
        stateManager.enterPlatformer();
        return true;
    }

    public void setDeveloperNoDamage(boolean enabled) {
        developerNoDamage = enabled;
    }

    public void setDeveloperNoEnemies(boolean enabled) {
        if (developerNoEnemies == enabled) return;
        developerNoEnemies = enabled;
        if (!enabled) return;
        enemies.clear();
        nearbyEnemies.clear();
        projectiles.clear();
        laserPool.clear();
        enemyTargetCount = 0;
        enemiesDefeated = 0;
        if (!groundClearReported && planet != null && generatedLevel != null) {
            reportGroundCleared();
        }
    }


    public void update(double dt, double viewportWidth, double viewportHeight) {
        if (input.takeoffPressed()) startTakeoff();
        camera.setViewport(viewportWidth, viewportHeight);
        double simDt = feel.update(dt);
        refreshLocalTiles();
        refreshNearbyEnemies();
        renderCache.prepare(this, viewportWidth, viewportHeight);
        accumulator = Math.min(accumulator + simDt,
                PhysicsConfig.PLATFORMER_FIXED_STEP * 8);
        while (accumulator >= PhysicsConfig.PLATFORMER_FIXED_STEP) {
            updateFixed(PhysicsConfig.PLATFORMER_FIXED_STEP);
            accumulator -= PhysicsConfig.PLATFORMER_FIXED_STEP;
        }
        updateVisuals(dt, simDt);
    }

    private void updateFixed(double dt) {
        updateSafeHealthRegeneration(dt);
        if (nightfallElapsed >= 0) {
            nightfallElapsed = Math.min(NIGHTFALL_DURATION,
                    nightfallElapsed + dt);
        }
        if (player.isDead()) updateDeath(dt);

        controller.step(dt, player,
                new PlayerController.Controls(input.platformerLeft(), input.platformerRight(),
                        input.jumpHeld(), input.crouchHeld(), input.platformerDashHeld()),
                localTiles, getLevelWidth(), getLevelHeight(), playerEvents);
        double playerBottomBeforeMove = controller.getBottomBeforeMove();
        double playerVyBeforeMove = controller.getVyBeforeMove();
        if (checkpoints != null && !player.isDead()
                && checkpoints.update(player.getX() + player.getWidth() / 2)) {
            onCheckpoint();
        }
        trackSafeGround(dt);

        if (input.attackPressed() && !player.isDead() && !player.isStunned()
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
            particles.muzzle(px, py, player.getFacing());
            feel.addTrauma(0.03);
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
                    particles.sparks(projectile.getX(), projectile.getY(),
                            -player.getFacing(), -0.3, 0.7, 4, ParticleSystem.PAL_YELLOW);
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
            enemy.updateScheduled(dt, player, localTiles, this::shootEnemyLaser,
                    nearbyEnemies);
            if (!enemy.isAlive()) continue;

            if (!player.isDead() && rectanglesOverlap(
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
                    squash.punch(0.85, 1.2);
                    feel.addTrauma(0.15);
                } else {
                    hurtPlayer(PhysicsConfig.PLATFORMER_ENEMY_DAMAGE,
                            enemy.getX() + enemy.getWidth() / 2);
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
            for (PlatformerTile tile : localTiles) {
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
                hurtPlayer(laser.getDamage(), laser.getX());
                laserPool.release(laser);
            }
        }

        camera.follow(player, getLevelWidth(), dt);
        refreshLocalTiles();
        refreshNearbyEnemies();
        if (!player.isDead() && overlapsPortal()) completeLevel();
    }

    private double feetX() { return player.getX() + player.getWidth() / 2; }
    private double feetY() { return player.getY() + player.getHeight(); }

    private void hurtPlayer(int amount, double sourceX) {
        if (developerNoDamage) return;
        if (!player.takeDamage(amount)) return;
        double centerX = feetX();
        double centerY = player.getY() + player.getHeight() * 0.4;
        feel.flashDamage();
        if (player.isDead()) {
            deathTimer = PhysicsConfig.PLATFORMER_DEATH_SECONDS;
            particles.deathBurst(centerX, centerY);
            feel.addTrauma(0.9);
            feel.hitStop(0.12);
            return;
        }
        player.applyKnockback(sourceX);
        feel.addTrauma(0.55);
        feel.hitStop(0.07);
        particles.sparks(centerX, centerY, centerX < sourceX ? -1 : 1,
                -0.3, 1, 8, ParticleSystem.PAL_RED);
        squash.punch(1.25, 0.8);
    }

    private void updateDeath(double dt) {
        deathTimer -= dt;
        if (deathTimer > 0) return;
        double[] position = checkpoints == null
                ? new double[]{START_PLAYER_X, START_PLAYER_Y}
                : checkpoints.respawnPosition();
        player.reviveAt(position[0], position[1],
                PhysicsConfig.PLATFORMER_RESPAWN_INVINCIBILITY);
        controller.reset(input.jumpHeld(), input.platformerDashHeld());
        camera.snapTo(player, getLevelWidth());
        lastSafeX = position[0];
        lastSafeY = position[1];
        safeTimer = 0;
        deathTimer = 0;
        refreshLocalTiles();
        squash.reset();
        particles.checkpoint(feetX(), feetY());
    }

    private void onCheckpoint() {
        feel.showCheckpoint();
        particles.checkpoint(feetX(), feetY());
        player.heal(25);
    }

    private void onPitFall() {
        if (player.isDead()) return;
        if (!developerNoDamage) {
            player.takeNonLethalDamage(PhysicsConfig.PLATFORMER_PIT_DAMAGE);
        }
        player.teleport(lastSafeX, lastSafeY);
        controller.reset(input.jumpHeld(), input.platformerDashHeld());
        camera.snapTo(player, getLevelWidth());
        refreshLocalTiles();
        feel.addTrauma(0.4);
        feel.flashDamage();
        feel.hitStop(0.05);
    }

    private void trackSafeGround(double dt) {
        if (!player.isGrounded() || player.isDead() || player.isStunned()) {
            safeTimer = 0;
            return;
        }
        safeTimer += dt;
        if (safeTimer < 0.3) return;
        double groundY = feetY();
        if (hasGroundUnder(player.getX() - 36, groundY)
                && hasGroundUnder(player.getX() + player.getWidth() + 36, groundY)) {
            lastSafeX = player.getX();
            lastSafeY = player.getY();
        }
    }

    private boolean hasGroundUnder(double x, double feetY) {
        for (PlatformerTile tile : localTiles) {
            if (tile.kind() == PlatformerTile.Kind.GROUND
                    && x >= tile.x() && x <= tile.x() + tile.width()
                    && Math.abs(tile.y() - feetY) < 20) return true;
        }
        return false;
    }

    private void refreshLocalTiles() {
        if (tileWindow == null) return;
        double margin = PhysicsConfig.PLATFORMER_WINDOW_MARGIN;
        double left = Math.min(camera.getX(), player.getX()) - margin;
        double right = Math.max(camera.getX() + camera.getViewportWidth(),
                player.getX() + player.getWidth()) + margin;
        tileWindow.query(left, right, localTiles);
    }

    private void resetJuice() {
        controller.reset(input.jumpHeld(), input.platformerDashHeld());
        feel.reset();
        particles.clear();
        ghosts.clear();
        squash.reset();
        deathTimer = 0;
        lastSafeX = START_PLAYER_X;
        lastSafeY = START_PLAYER_Y;
        safeTimer = 0;
        ghostTimer = 0;
        refreshLocalTiles();
    }

    private void updateVisuals(double dt, double simDt) {
        squash.update(simDt);
        particles.update(simDt);
        ghosts.update(simDt);
        if (player.isDashing()) {
            ghostTimer -= simDt;
            if (ghostTimer <= 0) {
                ghosts.record(player.getX(), player.getY(), player.getFacing());
                ghostTimer = 0.03;
            }
        }
        double speedFraction = Math.min(1,
                Math.abs(player.getVx()) / PhysicsConfig.PLATFORMER_MAX_SPEED);
        double lookY = player.isCrouching() ? 50 : player.isJetpacking() ? -25 : 0;
        feel.setLookTarget(player.getFacing() * 90 * speedFraction, lookY);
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
        particles.explosion(enemy.getX() + enemy.getWidth() / 2,
                enemy.getY() + enemy.getHeight() / 2, 1);
        feel.addTrauma(0.28);
        feel.hitStop(0.045);
        if (enemiesDefeated == nightfallThreshold()) nightfallElapsed = 0;
        if (!groundClearReported && enemyTargetCount > 0
                && enemiesDefeated >= enemyTargetCount) {
            reportGroundCleared();
        }
    }

    private void reportGroundCleared() {
        if (groundClearReported || planet == null) return;
        groundClearReported = true;
        int level = levels.getPlanetLevel(planet.getName());
        events.publishEvent(new GameEvents.GroundCleared(level));
        syncRelaySpawn(level);
    }

    private void syncRelaySpawn(int level) {
        if (relay == null && levelFlow.hasActiveRelay(level)
                && generatedLevel != null) {
            relay = new PlatformerRelay(generatedLevel.exitPortal());
        }
    }

    private void updateSafeHealthRegeneration(double dt) {
        if (player.isDead() || player.getHealth() >= player.getMaxHealth()
                || hasEnemyWithinSafeRange()) {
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
                particles.healBurst(pickup.getX(), pickup.getY());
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
        return relay != null && levelFlow.hasActiveRelay(
                planet == null ? 0 : levels.getPlanetLevel(planet.getName()));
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
    public PlatformerRelay getRelay() { return relay; }
    public List<PlatformerHealthPickup> getHealthPickups() { return healthPickupsView; }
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

    public String getPlanetName() {
        return planet == null ? "" : planet.getName();
    }

    public PlatformerPlayer getPlayer() { return player; }
    public PlatformerCamera getCamera() { return camera; }
    public List<PlatformerProjectile> getProjectiles() { return projectilesView; }
    public List<PlatformerLaser> getLasers() {
        return laserPool.getActive();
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
    public List<PlatformerTile> getTiles() { return tilesView; }
    public GameFeel getFeel() { return feel; }
    public ParticleSystem getParticles() { return particles; }
    public SquashSpring getSquash() { return squash; }
    public GhostTrail getGhosts() { return ghosts; }
    public int getCheckpointIndex() { return checkpoints == null ? -1 : checkpoints.activeIndex(); }
    public int getCheckpointCount() { return checkpoints == null ? 0 : checkpoints.count(); }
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
