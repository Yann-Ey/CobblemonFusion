package io.github.yanney.cobblemonfusion.game;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.reflect.TypeToken;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import io.github.yanney.cobblemonfusion.network.HudPayload;
import io.github.yanney.cobblemonfusion.network.ScenePayload;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

/** Compteurs de la partie, annoncés à la fin (fusions trouvées, boss battus ou capturés, duel gagné). */
public final class GameStats {
    private static final class Stats {
        String name;
        int fusions, bossesDefeated, bossesCaptured, duelsWon;
        /** Types de blocs dont ce joueur a déjà sorti la fusion pendant la partie. */
        final Set<String> discovered = new HashSet<>();
    }

    private static final Map<UUID, Stats> STATS = new LinkedHashMap<>();

    private GameStats() {}

    static JsonElement save() {
        return new Gson().toJsonTree(STATS);
    }

    static void load(JsonElement saved) {
        STATS.clear();
        STATS.putAll(new Gson().fromJson(saved, new TypeToken<LinkedHashMap<UUID, Stats>>() {}));
    }

    public static void reset() {
        STATS.clear();
    }

    private static Stats of(ServerPlayer p) {
        Stats s = STATS.computeIfAbsent(p.getUUID(), id -> new Stats());
        s.name = p.getGameProfile().getName();
        return s;
    }

    static ScenePayload.Side side(ServerPlayer p) {
        Stats s = of(p);
        return new ScenePayload.Side(s.name, Show.party(p).size(), s.fusions, s.bossesDefeated + s.bossesCaptured, s.duelsWon);
    }

    public static void fusionFound(ServerPlayer p) {
        of(p).fusions++;
    }

    /** Note le bloc comme découvert ; renvoie true la première fois pour ce joueur. */
    public static boolean discover(ServerPlayer p, String blockId) {
        return of(p).discovered.add(blockId);
    }

    /** Lignes du tableau de partie, dans l'ordre d'arrivée des joueurs connectés. */
    public static List<HudPayload.Row> rows(MinecraftServer server) {
        List<HudPayload.Row> rows = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isSpectator()) continue;
            Stats s = STATS.get(p.getUUID());
            Teams.Side side = Teams.enabled() ? Teams.sideOf(p) : null;
            rows.add(new HudPayload.Row(p.getGameProfile().getName(), side == null ? -1 : side.ordinal(),
                    s == null ? 0 : s.fusions, s == null ? 0 : s.discovered.size(),
                    s == null ? 0 : s.bossesDefeated + s.bossesCaptured));
        }
        return rows;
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
        if (!FusionConfig.get().game.endOfGameStats) return;
        // Un joueur qui n'a rien trouvé apparaît quand même, à zéro.
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!p.isSpectator()) of(p);
        if (STATS.isEmpty()) return;
        server.getPlayerList().broadcastSystemMessage(Component.translatable("stats.cobblemonfusion.title")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        for (Stats s : STATS.values()) {
            server.getPlayerList().broadcastSystemMessage(Component.translatable("stats.cobblemonfusion.line",
                    s.name, s.fusions, s.bossesDefeated, s.bossesCaptured, s.duelsWon).withStyle(ChatFormatting.YELLOW), false);
        }
    }
}
