package project.aoop.space_sandbox.engine;

import org.springframework.stereotype.Component;
import project.aoop.space_sandbox.entity.Planet;
import project.aoop.space_sandbox.network.NetworkService;
import project.aoop.space_sandbox.physics.OrbitalMechanics;
import project.aoop.space_sandbox.service.LevelService;
import project.aoop.space_sandbox.service.ShipUpgradeService;

import java.util.List;

@Component
public class CampaignProgression {

    private final OrbitalMechanics orbitalMechanics;
    private final List<Planet> planets;
    private final LevelService levelService;
    private final PlatformerState platformerState;
    private final ShipUpgradeService shipUpgrades;
    private final NetworkService networkService;

    public CampaignProgression(OrbitalMechanics orbitalMechanics,
                               List<Planet> planets,
                               LevelService levelService,
                               PlatformerState platformerState,
                               ShipUpgradeService shipUpgrades,
                               NetworkService networkService) {
        this.orbitalMechanics = orbitalMechanics;
        this.planets = planets;
        this.levelService = levelService;
        this.platformerState = platformerState;
        this.shipUpgrades = shipUpgrades;
        this.networkService = networkService;
    }

    public void developerIncreaseLevel() {
        if (networkService.isClient()) return;
        int previousLevel = levelService.getLevel();
        levelService.levelUp();
        int newLevel = levelService.getLevel();
        if (newLevel > previousLevel) shipUpgrades.grantLevelResources(newLevel);
    }

    public void developerDecreaseLevel() {
        if (networkService.isClient()) return;
        int previousLevel = levelService.getLevel();
        levelService.levelDown();
        int newLevel = levelService.getLevel();
        if (newLevel < previousLevel) shipUpgrades.removeLevelResources(previousLevel);
    }

    public void advanceAfterTakeoff() {
        if (!platformerState.consumeCompletedTakeoff()) return;

        String planetName = platformerState.getPlanetName();
        int completedLevel = levelService.getPlanetLevel(planetName);

        int targetLevel = Math.min(LevelService.MAX_LEVEL, completedLevel + 1);
        if (completedLevel == 4) {
            alignJupiterAndSaturn();
            levelService.unlockJupiterRoute();
        }
        int previousLevel = levelService.getLevel();
        while (levelService.getLevel() < targetLevel) {
            levelService.levelUp();
        }
        int newLevel = levelService.getLevel();
        if (newLevel > previousLevel) {
            for (int level = previousLevel + 1; level <= newLevel; level++) {
                shipUpgrades.grantLevelResources(level);
            }
        }
    }

    private void alignJupiterAndSaturn() {
        Planet jupiter = findPlanet("Jupiter");
        Planet saturn = findPlanet("Saturn");
        if (jupiter == null || saturn == null) return;
        saturn.setOrbitalAngle(jupiter.getOrbitalAngle());
        orbitalMechanics.update(jupiter, 0);
        orbitalMechanics.update(saturn, 0);
    }

    private Planet findPlanet(String name) {
        return planets.stream()
                .filter(planet -> planet.getName().equalsIgnoreCase(name))
                .findFirst().orElse(null);
    }

}