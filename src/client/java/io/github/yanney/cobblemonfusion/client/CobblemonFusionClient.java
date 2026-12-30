package io.github.yanney.cobblemonfusion.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.yanney.cobblemonfusion.network.FilmPayload;
import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import io.github.yanney.cobblemonfusion.network.HudPayload;
import io.github.yanney.cobblemonfusion.network.NoticePayload;
import io.github.yanney.cobblemonfusion.network.OpenSetupPayload;
import io.github.yanney.cobblemonfusion.network.ScenePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class CobblemonFusionClient implements ClientModInitializer {
    static final KeyMapping DEX_KEY = new KeyMapping("key.cobblemonfusion.dex", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_J, "key.categories.cobblemonfusion");
    static final KeyMapping HUD_KEY = new KeyMapping("key.cobblemonfusion.hud", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H, "key.categories.cobblemonfusion");
    static final KeyMapping FILM_KEY = new KeyMapping("key.cobblemonfusion.film", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_N, "key.categories.cobblemonfusion");

    @Override
    public void onInitializeClient() {
        BattleKey.register();
        ClientPlayNetworking.registerGlobalReceiver(OpenSetupPayload.TYPE, (payload, context) ->
                context.client().execute(() -> context.client().setScreen(new SetupScreen(payload))));
        ClientPlayNetworking.registerGlobalReceiver(HudPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientGameState.onHud(payload)));
        ClientPlayNetworking.registerGlobalReceiver(FusionRevealPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    ClientGameState.onReveal(payload);
                    BrollMarks.reveal(payload);
                }));
        ClientPlayNetworking.registerGlobalReceiver(ScenePayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    Scenes.play(payload);
                    BrollMarks.scene(payload);
                }));
        ClientPlayNetworking.registerGlobalReceiver(NoticePayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    Notices.add(payload);
                    BrollMarks.notice(payload);
                }));
        KeyBindingHelper.registerKeyBinding(DEX_KEY);
        KeyBindingHelper.registerKeyBinding(HUD_KEY);
        KeyBindingHelper.registerKeyBinding(FILM_KEY);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            FusionHud.tick();
            while (DEX_KEY.consumeClick()) {
                if (client.screen == null) client.setScreen(new FusiodexScreen());
            }
            while (HUD_KEY.consumeClick()) ClientGameState.toggleHud();
            while (FILM_KEY.consumeClick()) {
                if (client.player != null && ClientPlayNetworking.canSend(FilmPayload.TYPE)) {
                    ClientPlayNetworking.send(new FilmPayload(client.player.isShiftKeyDown()));
                }
            }
        });
        HudRenderCallback.EVENT.register(FusionHud::render);
        HudRenderCallback.EVENT.register(Scenes::render);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientGameState.disconnect());
    }
}
