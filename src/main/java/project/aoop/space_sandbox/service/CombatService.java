package project.aoop.space_sandbox.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.aoop.space_sandbox.entity.Blast;
import project.aoop.space_sandbox.entity.Bullet;
import project.aoop.space_sandbox.entity.CelestialBody;
import project.aoop.space_sandbox.entity.EnemyShip;
import project.aoop.space_sandbox.entity.Impact;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.RemoteShip;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.ShipGeometry;
import project.aoop.space_sandbox.entity.Star;
import project.aoop.space_sandbox.physics.RayCircleIntersection;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Player weapons and projectile simulation. Input methods are called before update();
 * update() runs after the ship has moved.
 */
@Service
public class CombatService {

    public enum Primary { PULSE, ROCKET, BEAM }

    private static final double BULLET_RANGE = 45.0;
    private static final double BULLET_MIN_SPEED = 20.0;
    private static final double BULLET_SPEED_FACTOR = 1.6;
    private static final double FIRE_BUFFER = 0.15;
    private static final double BLOOM_PER_SHOT = 0.14;
    private static final double BLOOM_DECAY = 1.4;
    private static final double BLOOM_SPREAD = 0.09;

    public static final double ENERGY_MAX = 100.0;
    private static final double ENERGY_REGEN = 16.0;
    private static final double ENERGY_REGEN_DELAY = 0.6;
    private static final double BEAM_DRAIN = 22.0;
    private static final double BEAM_MIN_ENERGY = 8.0;
    private static final double OVERHEAT_TIME = 2.2;

    public static final double DASH_COST = 20.0;
    public static final double DASH_COOLDOWN = 1.6;
    public static final int ROCKET_MAX_CHARGES = 4;
    public static final int ROCKET_UNLOCK_LEVEL = 3;
    public static final double LOCK_TIME = 0.20;
    private static final double LOCK_RANGE = 70.0;
    private static final double LOCK_CONE = 0.42;
    private static final double ASSIST_RANGE = 60.0;
    private static final double ASSIST_TURN = 2.4;
    private static final double ROCKET_LAUNCH_SPEED = 16.0;

    private final List<Bullet> bullets = new ArrayList<>();
    private final List<Impact> impacts = new ArrayList<>();
    private final List<Blast> blasts = new ArrayList<>();
    private final List<CelestialBody> solids = new ArrayList<>();
    private final LevelService levelService;
    private final RemoteShip remoteShip;
    private final PlayerDefense defense;
    private final ShipStats stats;
    private final Random rng = new Random();
    private CombatFeedback feedback = new CombatFeedback();
    private CombatModifiers mods = new CombatModifiers();

    private Consumer<Bullet> fireListener;
    private Supplier<List<EnemyShip>> targetProvider;
    private Consumer<Blast> blastHandler;

    private Primary primary = Primary.PULSE;
    private boolean triggerDown;
    private double shootCooldown;
    private double fireBuffer;
    private double bulletFlash;
    private double bloom;
    private Bullet beam;

    private double energy = ENERGY_MAX;
    private double regenDelay;
    private double overheat;
    private double dashCooldown;
    private double laserChargeElapsed;

    private int rocketCharges = ROCKET_MAX_CHARGES;
    private double rocketRecharge;
    private boolean locking;
    private boolean lockHeld;
    private final List<EnemyShip> locks = new ArrayList<>();
    private EnemyShip acquireTarget;
    private double acquire;

    @Autowired
    public CombatService(LevelService levelService, Star star, List<Planet> planets,
                         RemoteShip remoteShip, PlayerDefense defense, ShipUpgradeService upgrades) {
        this.levelService = levelService;
        this.remoteShip = remoteShip;
        this.defense = defense;
        this.stats = upgrades.getStats();
        solids.add(star);
        solids.addAll(planets);
    }

    public CombatService(LevelService levelService, Star star, List<Planet> planets,
                         RemoteShip remoteShip) {
        this(levelService, star, planets, remoteShip, new PlayerDefense(), new ShipUpgradeService());
    }

    public CombatService(LevelService levelService, Star star, List<Planet> planets,
                         RemoteShip remoteShip, PlayerDefense defense) {
        this(levelService, star, planets, remoteShip, defense, new ShipUpgradeService());
    }

    public void setFireListener(Consumer<Bullet> listener) { fireListener = listener; }
    public void setTargetProvider(Supplier<List<EnemyShip>> provider) { targetProvider = provider; }
    public void setBlastHandler(Consumer<Blast> handler) { blastHandler = handler; }

