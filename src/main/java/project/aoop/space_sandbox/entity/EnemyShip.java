package project.aoop.space_sandbox.entity;

/**
 * A hostile ship (grunt or boss). Data + bookkeeping only; the brain is EnemyService.
 * Design space is the same as the player's ship: nose = -y, +x = right wing.
 * Every design has its cannon tip at (MUZZLE_X, MUZZLE_Y); plasma and lasers leave from there.
 */
public class EnemyShip {

    public static final double WORLD_PER_UNIT = 0.10;
    public static final double BASE_RADIUS    = 8.0 * WORLD_PER_UNIT;
    public static final double MUZZLE_X       = 0.0;
    public static final double MUZZLE_Y       = -11.0;
    public static final double BEAM_DURATION  = 1.2;    // seconds a beam stays on
    public static final double BEAM_SPREAD    = 0.38;   // rad between the beams of a triple laser
    public static final double EXPOSED_DAMAGE_MULT = 1.5;
    public static final double SPIRAL_WINDUP       = 0.8;
    public static final double LUNGE_WINDUP  = 0.75;
    public static final double LUNGE_DASH    = 0.55;
    public static final double LUNGE_RECOVER = 1.4;
    public static final double LUNGE_SPEED   = 52.0;
    public static final double LUNGE_LENGTH  = LUNGE_SPEED * LUNGE_DASH;

    public enum LaserState { IDLE, CHARGING, FIRING }
    public enum Lunge { NONE, WINDUP, DASH, RECOVER }

    /** Angle of beam i (of n) relative to the ship's heading. */
    public static double beamOffset(int i, int n) {
        return n <= 1 ? 0.0 : (i - (n - 1) / 2.0) * BEAM_SPREAD;
    }

    private final EnemyKind kind;
    private double maxHealth;
    private double health;
    private double shieldMax;
    private final double[] shieldHealth = new double[3];
    private double shieldDirection;
    private boolean shieldsEnabled;

    private double x, y, vx, vy, angle;
    private int    strafeDir;               // no longer final: the orbit direction flips now and then
    private double strafeTimer = 3.0;
    private int    burstLeft;               // boss machine gun: shots left in the current burst
    private double exposedTimer;            // boss is venting: no shield, takes extra damage
    private double spiralWindup;            // telegraph before the spiral starts
    private double rangeBias;             // spreads ships out so they don't stack
    private double slot;                  // angle of this ship's slot when surrounding the player

    // idle patrol around the home planet
    private double homeAngle, homeRadius, patrolRate;

    private double  fireCooldown    = 1.0;
    private double  hitFlash        = 0;
    private double  muzzleFlash     = 0;
    private boolean thrusting       = false;
    private boolean openerReady     = true;

    // plasma firing solution: the intercept point it is aiming at, refreshed only now and then
    private double  aimX, aimY, aimRefresh;

    // laser lock: direction frozen for the last second of the charge
    private boolean locked;
    private double  lockAngle;

    // laser (a boss can fire up to 3 beams at once)
    private boolean    laserCapable;
    private LaserState laserState = LaserState.IDLE;
    private double     laserTimer;        // CHARGING: seconds charged. FIRING: seconds left
    private double     laserCooldown;
    private double     chargeTime;
    private int        beamCount = 1;
    private final double[] beamLengths = new double[3];

    // final-boss powers
    private int    lastPhase = 1;         // to detect phase changes (reinforcements)
    private double spiralTime;            // seconds of spiral barrage left
    private double spiralAccum;
    private double spiralAngle;
    private double spiralCooldown = 5.0;
    private boolean hidden;
    private double rocketWarningTimer;
    private double rocketCooldown;
    private double rocketTargetX, rocketTargetY;

    private EnemyRole role = EnemyRole.GUNNER;
    private Lunge lunge = Lunge.NONE;
    private double lungeTimer, lungeAngle, lungeCooldown = 1.5;
    private boolean suicide;

