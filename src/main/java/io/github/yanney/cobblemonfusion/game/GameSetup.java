package io.github.yanney.cobblemonfusion.game;

import io.github.yanney.cobblemonfusion.config.FusionConfig;
import io.github.yanney.cobblemonfusion.network.OpenSetupPayload;
import io.github.yanney.cobblemonfusion.network.SetupOption;
import io.github.yanney.cobblemonfusion.network.StartGamePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

import static io.github.yanney.cobblemonfusion.network.SetupOption.BOOL;
import static io.github.yanney.cobblemonfusion.network.SetupOption.MINUTES;
import static io.github.yanney.cobblemonfusion.network.SetupOption.NUMBER;
import static io.github.yanney.cobblemonfusion.network.SetupOption.ONE_IN;
import static io.github.yanney.cobblemonfusion.network.SetupOption.PERCENT;
import static io.github.yanney.cobblemonfusion.network.SetupOption.SECONDS;

/** Menu de début de partie : les réglages modifiables au clic, lus et écrits dans la config. */
public final class GameSetup {
    private GameSetup() {}

    private static int b(boolean v) {
        return v ? 1 : 0;
    }

    private static int pct(double v) {
        return (int) Math.round(v * 100);
    }

    public static List<SetupOption> options() {
        FusionConfig c = FusionConfig.get();
        FusionConfig.GameSettings g = c.game;
        FusionConfig.BlockSettings bl = c.blocks;
        FusionConfig.TwistSettings t = c.twists;
        List<SetupOption> o = new ArrayList<>();
        // Partie
        o.add(new SetupOption("duration", "game", "minecraft:clock", MINUTES, g.defaultMinutes, g.minMinutes, g.maxMinutes, 5));
        o.add(new SetupOption("teams", "game", "minecraft:red_banner", BOOL, b(g.teams), 0, 1, 1));
        o.add(new SetupOption("offer_starter", "game", "cobblemon:poke_ball", BOOL, b(g.offerStarter), 0, 1, 1));
        o.add(new SetupOption("fuse_starter", "game", "minecraft:amethyst_shard", BOOL, b(g.fuseStarter), 0, 1, 1));
        o.add(new SetupOption("kit", "game", "minecraft:bread", BOOL, b(g.giveKit), 0, 1, 1));
        o.add(new SetupOption("end_stats", "game", "minecraft:writable_book", BOOL, b(g.endOfGameStats), 0, 1, 1));
        // Blocs
        o.add(new SetupOption("pokemon_chance", "blocks", "minecraft:grass_block", PERCENT, pct(bl.pokemonChance), 0, 100, 5));
        o.add(new SetupOption("item_chance", "blocks", "minecraft:chest", PERCENT, pct(bl.itemChance), 0, 100, 5));
        o.add(new SetupOption("min_level", "blocks", "minecraft:experience_bottle", NUMBER, bl.minLevel, 1, 100, 1));
        o.add(new SetupOption("max_level", "blocks", "minecraft:experience_bottle", NUMBER, bl.maxLevel, 1, 100, 1));
        o.add(new SetupOption("legendary_share", "blocks", "minecraft:nether_star", PERCENT, pct(bl.legendaryShare), 0, 50, 1));
        o.add(new SetupOption("shiny_one_in", "blocks", "minecraft:glowstone_dust", ONE_IN, bl.shinyOneIn, 2, 4096, 2));
        // Rebondissements
        o.add(new SetupOption("mid_duel", "twists", "minecraft:iron_sword", BOOL, b(t.midDuel), 0, 1, 1));
        o.add(new SetupOption("duel_percent", "twists", "minecraft:clock", PERCENT, t.duelAtPercent, 10, 90, 5));
        o.add(new SetupOption("boss", "twists", "minecraft:dragon_head", BOOL, b(t.bosses), 0, 1, 1));
        o.add(new SetupOption("boss_one_in", "twists", "minecraft:ender_eye", ONE_IN, t.bossOneIn, 10, 5000, 10));
        o.add(new SetupOption("boss_level", "twists", "minecraft:experience_bottle", NUMBER, t.bossLevel, 1, 100, 5));
        o.add(new SetupOption("boss_catch", "twists", "cobblemon:ultra_ball", PERCENT, pct(t.bossCatchMultiplier), 1, 100, 1));
        // Arène
        o.add(new SetupOption("arena_level", "arena", "minecraft:experience_bottle", NUMBER, g.arenaLevel, 1, 100, 5));
        o.add(new SetupOption("heal", "arena", "minecraft:glistering_melon_slice", BOOL, b(g.healInArena), 0, 1, 1));
        o.add(new SetupOption("countdown", "arena", "minecraft:note_block", SECONDS, g.arenaCountdownSeconds, 0, 60, 5));
        o.add(new SetupOption("arena_structure", "arena", "minecraft:bricks", BOOL, b(g.useArenaStructure), 0, 1, 1));
        o.add(new SetupOption("auto_battle", "arena", "cobblemon:poke_ball", BOOL, b(g.autoBattle), 0, 1, 1));
        o.add(new SetupOption("arena_lights", "arena", "minecraft:glowstone", BOOL, b(g.arenaLights), 0, 1, 1));
        return o;
    }

