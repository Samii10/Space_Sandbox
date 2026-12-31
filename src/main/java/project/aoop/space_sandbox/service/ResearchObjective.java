package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import project.aoop.space_sandbox.config.MercuryProperties;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.ShipGeometry;
import project.aoop.space_sandbox.event.GameEvents;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

@Service
public class ResearchObjective {
    public static final class Canister {
        private final String id;
        private double offsetX;
        private double offsetY;

        private Canister(String id, double offsetX, double offsetY) {
            this.id = id;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
        }

        public String id() { return id; }
        public double x(Planet mercury, MercuryProperties.Station station) {
            return mercury.getX() + station.offsetX() + offsetX;
        }
        public double y(Planet mercury, MercuryProperties.Station station) {
            return mercury.getY() + station.offsetY() + offsetY;
        }
        public boolean collected(Set<String> ids) { return ids.contains(id); }
    }

    private final MercuryProperties properties;
    private final ApplicationEventPublisher publisher;
    private final List<Canister> canisters = new ArrayList<>();
    private final Set<String> collected = new HashSet<>();
    private boolean initialized;

    public ResearchObjective(MercuryProperties properties,
                            ApplicationEventPublisher publisher) {
        this.properties = properties;
        this.publisher = publisher;
    }

    private void initialize() {
        if (initialized) return;
        initialized = true;
        Random random = new Random(properties.research().seed());
        int total = properties.research().canisterCount();
        for (int i = 0; i < total; i++) {
            double angle = Math.PI * 2 * i / total + (random.nextDouble() - 0.5) * 0.2;
            double radius = properties.research().firstRadius()
                    + random.nextDouble() * properties.research().radiusSpacing() * total;
            canisters.add(new Canister("MERCURY_RESEARCH_" + (i + 1),
                    Math.cos(angle) * radius, Math.sin(angle) * radius));
        }
    }

    public void update(double dt, Ship ship, Planet mercury) {
        initialize();
        MercuryProperties.Research research = properties.research();
        MercuryProperties.Station station = properties.station();
        for (Canister canister : canisters) {
            if (canister.collected(collected)) continue;
            double x = canister.x(mercury, station);
            double y = canister.y(mercury, station);
            double dx = ship.getX() - x;
            double dy = ship.getY() - y;
            double distance = Math.hypot(dx, dy);
            if (distance < research.magnetRadius() && distance > 1e-9) {
                double pull = Math.min(research.magnetSpeed() * dt,
                        distance * 0.45);
                canister.offsetX += dx / distance * pull;
                canister.offsetY += dy / distance * pull;
                x = canister.x(mercury, station);
                y = canister.y(mercury, station);
                dx = ship.getX() - x;
                dy = ship.getY() - y;
                distance = Math.hypot(dx, dy);
            }
            double touch = research.touchRadius() + ShipGeometry.COLLISION_RADIUS;
            if (distance <= touch && collected.add(canister.id())) {
                int percent = (int) Math.round(100.0 * collected.size() / canisters.size());
                publisher.publishEvent(new GameEvents.ResearchProgress("MERCURY", percent));
            }
        }
    }

    public int collectedCount() { return collected.size(); }
    public Set<String> collectedIds() { return Set.copyOf(collected); }
    public int totalCount() { initialize(); return canisters.size(); }
    public int percent() {
        int total = totalCount();
        return total == 0 ? 0 : (int) Math.round(100.0 * collected.size() / total);
    }
    public List<Canister> canisters() { initialize(); return List.copyOf(canisters); }
    public double worldX(Canister canister, Planet mercury) {
        return canister.x(mercury, properties.station());
    }
    public double worldY(Canister canister, Planet mercury) {
        return canister.y(mercury, properties.station());
    }
    public void reset() {
        canisters.clear();
        collected.clear();
        initialized = false;
    }
}