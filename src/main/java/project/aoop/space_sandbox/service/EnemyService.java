package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.entity.Blast;
import project.aoop.space_sandbox.entity.Bullet;
import project.aoop.space_sandbox.entity.CelestialBody;
import project.aoop.space_sandbox.entity.EnemyKind;
import project.aoop.space_sandbox.entity.EnemyShip;
import project.aoop.space_sandbox.entity.EnemyShip.LaserState;
import project.aoop.space_sandbox.entity.Impact;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.ShipGeometry;
import project.aoop.space_sandbox.entity.Star;
import project.aoop.space_sandbox.physics.RayCircleIntersection;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Spawns the enemy sector of the CURRENT LEVEL (see EnemySector), steers the ships, fires
 * their plasma and lasers, runs the boss attacks and resolves every hit.
 *
 * Enemy plasma lives in CombatService's bullet list (team = ENEMY) so planets block it and
 * BulletRenderer draws it. Enemy lasers are owned by the ship (see EnemyShip / EnemyRenderer).
 *
 * Call update(dt, ship) AFTER combatService.update(...) each frame.
 */
@Service
public class EnemyService {

    // ── movement ──
    private static final double ACCEL          = 14.0;
    private static final double TURN_SPEED     = 1.5;    // rad/s (bosses turn slower)
    private static final double STRAFE_WEIGHT  = 0.6;
    private static final double PATROL_RATE    = 0.06;   // rad/s of the idle patrol around the planet
    private static final double SURROUND_OMEGA = 0.25;   // how fast the flanking slots rotate around you

    // ── weapons ──
    private static final double AIM_TOLERANCE  = 0.12;   // rad
    private static final double BULLET_SPEED_FACTOR = 1.6;
    private static final double BULLET_RADIUS  = 0.15;
    // ── aiming: accurate once, then they must re-aim ──
    private static final double LASER_LOCK_TIME = 1.0;   // beam direction freezes this long before it fires
    private static final double BEAM_REACT      = 0.35;  // after firing, beam stays put this long before it adjusts

    // ── tether: ships never leave their planet ──
    private static final double TETHER_GRUNT            = 120.0;  // max distance beyond the planet's gravity radius
    private static final double TETHER_BOSS             = 160.0;
    private static final double TETHER_PERSISTENT_EXTRA = 60.0;   // Neptune / Earth squads roam a bit further
    private static final double PLANET_STATION_CLEARANCE = 20.0;
    private static final double VENUS_SPAWN_INTERVAL = 1.5;

    // ── damage from the player ──
    private static final double LASER_DPS_BASE       = 20.0;
    private static final double LASER_DPS_CHARGE     = 40.0;

    private final List<EnemyShip>     enemies = new ArrayList<>();
    private final List<EnemyShip>     pendingSpawns = new ArrayList<>();   // reinforcements, added after the loop
    private final List<EnemyShip>     queuedSectorSpawns = new ArrayList<>();
    private final List<CelestialBody> solids  = new ArrayList<>();
    private final List<Planet>        planets;
    private final CombatService       combat;
    private final LevelService        levelService;
    private final DifficultySettings  difficultySettings;
    private final PlayerDefense       playerDefense;
    private final ShipUpgradeService  shipUpgrades;
    private final ShipStats           stats;
    private final PickupService       pickupService;
    private final Random              rng = new Random();

    private EnemySector sector;               // null on safe levels
    private Planet      sectorPlanet;
    private int         spawnedLevel = -1;
    private double      clock        = 0;
    private double      playerDmgCarry = 0;
    private boolean     playerKilled = false;
    private boolean     finalBossDefeated = false;
    private boolean     clearedReported   = false;
    private boolean     finalArenaActive;
    private boolean     sectorEngaged;
    private boolean     developerMode;
    private boolean     developerEnemiesEnabled;
    private boolean     previousPlayerPositionKnown;
    private double      previousPlayerX;
    private double      previousPlayerY;
    private double      viewHalf = 40.0;
    private Ship        currentShip;
    private Consumer<String> bossDefeatedListener = boss -> {};
    private BiConsumer<String, String> bossEventListener = (boss, event) -> {};
    private final boolean[] finalShieldReported = new boolean[3];
    private int finalShieldSectorCount;
    private boolean finalLowHealthReported;
    private double sectorSpawnTimer;

    @Autowired
    public EnemyService(CombatService combat, LevelService levelService,
                        DifficultySettings difficultySettings, Star star, List<Planet> planets,
                        PlayerDefense playerDefense, ShipUpgradeService shipUpgrades,
                        PickupService pickupService) {
        this.combat       = combat;
        this.levelService = levelService;
        this.difficultySettings = difficultySettings;
        this.planets      = planets;
        this.playerDefense = playerDefense;
        this.shipUpgrades = shipUpgrades;
        this.stats = shipUpgrades.getStats();
        this.pickupService = pickupService;
        solids.add(star);
        solids.addAll(planets);
        combat.setTargetProvider(this::getEnemies);
        combat.setBlastHandler(this::applyBlast);
    }

    public void setBossDefeatedListener(Consumer<String> listener) {
        bossDefeatedListener = listener == null ? boss -> {} : listener;
    }

    public void setBossEventListener(BiConsumer<String, String> listener) {
        bossEventListener = listener == null ? (boss, event) -> {} : listener;
    }

    public EnemyService(CombatService combat, LevelService levelService,
                        Star star, List<Planet> planets) {
        this(combat, levelService, new DifficultySettings(), star, planets,
                new PlayerDefense(), new ShipUpgradeService(), new PickupService());
    }

    public EnemyService(CombatService combat, LevelService levelService,
                        DifficultySettings difficultySettings, Star star, List<Planet> planets) {
        this(combat, levelService, difficultySettings, star, planets,
                new PlayerDefense(), new ShipUpgradeService(), new PickupService());
    }

    // ── Frame update ─────────────────────────────────────────────────────

    public void update(double dt, Ship ship, double viewHalf) {
        this.viewHalf = viewHalf;
        update(dt, ship);
    }

    public void update(double dt, Ship ship) {
        currentShip = ship;
        clock += dt;
        syncSector(ship);
        updateQueuedSectorSpawns(dt);
        updateSectorEngagement(ship);
        updateFinalArena(ship);
        if (finalArenaActive) confinePlayerToArena(ship);
        for (EnemyShip e : enemies) {
            e.tick(dt);
            if (e.isHidden()) continue;
            think(e, ship, dt);
            double previousX = e.getX();
            double previousY = e.getY();
            e.move(dt);
            pushOutOfBodies(e, previousX, previousY);
            tether(e);
            pushOutOfBodies(e);
        }

        enemies.addAll(pendingSpawns);
        pendingSpawns.clear();
        updateBossIntermissions(ship);
        if (finalArenaActive) {
            for (EnemyShip enemy : enemies) confineEnemyToArena(enemy);
        }

        resolveBulletHits(ship, dt);
        removeDead();
        if (finalBossDefeated) finalArenaActive = false;
        previousPlayerX = ship.getX();
        previousPlayerY = ship.getY();
        previousPlayerPositionKnown = true;
    }

    /** Call when the game restarts (GameSession reset / leaveToMenu). */
    public void reset() {
        enemies.clear();
        pendingSpawns.clear();
        queuedSectorSpawns.clear();
        combat.getBullets().removeIf(Bullet::isEnemy);
        sector = null;
        spawnedLevel = -1;
        playerDmgCarry = 0;
        playerKilled = false;
        finalBossDefeated = false;
        clearedReported = false;
        finalArenaActive = false;
        sectorEngaged = false;
        developerEnemiesEnabled = false;
        resetFinalBossStoryEvents();
        previousPlayerPositionKnown = false;
    }

