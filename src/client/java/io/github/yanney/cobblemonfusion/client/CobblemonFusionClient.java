package io.github.yanney.cobblemonfusion.client;

import io.github.yanney.cobblemonfusion.network.OpenSetupPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class CobblemonFusionClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(OpenSetupPayload.TYPE, (payload, context) ->
                context.client().execute(() -> context.client().setScreen(new SetupScreen(payload))));
    }
}
