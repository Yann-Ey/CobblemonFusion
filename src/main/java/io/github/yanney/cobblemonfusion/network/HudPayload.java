package io.github.yanney.cobblemonfusion.network;

import io.github.yanney.cobblemonfusion.CobblemonFusion;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Serveur → client, une fois par seconde pendant une partie : de quoi dessiner le petit tableau de partie.
 *
 * @param running     false : partie finie, le client cache le tableau
 * @param gameId      identifiant de la partie
 * @param secondsLeft temps restant
 * @param nextEvent   {@link #EVENT_NONE}, {@link #EVENT_DUEL}, {@link #EVENT_DUEL_NOW} ou {@link #EVENT_ARENA}
 * @param eventIn     secondes avant le prochain événement
 * @param rows        une ligne par joueur
 */
public record HudPayload(boolean running, int gameId, int secondsLeft, int nextEvent, int eventIn, List<Row> rows)
        implements CustomPacketPayload {
    public static final int EVENT_NONE = 0, EVENT_DUEL = 1, EVENT_DUEL_NOW = 2, EVENT_ARENA = 3;

    /** Un joueur : nom, équipe (-1 aucune, 0 rouge, 1 bleue), fusions sorties, blocs découverts, boss battus/capturés. */
    public record Row(String name, int side, int fusions, int discoveries, int bosses) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Row::name,
                ByteBufCodecs.VAR_INT, Row::side,
                ByteBufCodecs.VAR_INT, Row::fusions,
                ByteBufCodecs.VAR_INT, Row::discoveries,
                ByteBufCodecs.VAR_INT, Row::bosses,
                Row::new);
    }

    public static final Type<HudPayload> TYPE = new Type<>(CobblemonFusion.id("hud"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HudPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, HudPayload::running,
            ByteBufCodecs.INT, HudPayload::gameId,
            ByteBufCodecs.VAR_INT, HudPayload::secondsLeft,
            ByteBufCodecs.VAR_INT, HudPayload::nextEvent,
            ByteBufCodecs.VAR_INT, HudPayload::eventIn,
            Row.CODEC.apply(ByteBufCodecs.list()), HudPayload::rows,
            HudPayload::new);

    public static HudPayload stopped() {
        return new HudPayload(false, 0, 0, EVENT_NONE, 0, List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