    // ── Sector spawning (follows the level) ──────────────────────────────

    private void syncSector(Ship ship) {
        int lvl = levelService.getLevel();
        if (lvl == spawnedLevel) return;
        spawnedLevel = lvl;
        if (developerMode) developerEnemiesEnabled = false;
        previousPlayerPositionKnown = false;
        finalArenaActive = false;
        sectorEngaged = false;
        finalBossDefeated = false;
        enemies.clear();
        pendingSpawns.clear();
        queuedSectorSpawns.clear();
        combat.getBullets().removeIf(Bullet::isEnemy);
        clearedReported = false;
        resetFinalBossStoryEvents();

        sector = EnemySector.forLevel(lvl);
        sectorPlanet = null;
        if (sector != null) {
            for (Planet p : planets) {
                if (sector.planet().equalsIgnoreCase(p.getName())) { sectorPlanet = p; break; }
            }
            if (sectorPlanet == null) { sector = null; return; }
            if (!developerMode || developerEnemiesEnabled) spawnSector();
            else clearedReported = true;
        }
    }

    public void setDeveloperMode(boolean enabled) {
        if (developerMode == enabled) return;
        developerMode = enabled;
        developerEnemiesEnabled = false;
        clearDeveloperEnemies();
        if (!enabled) {
            spawnedLevel = -1;
            if (currentShip != null) syncSector(currentShip);
        }
    }

    public void showDeveloperEnemies(Ship ship) {
        if (!developerMode || developerEnemiesEnabled) return;
        syncSector(ship);
        developerEnemiesEnabled = true;
        if (sector != null && enemies.isEmpty() && pendingSpawns.isEmpty()
                && queuedSectorSpawns.isEmpty()) {
            clearedReported = false;
            spawnSector();
        }
    }

    public void hideDeveloperEnemies() {
        if (!developerMode) return;
        developerEnemiesEnabled = false;
        clearDeveloperEnemies();
    }

    private void clearDeveloperEnemies() {
        enemies.clear();
        pendingSpawns.clear();
        queuedSectorSpawns.clear();
        combat.getBullets().removeIf(Bullet::isEnemy);
        sectorEngaged = false;
        finalArenaActive = false;
        finalBossDefeated = false;
        clearedReported = true;
        previousPlayerPositionKnown = false;
        resetFinalBossStoryEvents();
    }

    public boolean isDeveloperMode() { return developerMode; }

    private void updateFinalArena(Ship ship) {
        if (!levelService.isBossLevel() || finalBossDefeated || sectorPlanet == null
                || !"Earth".equalsIgnoreCase(sectorPlanet.getName())) {
            finalArenaActive = false;
            return;
        }

        boolean bossAlive = false;
        for (EnemyShip enemy : enemies) {
            if (enemy.getKind() == EnemyKind.BOSS_FINAL && enemy.isAlive()) {
                bossAlive = true;
                break;
            }
        }
        if (!bossAlive) {
            finalArenaActive = false;
            return;
        }
        if (!finalArenaActive) {
            double dx = ship.getX() - sectorPlanet.getX();
            double dy = ship.getY() - sectorPlanet.getY();
            double radius = PhysicsConfig.FINAL_BATTLE_ARENA_RADIUS;
            finalArenaActive = dx * dx + dy * dy <= radius * radius
                    || (previousPlayerPositionKnown && segmentIntersectsCircle(
                    previousPlayerX, previousPlayerY, ship.getX(), ship.getY(),
                    sectorPlanet.getX(), sectorPlanet.getY(), radius));
            if (finalArenaActive) bossEventListener.accept("ANNIHILATOR", "START");
        }
    }

    private static boolean segmentIntersectsCircle(double x0, double y0, double x1, double y1,
                                                   double cx, double cy, double radius) {
        double dx = x1 - x0, dy = y1 - y0;
        double lengthSquared = dx * dx + dy * dy;
        double t = lengthSquared < 1e-12 ? 0
                : ((cx - x0) * dx + (cy - y0) * dy) / lengthSquared;
        t = Math.max(0, Math.min(1, t));
        double nearestX = x0 + dx * t - cx;
        double nearestY = y0 + dy * t - cy;
        return nearestX * nearestX + nearestY * nearestY <= radius * radius;
    }

    private void confinePlayerToArena(Ship ship) {
        double dx = ship.getX() - sectorPlanet.getX();
        double dy = ship.getY() - sectorPlanet.getY();
        double distance = Math.hypot(dx, dy);
        double limit = Math.max(0, PhysicsConfig.FINAL_BATTLE_ARENA_RADIUS
                - ShipGeometry.COLLISION_RADIUS - PhysicsConfig.FINAL_BATTLE_ARENA_MARGIN);
        if (distance <= limit || distance < 1e-9) return;

        double nx = dx / distance, ny = dy / distance;
        ship.setX(sectorPlanet.getX() + nx * limit);
        ship.setY(sectorPlanet.getY() + ny * limit);
        double outwardSpeed = ship.getVx() * nx + ship.getVy() * ny;
        if (outwardSpeed > 0) {
            ship.setVx(ship.getVx() - outwardSpeed * nx);
            ship.setVy(ship.getVy() - outwardSpeed * ny);
        }
    }

    private void confineEnemyToArena(EnemyShip enemy) {
        double dx = enemy.getX() - sectorPlanet.getX();
        double dy = enemy.getY() - sectorPlanet.getY();
        double distance = Math.hypot(dx, dy);
        double limit = Math.max(0, PhysicsConfig.FINAL_BATTLE_ARENA_RADIUS
                - enemy.getRadius() - PhysicsConfig.FINAL_BATTLE_ARENA_MARGIN);
        if (distance <= limit || distance < 1e-9) return;

        double nx = dx / distance, ny = dy / distance;
        enemy.setX(sectorPlanet.getX() + nx * limit);
        enemy.setY(sectorPlanet.getY() + ny * limit);
        double outwardSpeed = enemy.getVx() * nx + enemy.getVy() * ny;
        if (outwardSpeed > 0) {
            enemy.setVx(enemy.getVx() - outwardSpeed * nx);
            enemy.setVy(enemy.getVy() - outwardSpeed * ny);
        }
    }

    private void spawnSector() {
        int total = sector.total();
        int idx = 0;

        for (int i = 0; i < sector.grunts(); i++) {
            EnemyShip e = newShip(EnemyKind.GRUNT, idx++, total);
            e.setLaserCapable(sector.laserGrunts() < 0 || i < sector.laserGrunts());
            if (spawnedLevel == 1 && i >= 2) queuedSectorSpawns.add(e);
            else enemies.add(e);
        }
        if (sector.boss() != null) {
            EnemyShip b = newShip(sector.boss(), idx, total);
            b.setLaserCapable(sector.laserDps() > 0);
            enemies.add(b);
        }
        sectorSpawnTimer = VENUS_SPAWN_INTERVAL;
    }

    private void updateQueuedSectorSpawns(double dt) {
        if (queuedSectorSpawns.isEmpty()) return;
        sectorSpawnTimer -= dt;
        while (sectorSpawnTimer <= 0 && !queuedSectorSpawns.isEmpty()) {
            enemies.add(queuedSectorSpawns.remove(0));
            sectorSpawnTimer += VENUS_SPAWN_INTERVAL;
        }
    }

