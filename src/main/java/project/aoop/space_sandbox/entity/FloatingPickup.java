package project.aoop.space_sandbox.entity;

public final class FloatingPickup {
    public record Snapshot(String id, double x, double y, double vx, double vy,
                           double age) {}

    private final String id;
    private double x;
    private double y;
    private double vx;
    private double vy;
    private double age;

    public FloatingPickup(String id, double x, double y, double vx, double vy) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
    }

    public void update(double dt) {
        age += dt;
        double drag = Math.pow(0.30, dt);
        vx *= drag;
        vy *= drag;
        x += vx * dt;
        y += vy * dt;
    }

    public double bob() { return Math.sin(age * 2.2) * 4.0; }
    public double spin() { return age * 1.4; }
    public String id() { return id; }
    public double x() { return x; }
    public double y() { return y; }
    public double vx() { return vx; }
    public double vy() { return vy; }
    public double age() { return age; }
    public void setPosition(double x, double y) { this.x = x; this.y = y; }
    public Snapshot snapshot() { return new Snapshot(id, x, y, vx, vy, age); }

    public static FloatingPickup restore(Snapshot snapshot) {
        FloatingPickup pickup = new FloatingPickup(snapshot.id(), snapshot.x(),
                snapshot.y(), snapshot.vx(), snapshot.vy());
        pickup.age = Math.max(0, snapshot.age());
        return pickup;
    }
}