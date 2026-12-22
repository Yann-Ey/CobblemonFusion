package io.github.yanney.cobblemonfusion.fusion;

import com.arnau.fusionmon.fusion.FusionData;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.pokemon.PokemonCapturedEvent;
import com.cobblemon.mod.common.pokemon.Pokemon;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.game.GameManager;
import io.github.yanney.cobblemonfusion.game.Show;
import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

/** Pendant une partie, annonce à tous la capture d'un légendaire ou d'un shiny (les boss ont leur propre annonce). */
public final class CaptureNews {
    private CaptureNews() {}

    public static void register() {
        CobblemonEvents.POKEMON_CAPTURED.subscribe(Priority.NORMAL, (Consumer<PokemonCapturedEvent>) CaptureNews::onCaptured);
    }

    private static void onCaptured(PokemonCapturedEvent event) {
        Pokemon pokemon = event.getPokemon();
        if (!GameManager.isRunning() || BossFusion.isBoss(pokemon)) return;
        ServerPlayer player = event.getPlayer();
        try {
            int rarity = rarity(pokemon, player);
            if (rarity == FusionRevealPayload.COMMON) return;
            boolean legendary = rarity == FusionRevealPayload.LEGENDARY;
            ChatFormatting color = legendary ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD;
            Component name = pokemon.getDisplayName(false);
            Show.notice(player, Component.translatable("notice.cobblemonfusion.captured", name).withStyle(color),
                    Component.translatable(legendary ? "capture.cobblemonfusion.legendary" : "capture.cobblemonfusion.shiny",
                            player.getDisplayName(), name).withStyle(color));
        } catch (Exception e) {
            CobblemonFusion.LOGGER.error("Annonce de capture de {}", player.getName().getString(), e);
        }
    }

    /** Une fusion compte comme légendaire si sa tête ou son corps l'est. */
    public static int rarity(Pokemon pokemon, ServerPlayer player) {
        Pokemon body = FusionData.isFusion(pokemon)
                ? FusionData.readBody(pokemon, player.serverLevel().registryAccess()) : null;
        return FusionReveal.rarity(pokemon.getSpecies(), body == null ? null : body.getSpecies(), pokemon.getShiny());
    }
}