    private EnemyShip newShip(EnemyKind kind, int index, int total) {
        Planet p = sectorPlanet;
        boolean venusOpeningGrunt = spawnedLevel == 1 && kind == EnemyKind.GRUNT;
        double ang = venusOpeningGrunt ? index * Math.PI * 2 / Math.max(1, total)
                : rng.nextDouble() * Math.PI * 2;
        double clearance = venusOpeningGrunt
                ? PhysicsConfig.VENUS_ENEMY_SURFACE_CLEARANCE_MIN
                + rng.nextDouble() * (PhysicsConfig.VENUS_ENEMY_SURFACE_CLEARANCE_MAX
                - PhysicsConfig.VENUS_ENEMY_SURFACE_CLEARANCE_MIN)
                : 0.0;
        double enemyRadius = EnemyShip.BASE_RADIUS * kind.scale;
        double r = venusOpeningGrunt ? p.getRadius() + enemyRadius + clearance
                : p.getRadius() + enemyRadius + PLANET_STATION_CLEARANCE;
        double x = p.getX() + Math.cos(ang) * r;
        double y = p.getY() + Math.sin(ang) * r;
        EnemyShip e = new EnemyShip(kind,
                x, y, rng.nextDouble() * Math.PI * 2, rng.nextBoolean() ? 1 : -1);
        double rate = (rng.nextBoolean() ? 1 : -1) * PATROL_RATE * (kind.isBoss() ? 0.5 : 1.0);
        double homeX = x - p.getX(), homeY = y - p.getY();
        e.setHome(Math.atan2(homeY, homeX), Math.hypot(homeX, homeY), rate);
        e.setSlot(index * Math.PI * 2 / Math.max(1, total));
        e.setRangeBias(kind.isBoss() ? 0 : -4 + rng.nextDouble() * 10);
        e.setLaserCooldown(2.0 + rng.nextDouble() * 8.0);   // stagger the first beams
        e.setShieldsEnabled(kind == EnemyKind.BOSS_FINAL && difficultySettings.areBossShieldsEnabled());
        double levelHealth = kind.isBoss() ? 1.0 : 1.0 + 0.15 * (spawnedLevel - 1);
        if (venusOpeningGrunt) levelHealth *= PhysicsConfig.VENUS_GRUNT_HEALTH_MULTIPLIER;
        e.scaleHealth(levelHealth * difficultySettings.getEnemyHealthMultiplier());
        return e;
    }

    private double[] patrolPoint(EnemyShip e, double dt) {
        if (sectorPlanet == null) return new double[]{e.getX(), e.getY()};
        e.advanceHome(dt);
        return new double[]{
                sectorPlanet.getX() + Math.cos(e.getHomeAngle()) * e.getHomeRadius(),
                sectorPlanet.getY() + Math.sin(e.getHomeAngle()) * e.getHomeRadius()
        };
    }

    // ── AI ───────────────────────────────────────────────────────────────

    private void think(EnemyShip e, Ship ship, double dt) {
        EnemyKind k = e.getKind();
        if (k == EnemyKind.BOSS_FINAL && ship.getHealth() > 0) {
            e.trackShieldsToward(ship.getX(), ship.getY(), dt,
                    project.aoop.space_sandbox.config.PhysicsConfig.ENEMY_SHIELD_TURN_RATE);
        }
        boolean playerAlive = ship.getHealth() > 0;
        double dx = ship.getX() - e.getX();
        double dy = ship.getY() - e.getY();
        double dist = Math.max(1e-6, Math.hypot(dx, dy));

        double[] home = patrolPoint(e, dt);
        double homeDist = Math.hypot(e.getX() - home[0], e.getY() - home[1]);

        // who is hunting? Only while the player is inside THIS planet's zone
        double tether = tetherRadius(e);
        boolean persistent = sector.persistent();
        boolean hunting = playerAlive && sectorEngaged;

        double baseMax  = k.maxSpeed * sector.speedMult()
                * (k == EnemyKind.BOSS_FINAL && e.getPhase() >= 3 ? 1.25 : 1.0);
        double maxSpeed = baseMax;
        double prefMin  = k.prefMin + e.getRangeBias();
        double prefMax  = k.prefMax + e.getRangeBias();
        if (spawnedLevel == 1 && k == EnemyKind.GRUNT) {
            prefMin = PhysicsConfig.VENUS_ENEMY_PREFERRED_MIN;
            prefMax = PhysicsConfig.VENUS_ENEMY_PREFERRED_MAX;
        }
        if (k.isBoss()) {
            prefMax = Math.min(prefMax, viewHalf * 0.65);
            prefMin = Math.min(prefMin, prefMax * 0.6);
        }
        LaserState ls   = e.getLaserState();

        double mvx, mvy, aim;
        double acc = sector.accuracy();

        if (hunting) {
            double ux = dx / dist, uy = dy / dist;

            // persistent squads catch up with a player who tries to run
            if (persistent && dist > prefMax * 1.5) {
                maxSpeed = k.isBoss()
                        ? baseMax * 1.5
                        : Math.max(baseMax, Math.min(60.0, ship.getSpeed() * 1.1));
            }

            if (sector.surround() && !k.isBoss()) {
                // flank / gang up: every ship heads for its own slot on a ring around the player
                double slot = e.getSlot() + clock * SURROUND_OMEGA;
                double px = ship.getX() + Math.cos(slot) * prefMax - e.getX();
                double py = ship.getY() + Math.sin(slot) * prefMax - e.getY();
                double pd = Math.max(1e-6, Math.hypot(px, py));
                double sp = Math.min(maxSpeed, pd * 1.2);
                mvx = px / pd * sp;
                mvy = py / pd * sp;
            } else {
                double radial = dist > prefMax ? 1 : (dist < prefMin ? -1 : 0);
                if (e.strafeDue()) {
                    e.flipStrafe(k.isBoss() ? 2.5 + rng.nextDouble() * 3.0
                            : 4.0 + rng.nextDouble() * 4.0);
                }
                double tx = -uy * e.getStrafeDir(), ty = ux * e.getStrafeDir();
                mvx = ux * radial + tx * STRAFE_WEIGHT;
                mvy = uy * radial + ty * STRAFE_WEIGHT;

                if (finalArenaActive && k.isBoss()) {
                    double wx = e.getX() - sectorPlanet.getX();
                    double wy = e.getY() - sectorPlanet.getY();
                    double wd = Math.max(1e-6, Math.hypot(wx, wy));
                    double limit = PhysicsConfig.FINAL_BATTLE_ARENA_RADIUS - e.getRadius()
                            - PhysicsConfig.FINAL_BATTLE_ARENA_MARGIN;
                    double edge = Math.max(0, (wd / limit - 0.65) / 0.35);
                    mvx -= wx / wd * edge * 1.5;
                    mvy -= wy / wd * edge * 1.5;
                }

                double len = Math.hypot(mvx, mvy);
                if (len > 1) { mvx /= len; mvy /= len; }
                mvx *= maxSpeed;
                mvy *= maxSpeed;
            }

            // ships hold still-ish while charging / firing a laser
            double f = ls == LaserState.FIRING ? 0.3 : (ls == LaserState.CHARGING ? 0.5 : 1.0);
            if (e.isExposed()) f *= 0.35;
            mvx *= f;
            mvy *= f;
            double drift = k.isBoss() ? 0.4 : 0.8;
            mvx += ship.getVx() * drift;
            mvy += ship.getVy() * drift;

            // ── aiming ──
            // Plasma: the enemy only takes a fresh firing solution every `reaction` seconds
            // (continuously, until it has fired, for the opening shot). In between it keeps aiming
            // at the OLD intercept point, so if you change direction its next shots miss
            // until it has re-aimed.
            // Laser: tracks you while charging, then LOCKS its direction for the last second.
            // Dodge after the lock and the beam fires at the spot you left.
            acc = k.isBoss() ? 0.6
                    : (sector.accurateOpener() && e.isOpenerReady() ? 1.0 : sector.accuracy());

            if (ls == LaserState.CHARGING) {
                double left = e.getChargeTime() - e.getLaserTimer();
                if (left > LASER_LOCK_TIME) {
                    aim = Math.atan2(dy, dx);                       // still tracking you
                } else {
                    if (!e.isLocked()) e.lockAim(Math.atan2(dy, dx)); // exact aim, taken ONCE
                    aim = e.getLockAngle();
                }
            } else if (ls == LaserState.FIRING) {
                boolean reacting = EnemyShip.BEAM_DURATION - e.getLaserTimer() >= BEAM_REACT;
                aim = reacting ? Math.atan2(dy, dx) : e.getLockAngle();
            } else {
                boolean opener = sector.accurateOpener() && e.isOpenerReady();
                if (opener || e.getAimRefresh() <= 0) {
                    double flight = dist / bulletSpeed(k);
                    e.setAimPoint(ship.getX() + (ship.getVx() - e.getVx()) * flight * acc,
                            ship.getY() + (ship.getVy() - e.getVy()) * flight * acc);
                    e.setAimRefresh(reactionFor(e));
                }
                aim = Math.atan2(e.getAimY() - e.getY(), e.getAimX() - e.getX());
            }
        } else {
            e.setOpenerReady(true);
            e.setAimRefresh(0);
            double hx = home[0] - e.getX(), hy = home[1] - e.getY();
            double speed = Math.min(maxSpeed * 0.5, homeDist * 0.8);
            if (homeDist > 1e-6) { mvx = hx / homeDist * speed; mvy = hy / homeDist * speed; }
            else                 { mvx = 0; mvy = 0; }
            aim = speed > 1.0 ? Math.atan2(mvy, mvx) : e.getAngle();
        }

        // keep ships from stacking on each other
        for (EnemyShip o : enemies) {
            if (o == e) continue;
            double sx = e.getX() - o.getX(), sy = e.getY() - o.getY();
            double d = Math.hypot(sx, sy);
            double minD = (e.getRadius() + o.getRadius()) * 3.0 + 1.0;
            if (d < minD && d > 1e-6) {
                double push = (minD - d) / minD * baseMax;
                mvx += sx / d * push;
                mvy += sy / d * push;
            }
        }
        // While engaged, keep the chase within the sector's wider leash.
        double ex = e.getX() - sectorPlanet.getX(), ey = e.getY() - sectorPlanet.getY();
        double ed = Math.max(1e-6, Math.hypot(ex, ey));
        double over = ed - (tether - 20.0);
        if (sectorEngaged && over > 0) {
            double pull = Math.min(1.0, over / 20.0) * baseMax;
            mvx -= ex / ed * pull;
            mvy -= ey / ed * pull;
        }
        double sp = Math.hypot(mvx, mvy);
        if (sp > maxSpeed) { mvx *= maxSpeed / sp; mvy *= maxSpeed / sp; }

        // turn: normal speed, or the (slow) beam-tracking speed while the beam is on
        double turnRate = (ls == LaserState.FIRING ? sector.beamTrack() * 0.6 : TURN_SPEED)
                * (k.isBoss() ? 0.6 : 1.0);
        double diff = normalize(aim - e.getAngle());
        double step = Math.max(-turnRate * dt, Math.min(turnRate * dt, diff));
        e.setAngle(e.getAngle() + step);

        // accelerate toward the desired velocity
        double accel = ACCEL * Math.max(1.0, maxSpeed / baseMax) * (k.isBoss() ? 0.7 : 1.0);
        double ax = mvx - e.getVx(), ay = mvy - e.getVy();
        double al = Math.hypot(ax, ay);
        double maxStep = accel * dt;
        e.setThrusting(al > 0.5);
        if (al > maxStep) { ax *= maxStep / al; ay *= maxStep / al; }
        e.setVx(e.getVx() + ax);
        e.setVy(e.getVy() + ay);

        // weapons
        updateLaser(e, ship, hunting, dist, dt);

        double tol = k == EnemyKind.BOSS_FINAL ? AIM_TOLERANCE : (k.isBoss() ? 0.3 : AIM_TOLERANCE);
        if (hunting && e.getLaserState() == LaserState.IDLE && e.getFireCooldown() <= 0
                && !e.isSpiraling() && !e.isExposed()
                && dist <= k.reach * 0.9
                && Math.abs(normalize(aim - e.getAngle())) <= tol) {
            firePlasma(e, acc);
        }
        if (k == EnemyKind.BOSS_FINAL) finalBossPowers(e, hunting, dt);
    }

