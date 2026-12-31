package project.aoop.space_sandbox.entity;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything that flies:
 * PLASMA: straight bolt
 * ROCKET: homing missile with a blast
 * BEAM: charged or sustained laser.
 */
public class Bullet {

    public enum Team { PLAYER, ENEMY }
    public enum Kind { PLASMA, ROCKET, BEAM }

    private static final double FADE_IN = 0.08;
    private static final double FADE_OUT = 0.45;
    public static final double BEAM_RANGE = 32.0;
    public static final double PLAYER_ROCKET_IGNITION = 0.22;

    private static final int TRAIL_MAX = 18;
    private static final double TRAIL_STEP = 0.025;

    private double x, y;
    private double vx, vy;
    private double angle;
    private double lifetime;
    private final Kind kind;
    private final double chargeLevel;
    private boolean remote;
    private Team team = Team.PLAYER;
    private final double maxBeamLength;
    private double beamLength;
    private int damage;
    private double power = 10.0;
    private double age;

    private boolean held;
    private EnemyShip focusTarget;
    private double focus;

    private double health = 1.0;
    private double blastRadius, blastDamage;
    private double turnRate, accel, maxSpeed;
    private double ignitionDelay;
    private EnemyShip target;
    private boolean seeksPlayer;

    private int pierceLeft;
    private List<EnemyShip> pierced;
    private int cluster;

    private final double[] trailX = new double[TRAIL_MAX];
    private final double[] trailY = new double[TRAIL_MAX];
    private int trailCount;
    private double trailTimer;

