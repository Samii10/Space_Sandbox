package project.aoop.space_sandbox.service;

import org.junit.jupiter.api.Test;
import project.aoop.space_sandbox.entity.EnemyKind;
import project.aoop.space_sandbox.entity.EnemyShip;
import project.aoop.space_sandbox.entity.RemoteShip;
import project.aoop.space_sandbox.entity.Star;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnemyWeaponSystemTest {

    @Test
    void bossPlasmaKeepsConfiguredVolleyAndCooldown() {
        LevelService levels = new LevelService();
        CombatService combat = new CombatService(
                levels, new Star(), List.of(), new RemoteShip());
        EnemyWeaponSystem weapons = new EnemyWeaponSystem(combat, levels, new Random(1));
        EnemyShip boss = new EnemyShip(EnemyKind.BOSS_LOW, 0, 0, 0, 1);

        weapons.firePlasma(boss, 0.5, EnemySector.forLevel(4), 4);

        assertEquals(3, combat.getBullets().size());
        assertEquals(14, combat.getBullets().getFirst().getDamage());
        assertEquals(1.3, boss.getFireCooldown(), 1e-9);
    }
}