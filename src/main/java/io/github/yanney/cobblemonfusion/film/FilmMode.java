package io.github.yanney.cobblemonfusion.film;

import com.bigdadguys.projectfusion.FuserBlockEntity;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.fusion.FrenchNames;
import io.github.yanney.cobblemonfusion.fusion.FusionFactory;
import io.github.yanney.cobblemonfusion.fusion.FusionReveal;
import io.github.yanney.cobblemonfusion.fusion.Fusions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Tournage des TikToks : une seule touche enchaîne les fusions dans un vrai Fuser, sans commande, sans menu et sans
 * Poké Ball. Un appui met les deux Pokémon dans la machine, le suivant lance la fusion, qui sort toute seule.
 */
public final class FilmMode {
    private static final int LEVEL = 50;
    /** Temps pendant lequel on voit la fusion finie dans la cuve avant qu'elle sorte. */
    private static final int HOLD_TICKS = 20;

    private enum Stage { EMPTY, LOADED, FUSING, OUT }

    private static final class Shoot {
        final ServerLevel level;
        final BlockPos core;
        final List<TikToks.Pair> pairs;
        /** Numéro du TikTok (à partir de 0), ou -1 pour une paire choisie à la main. */
        final int number;
        final boolean follow;
        int step;
        int hold;
        Stage stage = Stage.EMPTY;
        Pokemon head, body;
        PokemonEntity shown;

        Shoot(ServerLevel level, BlockPos core, List<TikToks.Pair> pairs, int number, boolean follow) {
            this.level = level;
            this.core = core;
            this.pairs = pairs;
            this.number = number;
            this.follow = follow;
        }
    }

    private static final Map<UUID, Shoot> SHOOTS = new HashMap<>();

    private FilmMode() {}

    /** Prépare un TikTok (numéro à partir de 1). Renvoie l'erreur à afficher, ou null. */
    public static Component begin(ServerPlayer player, int number, boolean follow) {
        TikToks.TikTok tiktok = TikToks.ALL.get(number - 1);
        Component error = begin(player, tiktok.pairs(), number - 1, follow);
        if (error == null) {
            player.sendSystemMessage(Component.translatable("film.cobblemonfusion.ready", number, tiktok.hook(),
                    Component.keybind("key.cobblemonfusion.film"), Component.keybind("key.sneak")));
        }
        return error;
    }

    /** Prépare une seule paire, choisie à la main. */
    public static Component beginPair(ServerPlayer player, String head, String body) {
        Component error = begin(player, List.of(new TikToks.Pair(head, body)), -1, false);
        if (error == null) {
            player.sendSystemMessage(Component.translatable("film.cobblemonfusion.ready_pair",
                    Component.keybind("key.cobblemonfusion.film"), Component.keybind("key.sneak")));
        }
        return error;
    }

    private static Component begin(ServerPlayer player, List<TikToks.Pair> pairs, int number, boolean follow) {
        for (TikToks.Pair pair : pairs) {
            for (String name : List.of(pair.head(), pair.body())) {
                if (species(name, follow) == null) {
                    return Component.translatable(name.equals(TikToks.SUBSCRIBE) ? "film.cobblemonfusion.no_button"
                            : "film.cobblemonfusion.unknown", name);
                }
            }
        }
        stop(player);
        BlockPos core = FuserMachine.near(player);
        if (core == null) core = FuserMachine.build(player);
        if (core == null) return Component.translatable("film.cobblemonfusion.no_room");
        ServerLevel level = player.serverLevel();
        if (!FuserMachine.entity(level, core).idle()) return Component.translatable("film.cobblemonfusion.busy");
        FuserMachine.mow(level, core);
        SHOOTS.put(player.getUUID(), new Shoot(level, core, pairs, number, follow));
        return null;
    }

    /** Appui sur la touche de tournage ; {@code redo} (accroupi) recommence la paire en cours. */
    public static void press(ServerPlayer player, boolean redo) {
        Shoot shoot = SHOOTS.get(player.getUUID());
        if (shoot == null) {
            if (player.hasPermissions(2)) tell(player, Component.translatable("film.cobblemonfusion.none"));
            return;
        }
        // Pendant l'animation, un appui de trop ne doit rien gâcher.
        if (shoot.stage == Stage.FUSING) return;
        FuserBlockEntity fuser = FuserMachine.entity(shoot.level, shoot.core);
        if (fuser == null || player.level() != shoot.level) {
            stop(player);
            tell(player, Component.translatable("film.cobblemonfusion.lost"));
            return;
        }
        if (!fuser.idle()) {
            tell(player, Component.translatable("film.cobblemonfusion.busy"));
            return;
        }
        switch (shoot.stage) {
            case EMPTY -> load(shoot);
            case LOADED -> {
                if (redo) return;
                FuserMachine.show(shoot.level, shoot.core, null, null);
                FuserMachine.start(fuser, player, shoot.head, shoot.body);
                shoot.hold = 0;
                shoot.stage = Stage.FUSING;
            }
            case OUT -> {
                clear(shoot);
                if (!redo) shoot.step++;
                if (shoot.step < shoot.pairs.size()) load(shoot);
                else finish(player, shoot);
            }
            default -> { }
        }
    }

