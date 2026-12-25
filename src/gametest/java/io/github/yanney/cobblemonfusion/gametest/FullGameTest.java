package io.github.yanney.cobblemonfusion.gametest;

import com.arnau.fusionmon.fusion.FusionData;
import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.events.battles.BattleVictoryEvent;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.battles.BattleRegistry;
import com.cobblemon.mod.common.battles.ShowdownActionRequest;
import com.cobblemon.mod.common.battles.ai.RandomBattleAI;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.mojang.authlib.GameProfile;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import io.github.yanney.cobblemonfusion.fusion.BlockTable;
import io.github.yanney.cobblemonfusion.fusion.CaptureNews;
import io.github.yanney.cobblemonfusion.fusion.FusionFactory;
import io.github.yanney.cobblemonfusion.game.GameManager;
import io.github.yanney.cobblemonfusion.game.GameStats;
import io.github.yanney.cobblemonfusion.game.MidDuel;
import io.github.yanney.cobblemonfusion.game.Teams;
import io.github.yanney.cobblemonfusion.network.FusionRevealPayload;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Une partie entière d'une minute avec des joueurs simulés, en 1v1 puis en 2v2 : départ, mini-duel à mi-partie
 * avec absorption, reprise du chrono, téléportation, niveau commun et combat final joué jusqu'au bout.
 */
public class FullGameTest implements FabricGameTest {
    private static final String[][] PAIRS = {
            {"bulbasaur", "charmander"}, {"squirtle", "pikachu"}, {"eevee", "machop"}, {"vulpix", "gastly"},
            {"abra", "oddish"}, {"growlithe", "poliwag"}, {"magikarp", "zubat"}, {"applin", "sandslash"}};
    private static final int MAX_TICKS = 300000;
    private static final List<BattleVictoryEvent> VICTORIES = new ArrayList<>();
    private static boolean listening;

