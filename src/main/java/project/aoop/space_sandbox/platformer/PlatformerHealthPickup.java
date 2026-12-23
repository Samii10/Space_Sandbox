package project.aoop.space_sandbox.platformer;

/** Health dropped by a defeated surface enemy. */
public final class PlatformerHealthPickup {

    private static final double LIFETIME_SECONDS = 45.0;

    private final double x;
    private final double y;
    private final int amount;
    private double age;

    public PlatformerHealthPickup(double x, double y, int amount) {
        if (amount <= 0) throw new IllegalArgumentException("Health amount must be positive");
        this.x = x;
        this.y = y;
        this.amount = amount;
    }

    public void update(double dt) { age += dt; }
    public boolean isExpired() { return age >= LIFETIME_SECONDS; }
    public double getX() { return x; }
    public double getY() { return y; }
    public int getAmount() { return amount; }
    public double getAge() { return age; }
}