    @Autowired(required = false)
    public void setFeedback(CombatFeedback feedback) {
        if (feedback != null) this.feedback = feedback;
    }

    @Autowired(required = false)
    public void setModifiers(CombatModifiers modifiers) {
        if (modifiers != null) {
            this.mods = modifiers;
            energy = maxEnergy();
            rocketCharges = rocketMaxCharges();
            rocketRecharge = 0;
        }
    }

    public void onMousePressed(Ship ship) {
        if (primary == Primary.ROCKET) {
            if (!rocketsUnlocked() || rocketCharges <= 0) return;
            locking = true;
            lockHeld = true;
            locks.clear();
            acquireTarget = null;
            acquire = 0;
            return;
        }
        triggerDown = true;
        if (primary == Primary.PULSE) fireBuffer = FIRE_BUFFER;
    }

    public void onMouseHeld(Ship ship, double dt) {
        if (primary == Primary.ROCKET) {
            if (locking) lockHeld = true;
            return;
        }
        triggerDown = true;
        if (primary == Primary.PULSE) fireBuffer = FIRE_BUFFER;
    }

    public void onMouseReleased(Ship ship) {
        if (primary == Primary.ROCKET && locking) launchRockets(ship);
        cancelLock();
        triggerDown = false;
        fireBuffer = 0;
    }

    public void toggleWeaponMode() {
        if (!levelService.hasLaser()) return;
        selectPrimary(primary == Primary.BEAM ? Primary.PULSE : Primary.BEAM);
    }

    public Primary cycleWeaponMode() {
        Primary next = primary;
        for (int i = 0; i < Primary.values().length; i++) {
            next = switch (next) {
                case PULSE -> Primary.ROCKET;
                case ROCKET -> Primary.BEAM;
                case BEAM -> Primary.PULSE;
            };
            if ((next != Primary.ROCKET || rocketsUnlocked())
                    && (next != Primary.BEAM || beamUnlocked())) {
                selectPrimary(next);
                return primary;
            }
        }
        return primary;
    }

    private void selectPrimary(Primary selected) {
        if (primary == selected) return;
        primary = selected;
        triggerDown = false;
        fireBuffer = 0;
        bloom = 0;
        stopBeam();
        cancelLock();
    }

    public void equipBeam() {
        if (!levelService.hasLaser()) return;
        selectPrimary(Primary.BEAM);
    }

    public void onDodge() {
        defense.grantInvulnerability(mods.dodgeInvulnerability());
    }

    public void onKill(int combo) {
        energy = Math.min(maxEnergy(), energy + (5.0 + Math.min(combo, 10)) * mods.killRefundMult());
        if (rocketCharges < rocketMaxCharges()) rocketRecharge += 0.6 * mods.killRefundMult();
    }

    public boolean tryDash() {
        if (dashCooldown > 0 || energy < DASH_COST) return false;
        energy -= DASH_COST;
        regenDelay = Math.max(regenDelay, 0.5);
        dashCooldown = DASH_COOLDOWN;
        defense.grantInvulnerability(mods.dodgeInvulnerability());
        return true;
    }

    public void resetWeapons() {
        fireBuffer = 0;
        shootCooldown = 0;
        bloom = 0;
        triggerDown = false;
        primary = Primary.PULSE;
        beam = null;
        energy = maxEnergy();
        overheat = 0;
        regenDelay = 0;
        laserChargeElapsed = 0;
        dashCooldown = 0;
        rocketCharges = rocketMaxCharges();
        rocketRecharge = 0;
        cancelLock();
        bullets.clear();
        impacts.clear();
        blasts.clear();
        defense.reset();
        feedback.reset();
    }

    private void firePulse(Ship ship) {
        double spread = bloom * BLOOM_SPREAD * mods.bloomSpreadMult();
        spawnBolt(ship, ShipGeometry.BULLET_MUZZLE_X, ShipGeometry.BULLET_MUZZLE_Y, spread);
        spawnBolt(ship, ShipGeometry.SECOND_BULLET_MUZZLE_X, ShipGeometry.BULLET_MUZZLE_Y, spread);
        bloom = Math.min(1.0, bloom + BLOOM_PER_SHOT);
        shootCooldown = stats.getFireCooldown() / overdriveMult();
        bulletFlash = 1.0;
        feedback.shake(0.35);
    }

