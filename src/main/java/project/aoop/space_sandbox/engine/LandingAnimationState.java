package project.aoop.space_sandbox.engine;

import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.entity.SpaceReturnPoint;
import project.aoop.space_sandbox.config.AnimationConfig;

/**
 * Plays the timed ship descent before entering a planet surface.
 */
@Component
public class LandingAnimationState {

    public static final double DURATION = AnimationConfig.LANDING_DURATION_SECONDS;

    private final GameStateManager stateManager;
    private final PlatformerState platformerState;
    private Planet planet;
    private SpaceReturnPoint returnPoint;
    private double elapsed;

    public LandingAnimationState(GameStateManager stateManager,
                                 PlatformerState platformerState) {
        this.stateManager = stateManager;
        this.platformerState = platformerState;
    }

    public void enter(Planet planet, SpaceReturnPoint returnPoint) {
        this.planet = planet;
        this.returnPoint = returnPoint;
        elapsed = 0;
        if (!platformerState.prepareEntry(planet, returnPoint)) {
            this.planet = null;
            this.returnPoint = null;
            return;
        }
        stateManager.enterLandingAnimation();
    }

    public void update(double dt) {
        elapsed = Math.min(DURATION, elapsed + dt);
        if (elapsed >= DURATION) platformerState.applyPreparedEntry();
    }

    public double getProgress() {
        return elapsed / DURATION;
    }

    public Planet getPlanet() {
        return planet;
    }
}
