package io.github.yanney.boutonabonner;

import com.bigdadguys.projectfusion.FusionData;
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
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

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
        return isButton(FusionData.head(aspects))
                || SPECIES.contains(entity.getPokemon().getSpecies().getResourceIdentifier().getPath());
    }

    private static boolean isButton(FusionData.Head head) {
        return head != null && SPECIES.contains(head.species().substring(head.species().indexOf(':') + 1));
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

    /**
     * Montre un état du bouton (null = relevé). Project Fusion range l'apparence de la tête dans un aspect codé :
     * si le bouton est la tête, c'est là que son état doit aller.
     */
    private static void show(Pokemon pokemon, String state) {
        Set<String> aspects = withState(pokemon.getForcedAspects(), state);
        FusionData.Head head = FusionData.head(aspects);
        if (isButton(head)) {
            aspects.remove(FusionData.find(aspects));
            aspects.add(FusionData.aspect(new FusionData.Head(head.species(), head.form(),
                    withState(head.aspects(), state), head.look())));
        }
        pokemon.setForcedAspects(aspects);
        pokemon.updateAspects();
    }

    private static Set<String> withState(Set<String> aspects, String state) {
        Set<String> result = new TreeSet<>(aspects);
        result.remove(PRESSED);
        result.remove(CLICKED);
        if (state != null) result.add(state);
        return result;
    }
}
