package project.aoop.space_sandbox.engine;

import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.entity.SpaceReturnPoint;
import project.aoop.space_sandbox.service.ShipService;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.config.AnimationConfig;

import java.util.List;

/**
 * Plays the surface takeoff transition and restores the saved space position.
 */
@Component
public class TakeoffTransitionState {

    public static final double DURATION = AnimationConfig.TAKEOFF_DURATION_SECONDS;

    private final GameStateManager stateManager;
    private final ShipService shipService;
    private final List<Planet> planets;
    private SpaceReturnPoint returnPoint;
    private double elapsed;

    public TakeoffTransitionState(GameStateManager stateManager,
                                  ShipService shipService,
                                  List<Planet> planets) {
        this.stateManager = stateManager;
        this.shipService = shipService;
        this.planets = planets;
    }

    public void enter(SpaceReturnPoint returnPoint) {
        this.returnPoint = returnPoint;
        elapsed = 0;
        stateManager.enterTakeoff();
    }

    public void update(double dt) {
        elapsed = Math.min(DURATION, elapsed + dt);
        if (elapsed >= DURATION) {
            Ship ship = shipService.getShip();
            returnPoint.restore(ship);
            nudgeOutsidePlanetGate(ship);
            stateManager.enterSpace();
        }
    }

    public double getProgress() {
        return elapsed / DURATION;
    }

    private void nudgeOutsidePlanetGate(Ship ship) {
        if (returnPoint == null) return;

        Planet planet = planets.stream()
                .filter(p -> p.getName().equals(returnPoint.planetId()))
                .filter(p -> p.getGate() != null)
                .findFirst()
                .orElse(null);
        if (planet == null) return;

        double dx = ship.getX() - planet.getGate().getCenterX();
        double dy = ship.getY() - planet.getGate().getCenterY();
        double distance = Math.hypot(dx, dy);
        if (distance < 1e-6) {
            dx = 1;
            dy = 0;
            distance = 1;
        }

        double outside = planet.getGate().getCollisionRadius()
                + PhysicsConfig.PLANET_GATE_NUDGE_MARGIN;
        ship.setX(planet.getGate().getCenterX()
                + dx / distance * outside);
        ship.setY(planet.getGate().getCenterY()
                + dy / distance * outside);
        ship.setVx(0);
        ship.setVy(0);
    }
}