    public EnemyShip(EnemyKind kind, double x, double y, double angle, int strafeDir) {
        this.kind = kind;
        this.maxHealth = kind.health;
        this.health = kind.health;
        if (kind == EnemyKind.BOSS_FINAL) {
            shieldMax = kind.health * 0.5;
            for (int i = 0; i < shieldHealth.length; i++) shieldHealth[i] = shieldMax;
            shieldsEnabled = true;
        }
        this.x = x;
        this.y = y;
        this.angle = angle;
        this.strafeDir = strafeDir;
    }

    // ── per-frame bookkeeping ────────────────────────────────────────────

    public void tick(double dt) {
        if (fireCooldown > 0)    fireCooldown    -= dt;
        if (aimRefresh > 0)      aimRefresh      -= dt;
        if (spiralCooldown > 0 && spiralTime <= 0) spiralCooldown -= dt;
        if (rocketCooldown > 0) rocketCooldown = Math.max(0, rocketCooldown - dt);
        if (laserState == LaserState.IDLE && laserCooldown > 0) laserCooldown -= dt;
        if (hitFlash > 0)        hitFlash    = Math.max(0, hitFlash - dt * 5.0);
        if (muzzleFlash > 0)     muzzleFlash = Math.max(0, muzzleFlash - dt * 8.0);
        strafeTimer -= dt;
        if (exposedTimer > 0) exposedTimer = Math.max(0, exposedTimer - dt);
        if (lungeCooldown > 0) lungeCooldown -= dt;
    }

    public void move(double dt) { x += vx * dt; y += vy * dt; }

    public void advanceHome(double dt) { homeAngle += patrolRate * dt; }

    public void damage(double amount) {
        health = Math.max(0, health - amount);
        hitFlash = 1.0;
    }

    public void damageFrom(double amount, double sourceX, double sourceY) {
        if (exposedTimer > 0) {
            damage(amount * EXPOSED_DAMAGE_MULT);
            return;
        }
        if (!shieldsEnabled || amount <= 0) {
            damage(amount);
            return;
        }
        double relative = normalize(Math.atan2(sourceY - y, sourceX - x) - shieldDirection);
        int sector = shieldSector(relative);
        if (sector < 0 || shieldHealth[sector] <= 0) {
            damage(amount);
            return;
        }
        double absorbed = Math.min(amount, shieldHealth[sector]);
        shieldHealth[sector] -= absorbed;
        if (amount > absorbed) damage(amount - absorbed);
        else hitFlash = 0.35;
    }

    public void trackShieldsToward(double targetX, double targetY, double dt, double turnRate) {
        double target = Math.atan2(targetY - y, targetX - x);
        double delta = normalize(target - shieldDirection);
        shieldDirection += Math.max(-turnRate * dt, Math.min(turnRate * dt, delta));
    }

    public void beginEscortIntermission() { hidden = true; }
    public void endEscortIntermission() { hidden = false; }
    public boolean isHidden() { return hidden; }

    public void startRocketWarning(double targetX, double targetY, double seconds) {
        if (rocketCooldown > 0) return;
        rocketTargetX = targetX;
        rocketTargetY = targetY;
        rocketWarningTimer = seconds;
        rocketCooldown = 14.0;
    }

    public boolean advanceRocketWarning(double dt) {
        if (rocketWarningTimer <= 0) return false;
        rocketWarningTimer = Math.max(0, rocketWarningTimer - dt);
        return rocketWarningTimer == 0;
    }

    public void setShieldsEnabled(boolean enabled) {
        shieldsEnabled = enabled && kind == EnemyKind.BOSS_FINAL;
        if (!shieldsEnabled) {
            for (int i = 0; i < shieldHealth.length; i++) shieldHealth[i] = 0;
        }
    }

    private static int shieldSector(double relativeAngle) {
        double abs = Math.abs(relativeAngle);
        if (abs <= Math.PI / 4) return 0;
        if (abs <= Math.PI * 3 / 4) return relativeAngle > 0 ? 1 : 2;
        return -1;
    }

