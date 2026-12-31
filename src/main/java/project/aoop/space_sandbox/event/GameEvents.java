package project.aoop.space_sandbox.event;

/** Events shared by campaign objectives and co-op synchronization. */
public final class GameEvents {
    private GameEvents() {}

    public record SectorCleared(int level) {}
    public record GroundCleared(int level) {}
    public record ResearchProgress(String planet, int percent) {}
    public record RelaySpawned(int level) {}
    public record RelayDestroyed(int level) {}
    public record PickupCollected(String id) {}
    public record PickupSpawned(String id, double x, double y, double vx, double vy) {}
}