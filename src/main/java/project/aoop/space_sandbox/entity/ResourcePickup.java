package project.aoop.space_sandbox.entity;

import project.aoop.space_sandbox.config.UpgradeConfig;

/** A drifting local resource pickup. */
public class ResourcePickup {

    public enum Kind { SCRAP, ALIEN_CORE, HEALTH }

    private final Kind kind;
    private final int amount;
    private final double radius;
    private double x;
    private double y;
    private double vx;
    private double vy;
    private double age;

    public ResourcePickup(Kind kind, int amount, double x, double y, double vx, double vy) {
        this.kind = kind;
        this.amount = amount;
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.radius = switch (kind) {
            case SCRAP -> UpgradeConfig.SCRAP_PICKUP_RADIUS;
            case ALIEN_CORE -> UpgradeConfig.CORE_PICKUP_RADIUS;
            case HEALTH -> UpgradeConfig.HEALTH_PICKUP_RADIUS;
        };
    }

    public void update(double dt) {
        vx *= Math.max(0, 1.0 - dt * UpgradeConfig.PICKUP_DRAG_PER_SECOND);
        vy *= Math.max(0, 1.0 - dt * UpgradeConfig.PICKUP_DRAG_PER_SECOND);
        x += vx * dt;
        y += vy * dt;
        age += dt;
    }

    public boolean isExpired() { return age >= UpgradeConfig.PICKUP_LIFETIME_SECONDS; }
    public Kind getKind() { return kind; }
    public int getAmount() { return amount; }
    public double getRadius() { return radius; }
    public double getX() { return x; }
    public double getY() { return y; }
}
