package project.aoop.space_sandbox.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import project.aoop.space_sandbox.config.SpecialPickupProperties;
import project.aoop.space_sandbox.entity.FloatingPickup;
import project.aoop.space_sandbox.config.UpgradeConfig;
import project.aoop.space_sandbox.entity.ResourcePickup;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.ShipGeometry;
import project.aoop.space_sandbox.network.NetworkService;
import project.aoop.space_sandbox.story.StoryEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Owns local drops, collection, and transient resource popups. */
@Service
public class PickupService {

    public record Snapshot(List<FloatingPickup.Snapshot> floating, boolean laserCoreCollected) {}

    public static final class Popup {
        private final String text;
        private final double x;
        private final double y;
        private double age;

        private Popup(String text, double x, double y) {
            this.text = text;
            this.x = x;
            this.y = y;
        }

        public String getText() { return text; }
        public double getX() { return x; }
        public double getY() { return y; }
        public double getAge() { return age; }
    }

    private final PlayerProfile profile;
    private final ShipStats stats;
    private final SpecialPickupProperties specialPickupProperties;
    private final ApplicationEventPublisher publisher;
    private final NetworkService network;
    private final Random random = new Random();
    private final List<ResourcePickup> pickups = new ArrayList<>();
    private final List<Popup> popups = new ArrayList<>();
    private final List<FloatingPickup> floatingPickups = new ArrayList<>();
    private boolean laserCoreCollected;

    @Autowired
    public PickupService(PlayerProfile profile, ShipStats stats,
                         SpecialPickupProperties specialPickupProperties,
                         ApplicationEventPublisher publisher, NetworkService network) {
        this.profile = profile;
        this.stats = stats;
        this.specialPickupProperties = specialPickupProperties;
        this.publisher = publisher;
        this.network = network;
    }

    public PickupService(PlayerProfile profile) {
        this(profile, new ShipStats(profile, new LevelService(profile)),
                new SpecialPickupProperties(260, 2.5, 260, 140, 36), null, null);
    }

    public PickupService(PlayerProfile profile, ShipStats stats) {
        this(profile, stats, new SpecialPickupProperties(260, 2.5, 260, 140, 36),
                null, null);
    }

    public PickupService() {
        this(new PlayerProfile());
    }

    public void dropGrunt(double x, double y, double vx, double vy) {
        spawnHealth(x, y, vx, vy, 10);
        spawnScrap(x, y, vx, vy, randomAmount(
                UpgradeConfig.GRUNT_SCRAP_MIN, UpgradeConfig.GRUNT_SCRAP_MAX));
        if (random.nextDouble() < UpgradeConfig.GRUNT_CORE_CHANCE) {
            spawnCore(x, y, vx, vy, 1);
        }
    }

    public void dropBoss(double x, double y, double vx, double vy) {
        spawnHealth(x, y, vx, vy, 50);
        spawnScrap(x, y, vx, vy, randomAmount(
                UpgradeConfig.BOSS_SCRAP_MIN, UpgradeConfig.BOSS_SCRAP_MAX));
        spawnCore(x, y, vx, vy, randomAmount(
                UpgradeConfig.BOSS_CORE_MIN, UpgradeConfig.BOSS_CORE_MAX));
    }

    public void dropLaserCore(double x, double y) {
        if (network != null && network.isClient()) return;
        if (laserCoreCollected || floatingPickups.stream()
                .anyMatch(pickup -> "LASER_CORE".equals(pickup.id()))) return;
        double angle = random.nextDouble() * Math.PI * 2;
        double speed = specialPickupProperties.laserCoreBurstSpeed();
        double vx = Math.cos(angle) * speed;
        double vy = Math.sin(angle) * speed;
        floatingPickups.add(new FloatingPickup("LASER_CORE", x, y, vx, vy));
        if (publisher != null) {
            publisher.publishEvent(new StoryEvents.PickupSpawned("LASER_CORE", x, y, vx, vy));
        }
    }

