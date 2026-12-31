package project.aoop.space_sandbox.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mercury")
public record MercuryProperties(Station station, Research research) {
    public record Station(double offsetX, double offsetY, double angle,
                          double captureRadius, double maxDockSpeed,
                          double dockTimeSeconds, double repairPerSecond,
                          double undockCooldownSeconds) {}

    public record Research(int canisterCount, long seed, double firstRadius,
                           double radiusSpacing, double magnetRadius,
                           double magnetSpeed, double touchRadius) {}
}