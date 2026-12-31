package project.aoop.space_sandbox.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import project.aoop.space_sandbox.service.Reactor;

import java.util.List;
import java.util.Map;

@ConfigurationProperties(prefix = "reactor")
public class ReactorProperties {

    private Map<Integer, Level> levels = Map.of();
    private double scoopRate = 10;
    private List<Double> scoopBand = List.of(1.35, 1.9);
    private double scoopMaxSpeedFraction = 0.4;
    private double orbitRegenMultiplier = 1.5;

    public static ReactorProperties defaults() {
        ReactorProperties properties = new ReactorProperties();
        properties.levels = Map.of(
                1, level(12, 8, 1.0, 10, 8, 0.08),
                2, level(12, 10, 0.8, 10, 8, 0.00),
                3, level(14, 8, 1.2, 12, 9, 0.08),
                4, level(16, 7, 1.4, 12, 10, 0.10),
                5, level(18, 7, 1.6, 13, 10, 0.10),
                6, level(20, 6, 1.8, 14, 11, 0.10),
                7, level(22, 6, 2.0, 15, 12, 0.12),
                8, level(24, 5, 2.0, 15, 12, 0.12));
        return properties;
    }

    private static Level level(double drain, double regen, double delay,
                                double dash, double dodge, double cellChance) {
        Level level = new Level();
        level.setBoostDrain(drain);
        level.setRegenRate(regen);
        level.setRegenDelay(delay);
        level.setDashCost(dash);
        level.setDodgeCost(dodge);
        level.setCellDropChance(cellChance);
        return level;
    }

    public Reactor.Tuning forLevel(int level) {
        Level tuning = levels.get(Math.max(1, Math.min(8, level)));
        if (tuning == null) {
            throw new IllegalStateException("Missing reactor tuning for campaign level " + level);
        }
        return new Reactor.Tuning(tuning.getBoostDrain(), tuning.getRegenRate(),
                tuning.getRegenDelay(), tuning.getDashCost(), tuning.getDodgeCost(),
                tuning.getCellDropChance());
    }

    public double scoopInnerRadiusFactor() { return scoopBand.get(0); }
    public double scoopOuterRadiusFactor() { return scoopBand.get(1); }
    public Map<Integer, Level> getLevels() { return levels; }
    public void setLevels(Map<Integer, Level> levels) { this.levels = levels; }
    public double getScoopRate() { return scoopRate; }
    public void setScoopRate(double scoopRate) { this.scoopRate = scoopRate; }
    public List<Double> getScoopBand() { return scoopBand; }
    public void setScoopBand(List<Double> scoopBand) { this.scoopBand = List.copyOf(scoopBand); }
    public double getScoopMaxSpeedFraction() { return scoopMaxSpeedFraction; }
    public void setScoopMaxSpeedFraction(double value) { scoopMaxSpeedFraction = value; }
    public double getOrbitRegenMultiplier() { return orbitRegenMultiplier; }
    public void setOrbitRegenMultiplier(double value) { orbitRegenMultiplier = value; }
    public static class Level {
        private double boostDrain;
        private double regenRate;
        private double regenDelay;
        private double dashCost;
        private double dodgeCost;
        private double cellDropChance;

        public double getBoostDrain() { return boostDrain; }
        public void setBoostDrain(double value) { boostDrain = value; }
        public double getRegenRate() { return regenRate; }
        public void setRegenRate(double value) { regenRate = value; }
        public double getRegenDelay() { return regenDelay; }
        public void setRegenDelay(double value) { regenDelay = value; }
        public double getDashCost() { return dashCost; }
        public void setDashCost(double value) { dashCost = value; }
        public double getDodgeCost() { return dodgeCost; }
        public void setDodgeCost(double value) { dodgeCost = value; }
        public double getCellDropChance() { return cellDropChance; }
        public void setCellDropChance(double value) { cellDropChance = value; }
    }
}