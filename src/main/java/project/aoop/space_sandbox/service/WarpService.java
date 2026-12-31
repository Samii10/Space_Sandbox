package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Service;
import project.aoop.space_sandbox.camera.GameCamera;
import project.aoop.space_sandbox.config.WarpProperties;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.WarpGate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class WarpService {
    public enum Phase { IDLE, CHARGE, TUNNEL, ARRIVE }

    public record UpdateResult(boolean started, boolean finished) {}
    public record Position(double x, double y) {}

    private final WarpProperties properties;
    private final List<Planet> planets;
    private final LevelService levels;
    private final Map<String, Double> previousDistances = new HashMap<>();
    private boolean unlocked;
    private Phase phase = Phase.IDLE;
    private double elapsed;
    private WarpGate entry;
    private WarpGate exit;
    private boolean teleported;

    public WarpService(WarpProperties properties, List<Planet> planets, LevelService levels) {
        this.properties = properties;
        this.planets = planets;
        this.levels = levels;
    }

    public UpdateResult update(double dt, Ship ship, GameCamera camera) {
        if (levels.getLevel() >= LevelService.MAX_LEVEL) unlocked = true;
        Phase before = phase;
        switch (phase) {
            case IDLE -> tryEnter(ship);
            case CHARGE -> charge(dt, ship);
            case TUNNEL -> tunnel(dt, ship, camera);
            case ARRIVE -> arrive(dt, ship);
        }
        return new UpdateResult(before == Phase.IDLE && phase == Phase.CHARGE,
                before == Phase.ARRIVE && phase == Phase.IDLE);
    }

    private void tryEnter(Ship ship) {
        if (!unlocked) return;
        for (WarpGate candidate : properties.gates()) {
            if (candidate.exitGateId() == null || candidate.exitGateId().isBlank()) continue;
            WarpGate destination = findGate(candidate.exitGateId());
            if (destination == null) continue;
            Position center = position(candidate);
            double distance = Math.hypot(ship.getX() - center.x(), ship.getY() - center.y());
            double threshold = candidate.ringRadius() * properties.entryRadiusFactor();
            double previous = previousDistances.getOrDefault(candidate.id(), Double.MAX_VALUE);
            previousDistances.put(candidate.id(), distance);
            if (distance > threshold || previous <= threshold) continue;
            entry = candidate;
            exit = destination;
            elapsed = 0;
            phase = Phase.CHARGE;
            teleported = false;
            ship.setInvulnerable(true);
            break;
        }
    }

    private void charge(double dt, Ship ship) {
        elapsed += dt;
        Position center = position(entry);
        double progress = Math.min(1, elapsed / properties.chargeSeconds());
        ship.setX(ship.getX() + (center.x() - ship.getX()) * progress * 0.2);
        ship.setY(ship.getY() + (center.y() - ship.getY()) * progress * 0.2);
        ship.setVx(0);
        ship.setVy(0);
        if (elapsed >= properties.chargeSeconds()) {
            phase = Phase.TUNNEL;
            elapsed = 0;
        }
    }

    private void tunnel(double dt, Ship ship, GameCamera camera) {
        elapsed += dt;
        if (!teleported && elapsed >= properties.tunnelSeconds() / 2) {
            Position center = position(exit);
            Planet planet = findPlanet(exit.planet());
            double outward = Math.atan2(center.y() - planet.getY(),
                    center.x() - planet.getX());
            ship.setX(center.x());
            ship.setY(center.y());
            ship.setAngle(outward);
            ship.setVx(Math.cos(outward) * properties.arrivalSpeed());
            ship.setVy(Math.sin(outward) * properties.arrivalSpeed());
            camera.follow(ship.getX(), ship.getY(), 0);
            teleported = true;
        }
        if (elapsed >= properties.tunnelSeconds()) {
            phase = Phase.ARRIVE;
            elapsed = 0;
        }
    }

    private void arrive(double dt, Ship ship) {
        elapsed += dt;
        if (elapsed < properties.arriveSeconds()) return;
        ship.setInvulnerable(false);
        phase = Phase.IDLE;
        elapsed = 0;
        teleported = false;
        previousDistances.put(entry.id(), Double.MAX_VALUE);
    }

    public Position position(WarpGate gate) {
        Planet planet = findPlanet(gate.planet());
        double angle = Math.toRadians(gate.orbitAngleDeg());
        return new Position(planet.getX() + Math.cos(angle) * gate.orbitRadius(),
                planet.getY() + Math.sin(angle) * gate.orbitRadius());
    }

    private Planet findPlanet(String name) {
        return planets.stream().filter(planet -> planet.getName().equalsIgnoreCase(name))
                .findFirst().orElseThrow();
    }

    private WarpGate findGate(String id) {
        return properties.gates().stream().filter(gate -> gate.id().equals(id))
                .findFirst().orElse(null);
    }

    public Phase phase() { return phase; }
    public boolean controlsLocked() { return phase != Phase.IDLE; }
    public boolean isUnlocked() { return unlocked || levels.getLevel() >= LevelService.MAX_LEVEL; }
    public List<WarpGate> gates() { return properties.gates(); }
    public double progress() {
        double duration = switch (phase) {
            case CHARGE -> properties.chargeSeconds();
            case TUNNEL -> properties.tunnelSeconds();
            case ARRIVE -> properties.arriveSeconds();
            case IDLE -> 1;
        };
        return phase == Phase.IDLE ? 0 : Math.min(1, elapsed / duration);
    }
    public double tunnelProgress() {
        return phase == Phase.TUNNEL
                ? Math.min(1, elapsed / properties.tunnelSeconds()) : 0;
    }
    public String entryPlanet() { return entry == null ? "" : entry.planet(); }
    public String exitPlanet() { return exit == null ? "" : exit.planet(); }
    public void reset() {
        unlocked = false;
        phase = Phase.IDLE;
        elapsed = 0;
        entry = null;
        exit = null;
        teleported = false;
        previousDistances.clear();
    }
}