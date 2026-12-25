package io.github.yanney.cobblemonfusion.game;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.api.events.pokemon.ExperienceGainedEvent;
import com.cobblemon.mod.common.api.pokemon.experience.BattleExperienceSource;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleFormat;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.BattleStartResult;
import com.cobblemon.mod.common.battles.SuccessfulBattleStart;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import io.github.yanney.cobblemonfusion.network.ScenePayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Combats automatiques dans l'arène, façon « roi de la colline » :
 * deux joueurs tirés au sort s'affrontent, le gagnant reste et affronte le suivant, jusqu'au champion.
 * À 2 joueurs c'est un simple 1 contre 1. Les deux équipes sont soignées avant chaque combat.
 */
public final class ArenaBattles {
    /** Pause avant chaque combat, pour que les joueurs se voient arriver. */
    private static final int DELAY_TICKS = 60;

    private static final Deque<UUID> waiting = new ArrayDeque<>();
    private static UUID holder;      // joueur qui reste en lice (gagnant du dernier combat)
    private static UUID challenger;
    private static UUID battleId;
    private static UUID lastBattleId; // gardé après la victoire : l'expérience peut arriver juste après
    private static boolean teamBattle;
    private static boolean shown;    // écran de duel en cours
    private static int startIn = -1; // ticks avant le prochain combat, -1 = rien de prévu
    private static boolean registered;
    private static MinecraftServer server;

    private ArenaBattles() {}