    private Bullet(double x, double y, double vx, double vy, double angle,
                   double lifetime, Kind kind, double chargeLevel, double maxBeamLength) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.angle = angle;
        this.lifetime = lifetime;
        this.kind = kind;
        this.chargeLevel = chargeLevel;
        this.maxBeamLength = kind == Kind.BEAM ? maxBeamLength : 0;
        this.beamLength = this.maxBeamLength;
    }

    public static Bullet plasma(double x, double y, double vx, double vy,
                                double angle, double lifetime) {
        return new Bullet(x, y, vx, vy, angle, lifetime, Kind.PLASMA, 0, 0);
    }

    public static Bullet enemyPlasma(double x, double y, double vx, double vy,
                                     double angle, double lifetime) {
        Bullet bullet = plasma(x, y, vx, vy, angle, lifetime);
        bullet.team = Team.ENEMY;
        return bullet;
    }

    public static Bullet laser(double x, double y, double angle, double chargeLevel) {
        return new Bullet(x, y, Math.cos(angle), Math.sin(angle), angle,
                chargeLevel * 10.0, Kind.BEAM, chargeLevel, 14.0 + 34.0 * chargeLevel);
    }

    public static Bullet beam(double x, double y, double angle) {
        Bullet bullet = new Bullet(x, y, Math.cos(angle), Math.sin(angle), angle,
                0.12, Kind.BEAM, 0.4, BEAM_RANGE);
        bullet.held = true;
        return bullet;
    }

    public static Bullet playerRocket(double x, double y, double vx, double vy,
                                      double angle, EnemyShip target) {
        Bullet bullet = new Bullet(x, y, vx, vy, angle, 4.5, Kind.ROCKET, 0, 0);
        bullet.health = 10.0;
        bullet.blastRadius = 4.5;
        bullet.blastDamage = 45.0;
        bullet.turnRate = target == null ? 0.0 : 3.4;
        bullet.accel = 55.0;
        bullet.maxSpeed = 46.0;
        bullet.ignitionDelay = PLAYER_ROCKET_IGNITION;
        bullet.target = target;
        return bullet;
    }

    public static Bullet enemyRocket(double x, double y, double vx, double vy, double angle) {
        Bullet bullet = new Bullet(x, y, vx, vy, angle, 6.5, Kind.ROCKET, 0, 0);
        bullet.team = Team.ENEMY;
        bullet.health = 15.0;
        bullet.blastRadius = 3.0;
        bullet.blastDamage = 22.0;
        bullet.turnRate = 1.0;
        bullet.accel = 14.0;
        bullet.maxSpeed = 26.0;
        bullet.seeksPlayer = true;
        return bullet;
    }

    public void update(double dt, Ship ship) {
        age += dt;
        if (kind == Kind.BEAM) {
            double[] muzzle = ShipGeometry.toWorld(ship,
                    ShipGeometry.LASER_MUZZLE_X, ShipGeometry.LASER_MUZZLE_Y);
            x = muzzle[0];
            y = muzzle[1];
            angle = ship.getAngle();
            vx = Math.cos(angle);
            vy = Math.sin(angle);
        } else {
            x += vx * dt;
            y += vy * dt;
            if (kind == Kind.ROCKET) recordTrail(dt);
        }
        lifetime -= dt;
    }

    private void recordTrail(double dt) {
        double previousX = x - vx * dt;
        double previousY = y - vy * dt;
        trailTimer += dt;
        while (trailTimer >= TRAIL_STEP) {
            trailTimer -= TRAIL_STEP;
            double fraction = dt <= 0 ? 1 : (dt - trailTimer) / dt;
            addTrailPoint(previousX + (x - previousX) * fraction,
                    previousY + (y - previousY) * fraction);
        }
    }

    private void addTrailPoint(double trailPointX, double trailPointY) {
        int n = Math.min(trailCount + 1, TRAIL_MAX);
        for (int i = n - 1; i > 0; i--) {
            trailX[i] = trailX[i - 1];
            trailY[i] = trailY[i - 1];
        }
        trailX[0] = trailPointX;
        trailY[0] = trailPointY;
        trailCount = n;
    }

    public void keepAlive() {
        if (held) lifetime = 0.12;
    }

    public void release() {
        held = false;
        lifetime = Math.min(lifetime, FADE_OUT * 0.5);
    }

    public void steer(double newAngle, double speed) {
        angle = newAngle;
        vx = Math.cos(newAngle) * speed;
        vy = Math.sin(newAngle) * speed;
    }

    public void hurt(double amount) {
        health -= amount;
    }

    public double getEnvelope() {
        double in = Math.min(1.0, age / FADE_IN);
        double out = held ? 1.0 : Math.min(1.0, lifetime / FADE_OUT);
        return Math.max(0, in * out);
    }

    public double getMaxBeamLength() { return maxBeamLength; }
    public double getBeamLength() { return beamLength; }
    public void setBeamLength(double len) {
        beamLength = Math.max(0, Math.min(maxBeamLength, len));
    }
    public boolean isBeamBlocked() { return isLaser() && beamLength < maxBeamLength - 1e-6; }
    public double getBeamHalfWidth() { return 0.08 + 0.26 * chargeLevel; }

    public boolean isExpired() { return lifetime <= 0; }
    public Kind getKind() { return kind; }
    public boolean isLaser() { return kind == Kind.BEAM; }
    public boolean isRocket() { return kind == Kind.ROCKET; }
    public double getChargeLevel() { return chargeLevel; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getVx() { return vx; }
    public double getVy() { return vy; }
    public double getAngle() { return angle; }
    public double getLifetime() { return lifetime; }
    public double getAge() { return age; }
    public boolean isEnemy() { return team == Team.ENEMY; }
    public Bullet markRemote() { remote = true; return this; }
    public boolean isRemote() { return remote; }
    public Bullet withDamage(int damage) { this.damage = damage; return this; }
    public int getDamage() { return damage; }
    public Bullet withPower(double power) { this.power = power; return this; }
    public double getPower() { return power; }
    public Bullet withBlastDamageMultiplier(double multiplier) {
        blastDamage *= multiplier;
        return this;
    }
    public Bullet withBlastRadiusMultiplier(double multiplier) {
        blastRadius *= multiplier;
        return this;
    }
    public Bullet withCluster(int bomblets) {
        cluster = Math.max(0, bomblets);
        return this;
    }
    public int getCluster() { return cluster; }

    public Bullet withPierce(int enemies) {
        pierceLeft = Math.max(0, enemies);
        return this;
    }
    public boolean hasHit(EnemyShip enemy) { return pierced != null && pierced.contains(enemy); }

    /** Registers an enemy hit; true means the bolt continues and loses 20% damage. */
    public boolean pierce(EnemyShip enemy) {
        if (pierced == null) pierced = new ArrayList<>(2);
        pierced.add(enemy);
        if (pierceLeft <= 0) return false;
        pierceLeft--;
        power *= 0.8;
        return true;
    }

    public double getHealth() { return health; }
    public double getBlastRadius() { return blastRadius; }
    public double getBlastDamage() { return blastDamage; }
    public double getTurnRate() { return turnRate; }
    public void setTurnRate(double turnRate) { this.turnRate = turnRate; }
    public double getAccel() { return accel; }
    public double getMaxSpeed() { return maxSpeed; }
    public boolean isIgnited() { return age >= ignitionDelay; }
    public boolean seeksPlayer() { return seeksPlayer; }
    public EnemyShip getTarget() { return target; }
    public void setTarget(EnemyShip target) { this.target = target; }

    public int getTrailCount() { return trailCount; }
    public double getTrailX(int i) { return trailX[i]; }
    public double getTrailY(int i) { return trailY[i]; }

    public EnemyShip getFocusTarget() { return focusTarget; }
    public void setFocusTarget(EnemyShip target) { focusTarget = target; }
    public double getFocus() { return focus; }
    public void setFocus(double focus) { this.focus = Math.max(0, Math.min(1, focus)); }
}
