package project.aoop.space_sandbox.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.config.ReactorProperties;
import project.aoop.space_sandbox.entity.Planet;

/** Compatibility facade for the shared reactor used by spaceflight systems. */
@Service
public class BoostService {

    public static final double MIN_TO_START = Reactor.BOOST_MIN_START;

    private final ShipStats stats;
    private final LevelService levels;
    private final DifficultySettings difficulty;
    private final ReactorProperties properties;
    private final Reactor reactor = new Reactor();
    private boolean held;
    private double evasiveBurstTimer;

    @Autowired
    public BoostService(ShipStats stats, LevelService levels,
                       DifficultySettings difficulty, ReactorProperties properties) {
        this.stats = stats;
        this.levels = levels;
        this.difficulty = difficulty;
        this.properties = properties;
        syncCapacity();
    }

    public BoostService(ShipStats stats) {
        this(stats, new LevelService(), new DifficultySettings(), ReactorProperties.defaults());
    }

    public BoostService() {
        this(new ShipStats(new PlayerProfile(), new LevelService()));
    }

    public void setHeld(boolean held) {
        this.held = held;
    }

    public void update(double dt) {
        update(dt, false);
    }

    public void update(double dt, boolean orbitAssistEngaged) {
        syncCapacity();
        evasiveBurstTimer = Math.max(0, evasiveBurstTimer - Math.max(0, dt));
        double regenMultiplier = orbitAssistEngaged
                ? properties.getOrbitRegenMultiplier() : 1.0;
        reactor.update(dt, held, tuning(), modifiers(), regenMultiplier);
    }

    public Reactor.Result tryDash() {
        syncCapacity();
        return reactor.tryDash(tuning(), modifiers());
    }

    public Reactor.Result tryDodge() {
        syncCapacity();
        Reactor.Result result = reactor.tryDodge(tuning(), modifiers());
        if (result == Reactor.Result.OK || result == Reactor.Result.OK_RESERVE) {
            evasiveBurstTimer = project.aoop.space_sandbox.config.PhysicsConfig.EVASIVE_DRIFT_DURATION;
        }
        return result;
    }

    public boolean tryEvasiveDodge() {
        Reactor.Result result = tryDodge();
        return result == Reactor.Result.OK || result == Reactor.Result.OK_RESERVE;
    }

    public Reactor.Result useCell() { return reactor.useCell(); }

    public boolean scoopFrom(Planet planet, double shipX, double shipY, double speed, double dt) {
        if (held || reactor.isBoosting() || dt <= 0 || planet == null
                || levels.isLocked(planet.getName())
                || !isGasGiant(planet.getName())
                || speed > stats.getTopSpeed() * properties.getScoopMaxSpeedFraction()) return false;
        double distance = Math.hypot(planet.getX() - shipX, planet.getY() - shipY);
        double inner = planet.getRadius() * properties.scoopInnerRadiusFactor();
        double outer = planet.getRadius() * properties.scoopOuterRadiusFactor();
        if (distance < inner || distance > outer) return false;
        reactor.add(properties.getScoopRate() * dt);
        return true;
    }

    private static boolean isGasGiant(String name) {
        return "Jupiter".equalsIgnoreCase(name) || "Saturn".equalsIgnoreCase(name)
                || "Uranus".equalsIgnoreCase(name) || "Neptune".equalsIgnoreCase(name);
    }

    private Reactor.Tuning tuning() { return properties.forLevel(levels.getLevel()); }

    private Reactor.Modifiers modifiers() {
        return Reactor.Modifiers.of(stats.getAfterburnerRank(), stats.getReactorCoolingRank(),
                difficulty.getDifficulty().name());
    }

    public void reset() {
        reactor.reset();
        held = false;
        evasiveBurstTimer = 0;
    }

    public void refuel() {
        syncCapacity();
        reactor.refill();
    }

    private void syncCapacity() {
        Reactor.Modifiers modifiers = modifiers();
        reactor.setCapacity(Reactor.BASE_CAPACITY * modifiers.capacity());
    }

    public boolean isActive() { return reactor.isBoosting(); }
    public boolean isEvasiveActive() { return evasiveBurstTimer > 0; }
    public boolean isReady() {
        return !reactor.isBoosting() && !reactor.isLockedOut()
                && reactor.fuel() >= MIN_TO_START;
    }
    public boolean isEvasiveReady() {
        return reactor.dodgeCooldown() <= 0 && reactor.fuel() >= tuning().dodgeCost()
                * modifiers().cost();
    }
    public boolean isReserveDodgeReady() { return reactor.isReserveDodgeReady(); }
    public boolean isLockedOut() { return reactor.isLockedOut(); }
    public boolean isHeld() { return held; }
    public double getLockoutRemaining() { return reactor.lockoutRemaining(); }
    public int getCells() { return reactor.cells(); }
    public double getFuel() { syncCapacity(); return reactor.fuel(); }
    public double getFuelCapacity() { syncCapacity(); return reactor.capacity(); }
    public double getFuelFraction() { syncCapacity(); return reactor.fraction(); }
    public double getEvasiveCooldown() { return reactor.dodgeCooldown(); }
    public double getDashCooldownFraction() { return reactor.dashCooldownFraction(); }
    public double getDodgeCooldownFraction() { return reactor.dodgeCooldownFraction(); }
    public double getCellCooldown() { return reactor.cellCooldown(); }
}