    private static double normalize(double angle) {
        return Math.atan2(Math.sin(angle), Math.cos(angle));
    }

    /** Scales max and current health (grunts get tougher on later levels). */
    public void scaleHealth(double mult) {
        maxHealth *= mult;
        health = maxHealth;
        shieldMax *= mult;
        for (int i = 0; i < shieldHealth.length; i++) shieldHealth[i] *= mult;
    }

    /** Converts a point on the enemy (design units) to world coordinates. */
    public double[] toWorld(double ux, double uy) {
        double s = getUnitScale();
        double sin = Math.sin(angle), cos = Math.cos(angle);
        return new double[]{
                x + (-ux * sin - uy * cos) * s,
                y + ( ux * cos - uy * sin) * s
        };
    }

    // ── laser state machine helpers ──────────────────────────────────────

    public void startCharge(double seconds, int beams) {
        laserState = LaserState.CHARGING;
        laserTimer = 0;
        chargeTime = seconds;
        beamCount = Math.max(1, Math.min(3, beams));
        locked = false;
    }
    public void startFiring()               { laserState = LaserState.FIRING; laserTimer = BEAM_DURATION; }
    public void endLaser(double cooldown)   { laserState = LaserState.IDLE; laserTimer = 0; laserCooldown = cooldown; locked = false; }
    public void addLaserTimer(double d)     { laserTimer += d; }

    // ── spiral barrage helpers ───────────────────────────────────────────

    public void startSpiral(double seconds) {
        spiralTime = seconds;
        spiralAccum = 0;
        spiralWindup = SPIRAL_WINDUP;
    }
    public boolean isSpiraling()            { return spiralTime > 0; }

    /** Advances the barrage; returns how many bolt rows are due this frame. */
    public int spiralTick(double dt, double step) {
        if (spiralWindup > 0) { spiralWindup -= dt; return 0; }
        spiralTime -= dt;
        spiralAccum += dt;
        int n = 0;
        while (spiralAccum >= step) { spiralAccum -= step; n++; }
        return n;
    }
    public double advanceSpiral(double by)  { spiralAngle += by; return spiralAngle; }

    // ── aiming state ─────────────────────────────────────────────────────

    public void   setAimPoint(double x, double y) { aimX = x; aimY = y; }
    public double getAimX()                       { return aimX; }
    public double getAimY()                       { return aimY; }
    public double getAimRefresh()                 { return aimRefresh; }
    public void   setAimRefresh(double t)         { aimRefresh = t; }
    public void   lockAim(double angle)           { locked = true; lockAngle = angle; }
    public boolean isLocked()                     { return locked; }
    public double getLockAngle()                  { return lockAngle; }

    // ── derived values ───────────────────────────────────────────────────

    public EnemyKind getKind()          { return kind; }
    public double getUnitScale()        { return WORLD_PER_UNIT * kind.scale; }
    public double getRadius()           { return BASE_RADIUS * kind.scale; }
    public double getBeamHalfWidth()    { return 0.06 + 0.14 * kind.scale; }
    public boolean isAlive()            { return health > 0; }
    public double getHealth()           { return health; }
    public double getMaxHealth()        { return maxHealth; }
    public double getHealthFraction()   { return health / maxHealth; }
    public boolean areShieldsEnabled()  { return shieldsEnabled; }
    public double getShieldHealth(int sector) { return shieldHealth[sector]; }
    public double getShieldFraction(int sector) {
        return shieldMax <= 0 ? 0 : shieldHealth[sector] / shieldMax;
    }
    public double getShieldDirection()  { return shieldDirection; }
    public double getRocketWarningTimer() { return rocketWarningTimer; }
    public double getRocketTargetX() { return rocketTargetX; }
    public double getRocketTargetY() { return rocketTargetY; }
    /** Boss phase 1..3 from remaining health (>66%, >33%, below). */
    public int    getPhase()            { double f = getHealthFraction(); return f > 0.66 ? 1 : (f > 0.33 ? 2 : 3); }

