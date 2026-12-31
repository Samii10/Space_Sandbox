package project.aoop.space_sandbox.config;

/** Tunable ship-upgrade ranks, costs, and effects. Rank zero is the unupgraded value. */
public final class UpgradeConfig {

    private UpgradeConfig() {}

    public enum Branch { ENGINE, DEFENSE, WEAPONS }

    public enum NodeId {
        THRUSTERS, AFTERBURNER, FUEL_CAPACITY, FUEL_EFFICIENCY, DAMPERS,
        HULL_PLATING, ARMOR_LAYER, SHIELD_GENERATOR, REPAIR_NANITES,
        PLASMA_CANNON, FIRE_CONTROL, LASER_LENS, LASER_CAPACITOR, REACTOR_COOLING
    }

    public enum Effect {
        TOP_SPEED, AFTERBURNER, FUEL_CAPACITY, FUEL_EFFICIENCY, DAMPERS, REACTOR_COOLING,
        HULL, ARMOR, SHIELD, HULL_REGEN,
        PLASMA_DAMAGE, FIRE_CONTROL, LASER_DAMAGE, LASER_CAPACITOR
    }

    public static final int CAMPAIGN_GRANT_LEVEL_COUNT = 8;

    // Purchase prices are indexed by rank.
    public static final int[] SCRAP_COSTS = {0, 15, 40, 90, 170, 300, 520, 820};
    public static final int[] CORE_COSTS = {0, 0, 0, 1, 2, 3, 4, 5};

    // Drop values/rates are local to each player's game instance.
    public static final int GRUNT_SCRAP_DROP = 4;
    public static final int WARDEN_SCRAP_DROP = 75;
    public static final int WARDEN_CORE_DROP = 3;
    public static final int DREADNOUGHT_SCRAP_DROP = 100;
    public static final int DREADNOUGHT_CORE_DROP = 4;
    public static final int ANNIHILATOR_SCRAP_DROP = 125;
    public static final int ANNIHILATOR_CORE_DROP = 3;
    public static final double LARGE_ASTEROID_RADIUS = 4.0; // minimum asteroid radius eligible for drops
    public static final int ASTEROID_SCRAP_DROP = 3;

    public static final double PICKUP_TOUCH_RADIUS = 10.0;  // max ship-to-pickup distance for collection
    public static final double PICKUP_POPUP_SECONDS = 1.2;  // resource popup lifetime
    public static final double PICKUP_LIFETIME_SECONDS = 45.0; // time before uncollected resources expire
    public static final double SCRAP_PICKUP_RADIUS = 0.55; // scrap pickup collision/render radius
    public static final double CORE_PICKUP_RADIUS = 0.75; // Alien Core pickup collision/render radius
    public static final double HEALTH_PICKUP_RADIUS = 0.7; // health pickup collision/render radius
    public static final double PICKUP_DRIFT_SPEED_MIN = 1.0; // minimum initial pickup drift
    public static final double PICKUP_DRIFT_SPEED_MAX = 3.0; // maximum initial pickup drift
    public static final double PICKUP_SOURCE_VELOCITY_FACTOR = 0.25; // inherit fraction of source velocity
    public static final double PICKUP_DRAG_PER_SECOND = 0.6; // free-drift slowdown rate