    private void spawnBolt(Ship ship, double muzzleX, double muzzleY, double spread) {
        double[] muzzle = ShipGeometry.toWorld(ship, muzzleX, muzzleY);
        double speed = bulletSpeed();
        double angle = ship.getAngle() + (rng.nextDouble() - 0.5) * 2.0 * spread;
        double vx = Math.cos(angle) * speed + ship.getVx();
        double vy = Math.sin(angle) * speed + ship.getVy();
        Bullet bullet = Bullet.plasma(muzzle[0], muzzle[1], vx, vy, angle, BULLET_RANGE / speed)
                .withPower(stats.getPlasmaDamage())
                .withPierce(mods.pierceCount());
        bullets.add(bullet);
        notifyFired(bullet);
    }

    private void launchRockets(Ship ship) {
        int count = Math.min(Math.max(1, locks.size()), rocketCharges);
        EnemyShip assist = locks.isEmpty()
                ? nearestEnemyAhead(ship.getX(), ship.getY(), ship.getAngle(), ASSIST_RANGE) : null;
        for (int i = 0; i < count; i++) {
            boolean locked = i < locks.size();
            EnemyShip target = locked ? locks.get(i) : assist;
            boolean left = i % 2 == 0;
            double[] muzzle = ShipGeometry.toWorld(ship,
                    left ? ShipGeometry.BULLET_MUZZLE_X : ShipGeometry.SECOND_BULLET_MUZZLE_X,
                    ShipGeometry.BULLET_MUZZLE_Y);
            double angle = ship.getAngle() + (left ? -1 : 1) * (0.45 + 0.18 * (i / 2));
            Bullet rocket = Bullet.playerRocket(muzzle[0], muzzle[1],
                    Math.cos(angle) * ROCKET_LAUNCH_SPEED + ship.getVx(),
                    Math.sin(angle) * ROCKET_LAUNCH_SPEED + ship.getVy(), angle, target)
                    .withBlastDamageMultiplier(getWeaponDamageMultiplier() * mods.blastDamageMult())
                    .withBlastRadiusMultiplier(mods.blastRadiusMult())
                    .withCluster(mods.clusterBomblets());
            rocket.setTurnRate(rocket.getTurnRate() * mods.rocketTurnMult());
            if (target != null && !locked) rocket.setTurnRate(ASSIST_TURN * mods.rocketTurnMult());
            bullets.add(rocket);
            notifyFired(rocket);
        }
        rocketCharges -= count;
        bulletFlash = 1.0;
        feedback.shake(1.6);
    }

    private void notifyFired(Bullet bullet) {
        if (fireListener != null) fireListener.accept(bullet);
    }

    private double bulletSpeed() {
        return Math.max(BULLET_MIN_SPEED, stats.getTopSpeed() * BULLET_SPEED_FACTOR);
    }

    public void detonate(Bullet rocket) {
        Blast blast = new Blast(rocket.getX(), rocket.getY(),
                rocket.getBlastRadius(), rocket.getBlastDamage(), rocket.isEnemy());
        blasts.add(blast);
        if (blastHandler != null) blastHandler.accept(blast);

        int bomblets = rocket.getCluster();
        for (int i = 0; i < bomblets; i++) {
            double angle = i * Math.PI * 2 / bomblets + rng.nextDouble() * 0.6;
            double distance = rocket.getBlastRadius() * 0.6;
            Blast bomblet = new Blast(rocket.getX() + Math.cos(angle) * distance,
                    rocket.getY() + Math.sin(angle) * distance,
                    rocket.getBlastRadius() * 0.45, rocket.getBlastDamage() * 0.35,
                    rocket.isEnemy());
            blasts.add(bomblet);
            if (blastHandler != null) blastHandler.accept(bomblet);
        }
    }

    public void spawnRemotePlasma(double x, double y, double vx, double vy,
                                  double angle, double lifetime) {
        bullets.add(Bullet.plasma(x, y, vx, vy, angle, lifetime).markRemote());
    }

    public void spawnRemoteBeam(double charge) {
        bullets.add(Bullet.laser(0, 0, 0, charge).markRemote());
    }

    public void clearRemoteBullets() {
        bullets.removeIf(Bullet::isRemote);
    }

    public void update(double dt, Ship ship) {
        update(dt, ship, true);
    }