    private static void load(Shoot shoot) {
        TikToks.Pair pair = shoot.pairs.get(shoot.step);
        shoot.head = species(pair.head(), shoot.follow).create(LEVEL);
        shoot.body = species(pair.body(), shoot.follow).create(LEVEL);
        // Un shiny tiré au hasard changerait les couleurs d'une prise à l'autre.
        shoot.head.setShiny(false);
        shoot.body.setShiny(false);
        FuserMachine.show(shoot.level, shoot.core, shoot.head, shoot.body);
        shoot.stage = Stage.LOADED;
    }

    /** Dernière fusion partie : le TikTok suivant est prêt, mais rien ne bouge avant le prochain appui. */
    private static void finish(ServerPlayer player, Shoot shoot) {
        SHOOTS.remove(player.getUUID());
        int next = shoot.number + 1;
        if (shoot.number < 0 || next >= TikToks.ALL.size()) {
            tell(player, Component.translatable("film.cobblemonfusion.done"));
            return;
        }
        SHOOTS.put(player.getUUID(), new Shoot(shoot.level, shoot.core, TikToks.ALL.get(next).pairs(), next, shoot.follow));
        tell(player, Component.translatable("film.cobblemonfusion.next", next + 1));
    }

    public static void tick(MinecraftServer server) {
        for (Map.Entry<UUID, Shoot> entry : SHOOTS.entrySet()) {
            Shoot shoot = entry.getValue();
            if (shoot.stage != Stage.FUSING) continue;
            FuserBlockEntity fuser = FuserMachine.entity(shoot.level, shoot.core);
            // Machine cassée ou interrompue : Project Fusion a rendu les Pokémon, on peut recharger la paire.
            if (fuser == null || fuser.idle()) shoot.stage = Stage.EMPTY;
            else if (fuser.done() && ++shoot.hold >= HOLD_TICKS) comeOut(shoot, fuser);
        }
    }

    private static void comeOut(Shoot shoot, FuserBlockEntity fuser) {
        FuserMachine.empty(shoot.level, shoot.core, fuser);
        Pokemon fusion = Fusions.fuse(shoot.head, shoot.body);
        Direction facing = FuserMachine.facing(shoot.level, shoot.core);
        float width = fusion.getForm().getHitbox().width() * fusion.getForm().getBaseScale();
        Vec3 at = Vec3.atBottomCenterOf(shoot.core).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(1.5 + width / 2));
        PokemonEntity entity = FusionFactory.spawn(shoot.level, fusion, at, at.add(Vec3.atLowerCornerOf(facing.getNormal())));
        // Elle pose pour la caméra : elle ne part pas, ne disparaît pas et ne prend pas de coup.
        entity.setNoAi(true);
        entity.setPersistenceRequired();
        entity.setInvulnerable(true);
        entity.setYBodyRot(facing.toYRot());
        entity.setYHeadRot(facing.toYRot());
        FusionReveal.effects(shoot.level, at, FusionReveal.rarity(shoot.head.getSpecies(), shoot.body.getSpecies(), false));
        shoot.shown = entity;
        shoot.stage = Stage.OUT;
    }

    private static void clear(Shoot shoot) {
        if (shoot.shown != null) shoot.shown.discard();
        shoot.shown = null;
    }

    /** Fin du tournage : la fusion exposée s'en va, la machine reste. */
    public static boolean stop(ServerPlayer player) {
        Shoot shoot = SHOOTS.remove(player.getUUID());
        if (shoot == null) return false;
        clear(shoot);
        FuserBlockEntity fuser = FuserMachine.entity(shoot.level, shoot.core);
        if (fuser != null) {
            FuserMachine.show(shoot.level, shoot.core, null, null);
            if (shoot.stage == Stage.FUSING) FuserMachine.empty(shoot.level, shoot.core, fuser);
        }
        return true;
    }

    public static void stopAll(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(FilmMode::stop);
        SHOOTS.clear();
    }

    private static void tell(ServerPlayer player, Component message) {
        player.displayClientMessage(message, true);
    }

    /** Une espèce d'après son nom anglais ou français, sans accents ni espaces (« electrode », « hooh »). */
    private static Species species(String name, boolean follow) {
        String key = plain(name.equals(TikToks.SUBSCRIBE) && follow ? TikToks.FOLLOW : name);
        Species english = PokemonSpecies.getByName(key);
        if (english != null) return english;
        for (Species s : PokemonSpecies.getImplemented()) if (plain(FrenchNames.of(s.getName())).equals(key)) return s;
        return null;
    }

    /** Noms français proposés par la commande. */
    public static List<String> names() {
        return PokemonSpecies.getImplemented().stream().map(s -> plain(FrenchNames.of(s.getName()))).sorted().toList();
    }

    private static String plain(String name) {
        return Normalizer.normalize(name.toLowerCase(Locale.ROOT).replace("œ", "oe").replace("♀", "f").replace("♂", "m"),
                Normalizer.Form.NFD).replaceAll("[^a-z0-9]", "");
    }
}
