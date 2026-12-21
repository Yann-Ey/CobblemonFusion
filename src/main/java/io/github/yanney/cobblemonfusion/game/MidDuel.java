package io.github.yanney.cobblemonfusion.game;

import com.arnau.fusionmon.fusion.FusionData;
import com.arnau.fusionmon.fusion.FusionService;
import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.battles.BattleBuilder;
import com.cobblemon.mod.common.battles.BattleFormat;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.BattleStartResult;
import com.cobblemon.mod.common.battles.SuccessfulBattleStart;
import com.cobblemon.mod.common.pokemon.Pokemon;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Mini-duel à mi-partie : les joueurs (ou les deux équipes) s'affrontent au niveau fixé par la config.
 * Chaque perdant perd un Pokémon tiré au sort, que le gagnant « absorbe » : il fusionne avec son Pokémon de tête.
 */
public final class MidDuel {
    /** Pause entre l'annonce et le début des combats. */
    private static final int ANNOUNCE_TICKS = 100;

    private static final Set<UUID> BATTLES = new HashSet<>();
    private static int startIn = -1;
    private static MinecraftServer server;

    private MidDuel() {}

    public static void register() {
        CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.NORMAL, (Consumer<BattleVictoryEvent>) MidDuel::onVictory);
    }

    /** Un duel est annoncé ou en cours : le chrono de la partie est en pause. */
    public static boolean active() {
        return startIn >= 0 || !BATTLES.isEmpty();
    }

    public static void reset() {
        BATTLES.clear();
        startIn = -1;
    }

    /** Annonce le duel ; les combats commencent quelques secondes plus tard. */
    public static void announce(MinecraftServer srv) {
        server = srv;
        reset();
        startIn = ANNOUNCE_TICKS;
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
            GameManager.title(p, Component.translatable("duel.cobblemonfusion.title").withStyle(ChatFormatting.GOLD),
                    Component.translatable("duel.cobblemonfusion.subtitle", FusionConfig.get().twists.duelLevel));
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 1f, 1f);
        }
    }

    public static void tick(MinecraftServer srv) {
        server = srv;
        if (!BATTLES.isEmpty() && srv.getTickCount() % 20 == 0) {
            // Combat fini sans vainqueur (fuite, déconnexion) : on l'oublie, la partie reprend.
            BATTLES.removeIf(id -> BattleRegistry.INSTANCE.getBattle(id) == null);
            if (BATTLES.isEmpty()) resume(srv);
        }
        if (startIn < 0) return;
        if (startIn-- > 0) return;
        startIn = -1;
        startBattles(srv);
        if (BATTLES.isEmpty()) resume(srv);
    }

    private static BattleFormat format(BattleFormat base) {
        return base.copy(base.getMod(), base.getBattleType(), base.getRuleSet(), base.getGen(),
                FusionConfig.get().twists.duelLevel);
    }

    private static void startBattles(MinecraftServer srv) {
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) if (canFight(p)) players.add(p);
        if (Teams.enabled()) {
            List<ServerPlayer> red = Teams.members(srv, Teams.Side.RED);
            List<ServerPlayer> blue = Teams.members(srv, Teams.Side.BLUE);
            red.removeIf(p -> !canFight(p));
            blue.removeIf(p -> !canFight(p));
            if (red.size() == 2 && blue.size() == 2) {
                List<ServerPlayer> four = List.of(red.get(0), red.get(1), blue.get(0), blue.get(1));
                record(BattleBuilder.INSTANCE.pvp2v2(four, leads(four), format(BattleFormat.Companion.getGEN_9_MULTI()), false, true), srv);
                return;
            }
            // Équipes incomplètes : un joueur de chaque équipe s'affronte.
            if (!red.isEmpty() && !blue.isEmpty()) {
                record(BattleBuilder.INSTANCE.pvp1v1(red.get(0), blue.get(0), null, null,
                        format(BattleFormat.Companion.getGEN_9_SINGLES()), false, true), srv);
                return;
            }
        }
        Collections.shuffle(players, GameManager.random());
        for (int i = 0; i + 1 < players.size(); i += 2) {
            record(BattleBuilder.INSTANCE.pvp1v1(players.get(i), players.get(i + 1), null, null,
                    format(BattleFormat.Companion.getGEN_9_SINGLES()), false, true), srv);
        }
    }

    private static void record(BattleStartResult result, MinecraftServer srv) {
        if (result instanceof SuccessfulBattleStart ok) {
            BATTLES.add(ok.getBattle().getBattleId());
        } else {
            srv.getPlayerList().broadcastSystemMessage(Component.translatable("duel.cobblemonfusion.error")
                    .withStyle(ChatFormatting.RED), false);
        }
    }

    /** Pokémon de tête de chaque joueur : pvp2v2 exige cette liste (null fait planter le serveur). */
    static List<UUID> leads(List<ServerPlayer> players) {
        List<UUID> leads = new ArrayList<>();
        for (ServerPlayer p : players) {
            UUID lead = null;
            PlayerPartyStore party = Cobblemon.INSTANCE.getStorage().getParty(p);
            for (int i = 0; i < 6 && lead == null; i++) if (party.get(i) != null) lead = party.get(i).getUuid();
            leads.add(lead);
        }
        return leads;
    }

    /** Un spectateur (caméraman) ou un joueur sans Pokémon ne combat pas. */
    static boolean canFight(ServerPlayer p) {
        if (p.isSpectator()) return false;
        PlayerPartyStore party = Cobblemon.INSTANCE.getStorage().getParty(p);
        for (int i = 0; i < 6; i++) if (party.get(i) != null) return true;
        return false;
    }

    private static void resume(MinecraftServer srv) {
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.translatable("duel.cobblemonfusion.resume").withStyle(ChatFormatting.YELLOW));
        }
    }

    private static void onVictory(BattleVictoryEvent event) {
        UUID id = event.getBattle().getBattleId();
        if (!BATTLES.remove(id) || server == null) return;
        List<ServerPlayer> winners = new ArrayList<>();
        List<ServerPlayer> losers = new ArrayList<>();
        for (BattleActor a : event.getWinners()) collect(a, winners);
        for (BattleActor a : event.getLosers()) collect(a, losers);
        Random random = GameManager.random();
        // En 2v2, chaque gagnant absorbe un Pokémon d'un perdant différent.
        Collections.shuffle(winners, random);
        for (int i = 0; i < losers.size() && !winners.isEmpty(); i++) {
            ServerPlayer loser = losers.get(i);
            ServerPlayer winner = winners.get(i % winners.size());
            try {
                absorb(winner, loser, random);
            } catch (Exception e) {
                CobblemonFusion.LOGGER.error("Absorption {} ← {}", winner.getName().getString(), loser.getName().getString(), e);
            }
        }
        for (ServerPlayer w : winners) GameStats.duelWon(w);
        if (BATTLES.isEmpty()) resume(server);
    }

    private static void collect(BattleActor actor, List<ServerPlayer> out) {
        for (UUID u : actor.getPlayerUUIDs()) {
            ServerPlayer p = server.getPlayerList().getPlayer(u);
            if (p != null) out.add(p);
        }
    }

    /**
     * Le perdant perd un Pokémon tiré au sort ; il devient le corps du Pokémon de tête du gagnant.
     * Si le perdant n'a qu'un seul Pokémon, il le garde (sinon il ne pourrait plus jouer).
     */
    public static void absorb(ServerPlayer winner, ServerPlayer loser, Random random) {
        PlayerPartyStore lp = Cobblemon.INSTANCE.getStorage().getParty(loser);
        PlayerPartyStore wp = Cobblemon.INSTANCE.getStorage().getParty(winner);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < 6; i++) if (lp.get(i) != null) slots.add(i);
        int targetSlot = -1;
        for (int i = 0; i < 6 && targetSlot < 0; i++) if (wp.get(i) != null) targetSlot = i;
        if (slots.size() < 2 || targetSlot < 0) {
            winner.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("duel.cobblemonfusion.no_absorb",
                    loser.getDisplayName()).withStyle(ChatFormatting.GRAY), false);
            return;
        }
        Pokemon target = wp.get(targetSlot);
        var registry = winner.serverLevel().registryAccess();
        // Une fusion ne se refusionne pas : on repart de la tête du gagnant et on prend la tête de la victime comme corps.
        Pokemon head = FusionData.isFusion(target) ? FusionData.readHead(target, registry) : target;
        // Une espèce fusionnée avec elle-même ne se voit pas : on cherche un Pokémon (sa tête, sinon son corps) différent.
        Collections.shuffle(slots, random);
        Pokemon taken = lp.get(slots.get(0));
        Pokemon body = bodyFor(head, taken, registry);
        for (int i = 1; i < slots.size() && body.getSpecies() == head.getSpecies(); i++) {
            Pokemon other = lp.get(slots.get(i));
            Pokemon otherBody = bodyFor(head, other, registry);
            if (otherBody.getSpecies() == head.getSpecies()) continue;
            taken = other;
            body = otherBody;
        }
        int level = Math.max(target.getLevel(), taken.getLevel());
        Component oldName = target.getDisplayName(false).copy();
        Component takenName = taken.getDisplayName(false).copy();
        lp.remove(taken);
        // On retire puis on repose le Pokémon : sinon l'écran du gagnant garde l'ancien nom et l'ancien modèle.
        wp.remove(target);
        FusionService.makeFusion(registry, head, body, false, false);
        head.setLevel(level); // après la fusion : Fusionmon fait la moyenne des deux niveaux
        wp.set(targetSlot, head);
        Pokemon result = wp.get(targetSlot);
        winner.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("duel.cobblemonfusion.absorbed",
                winner.getDisplayName(), oldName, takenName, loser.getDisplayName(),
                result == null ? oldName : result.getDisplayName(false)).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        winner.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1f, 1f);
        loser.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.MASTER, 0.6f, 1.4f);
    }

    /** Ce que la victime apporte : sa tête, ou son corps si sa tête est de la même espèce que celle du gagnant. */
    private static Pokemon bodyFor(Pokemon head, Pokemon taken, net.minecraft.core.RegistryAccess registry) {
        if (!FusionData.isFusion(taken)) return taken;
        Pokemon first = FusionData.readHead(taken, registry);
        return first.getSpecies() == head.getSpecies() ? FusionData.readBody(taken, registry) : first;
    }
}
