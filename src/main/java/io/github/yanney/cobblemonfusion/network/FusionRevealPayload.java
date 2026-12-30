package io.github.yanney.cobblemonfusion.network;

import io.github.yanney.cobblemonfusion.CobblemonFusion;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Serveur → client : une fusion vient de sortir d'un bloc cassé par ce joueur. Le client affiche la carte
 * « tête + corps = fusion » (modèles 3D) et l'ajoute à son Fusiodex.
 *
 * @param block       bloc cassé (identifiant), sert d'icône
 * @param head        espèce de la tête (identifiant Cobblemon)
 * @param body        espèce du corps
 * @param fusionName  nom affiché de la fusion (calculé par Project Fusion)
 * @param aspects     aspects du Pokémon fusionné : c'est grâce à eux que Project Fusion dessine le modèle fusionné
 * @param rarity      {@link #COMMON}, {@link #SHINY}, {@link #LEGENDARY} ou {@link #BOSS}
 * @param firstTime   premier bloc de ce type qui donne sa fusion à ce joueur pendant la partie
 * @param gameId      identifiant de la partie (le Fusiodex se vide quand il change)
 */
public record FusionRevealPayload(String block, String head, String body, String fusionName, List<String> aspects,
                                  int rarity, boolean firstTime, int gameId) implements CustomPacketPayload {
    public static final int COMMON = 0, SHINY = 1, LEGENDARY = 2, BOSS = 3;

    private static final StreamCodec<RegistryFriendlyByteBuf, List<String>> STRINGS =
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).cast();

    public static final Type<FusionRevealPayload> TYPE = new Type<>(CobblemonFusion.id("fusion_reveal"));
    // Plus de 6 champs : StreamCodec.composite ne suffit pas, on écrit l'encodage à la main.
    public static final StreamCodec<RegistryFriendlyByteBuf, FusionRevealPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, p.block);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.head);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.body);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.fusionName);
                STRINGS.encode(buf, p.aspects);
                buf.writeVarInt(p.rarity);
                buf.writeBoolean(p.firstTime);
                buf.writeInt(p.gameId);
            },
            buf -> new FusionRevealPayload(ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), STRINGS.decode(buf),
                    buf.readVarInt(), buf.readBoolean(), buf.readInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
