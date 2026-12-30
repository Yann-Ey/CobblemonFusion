package io.github.yanney.cobblemonfusion.network;

import io.github.yanney.cobblemonfusion.CobblemonFusion;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → serveur : appui sur la touche de tournage ; {@code redo} recommence la fusion en cours. */
public record FilmPayload(boolean redo) implements CustomPacketPayload {
    public static final Type<FilmPayload> TYPE = new Type<>(CobblemonFusion.id("film"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FilmPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, FilmPayload::redo, FilmPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
