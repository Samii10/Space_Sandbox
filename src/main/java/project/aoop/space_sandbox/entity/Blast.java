package project.aoop.space_sandbox.entity;

/** An expanding explosion. Damage is applied once, when it is created (see EnemyService.applyBlast). */
public class Blast {

    public static final double LIFE = 0.5;

    private final double x, y, radius, damage;
    private final boolean enemy;
    private double age;

    public Blast(double x, double y, double radius, double damage, boolean enemy) {
        this.x = x;
        this.y = y;
        this.radius = radius;
        this.damage = damage;
        this.enemy = enemy;
    }

    public void update(double dt) { age += dt; }
    public boolean isDead() { return age >= LIFE; }
    public double getProgress() { return Math.min(1.0, age / LIFE); }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getRadius() { return radius; }
    public double getDamage() { return damage; }
    public boolean isEnemy() { return enemy; }
}
