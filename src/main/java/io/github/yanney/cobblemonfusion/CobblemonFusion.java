package io.github.yanney.cobblemonfusion;

import io.github.yanney.cobblemonfusion.command.FusionCommands;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import io.github.yanney.cobblemonfusion.film.FilmMode;
import io.github.yanney.cobblemonfusion.fusion.BlockDrops;
import io.github.yanney.cobblemonfusion.fusion.BossFusion;
import io.github.yanney.cobblemonfusion.fusion.CaptureNews;
import io.github.yanney.cobblemonfusion.fusion.StarterFusion;
import io.github.yanney.cobblemonfusion.game.ArenaBattles;
import io.github.yanney.cobblemonfusion.game.ArenaStructure;
import io.github.yanney.cobblemonfusion.game.GameManager;
import io.github.yanney.cobblemonfusion.game.MidDuel;
import io.github.yanney.cobblemonfusion.network.FusionNetworking;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cobblemon Fusion : chaque bloc cassé peut faire sortir une fusion Pokémon (via Project Fusion) ou un objet,
 * pendant une partie chronométrée en 1 contre 1 ou 2 contre 2, avec mini-duel à mi-partie, boss fusion géants
 * et combat final dans l'arène.
 */
public class CobblemonFusion implements ModInitializer {
    public static final String MOD_ID = "cobblemonfusion";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        FusionConfig.load();
        FusionNetworking.register();
        ArenaBattles.register();
        MidDuel.register();
        BossFusion.register();
        StarterFusion.register();
        CaptureNews.register();
        PlayerBlockBreakEvents.AFTER.register(BlockDrops::onBreak);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> FusionCommands.register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            GameManager.tick(server);
            ArenaStructure.tickPaste(server);
            ArenaStructure.tickLights(server);
            ArenaBattles.tick(server);
            MidDuel.tick(server);
            BossFusion.tick(server);
            FilmMode.tick(server);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> GameManager.onJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> FilmMode.stop(handler.player));
        ArenaStructure.register();
        ServerLifecycleEvents.SERVER_STARTED.register(GameManager::restore);
        ServerLifecycleEvents.SERVER_STOPPING.register(GameManager::shutdown);
        ServerLifecycleEvents.SERVER_STOPPING.register(FilmMode::stopAll);
        PlayerSaves.register();
        LOGGER.info("Cobblemon Fusion chargé");
    }
}
