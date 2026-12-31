package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Service;
import project.aoop.space_sandbox.config.PhysicsConfig;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class LevelService {

    public static final int MAX_LEVEL   = 8;   // level 8 = boss battle at Earth
    public static final int LASER_LEVEL = 4;   // Jupiter Warden reward
    private int level = 1;
    private int highestUnlockedLevel = 1;
    private boolean jupiterRouteUnlocked;
    private final PlayerProfile profile;

    @Autowired
    public LevelService(PlayerProfile profile) {
        this.profile = profile;
    }

    public LevelService() {
        this(new PlayerProfile());
    }

    // Campaign order: Venus > Mercury > Mars > Jupiter > Saturn > Uranus > Neptune > Earth
    // Safe planets: Mercury and Earth before the final boss
    // Enemy planets: Venus, Mars, Jupiter, Saturn, Uranus, Neptune, and final Earth
    public int getPlanetLevel(String name) {
        return switch (name) {
            case "Earth"   -> MAX_LEVEL;
            case "Moon"    -> 0;
            case "Venus"   -> 1;
            case "Mercury" -> 2;
            case "Mars"    -> 3;
            case "Jupiter" -> 4;
            case "Saturn"  -> 5;
            case "Uranus"  -> 6;
            case "Neptune" -> 7;
            default        -> 0;
        };
    }

    // Safe = no enemies, just land and collect
    public boolean isSafePlanet(String name) {
        return switch (name) {
            case "Earth"          -> level < MAX_LEVEL;   // boss arena on the last level
            case "Moon", "Mercury" -> true;
            default               -> false;
        };
    }

    public boolean isBossLevel() { return level >= MAX_LEVEL; }

    // ── Planet access ─────────────────────────────────────────────────────
    public boolean isGravityActive(String name) { return getPlanetLevel(name) == level; }
    public boolean isAccessible(String name)    { return getPlanetLevel(name) <= highestUnlockedLevel; }
    public boolean isMastered(String name)      { return getPlanetLevel(name) < level;  }
    public boolean isLocked(String name)        { return !isAccessible(name); }
    public boolean canLandOnPlanet(String name, boolean hasEnemiesAtPlanet) {
        return isAccessible(name) && !hasEnemiesAtPlanet;
    }

    // Ship-stat compatibility accessors are fixed to rank zero; level only gates purchases.
    public double getSpeedLimit() { return getSpeedLimitForRank(0); }
    public double getDamageMultiplier() { return 1.0; }

    public double getSpeedLimitForRank(int rank) { return PhysicsConfig.SPEED_LIMITS[index(rank, PhysicsConfig.SPEED_LIMITS.length)]; }
    /** Campaign-scaled speed reference for hostile projectile/asteroid tuning only. */
    public double getEnemySpeedReference() {
        return PhysicsConfig.SPEED_LIMITS[index(level - 1, PhysicsConfig.SPEED_LIMITS.length)];
    }
    public double getThrustPowerForRank(int rank) { return PhysicsConfig.THRUST_POWERS[index(rank, PhysicsConfig.THRUST_POWERS.length)]; }
    public double getBrakeStopTimeForRank(int rank) { return PhysicsConfig.BRAKE_STOP_TIMES[index(rank, PhysicsConfig.BRAKE_STOP_TIMES.length)]; }
    public double getFireRateForRank(int rank) { return PhysicsConfig.FIRE_RATES[index(rank, PhysicsConfig.FIRE_RATES.length)]; }
    public double getLaserChargeTimeForRank(int rank) { return PhysicsConfig.CHARGE_TIMES[index(rank, PhysicsConfig.CHARGE_TIMES.length)]; }

    private static int index(int rank, int length) {
        return Math.max(0, Math.min(rank, length - 1));
    }

    public String getTargetPlanet() {
        return switch (level) {
            case 1 -> "Venus";
            case 2 -> "Mercury";
            case 3 -> "Mars";
            case 4 -> "Jupiter";
            case 5 -> "Saturn";
            case 6 -> "Uranus";
            case 7 -> "Neptune";
            default -> "Earth";   // level 8: back home for the boss
        };
    }

    private String describe() {
        String target = getTargetPlanet();
        if (level >= MAX_LEVEL) return "BOSS BATTLE";
        return isSafePlanet(target) ? "SAFE" : "ENEMIES";
    }

    public void levelUp() {
        if (level < 8) {
            level++;
            highestUnlockedLevel = Math.max(highestUnlockedLevel, level);
            System.out.println("★ LEVEL " + level
                    + " — target: " + getTargetPlanet()
                    + " | speed: " + getSpeedLimit() + " u/s"
                    + " | " + describe());
        }
    }

    public void levelDown() {
        if (level > 1) {
            level--;
            System.out.println("★ LEVEL " + level
                    + " — target: " + getTargetPlanet()
                    + " | speed: " + getSpeedLimit() + " u/s");
        }
    }

    public void unlockJupiterRoute() {
        jupiterRouteUnlocked = true;
    }

    public boolean hasJupiterRouteUnlocked() { return jupiterRouteUnlocked; }

    public void setLaserUnlocked(boolean unlocked) {
        profile.setLaserUnlocked(unlocked);
    }

    public void resetProgression() {
        level = 1;
        highestUnlockedLevel = 1;
        jupiterRouteUnlocked = false;
        profile.setLaserUnlocked(false);
    }

    // The Warden's laser is earned by defeating the Jupiter boss; its emitter appears at level 5.
    public boolean hasLaser()        { return profile.isLaserUnlocked(); }
    public int     getLevel()        { return level; }
}