    public void update(double dt, Ship ship, boolean safeToRegenerate) {
        feedback.setComboWindow(mods.comboWindow());
        tickTimers(dt);
        defense.update(dt, safeToRegenerate);
        updateLocks(ship, dt);
        updateBeam(ship, dt);

        Ship ghost = remoteShip.getGhost();
        Iterator<Bullet> it = bullets.iterator();
        while (it.hasNext()) {
            Bullet bullet = it.next();
            if (bullet.isRocket() && bullet.getHealth() <= 0) {
                detonate(bullet);
                it.remove();
                continue;
            }

            double prevX = bullet.getX(), prevY = bullet.getY();
            if (bullet.isRocket()) steer(bullet, ship, dt);
            Ship owner = bullet.isRemote() ? ghost : ship;
            bullet.update(dt, owner);

            if (bullet.isLaser()) {
                clipBeam(bullet, owner);
            } else if (hitSolid(bullet, prevX, prevY, owner)) {
                if (bullet.isRocket()) detonate(bullet);
                it.remove();
                continue;
            }
            if (bullet.isExpired()) {
                if (bullet.isRocket()) detonate(bullet);
                it.remove();
            }
        }

        if (fireBuffer > 0) {
            if (shootCooldown <= 0) {
                firePulse(ship);
                fireBuffer = 0;
            } else {
                fireBuffer -= dt;
            }
        }

        Iterator<Impact> impactsIterator = impacts.iterator();
        while (impactsIterator.hasNext()) {
            Impact impact = impactsIterator.next();
            impact.update(dt);
            if (impact.isDead()) impactsIterator.remove();
        }
        Iterator<Blast> blastsIterator = blasts.iterator();
        while (blastsIterator.hasNext()) {
            Blast blast = blastsIterator.next();
            blast.update(dt);
            if (blast.isDead()) blastsIterator.remove();
        }

        if (locking && !lockHeld) cancelLock();
        triggerDown = false;
        lockHeld = false;
    }

    private void tickTimers(double dt) {
        if (shootCooldown > 0) shootCooldown -= dt;
        if (bulletFlash > 0) bulletFlash = Math.max(0, bulletFlash - dt * 8.0);
        if (dashCooldown > 0) dashCooldown = Math.max(0, dashCooldown - dt);
        if (!triggerDown) bloom = Math.max(0, bloom - BLOOM_DECAY * mods.bloomDecayMult() * dt);

        if (overheat > 0) overheat = Math.max(0, overheat - dt);
        if (beam == null) {
            if (regenDelay > 0) regenDelay -= dt;
            else energy = Math.min(maxEnergy(), energy + ENERGY_REGEN * mods.energyRegenMult()
                    * dt * (overheat > 0 ? 0.5 : 1.0));
        }

        if (rocketCharges < rocketMaxCharges()) {
            rocketRecharge += dt;
            if (rocketRecharge >= rocketRechargeTime()) {
                rocketRecharge -= rocketRechargeTime();
                rocketCharges++;
            }
        } else {
            rocketRecharge = 0;
        }
    }

    private void updateBeam(Ship ship, double dt) {
        if (beam != null && beam.isExpired()) beam = null;
        boolean want = triggerDown && primary == Primary.BEAM
                && levelService.hasLaser() && overheat <= 0;

        if (want && beam == null && energy >= BEAM_MIN_ENERGY) {
            laserChargeElapsed = Math.min(stats.getLaserChargeTime(), laserChargeElapsed + dt);
        } else if (!want) {
            laserChargeElapsed = 0;
        }
        if (want && beam == null && energy >= BEAM_MIN_ENERGY
                && laserChargeElapsed >= stats.getLaserChargeTime()) {
            double[] muzzle = ShipGeometry.toWorld(ship,
                    ShipGeometry.LASER_MUZZLE_X, ShipGeometry.LASER_MUZZLE_Y);
            beam = Bullet.beam(muzzle[0], muzzle[1], ship.getAngle());
            bullets.add(beam);
        }
        if (beam == null) return;

        if (want && energy > 0) {
            beam.keepAlive();
            energy = Math.max(0, energy - BEAM_DRAIN * dt);
            regenDelay = ENERGY_REGEN_DELAY;
            feedback.shake(0.9);
            if (energy <= 0) {
                overheat = OVERHEAT_TIME;
                stopBeam();
            }
        } else {
            stopBeam();
        }
    }

    private void stopBeam() {
        if (beam != null) {
            beam.release();
            beam = null;
        }
        laserChargeElapsed = 0;
    }

    private int maxLocks() {
        return Math.min(rocketCharges, rocketMaxCharges());
    }

