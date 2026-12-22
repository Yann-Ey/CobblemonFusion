package io.github.yanney.cobblemonfusion.network;

import io.github.yanney.cobblemonfusion.CobblemonFusion;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Serveur → client : joue une scène par-dessus le jeu.
 *
 * @param kind     {@link #SIGN} (enseigne), {@link #VERSUS} (duel), {@link #BOSS} (entrée d'un boss) {@link #HALL} (Panthéon)
 *                 ou {@link #COUNT} (une seconde du compte à rebours)
 * @param title    texte de l'enseigne ou titre du Panthéon
 * @param subtitle seconde ligne de l'enseigne
 * @param winners  Panthéon : nombre de gagnants, au début de {@code sides} (deux en 2 contre 2)
 * @param sides    joueurs : le premier camp du duel puis le second, ou les gagnants puis les autres
 * @param mons     le boss, ou l'équipe du gagnant
 */
public record ScenePayload(int kind, Component title, Component subtitle, int winners, List<Side> sides, List<Mon> mons)
        implements CustomPacketPayload {
    public static final int SIGN = 0, VERSUS = 1, BOSS = 2, HALL = 3, COUNT = 4;
    /** Durée de l'écran de duel : le combat ne doit commencer qu'après. */
    public static final int VERSUS_TICKS = 84;

    /** Un joueur : son nom, la taille de son équipe et ses scores. */
    public record Side(String name, int team, int fusions, int bosses, int duelsWon) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Side> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Side::name,
                ByteBufCodecs.VAR_INT, Side::team,
                ByteBufCodecs.VAR_INT, Side::fusions,
                ByteBufCodecs.VAR_INT, Side::bosses,
                ByteBufCodecs.VAR_INT, Side::duelsWon,
                Side::new);
    }

    /** Un Pokémon à dessiner ; {@code dex} vaut 0 pour une fusion ou une forme spéciale, qui n'ont pas d'image. */
    public record Mon(Component name, ResourceLocation species, int dex, List<String> aspects, int level) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Mon> CODEC = StreamCodec.composite(
                ComponentSerialization.STREAM_CODEC, Mon::name,
                ResourceLocation.STREAM_CODEC, Mon::species,
                ByteBufCodecs.VAR_INT, Mon::dex,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Mon::aspects,
                ByteBufCodecs.VAR_INT, Mon::level,
                Mon::new);

        public boolean shiny() {
            return aspects.contains("shiny");
        }
    }

    public static final Type<ScenePayload> TYPE = new Type<>(CobblemonFusion.id("scene"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ScenePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ScenePayload::kind,
            ComponentSerialization.STREAM_CODEC, ScenePayload::title,
            ComponentSerialization.STREAM_CODEC, ScenePayload::subtitle,
            ByteBufCodecs.VAR_INT, ScenePayload::winners,
            Side.CODEC.apply(ByteBufCodecs.list()), ScenePayload::sides,
            Mon.CODEC.apply(ByteBufCodecs.list()), ScenePayload::mons,
            ScenePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
