package io.github.yanney.boutonabonner;

import com.arnau.fusionmon.fusion.FusionAspects;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Le clic sur un Pokémon-bouton, seul ou fusionné : il s'enfonce, puis passe au gris (« ABONNÉ » / « SUIVI »).
 * Un second clic le remet à zéro, pour refaire la prise. Le reste (espèces, modèles) n'est que des fichiers.
 */
public final class BoutonAbonner implements ModInitializer {
    private static final Set<String> SPECIES = Set.of("abonnetoi", "suismoi");
    /** Aspects lus par les resolvers du bouton : enfoncé mais encore rouge, puis enfoncé et gris. */
    private static final String PRESSED = "bouton_enfonce", CLICKED = "bouton_clique";
    private static final int PRESS_TICKS = 5;

    /** Boutons en train de s'enfoncer, et le tick où ils passent au gris. */
    private static final Map<PokemonEntity, Integer> PRESSING = new HashMap<>();

    @Override
    public void onInitialize() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            // Accroupi, on garde le menu de Cobblemon ; avec un objet en main, l'usage normal de l'objet
            if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || player.isSecondaryUseActive()
                    || !player.getMainHandItem().isEmpty() || !(entity instanceof PokemonEntity button)
                    || !isButton(button)) {
                return InteractionResult.PASS;
            }
            if (level instanceof ServerLevel server) click(server, button);
            return InteractionResult.SUCCESS;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> PRESSING.entrySet().removeIf(entry -> {
            PokemonEntity button = entry.getKey();
            boolean gone = button.isRemoved();
            if (!gone && server.getTickCount() < entry.getValue()) return false;
            show(button.getPokemon(), CLICKED);
            if (!gone) celebrate((ServerLevel) button.level(), button);
            return true;
        }));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PRESSING.clear());
    }

    private static boolean isButton(PokemonEntity entity) {
        // Les aspects de l'entité sont connus du serveur et du client, contrairement aux données de fusion
        Set<String> aspects = entity.getEntityData().get(PokemonEntity.Companion.getASPECTS());
        for (String species : SPECIES) {
            if (aspects.contains(FusionAspects.BODY_SPECIES_PREFIX + species)) return true;
        }
        return SPECIES.contains(entity.getPokemon().getSpecies().getResourceIdentifier().getPath());
    }

    private static void click(ServerLevel level, PokemonEntity button) {
        if (PRESSING.containsKey(button)) return;
        if (button.getPokemon().getForcedAspects().contains(CLICKED)) {
            show(button.getPokemon(), null);
            play(level, button, SoundEvents.STONE_BUTTON_CLICK_OFF, 1f);
            return;
        }
        show(button.getPokemon(), PRESSED);
        play(level, button, SoundEvents.STONE_BUTTON_CLICK_ON, 1f);
        PRESSING.put(button, level.getServer().getTickCount() + PRESS_TICKS);
    }

    private static void celebrate(ServerLevel level, PokemonEntity button) {
        play(level, button, SoundEvents.PLAYER_LEVELUP, 1.6f);
        level.sendParticles(ParticleTypes.HEART, button.getX(), button.getY() + button.getBbHeight() + 0.3, button.getZ(),
                8, button.getBbWidth() / 2, 0.3, button.getBbWidth() / 2, 0);
    }

    private static void play(ServerLevel level, PokemonEntity button, SoundEvent sound, float pitch) {
        level.playSound(null, button.blockPosition(), sound, SoundSource.NEUTRAL, 1f, pitch);
    }

    /** Montre un état du bouton (null = relevé), que le bouton soit la tête ou le corps de la fusion. */
    private static void show(Pokemon pokemon, String state) {
        Set<String> aspects = new HashSet<>(pokemon.getForcedAspects());
        for (String s : new String[]{PRESSED, CLICKED}) {
            aspects.remove(s);
            aspects.remove(FusionAspects.BODY_ASPECT_PREFIX + s);
        }
        if (state != null) {
            aspects.add(state);
            aspects.add(FusionAspects.BODY_ASPECT_PREFIX + state);
        }
        pokemon.setForcedAspects(aspects);
        pokemon.updateAspects();
    }
}
