package io.github.yanney.cobblemonfusion.game;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.google.gson.JsonObject;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import io.github.yanney.cobblemonfusion.fusion.BlockTable;
import io.github.yanney.cobblemonfusion.fusion.BossFusion;
import io.github.yanney.cobblemonfusion.network.HudPayload;
import io.github.yanney.cobblemonfusion.network.NoticePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Une partie : kit et starter fusionné, chrono en barre de boss, mini-duel à mi-partie, puis téléportation dans
 * l'arène (stade du mod gambling) avec tous les Pokémon au même niveau et combat final.
 */
public final class GameManager {
    private static boolean running;
    private static long totalTicks;
    private static long ticksLeft;
    private static ServerBossEvent bar;
    private static boolean arenaPrepared;
    private static boolean duelDone;
    /** Hasard de la partie : graine tirée au lancement (fixable avec /fusion debug seed pour rejouer). */
    private static Random random = new Random();
    private static Long forcedSeed;
    /** Identifiant de la partie en cours, envoyé au client (le Fusiodex se vide quand il change). */
    private static int gameId;
    /** Le collage progressif du stade commence au plus tard 60 s avant la fin. */
    private static final int ARENA_LEAD_SECONDS = 90;
    /** Un plantage fait perdre au plus 10 s de partie. */
    private static final int SAVE_EVERY_TICKS = 200;

    private GameManager() {}

    public static boolean isRunning() {
        return running;
    }

    public static long secondsLeft() {
        return ticksLeft / 20;
    }

    public static Random random() {
        return random;
    }

    public static int gameId() {
        return gameId;
    }

    /** La prochaine partie utilisera cette graine (tables des blocs et tirages identiques). */
    public static void forceSeed(Long seed) {
        forcedSeed = seed;
    }

