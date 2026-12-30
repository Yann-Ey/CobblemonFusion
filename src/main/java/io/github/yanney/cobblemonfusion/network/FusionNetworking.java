package io.github.yanney.cobblemonfusion.network;

import io.github.yanney.cobblemonfusion.film.FilmMode;
import io.github.yanney.cobblemonfusion.game.GameSetup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Paquets : menu de début de partie, carte de fusion, tableau de partie, scènes et notifications. */
public final class FusionNetworking {
    private FusionNetworking() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(OpenSetupPayload.TYPE, OpenSetupPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FusionRevealPayload.TYPE, FusionRevealPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HudPayload.TYPE, HudPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ScenePayload.TYPE, ScenePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(NoticePayload.TYPE, NoticePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(StartGamePayload.TYPE, StartGamePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(StartGamePayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            player.getServer().execute(() -> GameSetup.receive(player, payload));
        });
        PayloadTypeRegistry.playC2S().register(FilmPayload.TYPE, FilmPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(FilmPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            player.getServer().execute(() -> FilmMode.press(player, payload.redo()));
        });
    }
}
