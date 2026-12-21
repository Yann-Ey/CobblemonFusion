package io.github.yanney.cobblemonfusion.game;

import io.github.yanney.cobblemonfusion.config.FusionConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Compteurs de la partie, annoncés à la fin (fusions trouvées, boss battus ou capturés, duel gagné). */
public final class GameStats {
    private static final class Stats {
        String name;
        int fusions, bossesDefeated, bossesCaptured, duelsWon;
    }

    private static final Map<UUID, Stats> STATS = new LinkedHashMap<>();

    private GameStats() {}

    public static void reset() {
        STATS.clear();
    }

    private static Stats of(ServerPlayer p) {
        Stats s = STATS.computeIfAbsent(p.getUUID(), id -> new Stats());
        s.name = p.getGameProfile().getName();
        return s;
    }

    public static void fusionFound(ServerPlayer p) {
        of(p).fusions++;
    }

    public static void bossDefeated(ServerPlayer p) {
        of(p).bossesDefeated++;
    }

    public static void bossCaptured(ServerPlayer p) {
        of(p).bossesCaptured++;
    }

    public static void duelWon(ServerPlayer p) {
        of(p).duelsWon++;
    }

    public static void announce(MinecraftServer server) {
        if (!FusionConfig.get().game.endOfGameStats || STATS.isEmpty()) return;
        server.getPlayerList().broadcastSystemMessage(Component.translatable("stats.cobblemonfusion.title")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        for (Stats s : STATS.values()) {
            server.getPlayerList().broadcastSystemMessage(Component.translatable("stats.cobblemonfusion.line",
                    s.name, s.fusions, s.bossesDefeated, s.bossesCaptured, s.duelsWon).withStyle(ChatFormatting.YELLOW), false);
        }
    }
}
