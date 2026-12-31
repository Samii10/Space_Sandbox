package project.aoop.space_sandbox.platformer;

/**
 * Smooth horizontal camera clamped to the generated level bounds.
 */
public class PlatformerCamera {

    private double x;
    private double y;
    private double viewportWidth;
    private double viewportHeight;

    public PlatformerCamera(double viewportWidth, double viewportHeight) {
        this.viewportWidth = viewportWidth;
        this.viewportHeight = viewportHeight;
        y = 0;
    }

    public void setViewport(double width, double height) {
        viewportWidth = width;
        viewportHeight = height;
    }

    public void reset() {
        x = 0;
        y = 0;
    }

    public void snapTo(PlatformerPlayer player, double levelWidth) {
        double maximumX = Math.max(0, levelWidth - viewportWidth);
        double targetX = player.getX() + player.getWidth() / 2 - viewportWidth / 2;
        x = Math.max(0, Math.min(maximumX, targetX));
        y = 0;
    }

    public void follow(PlatformerPlayer player, double levelWidth, double dt) {
        double lookAhead = player.getFacing() * 90;
        double target = player.getX() + player.getWidth() / 2
                + lookAhead - viewportWidth / 2;
        double smoothing = 1 - Math.exp(-7 * dt);
        x += (target - x) * smoothing;
        x = Math.max(0, Math.min(levelWidth - viewportWidth, x));
    }

    public double toScreenX(double worldX) { return worldX - x; }
    public double toScreenY(double worldY) { return worldY - y; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getViewportWidth() { return viewportWidth; }
    public double getViewportHeight() { return viewportHeight; }
}