    public static void register() {
        if (registered) return;
        registered = true;
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.NORMAL, (Consumer<BattleVictoryEvent>) ArenaBattles::onVictory);
        // Tout le monde reste au même niveau : sans ça, le gagnant aborde le combat suivant au-dessus des autres.
        CobblemonEvents.EXPERIENCE_GAINED_EVENT_PRE.subscribe(Priority.NORMAL, (Consumer<ExperienceGainedEvent.Pre>) event -> {
            if (event.getSource() instanceof BattleExperienceSource source
                    && source.getBattle().getBattleId().equals(lastBattleId)) event.cancel();
        });
        // Une mort coupe le combat, et donc la finale : personne ne prend de dégâts au stade (sauf /kill et le vide).
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) ->
                !(active() && victim instanceof ServerPlayer && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)));
    }

    /** Appelé après la téléportation dans l'arène. */
    public static void begin(MinecraftServer srv) {
        reset();
        server = srv;
        if (!FusionConfig.get().game.autoBattle) return;
        if (Teams.enabled() && startTeamBattle(server)) return;
        List<UUID> ids = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (MidDuel.canFight(p)) ids.add(p.getUUID());
        if (ids.size() < 2) return;
        Collections.shuffle(ids);
        holder = ids.get(0);
        waiting.addAll(ids.subList(1, ids.size()));
        startIn = DELAY_TICKS;
    }

    /** Un combat de la finale est en cours ou va commencer. */
    private static boolean active() {
        return holder != null || battleId != null || startIn >= 0;
    }

    public static void reset() {
        waiting.clear();
        holder = null;
        challenger = null;
        battleId = null;
        startIn = -1;
        teamBattle = false;
        shown = false;
    }

    public static void tick(MinecraftServer srv) {
        server = srv;
        if (battleId != null) {
            // Combat terminé sans vainqueur (fuite, déconnexion…) : on arrête le tournoi.
            if (BattleRegistry.INSTANCE.getBattle(battleId) == null && server.getTickCount() % 20 == 0) {
                CobblemonFusion.LOGGER.info("Combat d'arène terminé sans vainqueur, tournoi arrêté");
                reset();
            }
            return;
        }
        if (startIn < 0) return;
        if (startIn-- > 0) return;
        startIn = -1;
        if (shown) fight(server);
        else startNext(server);
    }

    private static void startNext(MinecraftServer server) {
        ServerPlayer a = holder == null ? null : server.getPlayerList().getPlayer(holder);
        if (a == null) {
            // Le joueur en lice est parti : le suivant prend sa place.
            if (waiting.isEmpty()) { reset(); return; }
            holder = waiting.poll();
            startIn = 0;
            return;
        }
        ServerPlayer b = null;
        while (b == null && !waiting.isEmpty()) {
            challenger = waiting.poll();
            b = server.getPlayerList().getPlayer(challenger);
        }
        if (b == null) {
            champions(server, List.of(a));
            return;
        }
        show(server, List.of(a), List.of(b));
    }

    /** Écran de duel ; le combat commence quand il est fini. */
    private static void show(MinecraftServer server, List<ServerPlayer> a, List<ServerPlayer> b) {
        Show.versus(server.getPlayerList().getPlayers(), a, b);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 1f, 1.2f);
        }
        shown = true;
        startIn = ScenePayload.VERSUS_TICKS;
    }

    /** L'écran de duel est fini : le combat commence, si les joueurs sont toujours là. */
    private static void fight(MinecraftServer server) {
        shown = false;
        if (teamBattle) {
            fightTeams(server);
            return;
        }
        ServerPlayer a = server.getPlayerList().getPlayer(holder), b = server.getPlayerList().getPlayer(challenger);
        if (a == null || b == null) {
            if (b != null) waiting.addFirst(challenger);
            startNext(server);
            return;
        }
        BattleStartResult result = BattleBuilder.INSTANCE.pvp1v1(a, b, null, null, BattleFormat.Companion.getGEN_9_SINGLES(), false, true);
        if (result instanceof SuccessfulBattleStart ok) battleId = lastBattleId = ok.getBattle().getBattleId();
        else failed(server, a.getDisplayName(), b.getDisplayName());
    }

    private static void failed(MinecraftServer server, Component a, Component b) {
        server.getPlayerList().broadcastSystemMessage(Component.translatable("game.cobblemonfusion.battle.error", a, b)
                .withStyle(ChatFormatting.RED), false);
        reset();
    }

    /** 2 contre 2 : un seul combat, équipe rouge contre équipe bleue. Renvoie false si les équipes sont incomplètes. */
    private static boolean startTeamBattle(MinecraftServer server) {
        List<ServerPlayer> red = Teams.members(server, Teams.Side.RED);
        List<ServerPlayer> blue = Teams.members(server, Teams.Side.BLUE);
        if (red.size() != 2 || blue.size() != 2) return false;
        teamBattle = true;
        show(server, red, blue);
        return true;
    }

    private static void fightTeams(MinecraftServer server) {
        List<ServerPlayer> four = new ArrayList<>(Teams.members(server, Teams.Side.RED));
        four.addAll(Teams.members(server, Teams.Side.BLUE));
        // Quelqu'un est parti pendant l'écran de duel : ceux qui restent s'affrontent un contre un.
        if (four.size() != 4) {
            teamBattle = false;
            for (ServerPlayer p : four) if (MidDuel.canFight(p)) waiting.add(p.getUUID());
            holder = waiting.poll();
            startIn = DELAY_TICKS;
            return;
        }
        BattleStartResult result = BattleBuilder.INSTANCE.pvp2v2(four, MidDuel.leads(four), BattleFormat.Companion.getGEN_9_MULTI(), false, true);
        if (result instanceof SuccessfulBattleStart ok) battleId = lastBattleId = ok.getBattle().getBattleId();
        else failed(server, Teams.Side.RED.displayName(), Teams.Side.BLUE.displayName());
    }

    private static void onVictory(BattleVictoryEvent event) {
        if (battleId == null || !battleId.equals(event.getBattle().getBattleId())) return;
        if (teamBattle) {
            List<ServerPlayer> winners = new ArrayList<>();
            for (BattleActor actor : event.getWinners()) {
                for (UUID id : actor.getPlayerUUIDs()) {
                    ServerPlayer p = server.getPlayerList().getPlayer(id);
                    if (p != null) winners.add(p);
                }
            }
            champions(server, winners);
            reset();
            return;
        }
        UUID winner = null;
        for (BattleActor actor : event.getWinners()) {
            for (UUID id : actor.getPlayerUUIDs()) { winner = id; break; }
            if (winner != null) break;
        }
        battleId = null;
        if (winner == null || server == null) { reset(); return; }
        holder = winner;
        ServerPlayer w = server.getPlayerList().getPlayer(winner);
        if (waiting.isEmpty()) {
            if (w != null) champions(server, List.of(w));
            else reset();
            return;
        }
        if (w != null) {
            Show.notice(w, Component.translatable("notice.cobblemonfusion.next"),
                    Component.translatable("game.cobblemonfusion.battle.next", w.getDisplayName()).withStyle(ChatFormatting.YELLOW));
        }
        startIn = DELAY_TICKS;
    }

    private static void champions(MinecraftServer server, List<ServerPlayer> winners) {
        Show.hall(server, winners);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1f, 1f);
        }
        reset();
    }
}