    /** Le monde se ferme en pleine partie : au retour, tout est retrouvé, et le chrono attend les absents. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "reprise", timeoutTicks = 600)
    public void gameSurvivesRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer a = join(helper, "Hote", 0), b = join(helper, "Ami", 1);
        FusionConfig.get().game.teams = true;
        GameManager.start(server, 60);
        helper.runAfterDelay(60, () -> {
            var stone = BlockTable.get(Blocks.STONE);
            GameStats.discover(a, "minecraft:stone");
            Teams.Side side = Teams.sideOf(a);
            int gameId = GameManager.gameId();
            long left = GameManager.secondsLeft();
            GameManager.shutdown(server);
            helper.assertFalse(GameManager.isRunning(), "rien ne tourne une fois le monde fermé");
            server.getPlayerList().remove(b);
            GameManager.restore(server);
            helper.assertTrue(GameManager.isRunning() && GameManager.secondsLeft() == left, "chrono retrouvé : " + GameManager.secondsLeft());
            helper.assertTrue(BlockTable.get(Blocks.STONE).equals(stone), "la pierre donne toujours la même fusion");
            helper.assertFalse(GameStats.discover(a, "minecraft:stone"), "découverte retrouvée");
            helper.assertTrue(side != null && Teams.sideOf(a) == side && GameManager.gameId() == gameId, "équipes et Fusiodex retrouvés");
            FusionConfig.get().game.teams = false;
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(GameManager.secondsLeft() == left, "le chrono doit attendre le joueur absent");
                helper.assertTrue(GameManager.resume(server), "reprise sans attendre");
                helper.assertFalse(GameManager.resume(server), "déjà repartie");
                helper.runAfterDelay(60, () -> {
                    helper.assertTrue(GameManager.secondsLeft() < left, "le chrono doit repartir");
                    GameManager.stop(server, false);
                    GameManager.restore(server);
                    helper.assertFalse(GameManager.isRunning(), "une partie arrêtée ne revient pas");
                    server.getPlayerList().remove(a);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "partie_1v1", timeoutTicks = MAX_TICKS)
    public void fullGameOneVersusOne(GameTestHelper helper) {
        playGame(helper, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "partie_2v2", timeoutTicks = MAX_TICKS)
    public void fullGameTwoVersusTwo(GameTestHelper helper) {
        playGame(helper, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "absorption")
    public void absorbedPokemonNeverFusesWithItsOwnSpecies(GameTestHelper helper) {
        MidDuel.reset();
        ServerPlayer winner = join(helper, "Gagnant", 0), loser = join(helper, "Perdant", 1);
        var species = PokemonSpecies.getByName("bulbasaur");
        Cobblemon.INSTANCE.getStorage().getParty(winner).add(species.create(20));
        // Le perdant n'a que des fusions à tête de Bulbizarre : le gagnant doit prendre leur corps.
        for (String body : new String[]{"charmander", "squirtle"}) Cobblemon.INSTANCE.getStorage().getParty(loser)
                .add(FusionFactory.create(helper.getLevel(), species, PokemonSpecies.getByName(body), 10, false));
        MidDuel.absorb(winner, loser, new java.util.Random(1));
        Pokemon result = Cobblemon.INSTANCE.getStorage().getParty(winner).get(0);
        helper.assertTrue(FusionData.isFusion(result), "le Pokémon du gagnant doit être une fusion");
        helper.assertTrue(FusionData.readBody(result, helper.getLevel().registryAccess()).getSpecies() != species,
                "fusion d'une espèce avec elle-même");
        helper.assertTrue(result.getLevel() == 20, "niveau perdu : " + result.getLevel());
        helper.assertTrue(partySize(loser) == 1, "le perdant doit perdre un Pokémon");
        var list = helper.getLevel().getServer().getPlayerList();
        list.remove(winner);
        list.remove(loser);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "shiny")
    public void shinyFusionIsAnnouncedAsShiny(GameTestHelper helper) {
        ServerPlayer player = join(helper, "Shiny", 0);
        Pokemon fusion = FusionFactory.create(helper.getLevel(), PokemonSpecies.getByName("bulbasaur"),
                PokemonSpecies.getByName("charmander"), 10, true);
        helper.assertTrue(fusion.getShiny(), "la fusion doit être shiny");
        helper.assertTrue(CaptureNews.rarity(fusion, player) == FusionRevealPayload.SHINY, "rareté shiny attendue");
        player.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void playGame(GameTestHelper helper, int count, boolean teams) {
        if (!listening) {
            listening = true;
            CobblemonEvents.BATTLE_VICTORY.subscribe(Priority.LOWEST, (Consumer<BattleVictoryEvent>) VICTORIES::add);
        }
        VICTORIES.clear();
        MinecraftServer server = helper.getLevel().getServer();
        FusionConfig.GameSettings cfg = FusionConfig.get().game;
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        Vec3 arena = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 1, 4)));
        cfg.teams = teams;
        cfg.arenaSet = true;
        cfg.arenaX = arena.x;
        cfg.arenaY = arena.y;
        cfg.arenaZ = arena.z;
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ServerPlayer p = join(helper, "Joueur" + (i + 1), i);
            for (int k = 0; k < 2; k++) {
                String[] pair = PAIRS[i * 2 + k];
                Cobblemon.INSTANCE.getStorage().getParty(p).add(FusionFactory.create(helper.getLevel(),
                        PokemonSpecies.getByName(pair[0]), PokemonSpecies.getByName(pair[1]), 20 + i, false));
            }
            players.add(p);
        }
        // Un caméraman en mode spectateur ne doit être mis ni dans une équipe ni dans un combat.
        ServerPlayer camera = join(helper, "Camera", 0);
        camera.setGameMode(GameType.SPECTATOR);
        cfg.minMinutes = 1;
        GameManager.start(server, 1);
        Map<UUID, Integer> before = new HashMap<>();
        for (ServerPlayer p : players) before.put(p.getUUID(), partySize(p));
        boolean[] duelChecked = {false};
        helper.onEachTick(() -> {
            for (ServerPlayer p : players) {
                // Un vrai client confirme ses téléportations : sans ça, les chunks autour du joueur ne tournent pas.
                p.serverLevel().getChunkSource().move(p);
                playRandomly(p);
                if (duelChecked[0] && !MidDuel.active()) fallInBattle(helper, p);
            }
            if (VICTORIES.size() == 1 && !duelChecked[0]) {
                duelChecked[0] = true;
                checkDuel(helper, VICTORIES.get(0), before, count / 2);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(VICTORIES.size() == 2, "combats gagnés : " + VICTORIES.size() + " sur 2");
            helper.assertFalse(GameManager.isRunning(), "la partie doit être finie");
            helper.assertFalse(MidDuel.active(), "le mini-duel doit être fini");
            BattleVictoryEvent last = VICTORIES.get(1);
            helper.assertTrue(last.getWinners().size() == count / 2 && last.getLosers().size() == count / 2,
                    "camps du combat final incomplets");
            for (ServerPlayer p : players) {
                helper.assertTrue(p.position().distanceTo(arena) < 8, p.getScoreboardName() + " n'est pas dans l'arène");
                for (Pokemon pk : Cobblemon.INSTANCE.getStorage().getParty(p)) {
                    helper.assertTrue(pk.getLevel() == cfg.arenaLevel, "niveau d'arène : " + pk.getLevel());
                    // Un combat de la finale ne rapporte rien : un seul point d'expérience suffit à échouer, pas seulement un niveau.
                    helper.assertTrue(pk.getExperience() == pk.getExperienceGroup().getExperience(cfg.arenaLevel),
                            "expérience gagnée au stade : " + pk.getSpecies().getName());
                }
            }
            if (teams) {
                Teams.Side side = null;
                for (BattleActor a : last.getWinners()) for (UUID id : a.getPlayerUUIDs()) {
                    Teams.Side s = Teams.sideOf(server.getPlayerList().getPlayer(id));
                    helper.assertTrue(side == null || side == s, "les gagnants doivent être de la même équipe");
                    side = s;
                }
            }
            for (ServerPlayer p : players) server.getPlayerList().remove(p);
            server.getPlayerList().remove(camera);
            cfg.minMinutes = 10;
            cfg.teams = false;
            cfg.arenaSet = false;
        });
    }

    /** Chaque perdant a un Pokémon de moins, les gagnants gardent le même nombre, et toutes les équipes sont des fusions. */
    private static void checkDuel(GameTestHelper helper, BattleVictoryEvent event, Map<UUID, Integer> before, int side) {
        MinecraftServer server = helper.getLevel().getServer();
        helper.assertTrue(event.getWinners().size() == side && event.getLosers().size() == side, "camps du mini-duel incomplets");
        for (BattleActor a : event.getLosers()) for (UUID id : a.getPlayerUUIDs()) {
            int size = partySize(server.getPlayerList().getPlayer(id));
            helper.assertTrue(size == before.get(id) - 1, "le perdant doit perdre un Pokémon, il en a " + size);
        }
        for (BattleActor a : event.getWinners()) for (UUID id : a.getPlayerUUIDs()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            helper.assertTrue(partySize(p) == before.get(id), "le gagnant doit garder son équipe");
            helper.assertTrue(Cobblemon.INSTANCE.getStorage().getParty(p).get(0).getLevel() >= 20, "le gagnant a perdu des niveaux");
            for (Pokemon pk : Cobblemon.INSTANCE.getStorage().getParty(p)) {
                helper.assertTrue(FusionData.isFusion(pk), "le Pokémon du gagnant n'est plus une fusion");
            }
        }
    }

