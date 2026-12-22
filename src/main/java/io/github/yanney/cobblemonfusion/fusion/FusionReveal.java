package io.github.yanney.cobblemonfusion.fusion;

import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import io.github.yanney.cobblemonfusion.game.GameManager;
import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;

/** Mise en scène d'une fusion qui sort : particules selon la rareté et carte « tête + corps = fusion » côté client. */
public final class FusionReveal {
    private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(new Vector3f(1f, 0.8f, 0.2f), 1.4f);
    private static final DustParticleOptions PURPLE_DUST = new DustParticleOptions(new Vector3f(0.75f, 0.3f, 1f), 1.6f);

    private FusionReveal() {}

    public static int rarity(Species head, Species body, boolean shiny) {
        if (FusionFactory.isRare(head) || FusionFactory.isRare(body)) return FusionRevealPayload.LEGENDARY;
        return shiny ? FusionRevealPayload.SHINY : FusionRevealPayload.COMMON;
    }

    /** Particules et son à l'endroit où la fusion apparaît. */
    public static void effects(ServerLevel level, Vec3 at, int rarity) {
        switch (rarity) {
            case FusionRevealPayload.LEGENDARY -> {
                // Colonne de lumière visible de loin, comme une balise, puis éclat de totem.
                for (int i = 0; i < 24; i++) {
                    level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + i * 0.5, at.z, 2, 0.05, 0.1, 0.05, 0.01);
                    level.sendParticles(PURPLE_DUST, at.x, at.y + i * 0.5, at.z, 2, 0.15, 0.1, 0.15, 0);
                }
                level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y + 1, at.z, 60, 0.6, 0.8, 0.6, 0.4);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 1.2f);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.BLOCKS, 0.4f, 1.6f);
            }
            case FusionRevealPayload.SHINY -> {
                level.sendParticles(GOLD_DUST, at.x, at.y + 0.8, at.z, 40, 0.5, 0.6, 0.5, 0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.8, at.z, 30, 0.5, 0.6, 0.5, 0.2);
                level.sendParticles(ParticleTypes.FIREWORK, at.x, at.y + 1.2, at.z, 25, 0.2, 0.2, 0.2, 0.15);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1f, 1.6f);
            }
            default -> {
                level.sendParticles(ParticleTypes.WITCH, at.x, at.y + 0.6, at.z, 25, 0.4, 0.5, 0.4, 0.05);
                level.sendParticles(PURPLE_DUST, at.x, at.y + 0.6, at.z, 12, 0.4, 0.5, 0.4, 0);
            }
        }
    }

    /** Envoie la carte au joueur qui a cassé le bloc (s'il a le mod côté client). Renvoie true si elle est partie. */
    public static boolean card(ServerPlayer player, String blockId, Species head, Species body, Pokemon fusion, int rarity,
                            boolean firstTime) {
        if (!ServerPlayNetworking.canSend(player, FusionRevealPayload.TYPE)) return false;
        ServerPlayNetworking.send(player, new FusionRevealPayload(blockId, head.resourceIdentifier.toString(),
                body.resourceIdentifier.toString(), fusion.getDisplayName(false).getString(),
                new ArrayList<>(fusion.getAspects()), rarity, firstTime, GameManager.gameId()));
        return true;
    }
}
