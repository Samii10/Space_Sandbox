package project.aoop.space_sandbox.service;

/** Local reactor-fuel state shared by boost, space dash, dodge, and fuel cells. */
public final class Reactor {

    public record Tuning(double boostDrain, double regenRate, double regenDelay,
                         double dashCost, double dodgeCost, double cellDropChance) {}

    public record Modifiers(double drain, double regen, double delay, double cost,
                            double capacity, boolean removeOverheatLockout) {
        public static final Modifiers NONE = new Modifiers(1, 1, 1, 1, 1, false);

        public Modifiers(double drain, double regen, double delay, double cost, double capacity) {
            this(drain, regen, delay, cost, capacity, false);
        }

        public static Modifiers of(int afterburnerRank, int reactorCoolingRank, String difficulty) {
            int afterburner = Math.max(0, Math.min(7, afterburnerRank));
            int cooling = Math.max(0, Math.min(7, reactorCoolingRank));
            String mode = difficulty == null ? "HARD" : difficulty.toUpperCase(java.util.Locale.ROOT);
            double costMult = switch (mode) {
                case "EASY" -> 0.6;
                case "MEDIUM" -> 0.8;
                default -> 1.0;
            };
            double regenMult = switch (mode) {
                case "EASY" -> 1.4;
                case "MEDIUM" -> 1.2;
                default -> 1.0;
            };
            return new Modifiers(1 - 0.04 * afterburner,
                    regenMult * (1 + 0.12 * cooling),
                    Math.max(0.5, 1 - 0.06 * cooling),
                    costMult * (1 - 0.03 * afterburner),
                    1 + 0.03 * cooling,
                    "EASY".equals(mode));
        }
    }

    public static final double BASE_CAPACITY = 100;
    public static final double BOOST_MIN_START = 10;
    public static final double LOCKOUT_SECONDS = 2.5;
    public static final double DASH_COOLDOWN = 0.8;
    public static final double DODGE_COOLDOWN = 1.0;
    public static final double RESERVE_DODGE_COOLDOWN = 10;
    public static final double CELL_FUEL = 40;
    public static final double CELL_COOLDOWN = 3;
    public static final int MAX_CELLS = 3;
    public static final double CELL_OVERFLOW_FUEL = 20;

    public enum Result { OK, OK_RESERVE, COOLDOWN, NOT_ENOUGH_FUEL, NO_CELLS }

    private double capacity = BASE_CAPACITY;
    private double fuel = BASE_CAPACITY;
    private double sinceUse = 99;
    private double lockout;
    private double dashCooldown;
    private double dodgeCooldown;
    private double cellCooldown;
    private double reserveCooldown;
    private boolean boosting;
    private int cells;

    public double fuel() { return fuel; }
    public double capacity() { return capacity; }
    public double fraction() { return capacity <= 0 ? 0 : fuel / capacity; }
    public boolean isBoosting() { return boosting; }
    public boolean isLockedOut() { return lockout > 0; }
    public double lockoutRemaining() { return lockout; }
    public int cells() { return cells; }
    public double dodgeCooldown() { return dodgeCooldown; }
    public double dashCooldownFraction() { return dashCooldown / DASH_COOLDOWN; }
    public double dodgeCooldownFraction() { return dodgeCooldown / DODGE_COOLDOWN; }
    public double cellCooldown() { return cellCooldown; }
    public boolean isReserveDodgeReady() { return reserveCooldown <= 0; }

    public void setCapacity(double newCapacity) {
        if (!Double.isFinite(newCapacity) || newCapacity <= 0) {
            throw new IllegalArgumentException("Reactor capacity must be positive and finite");
        }
        double ratio = fraction();
        capacity = newCapacity;
        fuel = Math.min(capacity, ratio * capacity);
    }

    public void refill() { fuel = capacity; }
    public void add(double amount) {
        if (Double.isFinite(amount) && amount > 0) fuel = Math.min(capacity, fuel + amount);
    }

    public void update(double dt, boolean boostHeld, Tuning tuning, Modifiers modifiers) {
        update(dt, boostHeld, tuning, modifiers, 1.0);
    }

    public void update(double dt, boolean boostHeld, Tuning tuning, Modifiers modifiers,
                       double regenRateMultiplier) {
        if (!Double.isFinite(dt) || dt <= 0) return;
        dashCooldown = Math.max(0, dashCooldown - dt);
        dodgeCooldown = Math.max(0, dodgeCooldown - dt);
        cellCooldown = Math.max(0, cellCooldown - dt);
        reserveCooldown = Math.max(0, reserveCooldown - dt);
        lockout = Math.max(0, lockout - dt);
        sinceUse += dt;

        boolean canContinue = boosting || fuel >= BOOST_MIN_START;
        if (boostHeld && lockout <= 0 && canContinue && fuel > 0) {
            boosting = true;
            fuel = Math.max(0, fuel - tuning.boostDrain() * modifiers.drain() * dt);
            sinceUse = 0;
            if (fuel <= 0) {
                boosting = false;
                lockout = modifiers.removeOverheatLockout() ? 0 : LOCKOUT_SECONDS;
            }
            return;
        }

        boosting = false;
        if (!boostHeld && sinceUse >= tuning.regenDelay() * modifiers.delay()
                && fuel < capacity) {
            fuel = Math.min(capacity, fuel + tuning.regenRate() * modifiers.regen()
                    * Math.max(0, regenRateMultiplier) * dt);
        }
    }

    public Result tryDash(Tuning tuning, Modifiers modifiers) {
        if (dashCooldown > 0) return Result.COOLDOWN;
        double cost = tuning.dashCost() * modifiers.cost();
        if (fuel + 1e-9 < cost) return Result.NOT_ENOUGH_FUEL;
        fuel = Math.max(0, fuel - cost);
        dashCooldown = DASH_COOLDOWN;
        sinceUse = 0;
        return Result.OK;
    }

    public Result tryDodge(Tuning tuning, Modifiers modifiers) {
        if (dodgeCooldown > 0) return Result.COOLDOWN;
        double cost = tuning.dodgeCost() * modifiers.cost();
        dodgeCooldown = DODGE_COOLDOWN;
        if (fuel + 1e-9 >= cost) {
            fuel = Math.max(0, fuel - cost);
            sinceUse = 0;
            return Result.OK;
        }
        if (reserveCooldown <= 0) {
            reserveCooldown = RESERVE_DODGE_COOLDOWN;
            return Result.OK_RESERVE;
        }
        dodgeCooldown = 0;
        return Result.NOT_ENOUGH_FUEL;
    }

    public Result useCell() {
        if (cells <= 0) return Result.NO_CELLS;
        if (cellCooldown > 0) return Result.COOLDOWN;
        cells--;
        cellCooldown = CELL_COOLDOWN;
        add(CELL_FUEL);
        lockout = 0;
        return Result.OK;
    }

    public void pickUpCell() {
        if (cells < MAX_CELLS) cells++;
        else add(CELL_OVERFLOW_FUEL);
    }

    public void pickUpCells(int count) {
        for (int i = 0; i < Math.max(0, count); i++) pickUpCell();
    }

    public void reset() {
        fuel = capacity;
        sinceUse = 99;
        lockout = dashCooldown = dodgeCooldown = cellCooldown = reserveCooldown = 0;
        boosting = false;
        cells = 0;
    }
}