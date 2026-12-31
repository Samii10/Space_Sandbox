package project.aoop.space_sandbox.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import project.aoop.space_sandbox.engine.GameState;
import project.aoop.space_sandbox.entity.Ship;
import project.aoop.space_sandbox.network.NetworkService;

import java.util.function.Consumer;

/**
 * The only thing a menu needs to talk to. All callbacks run on the JavaFX thread,
 * and every method must be called from the JavaFX thread.
 */
@Service
public class GameSession {

    private final NetworkService network;
    private final GameState      gameState;
    private final Ship           ship;
    private final LevelService   levelService;
    private final ShipService shipService;
    private final CombatService  combatService;
    private final EnemyService   enemyService;
    private final ShipUpgradeService shipUpgrades;
    private final PickupService pickupService;
    private final NavigationService navigationService;
    private final ResearchObjective researchObjective;
    private final SlingshotService slingshotService;
    private final WarpService warpService;
    private final LevelFlowService levelFlow;
    private boolean gameActive;

    @Autowired
    public GameSession(NetworkService network, GameState gameState,
                       Ship ship, LevelService levelService, ShipService shipService,
                       CombatService combatService, EnemyService enemyService,
                       ShipUpgradeService shipUpgrades, PickupService pickupService,
                       NavigationService navigationService,
                       ResearchObjective researchObjective,
                       SlingshotService slingshotService, WarpService warpService,
                       LevelFlowService levelFlow) {
        this.network = network;
        this.gameState = gameState;
        this.ship = ship;
        this.levelService = levelService;
        this.shipService = shipService;
        this.combatService = combatService;
        this.enemyService = enemyService;
        this.shipUpgrades = shipUpgrades;
        this.pickupService = pickupService;
        this.navigationService = navigationService;
        this.researchObjective = researchObjective;
        this.slingshotService = slingshotService;
        this.warpService = warpService;
        this.levelFlow = levelFlow;
    }

    public void startNewGame() {
        freshStart();
        gameState.setState(GameState.State.RUNNING);
    }

    public void hostCoop(Consumer<String> onWaiting, Runnable onPartnerJoined,
                         Consumer<String> onError) {
        freshStart();
        network.hostCoop(onWaiting, () -> {
            gameState.setState(GameState.State.RUNNING);
            onPartnerJoined.run();
        }, onError);
    }

    public void joinCoop(String roomCode, Runnable onConnected, Consumer<String> onError) {
        freshStart();
        network.joinCoop(roomCode, () -> {
            gameState.setState(GameState.State.RUNNING);
            onConnected.run();
        }, onError);
    }

    /** Back out of a lobby. */
    public void cancelCoop() {
        network.close();
    }

    /** Leave the game (and any co-op session) and go back to the menu. */
    public void leaveToMenu() {
        network.close();
        gameActive = false;
        gameState.setState(GameState.State.MENU);
    }

    public boolean isGameActive() { return gameActive; }

    public void setNoticeListener(Consumer<String> listener) { network.setNoticeListener(listener); }

    private void freshStart() {
        navigationService.clearTarget();
        ship.reset();
        shipService.resetDrift();
        enemyService.reset();
        shipUpgrades.reset();
        pickupService.reset();
        levelFlow.reset();
        researchObjective.reset();
        slingshotService.reset();
        warpService.reset();
        combatService.resetWeapons();
        levelService.resetProgression();
        gameActive = true;
    }

}