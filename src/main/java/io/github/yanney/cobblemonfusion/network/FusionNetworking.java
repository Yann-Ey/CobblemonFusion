package io.github.yanney.cobblemonfusion.network;

import io.github.yanney.cobblemonfusion.game.GameSetup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Paquets : menu de début de partie, carte de fusion, tableau de partie. */
public final class FusionNetworking {
    private FusionNetworking() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(OpenSetupPayload.TYPE, OpenSetupPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FusionRevealPayload.TYPE, FusionRevealPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HudPayload.TYPE, HudPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(StartGamePayload.TYPE, StartGamePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(StartGamePayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            player.getServer().execute(() -> GameSetup.receive(player, payload));
        });
    }
}
