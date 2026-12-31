package project.aoop.space_sandbox.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import project.aoop.space_sandbox.config.LevelFlowProperties;
import project.aoop.space_sandbox.event.GameEvents;
import project.aoop.space_sandbox.network.NetworkService;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Service
public class LevelFlowService {
    public enum Step { SPACE_CLEARED, GROUND_CLEARED, RESEARCH_COMPLETE }

    private final LevelFlowProperties properties;
    private final ApplicationEventPublisher publisher;
    private final NetworkService network;
    private final Map<Integer, EnumSet<Step>> done = new HashMap<>();
    private final Set<Integer> relaySpawned = new HashSet<>();
    private final Set<Integer> relayDestroyed = new HashSet<>();

    @Autowired
    public LevelFlowService(LevelFlowProperties properties,
                            ApplicationEventPublisher publisher,
                            NetworkService network) {
        this.properties = properties;
        this.publisher = publisher;
        this.network = network;
    }

    public LevelFlowService(LevelFlowProperties properties,
                            ApplicationEventPublisher publisher) {
        this(properties, publisher, null);
    }

    @EventListener
    public synchronized void on(GameEvents.SectorCleared event) {
        if (!isAuthoritative()) return;
        mark(event.level(), Step.SPACE_CLEARED);
    }

    @EventListener
    public synchronized void on(GameEvents.GroundCleared event) {
        if (!isAuthoritative()) return;
        mark(event.level(), Step.GROUND_CLEARED);
    }

    @EventListener
    public synchronized void on(GameEvents.ResearchProgress event) {
        if (!isAuthoritative()) return;
        if (event.percent() >= 100 && "MERCURY".equalsIgnoreCase(event.planet())) {
            mark(2, Step.RESEARCH_COMPLETE);
        }
    }

    @EventListener
    public synchronized void on(GameEvents.RelayDestroyed event) {
        if (!isAuthoritative()) return;
        LevelFlowProperties.LevelRule rule = properties.levels().get(event.level());
        if (rule == null || !rule.relay() || !relaySpawned.contains(event.level())
                || !relayDestroyed.add(event.level())) return;
    }

    private boolean isAuthoritative() {
        return network == null || !network.isClient();
    }

    private void mark(int level, Step step) {
        mark(level, step, true);
    }

    private void mark(int level, Step step, boolean publish) {
        done.computeIfAbsent(level, key -> EnumSet.noneOf(Step.class)).add(step);
        LevelFlowProperties.LevelRule rule = properties.levels().get(level);
        if (rule == null || !rule.relay() || relaySpawned.contains(level)) return;
        if (done.get(level).containsAll(rule.requires())) {
            relaySpawned.add(level);
            if (publish) publisher.publishEvent(new GameEvents.RelaySpawned(level));
        }
    }

    public synchronized void applyRemoteEvent(String event, int level) {
        switch (event) {
            case "SPACE_CLEARED" -> mark(level, Step.SPACE_CLEARED, false);
            case "GROUND_CLEARED" -> mark(level, Step.GROUND_CLEARED, false);
            case "RELAY_SPAWNED" -> relaySpawned.add(level);
            case "RELAY_DESTROYED" -> {
                relaySpawned.add(level);
                relayDestroyed.add(level);
            }
            default -> { }
        }
    }

    public synchronized boolean isRelaySpawned(int level) {
        return relaySpawned.contains(level);
    }

    public synchronized boolean isRelayDestroyed(int level) {
        return relayDestroyed.contains(level);
    }

    public synchronized boolean hasActiveRelay(int level) {
        return isRelaySpawned(level) && !isRelayDestroyed(level);
    }

    public synchronized boolean isDone(int level, Step step) {
        return done.getOrDefault(level, EnumSet.noneOf(Step.class)).contains(step);
    }

    public synchronized void reset() {
        done.clear();
        relaySpawned.clear();
        relayDestroyed.clear();
    }
}