    public static void start(MinecraftServer server, int minutes) {
        FusionConfig.GameSettings cfg = FusionConfig.get().game;
        minutes = Math.max(cfg.minMinutes, Math.min(cfg.maxMinutes, minutes));
        stop(server, false);
        long seed = forcedSeed != null ? forcedSeed : new Random().nextLong();
        random = new Random(seed);
        gameId = (int) (seed ^ (seed >>> 32) ^ System.nanoTime());
        BlockTable.reset(seed);
        running = true;
        duelDone = false;
        totalTicks = minutes * 60L * 20L;
        ticksLeft = totalTicks;
        GameStats.reset();
        if (Teams.enabled()) Teams.assign(server, random);
        bar = newBar();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            bar.addPlayer(p);
            if (cfg.giveKit) giveKit(p, cfg);
            Component sub = Teams.enabled() && Teams.sideOf(p) != null
                    ? Component.translatable("game.cobblemonfusion.start.team", minutes, Teams.sideOf(p).displayName())
                    : Component.translatable("game.cobblemonfusion.start.subtitle", minutes);
            Show.sign(p, Component.translatable("game.cobblemonfusion.start.title").withStyle(ChatFormatting.LIGHT_PURPLE), sub);
            p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1f, 1f);
            if (cfg.offerStarter) offerStarter(p);
        }
        CobblemonFusion.LOGGER.info("Partie lancée pour {} min (graine {}, {})", minutes, seed, Teams.enabled() ? "2v2" : "1v1");
        warnIfArenaMissing(server);
        SavedGame.remember(server);
        save(server);
        SavedGame.saveWorld(server);
    }

    /** Le stade est activé mais son fichier est introuvable : on prévient l'hôte tout de suite. */
    public static void warnIfArenaMissing(MinecraftServer server) {
        if (!ArenaStructure.missing(server)) return;
        String config = ArenaStructure.file().getParent().toAbsolutePath().normalize().toString();
        String world = ArenaStructure.worldFile(server).getParent().toAbsolutePath().normalize().toString();
        CobblemonFusion.LOGGER.warn("Stade introuvable : ni {} ni {}", ArenaStructure.file(), ArenaStructure.worldFile(server));
        Component msg = Component.translatable("game.cobblemonfusion.arena.missing", config, world).withStyle(ChatFormatting.RED);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (server.getPlayerList().isOp(p.getGameProfile()) || server.isSingleplayerOwner(p.getGameProfile())) {
                p.sendSystemMessage(msg);
            }
        }
    }

    /** Fin voulue de la partie : elle ne reviendra pas au prochain lancement du monde. */
    public static void stop(MinecraftServer server, boolean announce) {
        reset(server, announce);
        SavedGame.delete(server);
    }

    /** Le monde se ferme : la partie en cours est gardée pour le prochain lancement. */
    public static void shutdown(MinecraftServer server) {
        if (running && !SavedGame.paused()) save(server);
        reset(server, false);
    }

    private static void save(MinecraftServer server) {
        JsonObject state = new JsonObject();
        state.addProperty("seed", BlockTable.seed());
        state.addProperty("gameId", gameId);
        state.addProperty("totalTicks", totalTicks);
        state.addProperty("ticksLeft", ticksLeft);
        // Un mini-duel coupé est rejoué.
        state.addProperty("duelDone", duelDone && !MidDuel.active());
        state.add("teams", Teams.save());
        state.add("stats", GameStats.save());
        SavedGame.write(server, state);
    }

    /** Au lancement du monde : retrouve la partie coupée, en pause jusqu'au retour des joueurs. */
    public static void restore(MinecraftServer server) {
        reset(server, false);
        JsonObject state = SavedGame.read(server);
        if (state == null) return;
        long seed = state.get("seed").getAsLong();
        gameId = state.get("gameId").getAsInt();
        totalTicks = state.get("totalTicks").getAsLong();
        ticksLeft = state.get("ticksLeft").getAsLong();
        duelDone = state.get("duelDone").getAsBoolean();
        random = new Random(seed ^ ticksLeft);
        BlockTable.reset(seed);
        Teams.load(state.get("teams"));
        GameStats.load(state.get("stats"));
        bar = newBar();
        running = true;
        CobblemonFusion.LOGGER.info("Partie en cours retrouvée : {} s restantes, en attente des joueurs", secondsLeft());
    }

    /** Repart sans attendre les absents ; false si aucune partie n'est en pause. */
    public static boolean resume(MinecraftServer server) {
        return running && SavedGame.unpause(server);
    }

    private static void reset(MinecraftServer server, boolean announce) {
        SavedGame.clear();
        if (bar != null) {
            bar.removeAllPlayers();
            bar = null;
        }
        if (running) sendHud(server, HudPayload.stopped());
        ArenaBattles.reset();
        MidDuel.reset();
        BossFusion.clear();
        arenaPrepared = false;
        ArenaStructure.cancelLoading();
        if (running && announce) {
            server.getPlayerList().broadcastSystemMessage(Component.translatable("game.cobblemonfusion.stopped"), false);
            GameStats.announce(server);
        }
        running = false;
    }

    private static ServerBossEvent newBar() {
        return new ServerBossEvent(barName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    }

    public static void onJoin(ServerPlayer player) {
        if (running && bar != null) bar.addPlayer(player);
    }

    /** HUD : envoyé à chacun une fois par seconde, avec le boss proche de lui. */
    private static void tickHud(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        int nextEvent = HudPayload.EVENT_ARENA;
        long eventIn = ticksLeft / 20;
        FusionConfig.TwistSettings tw = FusionConfig.get().twists;
        if (MidDuel.active()) {
            nextEvent = HudPayload.EVENT_DUEL_NOW;
            eventIn = 0;
        } else if (!duelDone && tw.midDuel) {
            nextEvent = HudPayload.EVENT_DUEL;
            eventIn = Math.max(0, (ticksLeft - totalTicks * (100 - tw.duelAtPercent) / 100) / 20);
        }
        List<HudPayload.Row> rows = GameStats.rows(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!showsHud(p)) continue;
            // Le mod affiche l'heure lui-même : la barre de boss ne sert qu'à un client sans le mod.
            bar.removePlayer(p);
            ServerPlayNetworking.send(p, new HudPayload(true, gameId, (int) Math.max(0, ticksLeft / 20), nextEvent, (int) eventIn,
                    rows, BossFusion.near(p)));
        }
    }

    private static void sendHud(MinecraftServer server, HudPayload payload) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, HudPayload.TYPE)) ServerPlayNetworking.send(p, payload);
        }
    }

    /** Une partie est en cours et ce joueur a le mod : son HUD montre déjà l'heure et la vie des boss. */
    public static boolean showsHud(ServerPlayer p) {
        return running && ServerPlayNetworking.canSend(p, HudPayload.TYPE);
    }

    public static void tick(MinecraftServer server) {
        if (!running) return;
        tickHud(server);
        if (SavedGame.paused()) {
            if (SavedGame.everyoneBack(server)) resume(server);
            return;
        }
        if (server.getTickCount() % SAVE_EVERY_TICKS == 0) save(server);
        // Pendant le mini-duel, le chrono est en pause.
        if (MidDuel.active()) {
            if (ticksLeft % 20 == 0) bar.setName(barName());
            return;
        }
        FusionConfig.TwistSettings tw = FusionConfig.get().twists;
        if (!duelDone && tw.midDuel && ticksLeft <= totalTicks * (100 - tw.duelAtPercent) / 100) {
            duelDone = true;
            MidDuel.announce(server);
            return;
        }
        ticksLeft--;
        if (ticksLeft % 20 == 0) {
            bar.setName(barName());
            bar.setProgress(Math.max(0f, (float) ticksLeft / totalTicks));
            long s = ticksLeft / 20;
            if (s == 600 || s == 300 || s == 60) {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    Component warning = Component.translatable("game.cobblemonfusion.warning", s / 60);
                    Show.notice(p, NoticePayload.BALL, null, warning, warning.copy().withStyle(ChatFormatting.YELLOW));
                    p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.MASTER, 1f, 1f);
                }
            }
            int countdown = countdownSeconds();
            if (!arenaPrepared && s <= Math.max(countdown, ARENA_LEAD_SECONDS)) {
                arenaPrepared = ArenaStructure.startWhenLoaded(server);
            }
            if (s > 0 && s <= countdown) {
                bar.setColor(BossEvent.BossBarColor.RED);
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    Show.count(p, (int) s, Component.translatable("game.cobblemonfusion.arena.countdown", s).withStyle(ChatFormatting.GOLD));
                    p.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.MASTER, 1f,
                            0.5f + Math.min(10, s) * 0.1f);
                }
            }
        }
        if (ticksLeft <= 0) endPhase(server);
    }

    private static Component barName() {
        long s = Math.max(0, ticksLeft / 20);
        Component base = Component.translatable("game.cobblemonfusion.timer", String.format("%d:%02d", s / 60, s % 60));
        if (MidDuel.active()) {
            return Component.empty().append(base).append(Component.literal("  ⚔ ").withStyle(ChatFormatting.GOLD))
                    .append(Component.translatable("duel.cobblemonfusion.title").withStyle(ChatFormatting.GOLD));
        }
        return base;
    }

    private static int countdownSeconds() {
        return Math.max(0, FusionConfig.get().game.arenaCountdownSeconds);
    }

    /** /fusion arena : saute au décompte avant l'arène. */
    public static void arenaCountdown(MinecraftServer server) {
        int countdown = countdownSeconds();
        if (countdown <= 0) {
            endPhase(server);
            return;
        }
        long ticks = countdown * 20L + 1;
        warnIfArenaMissing(server);
        if (running) {
            duelDone = true;
            MidDuel.reset();
            ticksLeft = Math.min(ticksLeft, ticks);
            return;
        }
        stop(server, false);
        running = true;
        duelDone = true;
        totalTicks = ticks;
        ticksLeft = ticks;
        bar = new ServerBossEvent(barName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) bar.addPlayer(p);
        SavedGame.remember(server);
    }

    /** Un joueur mort à l'appel du combat réapparaît d'abord : sinon l'écran de combat recouvre l'écran de mort. */
    static void reviveAll(MinecraftServer server) {
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            if (p.isDeadOrDying()) {
                p.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
            }
        }
    }

    /** Fin du temps : arène, niveau commun, combat final. */
    public static void endPhase(MinecraftServer server) {
        reviveAll(server);
        GameStats.announce(server);
        boolean prepared = arenaPrepared;
        stop(server, false);
        FusionConfig.GameSettings cfg = FusionConfig.get().game;
        if (prepared) ArenaStructure.finishNow();
        else prepared = ArenaStructure.prepare(server);
        ServerLevel arena = null;
        double ax = cfg.arenaX, ay = cfg.arenaY, az = cfg.arenaZ;
        if (prepared && ArenaStructure.preparedLevel() != null) {
            arena = ArenaStructure.preparedLevel();
            ax = ArenaStructure.preparedSpawn().x;
            ay = ArenaStructure.preparedSpawn().y;
            az = ArenaStructure.preparedSpawn().z;
        } else if (cfg.arenaSet) {
            ResourceLocation dim = ResourceLocation.tryParse(cfg.arenaDimension);
            if (dim != null) arena = server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        }
        ArenaStructure.reset();
        int i = 0;
        var players = server.getPlayerList().getPlayers();
        int count = players.size();
        for (ServerPlayer p : players) {
            try {
                setPartyLevel(p, cfg.arenaLevel, cfg.healInArena);
            } catch (Exception e) {
                CobblemonFusion.LOGGER.error("Niveau d'arène de l'équipe de {}", p.getName().getString(), e);
            }
            if (arena != null) {
                // En cercle de 5 blocs autour du point de l'arène, tournés vers le centre (face à face à 2).
                // En 2v2, chaque équipe est regroupée de son côté.
                int slot = Teams.enabled() ? teamSlot(server, p, i) : i;
                double angle = count <= 1 ? 0 : (Math.PI * 2 * slot / count);
                double x = ax + Math.cos(angle) * (count <= 1 ? 0 : 5);
                double z = az + Math.sin(angle) * (count <= 1 ? 0 : 5);
                float yaw = count <= 1 ? p.getYRot() : (float) Math.toDegrees(Math.atan2(-(ax - x), az - z));
                p.teleportTo(arena, x, ay, z, yaw, 0f);
                p.setYHeadRot(yaw);
                p.fallDistance = 0;
            }
            Show.sign(p, Component.translatable("game.cobblemonfusion.arena.title").withStyle(ChatFormatting.RED),
                    Component.translatable("game.cobblemonfusion.arena.subtitle", cfg.arenaLevel));
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 1f, 1f);
            i++;
        }
        if (arena != null) ArenaBattles.begin(server);
        else server.getPlayerList().broadcastSystemMessage(
                Component.translatable("game.cobblemonfusion.arena.not_set").withStyle(ChatFormatting.GRAY), false);
    }

    /** Place des joueurs d'une même équipe côte à côte : rouges d'un côté, bleus en face. */
    private static int teamSlot(MinecraftServer server, ServerPlayer p, int fallback) {
        Teams.Side side = Teams.sideOf(p);
        if (side == null) return fallback;
        var red = Teams.members(server, Teams.Side.RED);
        var blue = Teams.members(server, Teams.Side.BLUE);
        int n = red.size() + blue.size();
        if (side == Teams.Side.RED) return red.indexOf(p);
        return n / 2 + blue.indexOf(p);
    }

    public static void setPartyLevel(ServerPlayer player, int level, boolean heal) {
        PlayerPartyStore party = Cobblemon.INSTANCE.getStorage().getParty(player);
        for (int slot = 0; slot < 6; slot++) {
            Pokemon pk = party.get(slot);
            if (pk == null) continue;
            pk.setLevel(level);
            if (heal) pk.heal();
        }
        for (Pokemon pk : Cobblemon.INSTANCE.getStorage().getPC(player)) {
            if (pk == null) continue;
            pk.setLevel(level);
            if (heal) pk.heal();
        }
    }

    private static void giveKit(ServerPlayer player, FusionConfig.GameSettings cfg) {
        for (Map.Entry<String, Integer> e : cfg.starterKit.entrySet()) {
            ResourceLocation id = ResourceLocation.tryParse(e.getKey());
            if (id == null) continue;
            BuiltInRegistries.ITEM.getOptional(id).ifPresent(item ->
                    player.getInventory().placeItemBackInInventory(new ItemStack(item, e.getValue())));
        }
    }

    private static void offerStarter(ServerPlayer player) {
        try {
            PlayerPartyStore party = Cobblemon.INSTANCE.getStorage().getParty(player);
            boolean empty = true;
            for (int slot = 0; slot < 6; slot++) if (party.get(slot) != null) empty = false;
            if (empty) Cobblemon.INSTANCE.getStarterHandler().requestStarterChoice(player);
        } catch (Exception e) {
            CobblemonFusion.LOGGER.warn("Impossible d'ouvrir le choix du starter", e);
        }
    }

    /** Titre de Minecraft, pour un client sans le mod (sinon voir {@link Show}). */
    static void title(ServerPlayer p, Component title, Component subtitle) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 15));
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }
}
