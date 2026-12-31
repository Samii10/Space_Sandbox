package project.aoop.space_sandbox.config;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class PhysicsConfig {

    public record PlatformerPlanetDifficulty(
            String planetName,
            int enemyHealth,
            int laserDamage,
            double shootingCooldownSeconds,
            double detectionRange) {
    }

    public enum PlatformerEnemyPersonality {
        AGGRESSIVE, CAUTIOUS, GUARD
    }

    public record PlatformerEnemyPersonalityProfile(
            PlatformerEnemyPersonality personality,
            double preferredMinimumRange,
            double preferredMaximumRange,
            double approachSpeedMultiplier,
            double retreatSpeedMultiplier,
            double strafeChance,
            double jumpDodgeChance,
            double aimJitter,
            double cooldownVariation) {
    }

    // ── Platformer ────────────────────────────────────────────────────
    public static final double PLATFORMER_FIXED_STEP = 1.0 / 120.0;
    public static final double PLATFORMER_ACCEL = 1800.0;
    public static final double PLATFORMER_DECEL = 2200.0;
    public static final double PLATFORMER_AIR_CONTROL = 0.55;
    public static final double PLATFORMER_MAX_SPEED = 260.0;
    public static final double PLATFORMER_CROUCH_MAX_SPEED = 110.0;
    public static final double PLATFORMER_JUMP_SPEED = 520.0;
    public static final double PLATFORMER_RISING_GRAVITY = 1450.0;
    public static final double PLATFORMER_FALLING_GRAVITY = 2100.0;
    public static final double PLATFORMER_MAX_FALL_SPEED = 900.0;
    public static final double PLATFORMER_COYOTE_TIME = 0.10;
    public static final double PLATFORMER_JUMP_BUFFER = 0.10;
    public static final double PLATFORMER_CUT_JUMP_MULTIPLIER = 0.45;
    public static final double PLATFORMER_APEX_VELOCITY = 90.0;
    public static final double PLATFORMER_APEX_GRAVITY_MULT = 0.62;
    public static final double PLATFORMER_CORNER_CORRECTION = 9.0;
    public static final double PLATFORMER_DASH_SPEED = 560.0;
    public static final double PLATFORMER_DASH_TIME = 0.17;
    public static final double PLATFORMER_DASH_COOLDOWN = 0.55;
    public static final double PLATFORMER_HURT_STUN = 0.16;
    public static final double PLATFORMER_HURT_KNOCKBACK_X = 240.0;
    public static final double PLATFORMER_HURT_KNOCKBACK_Y = 200.0;
    public static final double PLATFORMER_CHECKPOINT_SPACING = 6000.0;
    public static final int PLATFORMER_PIT_DAMAGE = 12;
    public static final double PLATFORMER_DEATH_SECONDS = 1.3;
    public static final double PLATFORMER_RESPAWN_INVINCIBILITY = 1.6;
    public static final double PLATFORMER_WINDOW_MARGIN = 900.0;
    public static final int PLATFORMER_ENEMY_SQUAD_SIZE = 4;
    public static final double PLATFORMER_PROJECTILE_COOLDOWN = 0.35;
    public static final double PLATFORMER_PROJECTILE_SPEED = 520.0;
    public static final double PLATFORMER_LASER_SPEED = 700.0;
    public static final double PLATFORMER_LASER_RADIUS = 4.0;
    public static final int PLATFORMER_LASER_DAMAGE = 10;
    public static final int PLATFORMER_LASER_POOL_SIZE = 16;
    public static final int PLATFORMER_ENEMY_MAX_HEALTH = 30;
    public static final int PLATFORMER_ENEMY_DAMAGE = 10;
    public static final double PLATFORMER_ENEMY_SHOOT_COOLDOWN = 1.5;
    public static final double PLATFORMER_ENEMY_DETECTION_RANGE = 420.0;
    public static final double PLATFORMER_ENEMY_PATROL_SPEED = 55.0;
    public static final double PLATFORMER_ENEMY_RUN_SPEED = 180.0;
    public static final double PLATFORMER_ENEMY_SHOOTING_RANGE = 300.0;
    public static final double PLATFORMER_ENEMY_MEMORY_SECONDS = 3.0;
    public static final double PLATFORMER_ENEMY_JUMP_FORCE = 520.0;
    public static final double PLATFORMER_ENEMY_MAX_JUMP_HEIGHT = 90.0;
    public static final double PLATFORMER_ENEMY_MAX_JUMP_DISTANCE = 120.0;
    public static final double PLATFORMER_ENEMY_JUMP_COOLDOWN_SECONDS = 1.0;
    public static final double PLATFORMER_ENEMY_JUMP_OBSTACLE_CHECK_DISTANCE = 24.0;
    public static final double PLATFORMER_ENEMY_REACTION_DELAY_MIN = 0.3;
    public static final double PLATFORMER_ENEMY_REACTION_DELAY_MAX = 0.5;
    public static final double PLATFORMER_ENEMY_DODGE_INTERVAL_MIN = 1.0;
    public static final double PLATFORMER_ENEMY_DODGE_INTERVAL_MAX = 2.0;
    public static final double PLATFORMER_ENEMY_DODGE_DURATION_MIN = 0.25;
    public static final double PLATFORMER_ENEMY_DODGE_DURATION_MAX = 0.45;
    public static final double PLATFORMER_ENEMY_DODGE_STRAFE_SPEED = 90.0;
    public static final double PLATFORMER_ENEMY_SEPARATION_DISTANCE = 44.0;
    public static final double PLATFORMER_ENEMY_SEPARATION_SPEED = 55.0;
    public static final double PLATFORMER_ENEMY_HORIZONTAL_ACCELERATION = 600.0;
    public static final double PLATFORMER_ENEMY_HORIZONTAL_DECELERATION = 900.0;
    public static final double PLATFORMER_ENEMY_TURN_HYSTERESIS = 24.0;
    public static final double PLATFORMER_ENEMY_ACTIVATION_RAMP_SECONDS = 0.25;
    public static final double PLATFORMER_ENEMY_ANIMATION_MIN_STATE_SECONDS = 0.10;
    public static final double PLATFORMER_ENEMY_ANIMATION_BLEND_SECONDS = 0.08;
    public static final double PLATFORMER_ENEMY_SHOOT_ANIMATION_SECONDS = 0.34;
    public static final double PLATFORMER_ENEMY_SHOOT_FIRE_FRAME_SECONDS = 0.12;
    public static final double PLATFORMER_ENEMY_SHOOT_RECOIL_PIXELS = 1.2;
    public static final double PLATFORMER_ENEMY_HIT_ANIMATION_SECONDS = 0.18;
    public static final double PLATFORMER_ENEMY_LAND_ANIMATION_SECONDS = 0.14;
    public static final double PLATFORMER_ENEMY_RUN_ANIMATION_THRESHOLD =
            PLATFORMER_ENEMY_RUN_SPEED * 0.65;
    public static final double PLATFORMER_ENEMY_GAIT_CYCLE_DISTANCE = 56.0;
    public static final double PLATFORMER_ENEMY_MUZZLE_OFFSET_X = 14.0;
    public static final double PLATFORMER_ENEMY_MUZZLE_OFFSET_Y = 24.0;
    public static final boolean DEBUG_DRAW = false;
    public static final double PLATFORMER_ENEMY_AI_INTERVAL_SECONDS = 0.1;
    public static final Map<PlatformerEnemyPersonality,
            PlatformerEnemyPersonalityProfile> PLATFORMER_ENEMY_PERSONALITIES =
            Map.of(
                    PlatformerEnemyPersonality.AGGRESSIVE,
                    new PlatformerEnemyPersonalityProfile(
                            PlatformerEnemyPersonality.AGGRESSIVE,
                            100, 210, 1.0, 0.85, 0.16, 0.20, 12, 0.10),
                    PlatformerEnemyPersonality.CAUTIOUS,
                    new PlatformerEnemyPersonalityProfile(
                            PlatformerEnemyPersonality.CAUTIOUS,
                            210, 280, 0.65, 1.0, 0.24, 0.10, 20, 0.12),
                    PlatformerEnemyPersonality.GUARD,
                    new PlatformerEnemyPersonalityProfile(
                            PlatformerEnemyPersonality.GUARD,
                            150, 270, 0.25, 0.75, 0.08, 0.04, 8, 0.06));
    public static final List<PlatformerEnemyPersonality>
            PLATFORMER_ENEMY_PERSONALITY_MIX = List.of(
                    PlatformerEnemyPersonality.AGGRESSIVE,
                    PlatformerEnemyPersonality.CAUTIOUS,
                    PlatformerEnemyPersonality.GUARD,
                    PlatformerEnemyPersonality.AGGRESSIVE,
                    PlatformerEnemyPersonality.CAUTIOUS,
                    PlatformerEnemyPersonality.GUARD,
                    PlatformerEnemyPersonality.AGGRESSIVE,
                    PlatformerEnemyPersonality.GUARD);
    public static final double PLATFORMER_ENEMY_WIDTH = 30.0;
    public static final double PLATFORMER_ENEMY_HEIGHT = 46.0;
    public static final double PLATFORMER_ENEMY_MIN_PATROL_SPAN =
            2.0 * PLATFORMER_ENEMY_WIDTH;
    public static final double PLATFORMER_ENEMY_MIN_PLATFORM_WIDTH =
            PLATFORMER_ENEMY_WIDTH + PLATFORMER_ENEMY_MIN_PATROL_SPAN;
    public static final double PLATFORMER_ENEMY_SPAWN_OFFSET = 4.0;
    public static final double PLATFORMER_ENEMY_TURN_PAUSE_SECONDS = 0.35;
    public static final double PLATFORMER_ENEMY_WALL_CHECK_DISTANCE = 5.0;
    public static final double PLATFORMER_ENEMY_GROUND_CHECK_OFFSET = 5.0;
    public static final double PLATFORMER_ENEMY_GROUND_CHECK_DEPTH = 24.0;
    public static final double PLATFORMER_ENEMY_STUCK_SECONDS = 1.0;
    public static final double PLATFORMER_ENEMY_STUCK_MIN_PROGRESS = 3.0;
    public static final double PLATFORMER_ENEMY_STUCK_RECOVERY_SECONDS = 0.35;
    public static final double PLATFORMER_ENEMY_DEATH_EFFECT_SECONDS = 0.55;
    public static final int PLATFORMER_ENEMY_COUNT_PER_LEVEL = 100;
    public static final double PLATFORMER_ENEMY_MIN_SPAWN_SPACING = 700.0;
    public static final double PLATFORMER_ENEMY_START_SAFE_RADIUS = 700.0;
    public static final double PLATFORMER_ENEMY_PATROL_HALF_RANGE = 140.0;
    public static final double PLATFORMER_ENEMY_ACTIVE_MARGIN = 320.0;
    public static final double PLATFORMER_ENEMY_ACTIVE_EXIT_MARGIN = 420.0;
    public static final double HEALTH_REGEN_SAFE_RANGE = 100.0;
    public static final double PLATFORMER_HEALTH_REGEN_RATE = 1.0;
    // Difficulty table detection ranges are multiples of this many level coordinates.
    public static final double PLATFORMER_ENEMY_DETECTION_RANGE_UNIT_SCALE = 100.0;
    public static final List<PlatformerPlanetDifficulty>
            PLATFORMER_PLANET_JOURNEY = List.of(
                    new PlatformerPlanetDifficulty("Neptune", 20, 5, 2.2, 6),
                    new PlatformerPlanetDifficulty("Uranus", 25, 6, 2.0, 6.5),
                    new PlatformerPlanetDifficulty("Saturn", 30, 7, 1.8, 7),
                    new PlatformerPlanetDifficulty("Jupiter", 35, 8, 1.6, 8),
                    new PlatformerPlanetDifficulty("Mars", 40, 10, 1.4, 9),
                    new PlatformerPlanetDifficulty("Venus", 45, 11, 1.2, 10),
                    new PlatformerPlanetDifficulty("Mercury", 50, 13, 1.0, 11),
                    new PlatformerPlanetDifficulty("Earth", 60, 15, 0.8, 12));
    public static final Map<String, PlatformerPlanetDifficulty>
            PLATFORMER_PLANET_DIFFICULTY =
                    PLATFORMER_PLANET_JOURNEY.stream().collect(
                            Collectors.toUnmodifiableMap(
                                    PlatformerPlanetDifficulty::planetName,
                                    difficulty -> difficulty));

    public static PlatformerPlanetDifficulty
    platformerDifficultyForPlanet(String planetName) {
        PlatformerPlanetDifficulty difficulty =
                PLATFORMER_PLANET_DIFFICULTY.get(planetName);
        if (difficulty == null) {
            throw new IllegalArgumentException(
                    "No platformer difficulty configured for " + planetName);
        }
        return difficulty;
    }

    public static int platformerEnemyCountForPlanet(String planetName) {
        return "Mercury".equalsIgnoreCase(planetName)
                ? 0 : PLATFORMER_ENEMY_COUNT_PER_LEVEL;
    }
    public static final double PLATFORMER_JETPACK_THRUST = 200.0;
    public static final double PLATFORMER_JETPACK_MAX_RISE_SPEED = 620.0;
    public static final double PLATFORMER_GUN_MUZZLE_OFFSET = 36.0;
    public static final double PLATFORMER_MAX_JUMP_HEIGHT =
            (PLATFORMER_JUMP_SPEED * PLATFORMER_JUMP_SPEED)
                    / (2.0 * PLATFORMER_RISING_GRAVITY);
    public static final double PLATFORMER_MAX_JUMP_DISTANCE =
            PLATFORMER_MAX_SPEED
                    * (PLATFORMER_JUMP_SPEED / PLATFORMER_RISING_GRAVITY
                    + Math.sqrt((2.0 * PLATFORMER_JUMP_SPEED * PLATFORMER_JUMP_SPEED
                    / PLATFORMER_RISING_GRAVITY) / PLATFORMER_FALLING_GRAVITY));
    public static final double PLATFORMER_MAX_STEP_UP = 48.0;
    public static final double TARGET_LEVEL_TIME_SECONDS = 450.0;
    public static final double PLAYER_RUN_SPEED = PLATFORMER_MAX_SPEED;
    public static final double LEVEL_LENGTH_JUMP_FACTOR = 1.10;
    public static final double LEVEL_LENGTH =
            PLAYER_RUN_SPEED * TARGET_LEVEL_TIME_SECONDS * LEVEL_LENGTH_JUMP_FACTOR;
    public static double platformerLevelLengthForPlanet(String planetName) {
        double targetSeconds = switch (planetName) {
            case "Venus" -> 240.0;
            case "Mercury" -> 180.0;
            default -> TARGET_LEVEL_TIME_SECONDS;
        };
        return PLAYER_RUN_SPEED * targetSeconds * LEVEL_LENGTH_JUMP_FACTOR;
    }
    public static final double PLATFORMER_LEVEL_HEIGHT = 720.0;
    public static final double PLATFORMER_PIT_RESET_MARGIN = 200.0;
    public static final double GATE_REARM_DISTANCE = 50.0;
    public static final double PLANET_GATE_OFFSET = 5.0;
    public static final double PLANET_GATE_COLLISION_RADIUS = 3.0;
    public static final double PLANET_GATE_INTERACTION_RADIUS = 12.0;
    public static final double PLANET_GATE_NUDGE_MARGIN = 10.0;
    public static final double PLATFORMER_VIEWPORT_WIDTH = 1280.0;
    public static final double PLATFORMER_VIEWPORT_HEIGHT = 720.0;
    public static final double PLATFORMER_PLAYER_WIDTH = 28.0;
    public static final double PLATFORMER_PLAYER_HEIGHT = 44.0;
    public static final double PLATFORMER_CROUCH_HEIGHT = 28.0;
    public static final int PLATFORMER_PLAYER_MAX_HEALTH = 100;
    public static final double PLATFORMER_PLAYER_INVINCIBILITY_SECONDS = 1.0;
    public static final double PLATFORMER_PLAYER_FLASH_INTERVAL = 0.10;
    public static final double PLATFORMER_START_X = 80.0;
    public static final double PLATFORMER_START_Y = 540.0;
    public static final double TERRAIN_BOTTOM_EXTENSION = 800.0;
    public static final double CACHE_TILE_WIDTH = 512.0;
    public static final double CULL_MARGIN = 128.0;

    // ── Gravity ──────────────────────────────────────────────────────────
    public static final double G                  = 0.1;
    public static final double ORBIT_ASSIST_RATE  = 3.0;  // was 2.0 — snaps to orbit faster
    public static final double RADIAL_DAMPEN_RATE = 0.85; // was 0.2 — stops outward drift fast
    public static final double LOCKED_GRAVITY_MULT = 18.0;

    // ── Ship ─────────────────────────────────────────────────────────────
    public static final double SHIP_THRUST        = 5.6;
    // ── Mouse aiming and strafing ────────────────────────────────────────
    public static final double  TURN_RATE              = 8.0;    // rad/s the ship swings toward the mouse (0 = instant)
    public static final double  STRAFE_POWER           = 0.85;   // A / D acceleration compared with W
    public static final double  REVERSE_POWER          = 0.60;   // S acceleration compared with W
    public static final boolean MOVE_RELATIVE_TO_SHIP = true;    // false: WASD = up / left / down / right on screen

    // ── Movement: W builds speed, letting go coasts down ─────────────────
    public static final double ACCEL_TIME        = 3.0;   // seconds to reach top speed from a standstill
    public static final double COAST_TIME        = 6.0;   // seconds to coast from top speed to a stop

    // ── Boost and evasive drift ─────────────────────────────────────────
    public static final double BOOST_FACTOR = 1.5; // unupgraded boost top-speed multiplier
    public static final double BOOST_ACCEL_MULT = 2.5; // acceleration multiplier while boosting
    public static final double BOOST_BLEED_TIME = 2.5; // seconds to bleed boost-only excess speed
    public static final double EVASIVE_DODGE_LOOKAHEAD = 1.25; // time window for dodge prediction
    public static final double EVASIVE_DODGE_CLEARANCE = 4.5; // extra dodge clearance around the ship
    public static final double EVASIVE_LASER_WARNING = 1.5; // dodge warning window before enemy lasers
    public static final double SPACE_DASH_DURATION = 0.25;
    public static final double SPACE_DASH_IMPULSE_FRACTION = 0.60;

    // ── Evasive drift ────────────────────────────────────────────────────
    public static final double EVASIVE_DRIFT_DURATION = 0.28;
    public static final double EVASIVE_DRIFT_SPEED = 24.0; // world units per second

    // ── Venus opening encounter ──────────────────────────────────────────
    public static final double VENUS_GRUNT_HEALTH_MULTIPLIER = 0.75; // soften the first enemy wave
    public static final double VENUS_GRUNT_DAMAGE_MULTIPLIER = 0.65; // reduce first-level plasma damage
    public static final double VENUS_ENEMY_SURFACE_CLEARANCE_MIN = 15.0; // closest opening grunt hull clearance from Venus
    public static final double VENUS_ENEMY_SURFACE_CLEARANCE_MAX = 20.0; // farthest opening grunt hull clearance from Venus
    public static final double VENUS_ENEMY_PREFERRED_MIN = 4.0; // avoid crowding the player
    public static final double VENUS_ENEMY_PREFERRED_MAX = 9.0; // close enough to keep opening combat active

    // ── Annihilator shields ──────────────────────────────────────────────
    public static final double ENEMY_SHIELD_TURN_RATE = 2.4; // radians per second the shield sectors track the player
    public static final int ENEMY_SHIELD_PIECES = 10;        // visible pieces in each Annihilator shield sector
    public static final double ENEMY_INDICATOR_RANGE = 100.0; // distance for automatic combat camera zoom
    public static final double FINAL_BATTLE_ARENA_RADIUS = 220.0; // Earth-centered radius players and enemies cannot cross
    public static final double FINAL_BATTLE_ARENA_MARGIN = 0.25; // inset to avoid collision-edge and rounding escapes

    // Rank-indexed values. Rank zero preserves the former level-one ship values.
    public static final double[] SPEED_LIMITS = {
            15.0, 20.0, 25.0, 50.0, 60.0, 70.0, 90.0, 100.0
    };
    public static final double[] THRUST_POWERS = {
            SHIP_THRUST, SHIP_THRUST, SHIP_THRUST, SHIP_THRUST,
            SHIP_THRUST, SHIP_THRUST, SHIP_THRUST, SHIP_THRUST
    };

    // ── Camera ───────────────────────────────────────────────────────────
    public static final double CAMERA_BASE_ZOOM   = 50.0; // initial zoom used as the 1.0x HUD reference
    public static final double CAMERA_LOCK_ZOOM   = 25.0; // 0.5x zoom for nearby combat and the asteroid belt
    public static final double CAMERA_MIN_ZOOM    = 10.0; // smallest manual zoom
    public static final double CAMERA_MAX_ZOOM    = 200.0; // largest manual zoom
    public static final double CAMERA_ZOOM_SMOOTH = 8.0; // interpolation rate for wheel and automatic zoom changes

    // ── Sun ──────────────────────────────────────────────────────────────
    public static final double SUN_MASS           = 50000;
    public static final double SUN_RADIUS         = 60.0;
    public static final double SUN_GRAVITY_RADIUS = 140.0;
    public static final double SUN_X              = 0.0;
    public static final double SUN_Y              = 0.0;

    // ── Moon (orbits Earth, not Sun) ─────────────────────────────────────
    public static final double MOON_MASS           = 25;
    public static final double MOON_RADIUS         = 8.0;
    public static final double MOON_ORBIT_RADIUS   = 35.0;  // distance from Earth
    public static final double MOON_PERIOD         = 800;   // seconds per orbit around Earth
    public static final double MOON_GRAVITY_RADIUS = 20.0;
    public static final double MOON_START_ANGLE    = 0.8;

// Remove old Moon semi-major/minor — replaced by MOON_ORBIT_RADIUS

    // ── Earth ────────────────────────────────────────────────────────────
    public static final double EARTH_MASS           = 125;
    public static final double EARTH_RADIUS         = 20.0;
    public static final double EARTH_SEMI_MAJOR     = 500.0;
    public static final double EARTH_SEMI_MINOR     = 499.0;
    public static final double EARTH_PERIOD         = 2000;
    public static final double EARTH_GRAVITY_RADIUS = 50.0;
    public static final double EARTH_START_ANGLE    = 1.57;  // bottom of orbit (0, 499)

    // ── Mercury ──────────────────────────────────────────────────────────
    public static final double MERCURY_MASS           = 25;
    public static final double MERCURY_RADIUS         = 10.0;
    public static final double MERCURY_SEMI_MAJOR     = 200.0;
    public static final double MERCURY_SEMI_MINOR     = 196.0;
    public static final double MERCURY_PERIOD         = 600;
    public static final double MERCURY_GRAVITY_RADIUS = 25.0;
    public static final double MERCURY_START_ANGLE    = 0.5;

    // ── Venus ────────────────────────────────────────────────────────────
    public static final double VENUS_MASS           = 65;
    public static final double VENUS_RADIUS         = 18.0;
    public static final double VENUS_SEMI_MAJOR     = 350.0;
    public static final double VENUS_SEMI_MINOR     = 350.0;
    public static final double VENUS_PERIOD         = 1200;
    public static final double VENUS_GRAVITY_RADIUS = 40.0;
    public static final double VENUS_START_ANGLE    = 2.1;

    // ── Mars ─────────────────────────────────────────────────────────────
    public static final double MARS_MASS           = 45;
    public static final double MARS_RADIUS         = 13.0;
    public static final double MARS_SEMI_MAJOR     = 750.0;
    public static final double MARS_SEMI_MINOR     = 743.0;
    public static final double MARS_PERIOD         = 3800;
    public static final double MARS_GRAVITY_RADIUS = 35.0;
    public static final double MARS_START_ANGLE    = 1.2;

    // ── Jupiter ──────────────────────────────────────────────────────────
    public static final double JUPITER_MASS           = 1000;
    public static final double JUPITER_RADIUS         = 40.0;
    public static final double JUPITER_SEMI_MAJOR     = 2000.0;
    public static final double JUPITER_SEMI_MINOR     = 1997.0;
    public static final double JUPITER_PERIOD         = 12000;
    public static final double JUPITER_GRAVITY_RADIUS = 100.0;
    public static final double JUPITER_START_ANGLE    = 3.8;

    // Start at Venus's gate for the opening encounter.
    public static final double SHIP_START_X =
            VENUS_SEMI_MAJOR * Math.cos(VENUS_START_ANGLE)
                    + VENUS_RADIUS + PLANET_GATE_OFFSET;
    public static final double SHIP_START_Y =
            VENUS_SEMI_MINOR * Math.sin(VENUS_START_ANGLE);
    public static final double SHIP_START_VX = 0;
    public static final double SHIP_START_VY = 0;

    // ── Saturn ───────────────────────────────────────────────────────────
    public static final double SATURN_MASS           = 500;
    public static final double SATURN_RADIUS         = 32.0;
    public static final double SATURN_SEMI_MAJOR     = 3500.0;
    public static final double SATURN_SEMI_MINOR     = 3494.0;
    public static final double SATURN_PERIOD         = 24000;
    public static final double SATURN_GRAVITY_RADIUS = 80.0;
    public static final double SATURN_START_ANGLE    = 0.5;

    // ── Uranus ───────────────────────────────────────────────────────────
    public static final double URANUS_MASS           = 350;
    public static final double URANUS_RADIUS         = 26.0;
    public static final double URANUS_SEMI_MAJOR     = 5000.0;
    public static final double URANUS_SEMI_MINOR     = 4994.0;
    public static final double URANUS_PERIOD         = 48000;
    public static final double URANUS_GRAVITY_RADIUS = 70.0;
    public static final double URANUS_START_ANGLE    = 2.9;

    // ── Neptune ──────────────────────────────────────────────────────────
    public static final double NEPTUNE_MASS           = 350;
    public static final double NEPTUNE_RADIUS         = 25.0;
    public static final double NEPTUNE_SEMI_MAJOR     = 6500.0;
    public static final double NEPTUNE_SEMI_MINOR     = 6494.0;
    public static final double NEPTUNE_PERIOD         = 96000;
    public static final double NEPTUNE_GRAVITY_RADIUS = 70.0;
    public static final double NEPTUNE_START_ANGLE    = 5.1;

    // ── Fire cooldown per Fire Control rank (seconds between shots) ──────
    public static final double[] FIRE_RATES = {
            0.32,  // Rank 0: former level-one value
            0.32, 0.26, 0.20, 0.16, 0.12, 0.10, 0.08
    };

    public static final double[] BRAKE_STOP_TIMES = {
            4.0,   // Rank 0: former level-one value
            3.5, 3.0, 2.5, 2.0, 1.6, 1.3, 1.0
    };

    // ── Weapon values by Laser Capacitor rank ─────────────────────────────
    // Capacitor upgrades reduce the charge time of the Warden's laser.
    public static final double[] CHARGE_TIMES   = {1.8, 1.6, 1.4, 1.2, 1.0, 0.85, 0.7, 0.6};

}