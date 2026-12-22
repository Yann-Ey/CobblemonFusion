package io.github.yanney.cobblemonfusion.network;

import io.github.yanney.cobblemonfusion.CobblemonFusion;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;
import java.util.Optional;

/**
 * Serveur → client, une fois par seconde pendant une partie : de quoi dessiner le petit tableau de partie.
 *
 * @param running     false : partie finie, le client cache le tableau
 * @param gameId      identifiant de la partie
 * @param secondsLeft temps restant
 * @param nextEvent   {@link #EVENT_NONE}, {@link #EVENT_DUEL}, {@link #EVENT_DUEL_NOW} ou {@link #EVENT_ARENA}
 * @param eventIn     secondes avant le prochain événement
 * @param rows        une ligne par joueur
 * @param boss        boss fusion proche du joueur
 */
public record HudPayload(boolean running, int gameId, int secondsLeft, int nextEvent, int eventIn, List<Row> rows,
                         Optional<Boss> boss) implements CustomPacketPayload {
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

    /** Barre de boss : le Pokémon et ses PV restants en millièmes. */
    public record Boss(ScenePayload.Mon mon, int health) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Boss> CODEC = StreamCodec.composite(
                ScenePayload.Mon.CODEC, Boss::mon,
                ByteBufCodecs.VAR_INT, Boss::health,
                Boss::new);
    }

    public static final Type<HudPayload> TYPE = new Type<>(CobblemonFusion.id("hud"));
    // Plus de 6 champs : StreamCodec.composite ne suffit pas, on écrit l'encodage à la main.
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Row>> ROWS = Row.CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<Boss>> BOSS = ByteBufCodecs.optional(Boss.CODEC);
    public static final StreamCodec<RegistryFriendlyByteBuf, HudPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBoolean(p.running);
                buf.writeInt(p.gameId);
                buf.writeVarInt(p.secondsLeft);
                buf.writeVarInt(p.nextEvent);
                buf.writeVarInt(p.eventIn);
                ROWS.encode(buf, p.rows);
                BOSS.encode(buf, p.boss);
            },
            buf -> new HudPayload(buf.readBoolean(), buf.readInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    ROWS.decode(buf), BOSS.decode(buf)));

    public static HudPayload stopped() {
        return new HudPayload(false, 0, 0, EVENT_NONE, 0, List.of(), Optional.empty());
    }

    /** « 57:55 » ou « 1:12:00 ». */
    public static String clock(int seconds) {
        seconds = Math.max(0, seconds);
        return seconds >= 3600 ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