    public void applyRemotePickup(NetworkService.PickupMessage message) {
        if (network == null || !network.isClient()) return;
        if (message.spawned()) {
            if (!laserCoreCollected && floatingPickups.stream()
                    .noneMatch(pickup -> "LASER_CORE".equals(pickup.id()))) {
                floatingPickups.add(new FloatingPickup("LASER_CORE", message.x(), message.y(),
                        message.vx(), message.vy()));
            }
        } else {
            floatingPickups.removeIf(pickup -> "LASER_CORE".equals(pickup.id()));
            laserCoreCollected = true;
        }
    }

    public void dropLargeAsteroid(double x, double y, double vx, double vy) {
        spawnScrap(x, y, vx, vy, randomAmount(
                UpgradeConfig.ASTEROID_SCRAP_MIN, UpgradeConfig.ASTEROID_SCRAP_MAX));
        if (random.nextDouble() < UpgradeConfig.ASTEROID_CORE_CHANCE) {
            spawnCore(x, y, vx, vy, 1);
        }
    }

    private int randomAmount(int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    private void spawnScrap(double x, double y, double vx, double vy, int amount) {
        double angle = random.nextDouble() * Math.PI * 2;
        double speed = UpgradeConfig.PICKUP_DRIFT_SPEED_MIN
                + random.nextDouble() * (UpgradeConfig.PICKUP_DRIFT_SPEED_MAX
                - UpgradeConfig.PICKUP_DRIFT_SPEED_MIN);
        pickups.add(new ResourcePickup(ResourcePickup.Kind.SCRAP, amount, x, y,
                vx * UpgradeConfig.PICKUP_SOURCE_VELOCITY_FACTOR + Math.cos(angle) * speed,
                vy * UpgradeConfig.PICKUP_SOURCE_VELOCITY_FACTOR + Math.sin(angle) * speed));
    }

    private void spawnCore(double x, double y, double vx, double vy, int amount) {
        double angle = random.nextDouble() * Math.PI * 2;
        double speed = UpgradeConfig.PICKUP_DRIFT_SPEED_MIN
                + random.nextDouble() * (UpgradeConfig.PICKUP_DRIFT_SPEED_MAX
                - UpgradeConfig.PICKUP_DRIFT_SPEED_MIN);
        pickups.add(new ResourcePickup(ResourcePickup.Kind.ALIEN_CORE, amount, x, y,
                vx * UpgradeConfig.PICKUP_SOURCE_VELOCITY_FACTOR + Math.cos(angle) * speed,
                vy * UpgradeConfig.PICKUP_SOURCE_VELOCITY_FACTOR + Math.sin(angle) * speed));
    }

    private void spawnHealth(double x, double y, double vx, double vy, int amount) {
        double angle = random.nextDouble() * Math.PI * 2;
        double speed = UpgradeConfig.PICKUP_DRIFT_SPEED_MIN
                + random.nextDouble() * (UpgradeConfig.PICKUP_DRIFT_SPEED_MAX
                - UpgradeConfig.PICKUP_DRIFT_SPEED_MIN);
        pickups.add(new ResourcePickup(ResourcePickup.Kind.HEALTH, amount, x, y,
                vx * UpgradeConfig.PICKUP_SOURCE_VELOCITY_FACTOR + Math.cos(angle) * speed,
                vy * UpgradeConfig.PICKUP_SOURCE_VELOCITY_FACTOR + Math.sin(angle) * speed));
    }

    public void update(double dt, Ship ship) {
        double touchRadius = ShipGeometry.COLLISION_RADIUS + UpgradeConfig.PICKUP_TOUCH_RADIUS;
        for (int i = pickups.size() - 1; i >= 0; i--) {
            ResourcePickup pickup = pickups.get(i);
            pickup.update(dt);
            double dx = pickup.getX() - ship.getX();
            double dy = pickup.getY() - ship.getY();
            double contact = touchRadius + pickup.getRadius();
            boolean collected = dx * dx + dy * dy <= contact * contact
                    && collect(pickup, ship);
            if (collected || pickup.isExpired()) pickups.remove(i);
        }
        for (int i = popups.size() - 1; i >= 0; i--) {
            Popup popup = popups.get(i);
            popup.age += dt;
            if (popup.age >= UpgradeConfig.PICKUP_POPUP_SECONDS) popups.remove(i);
        }
        updateFloatingPickups(dt, ship);
    }

    private void updateFloatingPickups(double dt, Ship ship) {
        boolean authoritative = network == null || !network.isClient();
        for (int i = floatingPickups.size() - 1; i >= 0; i--) {
            FloatingPickup pickup = floatingPickups.get(i);
            pickup.update(dt);
            double dx = ship.getX() - pickup.x();
            double dy = ship.getY() - pickup.y();
            double distance = Math.hypot(dx, dy);
            if (pickup.age() > specialPickupProperties.laserCoreMagnetDelaySeconds()
                    && distance < specialPickupProperties.laserCoreMagnetRadius()
                    && distance > 1e-9) {
                double pull = specialPickupProperties.laserCoreMagnetSpeed()
                        * (1 - distance / specialPickupProperties.laserCoreMagnetRadius());
                pickup.setPosition(pickup.x() + dx / distance * pull * dt,
                        pickup.y() + dy / distance * pull * dt);
                dx = ship.getX() - pickup.x();
                dy = ship.getY() - pickup.y();
                distance = Math.hypot(dx, dy);
            }
            if (authoritative && distance <= specialPickupProperties.laserCoreTouchRadius()) {
                laserCoreCollected = true;
                if (publisher != null) {
                    publisher.publishEvent(new StoryEvents.PickupCollected(pickup.id()));
                }
                floatingPickups.remove(i);
            }
        }
    }

    private boolean collect(ResourcePickup pickup, Ship ship) {
        if (pickup.getKind() == ResourcePickup.Kind.SCRAP) {
            profile.addScrap(pickup.getAmount());
            popups.add(new Popup("+" + pickup.getAmount() + " scrap", pickup.getX(), pickup.getY()));
        } else if (pickup.getKind() == ResourcePickup.Kind.ALIEN_CORE) {
            profile.addAlienCores(pickup.getAmount());
            String label = pickup.getAmount() == 1
                    ? "+1 Alien Core" : "+" + pickup.getAmount() + " Alien Cores";
            popups.add(new Popup(label, pickup.getX(), pickup.getY()));
        } else {
            int maxHealth = stats.getMaxHull();
            int restored = Math.min(maxHealth, ship.getHealth() + pickup.getAmount())
                    - ship.getHealth();
            if (restored <= 0) return false;
            ship.setHealth(ship.getHealth() + restored);
            popups.add(new Popup("+" + restored + " health",
                    pickup.getX(), pickup.getY()));
        }
        return true;
    }

    public List<ResourcePickup> getPickups() { return pickups; }
    public List<Popup> getPopups() { return popups; }
    public List<FloatingPickup> getFloatingPickups() { return floatingPickups; }
    public boolean isLaserCoreCollected() { return laserCoreCollected; }
    public Snapshot snapshot() {
        return new Snapshot(floatingPickups.stream().map(FloatingPickup::snapshot).toList(),
                laserCoreCollected);
    }
    public void restore(Snapshot snapshot) {
        reset();
        if (snapshot == null) return;
        laserCoreCollected = snapshot.laserCoreCollected();
        if (snapshot.floating() != null) {
            snapshot.floating().stream()
                    .filter(state -> !laserCoreCollected || !"LASER_CORE".equals(state.id()))
                    .map(FloatingPickup::restore)
                    .forEach(floatingPickups::add);
        }
    }

    public void reset() {
        pickups.clear();
        popups.clear();
        floatingPickups.clear();
        laserCoreCollected = false;
    }
}