    private static final Definition[] DEFINITIONS = {
            new Definition(NodeId.THRUSTERS, "Thrusters", Branch.ENGINE, 5, null, Effect.TOP_SPEED,
                    "Increases top speed.", null),
            new Definition(NodeId.AFTERBURNER, "Afterburner", Branch.ENGINE, 7, NodeId.THRUSTERS,
                    Effect.AFTERBURNER, "Reduces boost drain and dash/dodge fuel costs.",
                    new double[][]{{1.00}, {0.96}, {0.92}, {0.88}, {0.84}, {0.80}, {0.76}, {0.72}}),
            new Definition(NodeId.REACTOR_COOLING, "Reactor Cooling", Branch.ENGINE, 7,
                    NodeId.AFTERBURNER, Effect.REACTOR_COOLING,
                    "Improves reactor capacity and passive regeneration.",
                    new double[][]{{100}, {103}, {106}, {109}, {112}, {115}, {118}, {121}}),
            new Definition(NodeId.DAMPERS, "Dampers", Branch.ENGINE, 3, NodeId.REACTOR_COOLING,
                    Effect.DAMPERS, "Improves braking and coast-down.",
                    damperValues()),

            new Definition(NodeId.HULL_PLATING, "Hull Plating", Branch.DEFENSE, 5, null, Effect.HULL,
                    "Raises maximum hull.", new double[][]{{100}, {120}, {145}, {175}, {210}, {250}}),
            new Definition(NodeId.ARMOR_LAYER, "Armor Layer", Branch.DEFENSE, 4,
                    NodeId.HULL_PLATING, Effect.ARMOR, "Reduces incoming hull damage.",
                    new double[][]{{1.0}, {0.90}, {0.82}, {0.75}, {0.68}}),
            new Definition(NodeId.SHIELD_GENERATOR, "Shield Generator", Branch.DEFENSE, 4,
                    NodeId.ARMOR_LAYER, Effect.SHIELD, "Adds a recharging shield layer.",
                    new double[][]{{0, 0}, {25, 20}, {50, 24}, {80, 28}, {115, 32}}),
            new Definition(NodeId.REPAIR_NANITES, "Repair Nanites", Branch.DEFENSE, 3,
                    NodeId.SHIELD_GENERATOR, Effect.HULL_REGEN,
                    "Improves hull repair when no enemies are nearby.",
                    new double[][]{{2.0}, {3.0}, {4.0}, {5.0}}),

            new Definition(NodeId.PLASMA_CANNON, "Plasma Cannon", Branch.WEAPONS, 5, null,
                    Effect.PLASMA_DAMAGE, "Increases plasma damage.",
                    new double[][]{{10}, {12}, {14}, {16}, {19}, {22}}),
            new Definition(NodeId.FIRE_CONTROL, "Fire Control", Branch.WEAPONS, 4,
                    NodeId.PLASMA_CANNON, Effect.FIRE_CONTROL, "Reduces fire cooldown.", null),
            new Definition(NodeId.LASER_LENS, "Laser Lens", Branch.WEAPONS, 4,
                    NodeId.FIRE_CONTROL, Effect.LASER_DAMAGE, "Increases laser damage.",
                    new double[][]{{1.0}, {1.2}, {1.4}, {1.6}, {1.8}}, true),
            new Definition(NodeId.LASER_CAPACITOR, "Laser Capacitor", Branch.WEAPONS, 4,
                    NodeId.LASER_LENS, Effect.LASER_CAPACITOR, "Reduces laser charge time.", null, true)
    };

    public static Definition[] definitions() { return DEFINITIONS; }

    // Each row is braking stop time and free-coast stop time by Dampers rank.
    private static double[][] damperValues() {
        return new double[][]{
                {PhysicsConfig.BRAKE_STOP_TIMES[0], PhysicsConfig.COAST_TIME},
                {PhysicsConfig.BRAKE_STOP_TIMES[1], 5.5},
                {PhysicsConfig.BRAKE_STOP_TIMES[2], 5.0},
                {PhysicsConfig.BRAKE_STOP_TIMES[3], 4.5}
        };
    }

    public static Definition definition(NodeId id) {
        for (Definition definition : DEFINITIONS) {
            if (definition.id == id) return definition;
        }
        throw new IllegalArgumentException("Unknown upgrade: " + id);
    }

    public static final class Definition {
        private final NodeId id;
        private final String label;
        private final Branch branch;
        private final int maxRank;
        private final NodeId prerequisite;
        private final Effect effect;
        private final String description;
        private final double[][] valuesByRank;
        private final boolean laserLocked;

        private Definition(NodeId id, String label, Branch branch, int maxRank,
                           NodeId prerequisite, Effect effect, String description,
                           double[][] valuesByRank) {
            this(id, label, branch, maxRank, prerequisite, effect, description, valuesByRank, false);
        }

        private Definition(NodeId id, String label, Branch branch, int maxRank,
                           NodeId prerequisite, Effect effect, String description,
                           double[][] valuesByRank, boolean laserLocked) {
            this.id = id;
            this.label = label;
            this.branch = branch;
            this.maxRank = maxRank;
            this.prerequisite = prerequisite;
            this.effect = effect;
            this.description = description;
            this.valuesByRank = valuesByRank;
            this.laserLocked = laserLocked;
        }

        public NodeId id() { return id; }
        public String label() { return label; }
        public Branch branch() { return branch; }
        public int maxRank() { return maxRank; }
        public NodeId prerequisite() { return prerequisite; }
        public Effect effect() { return effect; }
        public String description() { return description; }
        public boolean laserLocked() { return laserLocked; }
        public double value(int rank, int column) { return valuesByRank[rank][column]; }
    }
}
