package io.github.yanney.cobblemonfusion.game;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import io.github.yanney.cobblemonfusion.fusion.Fusions;
import io.github.yanney.cobblemonfusion.network.NoticePayload;
import io.github.yanney.cobblemonfusion.network.ScenePayload;
import io.github.yanney.cobblemonfusion.network.ScenePayload.Mon;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Tout ce que la partie montre aux joueurs : enseignes, duel, entrée d'un boss, Panthéon et notifications.
 * Un client sans le mod reçoit à la place un titre ou un message de Minecraft.
 */
public final class Show {
    private Show() {}

    /** Enseigne qui tombe du haut de l'écran. */
    public static void sign(ServerPlayer p, Component title, Component subtitle) {
        send(p, new ScenePayload(ScenePayload.SIGN, title, subtitle, 0, List.of(), List.of()), title, subtitle);
    }

    /** Une seconde du compte à rebours : un grand chiffre, sans rien cacher du jeu. */
    static void count(ServerPlayer p, int seconds, Component subtitle) {
        Component number = Component.literal(String.valueOf(seconds)).withStyle(ChatFormatting.RED);
        send(p, new ScenePayload(ScenePayload.COUNT, number, Component.empty(), 0, List.of(), List.of()), number, subtitle);
    }

    /** Écran de duel entre deux camps d'un ou deux joueurs ; compter {@link ScenePayload#VERSUS_TICKS} avant le combat. */
    static void versus(List<ServerPlayer> viewers, List<ServerPlayer> a, List<ServerPlayer> b) {
        Component title = Component.translatable("game.cobblemonfusion.battle.title").withStyle(ChatFormatting.RED);
        Component names = Component.translatable("game.cobblemonfusion.battle.vs", camp(a), camp(b))
                .withStyle(ChatFormatting.GOLD);
        ScenePayload scene = new ScenePayload(ScenePayload.VERSUS, title, names, 0,
                Stream.concat(a.stream(), b.stream()).map(GameStats::side).toList(), List.of());
        for (ServerPlayer p : viewers) send(p, scene, title, names);
    }

    /** Nom d'un camp : le joueur, ou son équipe s'ils sont deux. */
    private static Component camp(List<ServerPlayer> players) {
        Teams.Side side = Teams.sideOf(players.get(0));
        return players.size() == 1 || side == null ? players.get(0).getDisplayName() : side.displayName();
    }

    /** Entrée d'un boss. */
    public static void boss(List<ServerPlayer> viewers, Pokemon pokemon, Component title, Component subtitle) {
        ScenePayload scene = new ScenePayload(ScenePayload.BOSS, title, subtitle, 0, List.of(), List.of(mon(pokemon)));
        for (ServerPlayer p : viewers) send(p, scene, title, subtitle);
    }

    /** Panthéon : les gagnants (deux en 2 contre 2), leurs Pokémon et les scores de chacun. */
    public static void hall(MinecraftServer server, List<ServerPlayer> winners) {
        if (winners.isEmpty()) return;
        List<ServerPlayer> all = new ArrayList<>(winners);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!winners.contains(p) && !p.isSpectator()) all.add(p);
        // Six places : à deux gagnants, chacun montre ses trois premiers Pokémon.
        List<Mon> team = new ArrayList<>();
        for (ServerPlayer w : winners) party(w).stream().limit(6 / winners.size()).map(Show::mon).forEach(team::add);
        boolean pair = winners.size() > 1;
        Component name = winners.get(0).getDisplayName().copy().withStyle(ChatFormatting.YELLOW);
        Component title = pair ? Component.translatable("game.cobblemonfusion.battle.team_wins", camp(winners))
                : Component.translatable("scene.cobblemonfusion.wins", winners.get(0).getGameProfile().getName());
        ScenePayload scene = new ScenePayload(ScenePayload.HALL, title, Component.empty(), winners.size(),
                all.stream().map(GameStats::side).toList(), team);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            send(p, scene, Component.translatable("game.cobblemonfusion.battle.champion").withStyle(ChatFormatting.GOLD),
                    pair ? title : name);
        }
    }

    private static void send(ServerPlayer p, ScenePayload scene, Component title, Component subtitle) {
        if (ServerPlayNetworking.canSend(p, ScenePayload.TYPE)) ServerPlayNetworking.send(p, scene);
        else GameManager.title(p, title, subtitle);
    }

    static List<Pokemon> party(ServerPlayer p) {
        List<Pokemon> list = new ArrayList<>();
        for (Pokemon pk : Cobblemon.INSTANCE.getStorage().getParty(p)) list.add(pk);
        return list;
    }

    public static Mon mon(Pokemon pk) {
        // Une fusion n'a pas d'image : c'est le modèle 3D de Project Fusion qui la montre.
        boolean normal = !Fusions.isFusion(pk) && pk.getForm().getName().equals(pk.getSpecies().getStandardForm().getName());
        return new Mon(pk.getDisplayName(false), pk.getSpecies().getResourceIdentifier(),
                normal ? pk.getSpecies().getNationalPokedexNumber() : 0, List.copyOf(pk.getAspects()), pk.getLevel());
    }

    /** Notification à tout le monde, avec la tête du joueur concerné. */
    public static void notice(ServerPlayer about, Component text, Component chat) {
        for (ServerPlayer p : about.getServer().getPlayerList().getPlayers()) notice(p, NoticePayload.FACE, about, text, chat);
    }

    /** Comme {@link #notice(ServerPlayer, Component, Component)}, sauf au joueur concerné : il l'a vu lui-même. */
    public static void noticeOthers(ServerPlayer about, Component text, Component chat) {
        for (ServerPlayer p : about.getServer().getPlayerList().getPlayers()) {
            if (p != about) notice(p, NoticePayload.FACE, about, text, chat);
        }
    }

    public static void notice(ServerPlayer to, int icon, ServerPlayer about, Component text, Component chat) {
        if (!ServerPlayNetworking.canSend(to, NoticePayload.TYPE)) {
            to.sendSystemMessage(chat);
            return;
        }
        ServerPlayNetworking.send(to, new NoticePayload(icon, about == null ? "" : about.getGameProfile().getName(), text));
    }
}