    // ── Plasma ───────────────────────────────────────────────────────────

    private void firePlasma(EnemyShip e, double acc) {
        EnemyKind k = e.getKind();
        int n = shotsPerVolley(e);
        double spread = 0.005 + 0.04 * (1.0 - acc);        // narrow spread keeps fast shots readable
        double base = e.getAngle() + (rng.nextDouble() - 0.5) * 2 * spread;
        double[] m = e.toWorld(EnemyShip.MUZZLE_X, EnemyShip.MUZZLE_Y);
        double speed = bulletSpeed(k);
        double life = k.reach / speed;

        for (int i = 0; i < n; i++) {
            double a = base + (i - (n - 1) / 2.0) * 0.12;   // fan for bosses
            double vx = Math.cos(a) * speed + e.getVx();
            double vy = Math.sin(a) * speed + e.getVy();
            int damage = k.bulletDamage;
            if (spawnedLevel == 1 && k == EnemyKind.GRUNT) {
                damage = (int) Math.round(damage * PhysicsConfig.VENUS_GRUNT_DAMAGE_MULTIPLIER);
            }
            combat.getBullets().add(
                    Bullet.enemyPlasma(m[0], m[1], vx, vy, a, life).withDamage(damage));
        }
        double cd = cooldownFor(e);
        if (k == EnemyKind.BOSS_FINAL) {
            if (e.getBurstLeft() <= 0) e.setBurstLeft(6 + e.getPhase());
            e.setBurstLeft(e.getBurstLeft() - 1);
            if (e.getBurstLeft() == 0) cd = 1.6 - 0.2 * e.getPhase();
        }
        e.setFireCooldown(cd);
        e.setOpenerReady(false);
        e.flashMuzzle();
    }

    private int shotsPerVolley(EnemyShip e) {
        return switch (e.getKind()) {
            case GRUNT       -> 1;
            case BOSS_LOW    -> 3;
            case BOSS_MID    -> 5;
            case BOSS_FINAL  -> 1;                         // machine-gun stream, not a fan
        };
    }

    private double bulletSpeed() {
        return Math.max(20.0, levelService.getEnemySpeedReference() * BULLET_SPEED_FACTOR);
    }

    private double bulletSpeed(EnemyKind k) {
        return bulletSpeed() * (k == EnemyKind.BOSS_FINAL ? 0.7 : 1.0);
    }

    // how long a ship keeps shooting at its old firing solution before it re-aims
    private double reactionFor(EnemyShip e) {
        return switch (e.getKind()) {
            case GRUNT       -> 2.2 - 1.4 * sector.accuracy() + rng.nextDouble() * 0.4;
            case BOSS_LOW    -> 1.1;
            case BOSS_MID    -> 1.0;
            case BOSS_FINAL  -> e.getPhase() >= 3 ? 0.6 : 0.9;
        };
    }

    private double cooldownFor(EnemyShip e) {
        return switch (e.getKind()) {
            case GRUNT       -> 1.6 - 0.6 * sector.accuracy() + rng.nextDouble() * 0.3;
            case BOSS_LOW    -> 1.3;
            case BOSS_MID    -> 1.0;
            case BOSS_FINAL  -> e.getPhase() == 1 ? 0.22 : (e.getPhase() == 2 ? 0.16 : 0.12);
        };
    }

