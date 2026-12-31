package project.aoop.space_sandbox.engine;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.entity.SpaceReturnPoint;
import project.aoop.space_sandbox.event.GameEvents;
import project.aoop.space_sandbox.platformer.LevelCompleted;
import project.aoop.space_sandbox.service.BoostService;
import project.aoop.space_sandbox.service.LevelService;

/**
 * Consumes level-completion events and starts the surface-to-space transition.
 */
@Component
public class LevelCompletedHandler {

    private final TakeoffTransitionState takeoffTransition;
    private final LevelService levels;
    private final ApplicationEventPublisher events;
    private final BoostService boost;

    public LevelCompletedHandler(TakeoffTransitionState takeoffTransition,
                                 LevelService levels,
                                 ApplicationEventPublisher events,
                                 BoostService boost) {
        this.takeoffTransition = takeoffTransition;
        this.levels = levels;
        this.events = events;
        this.boost = boost;
    }

    public void handle(LevelCompleted event, SpaceReturnPoint returnPoint) {
        takeoffTransition.enter(returnPoint);
    }

    public void relayDestroyed(LevelCompleted event) {
        boost.refuel();
        int level = levels.getPlanetLevel(event.planetName());
        if (level > 0) events.publishEvent(new GameEvents.RelayDestroyed(level));
    }
}