    private void updateLocks(Ship ship, double dt) {
        if (!locking) return;
        locks.removeIf(enemy -> !enemy.isAlive());

        List<EnemyShip> pool = targetProvider == null ? List.of() : targetProvider.get();
        EnemyShip best = null;
        double bestOffset = LOCK_CONE;
        for (EnemyShip enemy : pool) {
            if (!enemy.isAlive() || enemy.isHidden() || locks.contains(enemy)) continue;
            double dx = enemy.getX() - ship.getX(), dy = enemy.getY() - ship.getY();
            double distance = Math.hypot(dx, dy);
            if (distance > LOCK_RANGE || distance < 1e-6) continue;
            double offset = Math.abs(normalize(Math.atan2(dy, dx) - ship.getAngle()))
                    - Math.atan2(enemy.getRadius(), distance);
            if (offset < bestOffset) {
                bestOffset = offset;
                best = enemy;
            }
        }

        if (best != null && locks.size() < maxLocks()) {
            if (best == acquireTarget) {
                acquire += dt;
                if (acquire >= lockTime()) {
                    locks.add(best);
                    acquireTarget = null;
                    acquire = 0;
                }
            } else {
                acquireTarget = best;
                acquire = 0;
            }
        } else {
            acquireTarget = null;
            acquire = 0;
        }
    }

    private void cancelLock() {
        locking = false;
        lockHeld = false;
        locks.clear();
        acquireTarget = null;
        acquire = 0;
    }

    private void steer(Bullet bullet, Ship player, double dt) {
        double current = Math.atan2(bullet.getVy(), bullet.getVx());
        double speed = Math.hypot(bullet.getVx(), bullet.getVy());
        double tx = 0, ty = 0;
        boolean hasTarget = false;

        if (bullet.seeksPlayer()) {
            if (player.getHealth() > 0) {
                tx = player.getX();
                ty = player.getY();
                hasTarget = true;
            }
        } else {
            EnemyShip target = bullet.getTarget();
            if ((target == null || !target.isAlive() || target.isHidden())
                    && bullet.getTurnRate() > 0) {
                target = nearestEnemyAhead(bullet.getX(), bullet.getY(), current, 40.0);
                bullet.setTarget(target);
            }
            if (target != null) {
                tx = target.getX();
                ty = target.getY();
                hasTarget = true;
            }
        }

        if (hasTarget && bullet.getTurnRate() > 0) {
            double diff = normalize(Math.atan2(ty - bullet.getY(), tx - bullet.getX()) - current);
            double maxTurn = bullet.getTurnRate() * dt;
            current += Math.max(-maxTurn, Math.min(maxTurn, diff));
        }
        speed = Math.min(bullet.getMaxSpeed(), speed + bullet.getAccel() * dt);
        bullet.steer(current, speed);
    }

