package project.aoop.space_sandbox.platformer;

/**
 * Surface relay that must be destroyed before the courier can take off.
 */
public final class PlatformerRelay {

    public static final double WIDTH = 90;
    public static final double HEIGHT = 150;
    public static final int MAX_HEALTH = 100;

    private final double x;
    private final double y;
    private int health = MAX_HEALTH;

    public PlatformerRelay(ExitPortal portal) {
        x = portal.x() + portal.width() / 2 - WIDTH / 2;
        y = portal.y() + portal.height() - HEIGHT;
    }

    public void takeDamage(int damage) {
        if (damage > 0) health = Math.max(0, health - damage);
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public int getHealth() { return health; }
    public boolean isDestroyed() { return health == 0; }
}
