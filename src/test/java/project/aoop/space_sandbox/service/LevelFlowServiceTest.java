package project.aoop.space_sandbox.service;

import org.junit.jupiter.api.Test;
import project.aoop.space_sandbox.config.LevelFlowProperties;
import project.aoop.space_sandbox.event.GameEvents;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LevelFlowServiceTest {

    @Test
    void destroyedRelayIsNoLongerActive() {
        LevelFlowService flow = newFlow();

        flow.on(new GameEvents.SectorCleared(2));

        assertTrue(flow.hasActiveRelay(2));
        flow.on(new GameEvents.RelayDestroyed(2));

        assertTrue(flow.isRelaySpawned(2));
        assertTrue(flow.isRelayDestroyed(2));
        assertFalse(flow.hasActiveRelay(2));
    }

    @Test
    void remoteRelayDestructionAlsoClearsActiveState() {
        LevelFlowService flow = newFlow();

        flow.applyRemoteEvent("RELAY_DESTROYED", 2);

        assertTrue(flow.isRelaySpawned(2));
        assertTrue(flow.isRelayDestroyed(2));
        assertFalse(flow.hasActiveRelay(2));
    }

    private static LevelFlowService newFlow() {
        LevelFlowProperties.LevelRule rule = new LevelFlowProperties.LevelRule(
                List.of(LevelFlowService.Step.SPACE_CLEARED), true);
        LevelFlowProperties properties = new LevelFlowProperties(Map.of(2, rule));
        return new LevelFlowService(properties, event -> { });
    }
}