    private static int partySize(ServerPlayer p) {
        int n = 0;
        for (Pokemon ignored : Cobblemon.INSTANCE.getStorage().getParty(p)) n++;
        return n;
    }

    /** Joue un coup au hasard dès que Cobblemon attend le choix de ce joueur. */
    private static void playRandomly(ServerPlayer player) {
        PokemonBattle battle = BattleRegistry.INSTANCE.getBattleByParticipatingPlayer(player);
        if (battle == null || battle.getEnded()) return;
        BattleActor actor = battle.getActor(player);
        if (actor == null || !actor.getMustChoose()) return;
        ShowdownActionRequest request = actor.getRequest();
        if (request == null || request.getWait()) return;
        RandomBattleAI ai = new RandomBattleAI();
        // Cette IA marque les Pokémon qu'elle envoie, et Cobblemon n'efface ces marques que pour ses PNJ. Sans ça, un Pokémon
        // rappelé ne peut plus être renvoyé : l'IA passe son tour et le combat se bloque.
        actor.getPokemonList().forEach(p -> p.setWillBeSwitchedIn(false));
        actor.setActionResponses(request.iterate(actor.getActivePokemon(),
                (active, moves, force) -> ai.choose(active, battle, actor.getSide(), moves, force)));
    }

    private static ServerPlayer join(GameTestHelper helper, String name, int index) {
        MinecraftServer server = helper.getLevel().getServer();
        // Le serveur de test ne simule que le chunk du joueur : un Pokémon envoyé juste à côté y resterait figé, et le combat avec lui.
        server.getPlayerList().setViewDistance(5);
        server.getPlayerList().setSimulationDistance(5);
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), profile, ClientInformation.createDefault());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, CommonListenerCookie.createInitial(profile, false));
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1 + index * 2 % 6, 1, 2 + index)));
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, 0f, 0f);
        player.setInvulnerable(true);
        return player;
    }

    /** Une chute mortelle en plein combat du stade ne doit pas tuer : le combat serait coupé. */
    private static void fallInBattle(GameTestHelper helper, ServerPlayer p) {
        if (BattleRegistry.INSTANCE.getBattleByParticipatingPlayer(p) == null) return;
        p.setInvulnerable(false);
        p.hurt(p.damageSources().fall(), 1000);
        p.setInvulnerable(true);
        helper.assertTrue(p.isAlive(), "personne ne doit mourir au stade");
    }
}