    // ── Laser: charge -> fire (follows you slowly) -> cooldown ───────────

    // ── THE ANNIHILATOR's extra powers ───────────────────────────────────
    //   rapid machine gun              every phase
    //   spiral barrage                 every phase: 1 / 2 / 3 rotating arms of slow bolts
    //   laser                          phase 2: one beam   phase 3: TRIPLE beam
    //   reinforcements                 4 escorts on entering phase 2 and again on phase 3
    //   rocket salvo                   after each escort group is defeated
    //   enrage                         +25% speed in phase 3
    // When it dies its escorts go down with it.

    private static final double SPIRAL_STEP   = 0.09;   // seconds between bolt rows
    private static final double SPIRAL_TURN   = 0.38;   // rad the arms rotate per row
    private static final double SPIRAL_SPEED  = 18.0;
    private static final int    SPIRAL_DAMAGE = 7;
    private static final int    MAX_ESCORTS   = 8;

    private void finalBossPowers(EnemyShip e, boolean hunting, double dt) {
        int phase = e.getPhase();

        if (phase > e.getLastPhase()) {                    // phase change: call for backup
            e.setLastPhase(phase);
            spawnEscorts(e, 4);
            e.beginEscortIntermission();
            bossEventListener.accept("ANNIHILATOR", "VANISHED");
        }
        if (e.isHidden()) return;
        if (e.getRocketWarningTimer() > 0) {
            if (e.advanceRocketWarning(dt)) launchRocketSalvo(e);
            return;
        }
        if (!hunting) return;

        if (e.isSpiraling()) {
            int rows = e.spiralTick(dt, SPIRAL_STEP);
            for (int r = 0; r < rows; r++) {
                double base = e.advanceSpiral(SPIRAL_TURN);
                for (int arm = 0; arm < phase; arm++) {
                    double a = base + arm * Math.PI * 2 / phase;
                    double bx = e.getX() + Math.cos(a) * e.getRadius();
                    double by = e.getY() + Math.sin(a) * e.getRadius();
                    combat.getBullets().add(Bullet.enemyPlasma(bx, by,
                            Math.cos(a) * SPIRAL_SPEED, Math.sin(a) * SPIRAL_SPEED, a,
                            55.0 / SPIRAL_SPEED).withDamage(SPIRAL_DAMAGE));
                }
            }
            if (!e.isSpiraling()) {
                e.setSpiralCooldown(phase >= 3 ? 7.0 : (phase == 2 ? 9.0 : 11.0));
                e.expose(2.5);
            }
        } else if (e.getSpiralCooldown() <= 0) {
            e.startSpiral(3.0);
        }
    }

    private void updateBossIntermissions(Ship ship) {
        boolean escortsAlive = false;
        for (EnemyShip enemy : enemies) {
            if (enemy.getKind() != EnemyKind.BOSS_FINAL && enemy.isAlive()) {
                escortsAlive = true;
                break;
            }
        }
        if (escortsAlive) return;

        for (EnemyShip enemy : enemies) {
            if (enemy.getKind() == EnemyKind.BOSS_FINAL && enemy.isAlive() && enemy.isHidden()) {
                enemy.endEscortIntermission();
                boolean warningStarted = enemy.getRocketWarningTimer() <= 0;
                enemy.startRocketWarning(ship.getX(), ship.getY(), 1.5);
                if (warningStarted && enemy.getRocketWarningTimer() > 0) {
                    bossEventListener.accept("ANNIHILATOR", "ROCKETS");
                }
            }
        }
    }

    private void launchRocketSalvo(EnemyShip boss) {
        int rockets = 7;
        double dx = boss.getRocketTargetX() - boss.getX();
        double dy = boss.getRocketTargetY() - boss.getY();
        double aim = Math.atan2(dy, dx);
        double speed = 28.0;
        double muzzleX = boss.getX() + Math.cos(aim) * boss.getRadius();
        double muzzleY = boss.getY() + Math.sin(aim) * boss.getRadius();
        for (int i = 0; i < rockets; i++) {
            double offset = (i - (rockets - 1) / 2.0) * 0.075;
            double angle = aim + offset;
            combat.getBullets().add(Bullet.enemyRocket(muzzleX, muzzleY,
                    Math.cos(angle) * speed + boss.getVx(),
                    Math.sin(angle) * speed + boss.getVy(), angle));
        }
        boss.flashMuzzle();
        boss.expose(2.5);
    }

    private void spawnEscorts(EnemyShip boss, int count) {
        if (sectorPlanet == null) return;
        int alive = pendingSpawns.size();
        for (EnemyShip o : enemies) if (o.getKind() == EnemyKind.GRUNT && o.isAlive()) alive++;
        for (int i = 0; i < count && alive < MAX_ESCORTS; i++, alive++) {
            double a = rng.nextDouble() * Math.PI * 2;
            double r = boss.getRadius() * 1.5 + 3.0;
            double x = boss.getX() + Math.cos(a) * r;
            double y = boss.getY() + Math.sin(a) * r;
            EnemyShip m = new EnemyShip(EnemyKind.GRUNT, x, y, a, rng.nextBoolean() ? 1 : -1);
            double hx = x - sectorPlanet.getX(), hy = y - sectorPlanet.getY();
            m.setHome(Math.atan2(hy, hx), Math.hypot(hx, hy),
                    (rng.nextBoolean() ? 1 : -1) * PATROL_RATE);
            m.setSlot(rng.nextDouble() * Math.PI * 2);
            m.setRangeBias(-4 + rng.nextDouble() * 10);
            m.scaleHealth((1.0 + 0.15 * (spawnedLevel - 1))
                    * difficultySettings.getEnemyHealthMultiplier());
            m.flashMuzzle();
            pendingSpawns.add(m);
        }
    }

    private int beamCountFor(EnemyShip e) {
        return e.getKind() == EnemyKind.BOSS_FINAL && e.getPhase() >= 3 ? 3 : 1;
    }

    private void updateLaser(EnemyShip e, Ship ship, boolean hunting, double dist, double dt) {
        if (!e.isLaserCapable()) return;
        EnemyKind k = e.getKind();

        switch (e.getLaserState()) {
            case IDLE -> {
                boolean allowed = k != EnemyKind.BOSS_FINAL || e.getPhase() >= 2;
                if (hunting && allowed && e.getLaserCooldown() <= 0 && dist <= k.reach * 0.85) {
                    if (k == EnemyKind.BOSS_FINAL) {
                        e.startCharge(0, beamCountFor(e));
                        e.startFiring();
                    } else {
                        e.startCharge(sector.laserCharge() * k.chargeMult, beamCountFor(e));
                    }
                }
            }
            case CHARGING -> {
                e.addLaserTimer(dt);
                if (!hunting || dist > k.reach) {
                    e.endLaser(2.0);                       // lost the target: fizzle out
                } else if (e.getLaserTimer() >= e.getChargeTime()) {
                    e.startFiring();
                }
            }
            case FIRING -> {
                e.addLaserTimer(-dt);
                if (e.getLaserTimer() <= 0) {
                    e.endLaser(laserCooldownFor(e));
                    if (k == EnemyKind.BOSS_FINAL) e.expose(3.0);
                    return;
                }
                double[] m = e.toWorld(EnemyShip.MUZZLE_X, EnemyShip.MUZZLE_Y);
                int beams = e.getBeamCount();
                for (int i = 0; i < beams; i++) {
                    double a = e.getAngle() + EnemyShip.beamOffset(i, beams);
                    double cx = Math.cos(a), cy = Math.sin(a);
                    double len = clipRay(m[0], m[1], cx, cy, k.reach, ship); // planets block except interior shots
                    e.setBeamLength(i, len);

                    if (ship.getHealth() > 0 && segmentHitsCircle(m[0], m[1],
                            m[0] + cx * len, m[1] + cy * len, ship.getX(), ship.getY(),
                            ShipGeometry.COLLISION_RADIUS + e.getBeamHalfWidth())) {
                        damagePlayer(ship, sector.laserDps() * k.dpsMult * dt, true);
                    }
                }
            }
        }
    }

