package project.aoop.space_sandbox.engine;

import project.aoop.space_sandbox.config.PhysicsConfig;
import project.aoop.space_sandbox.platformer.Biome;
import project.aoop.space_sandbox.platformer.GeneratedLevel;
import project.aoop.space_sandbox.platformer.LevelCompleted;
import project.aoop.space_sandbox.platformer.LevelGenerator;
import project.aoop.space_sandbox.platformer.PlatformerEnemy;
import project.aoop.space_sandbox.platformer.PlatformerEnemySpawner;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Builds the immutable parts of a platformer entry away from the game loop. */
final class PlatformerEntryPreparer {

    private final LevelGenerator levelGenerator;
    private final PlatformerEnemySpawner enemySpawner;

    PlatformerEntryPreparer(LevelGenerator levelGenerator,
                            PlatformerEnemySpawner enemySpawner) {
        this.levelGenerator = levelGenerator;
        this.enemySpawner = enemySpawner;
    }

    CompletableFuture<PreparedPlatformerEntry> prepare(Biome biome, int enemyCount) {
        return CompletableFuture.supplyAsync(() -> {
            GeneratedLevel level = levelGenerator.generate(biome);
            List<PlatformerEnemy> enemies = enemySpawner.spawn(
                    level,
                    PhysicsConfig.PLATFORMER_START_X,
                    PhysicsConfig.platformerDifficultyForPlanet(biome.name()),
                    enemyCount);
            return new PreparedPlatformerEntry(
                    level,
                    new LevelCompleted(biome.name(), biome.levelSeed()),
                    enemies,
                    enemyCount);
        });
    }

    record PreparedPlatformerEntry(
            GeneratedLevel level,
            LevelCompleted completion,
            List<PlatformerEnemy> enemies,
            int enemyCount) {}
}