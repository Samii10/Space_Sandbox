package project.aoop.space_sandbox.engine;

import org.springframework.stereotype.Component;

/**
 * Shared high-level state values for menu, space, pause, and surface gameplay.
 */
@Component
public class GameState {
    public enum State {
        MENU,
        RUNNING,
        SETTINGS,
        PAUSED,
        DESTROYED,
        LANDING_ANIMATION,
        TAKEOFF,
        PLATFORMER
    }

    private State current = State.MENU;

    public boolean isRunning() { return current == State.RUNNING; }
    public void setState(State s) { this.current = s; }
    public State getState() { return current; }
}