    private double laserCooldownFor(EnemyShip e) {
        return switch (e.getKind()) {
            case GRUNT       -> 6.0 + rng.nextDouble() * 4.0;
            case BOSS_LOW    -> 7.0;
            case BOSS_MID    -> 5.5;
            case BOSS_FINAL  -> e.getPhase() >= 3 ? 4.0 : 6.0;
        };
    }

    // shortest distance along a ray before it hits the Sun or a planet
    private double clipRay(double ox, double oy, double dirX, double dirY, double maxLen, Ship ship) {
        double best = maxLen;
        for (CelestialBody body : solids) {
            // Lasers ignore a planet when either the firing ship or the player is inside it.
            if (bodyContains(body, ox, oy) || bodyContains(body, ship.getX(), ship.getY())) continue;

            double t = RayCircleIntersection.distance(
                    ox, oy, dirX, dirY,
                    body.getX(), body.getY(), body.getRadius());
            if (t == 0) return 0;
            if (t >= 0 && t < best) best = t;
        }
        return best;
    }

    private boolean bodyContains(CelestialBody body, double x, double y) {
        double dx = x - body.getX();
        double dy = y - body.getY();
        return dx * dx + dy * dy <= body.getRadius() * body.getRadius();
    }

    // ── Tether: a ship can never be further than this from its planet ───

    private double tetherRadius(EnemyShip e) {
        if (!sectorEngaged) {
            return sectorPlanet.getRadius() + e.getRadius()
                    + PLANET_STATION_CLEARANCE;
        }
        double base = sectorPlanet.getGravityRadius()
                + (e.getKind().isBoss() ? TETHER_BOSS : TETHER_GRUNT);
        return sector.persistent() ? base + TETHER_PERSISTENT_EXTRA : base;
    }

    private void tether(EnemyShip e) {
        if (sectorPlanet == null) return;
        double dx = e.getX() - sectorPlanet.getX();
        double dy = e.getY() - sectorPlanet.getY();
        double d  = Math.hypot(dx, dy);
        double max = tetherRadius(e);
        if (d <= max || d < 1e-6) return;
        double nx = dx / d, ny = dy / d;
        e.setX(sectorPlanet.getX() + nx * max);
        e.setY(sectorPlanet.getY() + ny * max);
        double vn = e.getVx() * nx + e.getVy() * ny;
        if (vn > 0) {                       // cancel the outward part of the velocity
            e.setVx(e.getVx() - vn * nx);
            e.setVy(e.getVy() - vn * ny);
        }
    }

    // ── Collisions with bodies ───────────────────────────────────────────

    private void pushOutOfBodies(EnemyShip e) {
        pushOutOfBodies(e, e.getX(), e.getY());
    }

    private void pushOutOfBodies(EnemyShip e, double previousX, double previousY) {
        for (CelestialBody body : solids) {
            if (body instanceof Planet) continue;

            double dx = e.getX() - previousX;
            double dy = e.getY() - previousY;
            double min = body.getRadius() + e.getRadius();
            double sx = previousX - body.getX();
            double sy = previousY - body.getY();
            double c = sx * sx + sy * sy - min * min;
            double a = dx * dx + dy * dy;

            if (c < 0) {
                double startDistance = Math.hypot(sx, sy);
                double speed = Math.hypot(e.getVx(), e.getVy());
                double nx, ny;
                if (startDistance > 1e-9) {
                    nx = sx / startDistance;
                    ny = sy / startDistance;
                } else if (speed > 1e-9) {
                    nx = -e.getVx() / speed;
                    ny = -e.getVy() / speed;
                } else {
                    nx = 1.0;
                    ny = 0.0;
                }
                e.setX(body.getX() + nx * min);
                e.setY(body.getY() + ny * min);
                cancelInwardVelocity(e, nx, ny);
                continue;
            }

            if (a > 1e-12) {
                double b = sx * dx + sy * dy;
                double discriminant = b * b - a * c;
                if (discriminant >= 0) {
                    double t = (-b - Math.sqrt(discriminant)) / a;
                    if (t >= 0 && t <= 1) {
                        double hitX = sx + dx * t;
                        double hitY = sy + dy * t;
                        double hitDistance = Math.hypot(hitX, hitY);
                        if (hitDistance > 1e-9) {
                            double nx = hitX / hitDistance;
                            double ny = hitY / hitDistance;
                            e.setX(body.getX() + nx * min);
                            e.setY(body.getY() + ny * min);
                            cancelInwardVelocity(e, nx, ny);
                            continue;
                        }
                    }
                }
            }

            // Correct overlap too, including cases where a body moved or a tether moved the ship.
            double ox = e.getX() - body.getX();
            double oy = e.getY() - body.getY();
            double distance = Math.hypot(ox, oy);
            if (distance >= min) continue;

            double nx, ny;
            if (distance > 1e-9) {
                nx = ox / distance;
                ny = oy / distance;
            } else {
                double previousDistance = Math.hypot(sx, sy);
                double speed = Math.hypot(e.getVx(), e.getVy());
                if (previousDistance > 1e-9) {
                    nx = sx / previousDistance;
                    ny = sy / previousDistance;
                } else if (speed > 1e-9) {
                    nx = -e.getVx() / speed;
                    ny = -e.getVy() / speed;
                } else {
                    nx = 1.0;
                    ny = 0.0;
                }
            }
            e.setX(body.getX() + nx * min);
            e.setY(body.getY() + ny * min);
            cancelInwardVelocity(e, nx, ny);
        }
    }

    private static void cancelInwardVelocity(EnemyShip enemy, double nx, double ny) {
        double inwardSpeed = enemy.getVx() * nx + enemy.getVy() * ny;
        if (inwardSpeed < 0) {
            enemy.setVx(enemy.getVx() - inwardSpeed * nx);
            enemy.setVy(enemy.getVy() - inwardSpeed * ny);
        }
    }

    // ── Hits ─────────────────────────────────────────────────────────────

    private void resolveBulletHits(Ship ship, double dt) {
        double playerR = ShipGeometry.COLLISION_RADIUS + BULLET_RADIUS;

        Iterator<Bullet> it = combat.getBullets().iterator();
        while (it.hasNext()) {
            Bullet b = it.next();
            if (b.isRemote()) continue;   // enemies are local to each game instance

            if (b.isLaser()) {
                applyPlayerBeam(b, dt);
                continue;
            }

            // path travelled this frame (segment test so fast bullets can't tunnel)
            double x1 = b.getX(), y1 = b.getY();
            double x0 = x1 - b.getVx() * dt, y0 = y1 - b.getVy() * dt;

            if (b.isEnemy()) {
                if (ship.getHealth() > 0
                        && segmentHitsCircle(x0, y0, x1, y1, ship.getX(), ship.getY(), playerR)) {
                    if (b.isRocket()) {
                        combat.detonate(b);
                    } else {
                        damagePlayer(ship, b.getDamage() > 0 ? b.getDamage() : 8, false);
                    }
                    combat.getImpacts().add(new Impact(x1, y1, b.getAngle()));
                    it.remove();
                }
            } else {
                if (hitEnemyRocket(b, x0, y0)) {
                    if (b.isRocket()) combat.detonate(b);
                    combat.getImpacts().add(new Impact(x1, y1, b.getAngle()));
                    it.remove();
                    continue;
                }
                for (EnemyShip e : enemies) {
                    if (!e.isAlive() || e.isHidden()) continue;
                    if (segmentHitsCircle(x0, y0, x1, y1, e.getX(), e.getY(),
                            e.getRadius() + BULLET_RADIUS)) {
                        if (b.isRocket()) combat.detonate(b);
                        else hurtEnemy(e, b.getPower() * levelService.getDamageMultiplier(), x0, y0);
                        combat.getImpacts().add(new Impact(x1, y1, b.getAngle()));
                        it.remove();
                        break;
                    }
                }
            }
        }
    }