    /** Applique une valeur venue du menu (bornée par la définition du réglage). */
    private static void apply(List<SetupOption> defs, String key, int value) {
        SetupOption def = null;
        for (SetupOption o : defs) if (o.key().equals(key)) def = o;
        if (def == null) return;
        int v = Math.max(def.min(), Math.min(def.max(), value));
        boolean on = v != 0;
        FusionConfig c = FusionConfig.get();
        FusionConfig.GameSettings g = c.game;
        FusionConfig.BlockSettings bl = c.blocks;
        FusionConfig.TwistSettings t = c.twists;
        switch (key) {
            case "duration" -> g.defaultMinutes = v;
            case "teams" -> g.teams = on;
            case "offer_starter" -> g.offerStarter = on;
            case "fuse_starter" -> g.fuseStarter = on;
            case "kit" -> g.giveKit = on;
            case "end_stats" -> g.endOfGameStats = on;
            case "pokemon_chance" -> bl.pokemonChance = v / 100.0;
            case "item_chance" -> bl.itemChance = v / 100.0;
            case "min_level" -> bl.minLevel = v;
            case "max_level" -> bl.maxLevel = v;
            case "legendary_share" -> bl.legendaryShare = v / 100.0;
            case "shiny_one_in" -> bl.shinyOneIn = v;
            case "mid_duel" -> t.midDuel = on;
            case "duel_percent" -> t.duelAtPercent = v;
            case "boss" -> t.bosses = on;
            case "boss_one_in" -> t.bossOneIn = v;
            case "boss_level" -> t.bossLevel = v;
            case "boss_catch" -> t.bossCatchMultiplier = v / 100.0;
            case "arena_level" -> g.arenaLevel = v;
            case "heal" -> g.healInArena = on;
            case "countdown" -> g.arenaCountdownSeconds = v;
            case "arena_structure" -> g.useArenaStructure = on;
            case "arena_lights" -> g.arenaLights = on;
            case "auto_battle" -> g.autoBattle = on;
            default -> {}
        }
    }

    public static void open(ServerPlayer player) {
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        MinecraftServer server = player.getServer();
        List<String> names = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) names.add(p.getGameProfile().getName());
        ServerPlayNetworking.send(player, new OpenSetupPayload(options(), names, GameManager.isRunning(),
                (int) GameManager.secondsLeft()));
    }

    /** Réception du menu : enregistre les réglages puis lance ou arrête la partie. Réservé aux opérateurs. */
    public static void receive(ServerPlayer player, StartGamePayload payload) {
        if (!player.hasPermissions(2)) return;
        List<SetupOption> defs = options();
        int n = Math.min(payload.keys().size(), payload.values().size());
        for (int i = 0; i < n; i++) apply(defs, payload.keys().get(i), payload.values().get(i));
        FusionConfig.applyAndSave();
        MinecraftServer server = player.getServer();
        switch (payload.action()) {
            case StartGamePayload.START -> GameManager.start(server, FusionConfig.get().game.defaultMinutes);
            case StartGamePayload.STOP -> GameManager.stop(server, true);
            default -> {}
        }
    }
}