    private EnemyShip nearestEnemyAhead(double x, double y, double heading, double range) {
        if (targetProvider == null) return null;
        EnemyShip best = null;
        double bestDistance = Double.MAX_VALUE;
        for (EnemyShip enemy : targetProvider.get()) {
            if (!enemy.isAlive() || enemy.isHidden()) continue;
            double dx = enemy.getX() - x, dy = enemy.getY() - y;
            double distance = Math.hypot(dx, dy);
            if (distance > range || Math.abs(normalize(Math.atan2(dy, dx) - heading)) > 1.2) continue;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = enemy;
            }
        }
        return best;
    }

    private static double normalize(double angle) {
        return Math.atan2(Math.sin(angle), Math.cos(angle));
    }

    private boolean bodyContains(CelestialBody body, double x, double y) {
        double dx = x - body.getX();
        double dy = y - body.getY();
        return dx * dx + dy * dy <= body.getRadius() * body.getRadius();
    }

    private boolean hitSolid(Bullet bullet, double x0, double y0, Ship owner) {
        double x1 = bullet.getX(), y1 = bullet.getY();
        double dx = x1 - x0, dy = y1 - y0;
        double a = dx * dx + dy * dy;
        double bestT = Double.MAX_VALUE;

        for (CelestialBody body : solids) {
            boolean shooterInside = bodyContains(body, x0, y0);
            boolean ownerInside = bodyContains(body, owner.getX(), owner.getY());
            if (ownerInside || (bullet.isEnemy() && shooterInside)) continue;

            double fx = x0 - body.getX();
            double fy = y0 - body.getY();
            double radius = body.getRadius();
            double c = fx * fx + fy * fy - radius * radius;
            double t;
            if (c <= 0) {
                t = 0;
            } else {
                if (a < 1e-12) continue;
                double bq = 2 * (fx * dx + fy * dy);
                double discriminant = bq * bq - 4 * a * c;
                if (discriminant < 0) continue;
                t = (-bq - Math.sqrt(discriminant)) / (2 * a);
                if (t < 0 || t > 1) continue;
            }
            if (t < bestT) bestT = t;
        }

        if (bestT == Double.MAX_VALUE) return false;
        if (!bullet.isRocket()) {
            impacts.add(new Impact(x0 + dx * bestT, y0 + dy * bestT, bullet.getAngle()));
        }
        return true;
    }

    private void clipBeam(Bullet bullet, Ship owner) {
        double dirX = Math.cos(bullet.getAngle());
        double dirY = Math.sin(bullet.getAngle());
        double best = bullet.getMaxBeamLength();
        for (CelestialBody body : solids) {
            if (bodyContains(body, owner.getX(), owner.getY())) continue;
            double distance = RayCircleIntersection.distance(
                    bullet.getX(), bullet.getY(), dirX, dirY,
                    body.getX(), body.getY(), body.getRadius());
            if (distance == 0) {
                best = 0;
                break;
            }
            if (distance >= 0 && distance < best) best = distance;
        }
        bullet.setBeamLength(best);
    }

    public boolean rocketsUnlocked() { return levelService.getLevel() >= ROCKET_UNLOCK_LEVEL; }
    public boolean beamUnlocked() { return levelService.hasLaser(); }
    public Primary getPrimary() { return primary; }
    public boolean isBeamFiring() { return beam != null; }
    public boolean isOverheated() { return overheat > 0; }
    public double getEnergy() { return energy; }
    public double getEnergyFraction() { return energy / maxEnergy(); }
    public double getShield() { return defense.getShield(); }
    public double getShieldMax() { return defense.getShieldMax(); }
    public double getShieldFraction() { return defense.getShieldFraction(); }
    public double getShieldHitFlash() { return defense.getHitFlash(); }
    public boolean isInvulnerable() { return defense.isInvulnerable(); }
    public double getWeaponDamageMultiplier() { return stats.getPlasmaDamage() / 10.0; }
    public double getDashCooldownFraction() { return dashCooldown / DASH_COOLDOWN; }
    public int getRocketCharges() { return rocketCharges; }
    public int getRocketMaxCharges() { return rocketMaxCharges(); }
    public double getRocketRechargeFraction() {
        return Math.max(0, Math.min(1, rocketRecharge / rocketRechargeTime()));
    }
    public List<EnemyShip> getLockedTargets() { return locks; }
    public EnemyShip getAcquireTarget() { return acquireTarget; }
    public double getAcquireProgress() { return Math.min(1.0, acquire / lockTime()); }
    public boolean isLocking() { return locking; }

    public List<Bullet> getBullets() { return bullets; }
    public List<Impact> getImpacts() { return impacts; }
    public List<Blast> getBlasts() { return blasts; }
    public double getBulletFlash() { return bulletFlash; }
    public boolean isCharging() {
        if (locking) return true;
        return primary == Primary.BEAM && triggerDown && beam == null
                && overheat <= 0 && energy >= BEAM_MIN_ENERGY && levelService.hasLaser();
    }
    public double getCharge() {
        if (locking) {
            return maxLocks() == 0 ? 0 : Math.min(1.0, locks.size() / (double) maxLocks());
        }
        return getLaserChargeFraction();
    }
    public boolean isFullyCharged() {
        if (locking) return maxLocks() > 0 && locks.size() >= maxLocks();
        return getLaserChargeFraction() >= 1.0;
    }
    public boolean isLaserMode() { return primary == Primary.BEAM && levelService.hasLaser(); }
    public boolean isLaserBarrelVisible() { return isLaserMode(); }
    public boolean usesUnlimitedAmmo() { return true; }
    public double getLaserChargeFraction() {
        return Math.min(1.0, laserChargeElapsed / stats.getLaserChargeTime());
    }

    public int rocketMaxCharges() { return mods.rocketMaxCharges(); }
    private double rocketRechargeTime() { return mods.rocketRechargeTime(); }
    private double lockTime() { return LOCK_TIME * mods.lockTimeMult(); }
    public double maxEnergy() { return ENERGY_MAX + mods.bonusEnergy(); }
    private double overdriveMult() {
        return feedback.getCombo() >= 5 ? 1.0 + mods.overdriveBonus() : 1.0;
    }
}
