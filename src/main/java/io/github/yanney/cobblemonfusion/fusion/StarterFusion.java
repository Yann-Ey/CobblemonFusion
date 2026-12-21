package io.github.yanney.cobblemonfusion.fusion;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.starter.StarterChosenEvent;
import com.arnau.fusionmon.fusion.FusionService;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import io.github.yanney.cobblemonfusion.game.GameManager;

import java.util.function.Consumer;

/** Pendant une partie, le starter choisi est aussitôt fusionné avec une espèce tirée au sort. */
public final class StarterFusion {
    private StarterFusion() {}

    public static void register() {
        CobblemonEvents.STARTER_CHOSEN.subscribe(Priority.NORMAL, (Consumer<StarterChosenEvent>) StarterFusion::onChosen);
    }

    private static void onChosen(StarterChosenEvent event) {
        if (!GameManager.isRunning() || !FusionConfig.get().game.fuseStarter) return;
        try {
            var starter = event.getPokemon();
            var body = FusionFactory.randomSpecies(GameManager.random(), FusionConfig.get().blocks.legendaryShare)
                    .create(starter.getLevel());
            FusionService.makeFusion(event.getPlayer().serverLevel().registryAccess(), starter, body, false, false);
        } catch (Exception e) {
            CobblemonFusion.LOGGER.error("Fusion du starter de {}", event.getPlayer().getName().getString(), e);
        }
    }
}