    // ── plain getters / setters ──────────────────────────────────────────

    public double  getX()               { return x; }
    public double  getY()               { return y; }
    public double  getVx()              { return vx; }
    public double  getVy()              { return vy; }
    public double  getAngle()           { return angle; }
    public int     getStrafeDir()       { return strafeDir; }
    public double  getRangeBias()       { return rangeBias; }
    public double  getSlot()            { return slot; }
    public double  getHomeAngle()       { return homeAngle; }
    public double  getHomeRadius()      { return homeRadius; }
    public double  getFireCooldown()    { return fireCooldown; }
    public double  getHitFlash()        { return hitFlash; }
    public double  getMuzzleFlash()     { return muzzleFlash; }
    public boolean isThrusting()        { return thrusting; }
    public boolean isOpenerReady()      { return openerReady; }
    public boolean isLaserCapable()     { return laserCapable; }
    public LaserState getLaserState()   { return laserState; }
    public double  getLaserTimer()      { return laserTimer; }
    public double  getLaserCooldown()   { return laserCooldown; }
    public double  getChargeTime()      { return chargeTime; }
    public int     getBeamCount()       { return beamCount; }
    public double  getBeamLength(int i) { return beamLengths[i]; }
    public int     getLastPhase()       { return lastPhase; }
    public double  getSpiralCooldown()  { return spiralCooldown; }
    public boolean strafeDue()               { return strafeTimer <= 0; }
    public void    flipStrafe(double nextIn) { strafeDir = -strafeDir; strafeTimer = nextIn; }
    public int     getBurstLeft()            { return burstLeft; }
    public void    setBurstLeft(int n)       { burstLeft = n; }
    public EnemyRole getRole() { return role; }
    public void setRole(EnemyRole role) { this.role = role; }
    public Lunge getLunge() { return lunge; }
    public void setLunge(Lunge lunge, double timer) { this.lunge = lunge; lungeTimer = timer; }
    public double getLungeTimer() { return lungeTimer; }
    public void addLungeTimer(double amount) { lungeTimer += amount; }
    public double getLungeAngle() { return lungeAngle; }
    public void setLungeAngle(double angle) { lungeAngle = angle; }
    public double getLungeCooldown() { return lungeCooldown; }
    public void setLungeCooldown(double cooldown) { lungeCooldown = cooldown; }
    public void resetLunge() { lunge = Lunge.NONE; lungeTimer = 0; }
    public boolean isSuicide() { return suicide; }
    public void markSuicide() { suicide = true; }
    public void    expose(double seconds)    { exposedTimer = Math.max(exposedTimer, seconds); }
    public boolean isExposed()               { return exposedTimer > 0; }
    public double  getSpiralWindup()         { return spiralWindup; }

    public void setX(double x)                  { this.x = x; }
    public void setY(double y)                  { this.y = y; }
    public void setVx(double vx)                { this.vx = vx; }
    public void setVy(double vy)                { this.vy = vy; }
    public void setAngle(double a)              { this.angle = a; }
    public void setThrusting(boolean t)         { this.thrusting = t; }
    public void setOpenerReady(boolean b)       { this.openerReady = b; }
    public void setLaserCapable(boolean b)      { this.laserCapable = b; }
    public void setLaserCooldown(double c)      { this.laserCooldown = c; }
    public void setBeamLength(int i, double l)  { this.beamLengths[i] = l; }
    public void setFireCooldown(double c)       { this.fireCooldown = c; }
    public void setSpiralCooldown(double c)     { this.spiralCooldown = c; }
    public void setLastPhase(int p)             { this.lastPhase = p; }
    public void setRangeBias(double b)          { this.rangeBias = b; }
    public void setSlot(double s)               { this.slot = s; }
    public void flashMuzzle()                   { this.muzzleFlash = 1.0; }
    public void setHome(double angle, double radius, double rate) {
        this.homeAngle = angle;
        this.homeRadius = radius;
        this.patrolRate = rate;
    }
}