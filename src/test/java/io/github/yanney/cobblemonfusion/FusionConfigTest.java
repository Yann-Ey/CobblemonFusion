package io.github.yanney.cobblemonfusion;

import io.github.yanney.cobblemonfusion.config.FusionConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les réglages par défaut respectent les choix de Yann (21/12) et restent cohérents. */
class FusionConfigTest {
    private final FusionConfig config = new FusionConfig();

    @Test
    void gameLastsOneHourByDefaultAndCanGoToTwo() {
        assertTrue(config.game.defaultMinutes == 60, "1 h par défaut");
        assertTrue(config.game.maxMinutes >= 120, "il faut pouvoir régler 2 h");
        assertTrue(config.game.minMinutes <= config.game.defaultMinutes);
    }

    @Test
    void validatedTwistsAreOnByDefault() {
        assertTrue(config.twists.midDuel, "mini-duel validé par Yann");
        assertTrue(config.twists.bosses, "boss fusion géants validés par Yann");
        assertTrue(config.twists.bossCatchMultiplier < 0.5, "capturer un boss doit être vraiment difficile");
    }

    @Test
    void blocksGiveBothFusionsAndItems() {
        assertTrue(config.blocks.pokemonChance > 0 && config.blocks.itemChance > 0);
        assertTrue(config.blocks.minLevel <= config.blocks.maxLevel);
        assertTrue(!config.blocks.itemPool.isEmpty());
        assertTrue(config.blocks.legendaryShare < 0.2, "les légendaires doivent rester rares");
    }
}
