package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Service;
import project.aoop.space_sandbox.config.SlingshotProperties;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.Star;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SlingshotService {
    public enum Phase { IDLE, SWING, COAST }

    private final SlingshotProperties properties;
    private final List<Planet> planets;
    private final Star star;
    private final LevelService levels;
    private final Map<String, Double> previousDistances = new HashMap<>();
    private Phase phase = Phase.IDLE;
    private SlingshotRoute route;
    private Planet from;
    private Planet to;
    private double elapsed;
    private double startAngle;
    private double angleDelta;
    private double startRadius;
    private double periapsis;
    private double coastStartX;
    private double coastStartY;
    private double coastEndX;
    private double coastEndY;
    private double coastControlX;
    private double coastControlY;
    private String wrongFlashRoute = "";
    private long wrongFlashExpiresAt;
    private String pendingHint = "";

    public SlingshotService(SlingshotProperties properties, List<Planet> planets, Star star,
                            LevelService levels) {
        this.properties = properties;
        this.planets = planets;
        this.star = star;
        this.levels = levels;
    }

    public void update(double dt, Ship ship) {
        switch (phase) {
            case IDLE -> tryCapture(ship);
            case SWING -> swing(dt, ship);
            case COAST -> coast(dt, ship);
        }
    }

    private void tryCapture(Ship ship) {
        for (SlingshotRoute candidate : properties.routes()) {
            if (levels.getLevel() < candidate.minLevel()) continue;
            Planet origin = findPlanet(candidate.from());
            Planet destination = findPlanet(candidate.to());
            if (origin == null || destination == null) continue;
            double distance = Math.hypot(ship.getX() - origin.getX(),
                    ship.getY() - origin.getY());
            double gateRadius = origin.getRadius() * candidate.gateRadiusFactor();
            Double previousValue = previousDistances.put(candidate.id(), distance);
            double previous = previousValue == null ? Double.MAX_VALUE : previousValue;
            if (!(previous > gateRadius && distance <= gateRadius)) continue;

            SlingshotGeometry.Verdict verdict = SlingshotGeometry.classify(candidate,
                    origin.getX(), origin.getY(), destination.getX(), destination.getY(),
                    ship.getX(), ship.getY(), ship.getVx(), ship.getVy());
            switch (verdict) {
                case VALID -> begin(candidate, origin, destination, ship);
                case WRONG_SIDE -> {
                    wrongFlashRoute = candidate.id();
                    wrongFlashExpiresAt = System.nanoTime()
                            + (long) (properties.wrongSideFlashSeconds() * 1_000_000_000L);
                    pendingHint = "Wrong approach side. Come in from the marked arc.";
                }
                case TOO_SLOW -> pendingHint = "Too slow for a slingshot. Boost before the ring.";
                case NOT_INBOUND -> { }
            }
        }
    }

    private void begin(SlingshotRoute selected, Planet origin, Planet destination,
                       Ship ship) {
        route = selected;
        from = origin;
        to = destination;
        phase = Phase.SWING;
        elapsed = 0;
        double rx = ship.getX() - origin.getX();
        double ry = ship.getY() - origin.getY();
        startRadius = Math.hypot(rx, ry);
        periapsis = Math.min(startRadius,
                origin.getRadius() * properties.periapsisRadiusFactor());
        startAngle = Math.atan2(ry, rx);
        double targetAngle = Math.atan2(destination.getY() - origin.getY(),
                destination.getX() - origin.getX());
        double spin = Math.signum(rx * ship.getVy() - ry * ship.getVx());
        if (spin == 0) spin = 1;
        angleDelta = targetAngle - startAngle;
        if (spin > 0) {
            while (angleDelta <= 0) angleDelta += Math.PI * 2;
        } else {
            while (angleDelta >= 0) angleDelta -= Math.PI * 2;
        }
        ship.setInvulnerable(true);
    }

    private void swing(double dt, Ship ship) {
        elapsed += dt;
        double u = Math.min(1, elapsed / properties.swingSeconds());
        double eased = u * u * (3 - 2 * u);
        double angle = startAngle + angleDelta * eased;
        double radius = startRadius
                + (periapsis - startRadius) * Math.sin(Math.PI * eased);
        double x = from.getX() + Math.cos(angle) * radius;
        double y = from.getY() + Math.sin(angle) * radius;
        double tangent = angle + Math.signum(angleDelta) * Math.PI / 2;
        double targetHeading = Math.atan2(to.getY() - from.getY(),
                to.getX() - from.getX());
        double heading = lerpAngle(tangent, targetHeading, eased);
        ship.setX(x);
        ship.setY(y);
        ship.setAngle(heading);
        ship.setVx(Math.cos(heading) * route.exitSpeed() * eased);
        ship.setVy(Math.sin(heading) * route.exitSpeed() * eased);
        if (u >= 1) beginCoast(ship);
    }

    private void beginCoast(Ship ship) {
        phase = Phase.COAST;
        elapsed = 0;
        coastStartX = ship.getX();
        coastStartY = ship.getY();
        double dx = from.getX() - to.getX();
        double dy = from.getY() - to.getY();
        double length = Math.max(1e-9, Math.hypot(dx, dy));
        double arrivalDistance = to.getRadius() * 4;
        coastEndX = to.getX() + dx / length * arrivalDistance;
        coastEndY = to.getY() + dy / length * arrivalDistance;
        coastControlX = (coastStartX + coastEndX) / 2;
        coastControlY = (coastStartY + coastEndY) / 2;
        curveCoastAroundObstacles();
        ship.setAngle(Math.atan2(coastEndY - coastStartY,
                coastEndX - coastStartX));
    }

    private void curveCoastAroundObstacles() {
        double dx = coastEndX - coastStartX;
        double dy = coastEndY - coastStartY;
        double length = Math.hypot(dx, dy);
        if (length < 1e-9) return;
        double midX = (coastStartX + coastEndX) / 2;
        double midY = (coastStartY + coastEndY) / 2;
        double normalX = -dy / length;
        double normalY = dx / length;
        double largestOffset = 0;
        double offsetSign = 0;

        double starSafeRadius = star.getRadius() + properties.coastClearance();
        double starDistance = distanceToSegment(star.getX(), star.getY(),
                coastStartX, coastStartY, coastEndX, coastEndY);
        if (starDistance < starSafeRadius) {
            double side = (star.getX() - midX) * normalX
                    + (star.getY() - midY) * normalY;
            largestOffset = starSafeRadius - Math.abs(side);
            offsetSign = side >= 0 ? -1 : 1;
        }

        for (Planet planet : planets) {
            if (planet == from || planet == to || !levels.isLocked(planet.getName())) continue;
            double safeRadius = planet.getRadius()
                    * properties.lockedPlanetPullZoneFactor() + properties.coastClearance();
            double distance = distanceToSegment(planet.getX(), planet.getY(),
                    coastStartX, coastStartY, coastEndX, coastEndY);
            if (distance >= safeRadius) continue;
            double side = (planet.getX() - midX) * normalX
                    + (planet.getY() - midY) * normalY;
            double offset = safeRadius - Math.abs(side);
            if (offset > largestOffset) {
                largestOffset = offset;
                offsetSign = side >= 0 ? -1 : 1;
            }
        }
        if (largestOffset > 0) {
            coastControlX = midX + normalX * offsetSign * largestOffset * 2;
            coastControlY = midY + normalY * offsetSign * largestOffset * 2;
        }
    }

    private static double distanceToSegment(double x, double y,
                                            double x0, double y0,
                                            double x1, double y1) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double lengthSquared = dx * dx + dy * dy;
        double t = lengthSquared == 0 ? 0
                : Math.max(0, Math.min(1, ((x - x0) * dx + (y - y0) * dy)
                / lengthSquared));
        return Math.hypot(x - (x0 + t * dx), y - (y0 + t * dy));
    }

    private void coast(double dt, Ship ship) {
        elapsed += dt;
        double u = Math.min(1, elapsed / route.coastSeconds());
        double eased = u < 0.5 ? 2 * u * u
                : 1 - Math.pow(-2 * u + 2, 2) / 2;
        double remaining = 1 - eased;
        ship.setX(remaining * remaining * coastStartX
                + 2 * remaining * eased * coastControlX + eased * eased * coastEndX);
        ship.setY(remaining * remaining * coastStartY
                + 2 * remaining * eased * coastControlY + eased * eased * coastEndY);
        ship.setVx(0);
        ship.setVy(0);
        if (u < 1) return;

        double directionX = coastEndX - coastControlX;
        double directionY = coastEndY - coastControlY;
        double directionLength = Math.max(1e-9, Math.hypot(directionX, directionY));
        ship.setVx(directionX / directionLength * route.exitSpeed() * 0.08);
        ship.setVy(directionY / directionLength * route.exitSpeed() * 0.08);
        ship.setInvulnerable(false);
        previousDistances.put(route.id(), Double.MAX_VALUE);
        phase = Phase.IDLE;
    }

    private Planet findPlanet(String name) {
        return planets.stream().filter(planet -> planet.getName().equalsIgnoreCase(name))
                .findFirst().orElse(null);
    }

    private static double lerpAngle(double from, double to, double progress) {
        double delta = Math.atan2(Math.sin(to - from), Math.cos(to - from));
        return from + delta * progress;
    }

    public Phase phase() { return phase; }
    public boolean controlsLocked() { return phase != Phase.IDLE; }
    public double progress() {
        return switch (phase) {
            case SWING -> Math.min(1, elapsed / properties.swingSeconds());
            case COAST -> Math.min(1, elapsed / route.coastSeconds());
            case IDLE -> 0;
        };
    }
    public SlingshotRoute route() { return route; }
    public boolean isWrongFlash(String routeId) {
        return routeId.equals(wrongFlashRoute) && System.nanoTime() < wrongFlashExpiresAt;
    }
    public String consumeHint() {
        String hint = pendingHint;
        pendingHint = "";
        return hint;
    }
    public void reset() {
        phase = Phase.IDLE;
        route = null;
        from = null;
        to = null;
        elapsed = 0;
        coastControlX = 0;
        coastControlY = 0;
        previousDistances.clear();
        wrongFlashRoute = "";
        wrongFlashExpiresAt = 0;
        pendingHint = "";
    }

}