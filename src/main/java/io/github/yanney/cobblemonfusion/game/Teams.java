package io.github.yanney.cobblemonfusion.game;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.reflect.TypeToken;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Équipes du mode 2 contre 2 : rouge et bleue. Choisies avec /fusion equipe, sinon tirées au sort au lancement.
 * Elles sont aussi posées dans le tableau des scores de Minecraft pour colorer les pseudos.
 */
public final class Teams {
    public enum Side {
        RED("rouge", ChatFormatting.RED), BLUE("bleu", ChatFormatting.BLUE);

        public final String id;
        public final ChatFormatting color;

        Side(String id, ChatFormatting color) {
            this.id = id;
            this.color = color;
        }

        public Component displayName() {
            return Component.translatable("team.cobblemonfusion." + id).withStyle(color);
        }
    }

    private static final Map<UUID, Side> CHOSEN = new LinkedHashMap<>();

    private Teams() {}

    static JsonElement save() {
        return new Gson().toJsonTree(CHOSEN);
    }

    static void load(JsonElement saved) {
        CHOSEN.clear();
        CHOSEN.putAll(new Gson().fromJson(saved, new TypeToken<LinkedHashMap<UUID, Side>>() {}));
    }

    public static boolean enabled() {
        return FusionConfig.get().game.teams;
    }

    public static void choose(ServerPlayer player, Side side) {
        CHOSEN.put(player.getUUID(), side);
        apply(player.getServer());
    }

    public static Side sideOf(ServerPlayer player) {
        return CHOSEN.get(player.getUUID());
    }

    /** Complète les équipes au lancement : les joueurs sans équipe vont dans la moins remplie. */
    public static void assign(MinecraftServer server, Random random) {
        List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
        CHOSEN.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        Collections.shuffle(players, random);
        for (ServerPlayer p : players) {
            if (p.isSpectator() || CHOSEN.containsKey(p.getUUID())) continue;
            CHOSEN.put(p.getUUID(), members(server, Side.RED).size() <= members(server, Side.BLUE).size() ? Side.RED : Side.BLUE);
        }
        apply(server);
    }

    public static List<ServerPlayer> members(MinecraftServer server, Side side) {
        List<ServerPlayer> list = new ArrayList<>();
        for (Map.Entry<UUID, Side> e : CHOSEN.entrySet()) {
            if (e.getValue() != side) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null) list.add(p);
        }
        return list;
    }

    private static void apply(MinecraftServer server) {
        Scoreboard board = server.getScoreboard();
        for (Side side : Side.values()) {
            String name = "cobblemonfusion_" + side.id;
            PlayerTeam team = board.getPlayerTeam(name);
            if (team == null) team = board.addPlayerTeam(name);
            team.setColor(side.color);
            team.setAllowFriendlyFire(false);
            for (ServerPlayer p : members(server, side)) board.addPlayerToTeam(p.getScoreboardName(), team);
        }
    }

    public static void clear(MinecraftServer server) {
        Scoreboard board = server.getScoreboard();
        for (Side side : Side.values()) {
            PlayerTeam team = board.getPlayerTeam("cobblemonfusion_" + side.id);
            if (team != null) board.removePlayerTeam(team);
        }
    }
}