    // the player's beam is already clipped by planets (CombatService.clipBeam)
    private void applyPlayerBeam(Bullet b, double dt) {
        if (b.getEnvelope() < 0.2) return;
        double x0 = b.getX(), y0 = b.getY();
        double x1 = x0 + Math.cos(b.getAngle()) * b.getBeamLength();
        double y1 = y0 + Math.sin(b.getAngle()) * b.getBeamLength();
        double dps = (LASER_DPS_BASE + LASER_DPS_CHARGE * b.getChargeLevel())
                * stats.getLaserDamageMultiplier();

        for (EnemyShip e : enemies) {
            if (e.isAlive() && !e.isHidden() && segmentHitsCircle(x0, y0, x1, y1, e.getX(), e.getY(),
                    e.getRadius() + b.getBeamHalfWidth())) {
                if (b.getFocusTarget() != e) {
                    b.setFocusTarget(e);
                    b.setFocus(0);
                } else {
                    b.setFocus(b.getFocus() + dt * 0.5);
                }
                hurtEnemy(e, dps * dt * (1.0 + b.getFocus()), x0, y0);
            }
        }
    }

    private boolean hitEnemyRocket(Bullet playerBullet, double x0, double y0) {
        double x1 = playerBullet.getX(), y1 = playerBullet.getY();
        for (Bullet enemyBullet : combat.getBullets()) {
            if (enemyBullet == playerBullet || !enemyBullet.isEnemy() || !enemyBullet.isRocket()) continue;
            if (segmentHitsCircle(x0, y0, x1, y1, enemyBullet.getX(), enemyBullet.getY(), 0.6)) {
                enemyBullet.hurt(playerBullet.getPower());
                return true;
            }
        }
        return false;
    }

    private void hurtEnemy(EnemyShip e, double amount, double sourceX, double sourceY) {
        double[] shieldBefore = new double[3];
        if (e.getKind() == EnemyKind.BOSS_FINAL) {
            for (int i = 0; i < shieldBefore.length; i++) shieldBefore[i] = e.getShieldHealth(i);
        }
        double healthBefore = e.getHealthFraction();
        e.damageFrom(amount, sourceX, sourceY);
        if (e.getKind() == EnemyKind.BOSS_FINAL) {
            for (int i = 0; i < shieldBefore.length; i++) {
                if (shieldBefore[i] > 0 && e.getShieldHealth(i) <= 0 && !finalShieldReported[i]) {
                    finalShieldReported[i] = true;
                    finalShieldSectorCount++;
                    bossEventListener.accept("ANNIHILATOR",
                            "SECTOR_" + finalShieldSectorCount + "_DOWN");
                }
            }
            if (!finalLowHealthReported && healthBefore > 0.25 && e.getHealthFraction() <= 0.25) {
                finalLowHealthReported = true;
                bossEventListener.accept("ANNIHILATOR", "LOW_HEALTH");
            }
        }
        sectorEngaged = true;
    }

    // health is an int, beams deal fractions per frame, so carry the remainder
    private void damagePlayer(Ship ship, double amount, boolean continuous) {
        if (ship.isInvulnerable()) return;
        double scaled = amount * stats.getDamageTakenMultiplier()
                * difficultySettings.getIncomingDamageMultiplier();
        playerDmgCarry += playerDefense.absorb(scaled, continuous);
        int whole = (int) playerDmgCarry;
        if (whole <= 0) return;
        playerDmgCarry -= whole;
        int hp = Math.max(0, ship.getHealth() - whole);
        ship.setHealth(hp);
        if (hp == 0) playerKilled = true;
    }

    private void applyBlast(Blast blast) {
        double radius = blast.getRadius();
        if (radius <= 0) return;
        if (blast.isEnemy()) {
            if (currentShip == null) return;
            double distance = Math.hypot(blast.getX() - currentShip.getX(),
                    blast.getY() - currentShip.getY());
            if (distance <= radius + ShipGeometry.COLLISION_RADIUS) {
                double falloff = Math.max(0, 1.0 - Math.max(0, distance - ShipGeometry.COLLISION_RADIUS) / radius);
                damagePlayer(currentShip, blast.getDamage() * falloff, false);
            }
            return;
        }
        for (EnemyShip enemy : enemies) {
            if (!enemy.isAlive() || enemy.isHidden()) continue;
            double distance = Math.hypot(blast.getX() - enemy.getX(), blast.getY() - enemy.getY());
            if (distance <= radius + enemy.getRadius()) {
                double falloff = Math.max(0, 1.0 - Math.max(0, distance - enemy.getRadius()) / radius);
                hurtEnemy(enemy, blast.getDamage() * falloff * levelService.getDamageMultiplier(),
                        blast.getX(), blast.getY());
            }
        }
    }

    private void removeDead() {
        boolean finalDown = false;
        for (EnemyShip o : enemies) if (o.getKind() == EnemyKind.BOSS_FINAL && !o.isAlive()) finalDown = true;
        if (finalDown) {                                  // the escorts go down with the boss
            for (EnemyShip o : enemies) if (o.isAlive()) o.damage(1e9);
        }
        Iterator<EnemyShip> it = enemies.iterator();
        while (it.hasNext()) {
            EnemyShip e = it.next();
            if (e.isAlive()) continue;
            if (e.getKind().isBoss()) {
                pickupService.dropBoss(e.getX(), e.getY(), e.getVx(), e.getVy());
                if (e.getKind() == EnemyKind.BOSS_LOW) {
                    pickupService.dropLaserCore(e.getX(), e.getY());
                }
            } else {
                pickupService.dropGrunt(e.getX(), e.getY(), e.getVx(), e.getVy());
            }
            explode(e);
            if (e.getKind() == EnemyKind.BOSS_FINAL) finalBossDefeated = true;
            if (e.getKind().isBoss()) bossDefeatedListener.accept(storyBossName(e.getKind()));
            it.remove();
        }
    }

    private static String storyBossName(EnemyKind kind) {
        return switch (kind) {
            case BOSS_LOW -> "WARDEN";
            case BOSS_MID -> "DREADNOUGHT";
            case BOSS_FINAL -> "ANNIHILATOR";
            case GRUNT -> "";
        };
    }

    private void resetFinalBossStoryEvents() {
        for (int i = 0; i < finalShieldReported.length; i++) finalShieldReported[i] = false;
        finalShieldSectorCount = 0;
        finalLowHealthReported = false;
    }

    private void explode(EnemyShip e) {
        int n = e.getKind().isBoss() ? 40 : 10;
        for (int i = 0; i < n; i++) {
            double a = rng.nextDouble() * Math.PI * 2;
            double d = rng.nextDouble() * e.getRadius() * 1.5;
            combat.getImpacts().add(new Impact(
                    e.getX() + Math.cos(a) * d, e.getY() + Math.sin(a) * d, a));
        }
    }

