package project.aoop.space_sandbox.engine;

import org.springframework.stereotype.Component;

/**
 * Coordinates transitions between game states and remembers the resumable state.
 */
@Component
public class GameStateManager {

    private final GameState gameState;
    private GameState.State previousState = GameState.State.RUNNING;

    public GameStateManager(GameState gameState) {
        this.gameState = gameState;
    }

    public GameState.State getState() {
        return gameState.getState();
    }

    public boolean isMenu() {
        return getState() == GameState.State.MENU;
    }

    public boolean isPaused() {
        return getState() == GameState.State.PAUSED;
    }

    public boolean isRunning() {
        return getState() == GameState.State.RUNNING;
    }

    public void enterMenu() {
        previousState = GameState.State.RUNNING;
        gameState.setState(GameState.State.MENU);
    }

    public void enterRunning() {
        previousState = GameState.State.MENU;
        gameState.setState(GameState.State.RUNNING);
    }

    public void pause() {
        if (getState() == GameState.State.RUNNING
                || getState() == GameState.State.PLATFORMER) {
            previousState = getState();
            gameState.setState(GameState.State.PAUSED);
        }
    }

    public void resume() {
        if (getState() == GameState.State.PAUSED) {
            gameState.setState(previousState);
        }
    }

    public void enterLandingAnimation() {
        gameState.setState(GameState.State.LANDING_ANIMATION);
    }

    public void enterPlatformer() {
        gameState.setState(GameState.State.PLATFORMER);
    }

    public void enterTakeoff() {
        gameState.setState(GameState.State.TAKEOFF);
    }

    public void enterSpace() {
        gameState.setState(GameState.State.RUNNING);
    }

    public GameState.State getPreviousState() {
        return previousState;
    }
}