    /** Returns the direction away from the most urgent nearby projectile or beam, or NaN. */
    public double getThreatAvoidanceAngle(Ship ship) {
        double bestScore = 0;
        double bestX = 0, bestY = 0;
        double dangerRadius = ShipGeometry.COLLISION_RADIUS
                + PhysicsConfig.EVASIVE_DODGE_CLEARANCE;

        for (Bullet bullet : combat.getBullets()) {
            if (!bullet.isEnemy() || bullet.isLaser()) continue;
            double rx = bullet.getX() - ship.getX();
            double ry = bullet.getY() - ship.getY();
            double vx = bullet.getVx() - ship.getVx();
            double vy = bullet.getVy() - ship.getVy();
            double speedSquared = vx * vx + vy * vy;
            double time = speedSquared < 1e-9 ? 0 : -(rx * vx + ry * vy) / speedSquared;
            time = Math.max(0, time);
            if (time > PhysicsConfig.EVASIVE_DODGE_LOOKAHEAD || time > bullet.getLifetime()) continue;

            double nearX = rx + vx * time;
            double nearY = ry + vy * time;
            double distance = Math.hypot(nearX, nearY);
            if (distance >= dangerRadius) continue;

            double awayX = -nearX, awayY = -nearY;
            if (distance < 1e-6) {
                double relativeSpeed = Math.sqrt(speedSquared);
                if (relativeSpeed < 1e-6) continue;
                awayX = -vy / relativeSpeed;
                awayY = vx / relativeSpeed;
                if (awayX * ship.getVx() + awayY * ship.getVy() > 0) {
                    awayX = -awayX;
                    awayY = -awayY;
                }
            } else {
                awayX /= distance;
                awayY /= distance;
            }
            double score = (dangerRadius - distance) / (0.2 + time);
            if (score > bestScore) {
                bestScore = score;
                bestX = awayX;
                bestY = awayY;
            }
        }

        for (EnemyShip enemy : enemies) {
            if (!enemy.isAlive() || enemy.isHidden()) continue;
            LaserState state = enemy.getLaserState();
            if (state == LaserState.IDLE) continue;

            double untilFire = state == LaserState.FIRING ? 0
                    : Math.max(0, enemy.getChargeTime() - enemy.getLaserTimer());
            if (state == LaserState.CHARGING && !enemy.isLocked()
                    && untilFire > PhysicsConfig.EVASIVE_LASER_WARNING) continue;

            double[] muzzle = enemy.toWorld(EnemyShip.MUZZLE_X, EnemyShip.MUZZLE_Y);
            int beams = Math.max(1, enemy.getBeamCount());
            double baseAngle = enemy.isLocked() ? enemy.getLockAngle() : enemy.getAngle();
            for (int i = 0; i < beams; i++) {
                double angle = baseAngle + EnemyShip.beamOffset(i, beams);
                double dirX = Math.cos(angle), dirY = Math.sin(angle);
                double length = state == LaserState.FIRING
                        ? enemy.getBeamLength(i) : enemy.getKind().reach;
                if (length <= 0) continue;

                double along = (ship.getX() - muzzle[0]) * dirX
                        + (ship.getY() - muzzle[1]) * dirY;
                along = Math.max(0, Math.min(length, along));
                double nearX = muzzle[0] + dirX * along - ship.getX();
                double nearY = muzzle[1] + dirY * along - ship.getY();
                double distance = Math.hypot(nearX, nearY);
                double beamDangerRadius = dangerRadius + enemy.getBeamHalfWidth();
                if (distance >= beamDangerRadius) continue;

                double awayX = -nearX, awayY = -nearY;
                if (distance < 1e-6) {
                    awayX = -dirY;
                    awayY = dirX;
                    if (awayX * ship.getVx() + awayY * ship.getVy() > 0) {
                        awayX = -awayX;
                        awayY = -awayY;
                    }
                } else {
                    awayX /= distance;
                    awayY /= distance;
                }
                double score = (beamDangerRadius - distance) / (0.2 + untilFire);
                if (score > bestScore) {
                    bestScore = score;
                    bestX = awayX;
                    bestY = awayY;
                }
            }
        }
        return bestScore > 0 ? Math.atan2(bestY, bestX) : Double.NaN;
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private static boolean segmentHitsCircle(double x0, double y0, double x1, double y1,
                                             double cx, double cy, double r) {
        double dx = x1 - x0, dy = y1 - y0;
        double l2 = dx * dx + dy * dy;
        double t  = l2 < 1e-12 ? 0 : ((cx - x0) * dx + (cy - y0) * dy) / l2;
        t = Math.max(0, Math.min(1, t));
        double px = x0 + dx * t - cx;
        double py = y0 + dy * t - cy;
        return px * px + py * py <= r * r;
    }

    private static double normalize(double a) {
        while (a >  Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }

    // ── Getters (HUD / level progression can use these) ──────────────────

    public List<EnemyShip> getEnemies()        { return enemies; }
    public EnemySector     getSector()         { return sector; }
    public int             getAliveCount()     {
        return enemies.size() + pendingSpawns.size() + queuedSectorSpawns.size();
    }
    public boolean hasLivingEnemies() {
        for (EnemyShip enemy : enemies) {
            if (enemy.isAlive()) return true;
        }
        for (EnemyShip enemy : pendingSpawns) {
            if (enemy.isAlive()) return true;
        }
        for (EnemyShip enemy : queuedSectorSpawns) {
            if (enemy.isAlive()) return true;
        }
        return false;
    }
    public boolean hasLivingEnemiesAt(String planetName) {
        return sector != null && sector.planet().equalsIgnoreCase(planetName)
                && hasLivingEnemies();
    }
    private void updateSectorEngagement(Ship ship) {
        if (sectorEngaged || sectorPlanet == null || !hasLivingEnemies()) return;
        double dx = ship.getX() - sectorPlanet.getX();
        double dy = ship.getY() - sectorPlanet.getY();
        double arrivalDistance = sectorPlanet.getRadius()
                + PLANET_STATION_CLEARANCE + ShipGeometry.COLLISION_RADIUS;
        if (dx * dx + dy * dy <= arrivalDistance * arrivalDistance) {
            sectorEngaged = true;
        }
    }
    public boolean hasEnemyWithin(Ship ship, double distance) {
        double limitSquared = distance * distance;
        for (EnemyShip enemy : enemies) {
            if (!enemy.isAlive()) continue;
            double dx = enemy.getX() - ship.getX();
            double dy = enemy.getY() - ship.getY();
            if (dx * dx + dy * dy < limitSquared) return true;
        }
        return false;
    }
    public boolean isFinalArenaActive() { return finalArenaActive; }
    public double getFinalArenaX() { return sectorPlanet == null ? 0 : sectorPlanet.getX(); }
    public double getFinalArenaY() { return sectorPlanet == null ? 0 : sectorPlanet.getY(); }
    public int             getSectorTotal()    { return sector == null ? 0 : sector.total(); }
    public boolean         isSectorCleared()   {
        return sector != null && enemies.isEmpty()
                && pendingSpawns.isEmpty() && queuedSectorSpawns.isEmpty();
    }
    public boolean         isFinalBossDefeated() { return finalBossDefeated; }
    /** True if the hit that took the player's health to 0 came from an enemy. */
    public boolean         killedPlayer()      { return playerKilled; }

    /** Returns true exactly once per sector, the moment its last enemy dies. */
    public boolean consumeSectorCleared() {
        if (isSectorCleared() && !clearedReported) { clearedReported = true; return true; }
        return false;
    }
}