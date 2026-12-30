package io.github.yanney.cobblemonfusion.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import io.github.yanney.cobblemonfusion.film.FilmMode;
import io.github.yanney.cobblemonfusion.film.TikToks;
import io.github.yanney.cobblemonfusion.fusion.BlockTable;
import io.github.yanney.cobblemonfusion.fusion.BossFusion;
import io.github.yanney.cobblemonfusion.fusion.FusionFactory;
import io.github.yanney.cobblemonfusion.fusion.FusionReveal;
import io.github.yanney.cobblemonfusion.game.ArenaStructure;
import io.github.yanney.cobblemonfusion.game.GameManager;
import io.github.yanney.cobblemonfusion.game.GameSetup;
import io.github.yanney.cobblemonfusion.game.MidDuel;
import io.github.yanney.cobblemonfusion.game.Show;
import io.github.yanney.cobblemonfusion.game.Teams;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * /fusion menu | start [minutes] | stop
 * /fusion equipe &lt;joueur&gt; rouge|bleu        (mode 2 contre 2)
 * /fusion arena [now|build|save &lt;coin1&gt; &lt;coin2&gt;] | setarena
 * /fusion tiktok &lt;1-10&gt; [suivre] | paire &lt;tête&gt; &lt;corps&gt; | stop   (tournage : la touche N enchaîne les fusions)
 * /fusion debug table | fusion | boss | duel | seed &lt;graine&gt;   (tests rapides et plan B en tournage)
 */
public final class FusionCommands {
    private FusionCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("fusion")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("menu").executes(ctx -> {
                    GameSetup.open(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("start")
                        .executes(ctx -> {
                            GameManager.start(ctx.getSource().getServer(), FusionConfig.get().game.defaultMinutes);
                            return 1;
                        })
                        .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 1440)).executes(ctx -> {
                            int minutes = IntegerArgumentType.getInteger(ctx, "minutes");
                            FusionConfig.GameSettings g = FusionConfig.get().game;
                            if (minutes < g.minMinutes || minutes > g.maxMinutes) {
                                ctx.getSource().sendSystemMessage(Component.translatable("game.cobblemonfusion.clamped",
                                        g.minMinutes, g.maxMinutes).withStyle(ChatFormatting.YELLOW));
                            }
                            GameManager.start(ctx.getSource().getServer(), minutes);
                            return 1;
                        })))
                .then(Commands.literal("resume").executes(ctx -> {
                    if (GameManager.resume(ctx.getSource().getServer())) return 1;
                    ctx.getSource().sendFailure(Component.translatable("game.cobblemonfusion.not_paused"));
                    return 0;
                }))
                .then(Commands.literal("stop").executes(ctx -> {
                    GameManager.stop(ctx.getSource().getServer(), true);
                    return 1;
                }))
                .then(Commands.literal("equipe")
                        .then(Commands.argument("joueur", EntityArgument.player())
                                .then(Commands.literal("rouge").executes(ctx -> team(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "joueur"), Teams.Side.RED)))
                                .then(Commands.literal("bleu").executes(ctx -> team(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "joueur"), Teams.Side.BLUE)))))
                .then(Commands.literal("arena")
                        .executes(ctx -> {
                            GameManager.arenaCountdown(ctx.getSource().getServer());
                            return 1;
                        })
                        .then(Commands.literal("now").executes(ctx -> {
                            GameManager.endPhase(ctx.getSource().getServer());
                            return 1;
                        }))
                        .then(Commands.literal("save")
                                .then(Commands.argument("from", BlockPosArgument.blockPos())
                                        .then(Commands.argument("to", BlockPosArgument.blockPos()).executes(ctx -> {
                                            CommandSourceStack src = ctx.getSource();
                                            BlockPos from = BlockPosArgument.getLoadedBlockPos(ctx, "from");
                                            BlockPos to = BlockPosArgument.getLoadedBlockPos(ctx, "to");
                                            try {
                                                String size = ArenaStructure.save(src.getLevel(), from, to, src.getPosition());
                                                FusionConfig.get().game.arenaDimension = src.getLevel().dimension().location().toString();
                                                FusionConfig.save();
                                                src.sendSuccess(() -> Component.translatable("game.cobblemonfusion.arena.structure_saved",
                                                        size, ArenaStructure.file().getFileName().toString()), true);
                                                return 1;
                                            } catch (ArenaStructure.TooBigException e) {
                                                src.sendFailure(Component.translatable("game.cobblemonfusion.arena.too_big",
                                                        e.volume, ArenaStructure.MAX_VOLUME));
                                                return 0;
                                            } catch (Exception e) {
                                                src.sendFailure(Component.literal(String.valueOf(e.getMessage())));
                                                return 0;
                                            }
                                        }))))
                        .then(Commands.literal("build").executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            if (!ArenaStructure.prepare(src.getServer())) {
                                src.sendFailure(Component.translatable("game.cobblemonfusion.arena.no_structure",
                                        ArenaStructure.file().toAbsolutePath().normalize() + " / "
                                                + ArenaStructure.gambleFile().toAbsolutePath().normalize()));
                                return 0;
                            }
                            ServerPlayer p = src.getPlayer();
                            if (p != null) {
                                var spawn = ArenaStructure.preparedSpawn();
                                p.teleportTo(ArenaStructure.preparedLevel(), spawn.x, spawn.y, spawn.z, p.getYRot(), p.getXRot());
                            }
                            ArenaStructure.reset();
                            src.sendSuccess(() -> Component.translatable("game.cobblemonfusion.arena.built"), true);
                            return 1;
                        })))
                .then(Commands.literal("setarena").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    FusionConfig.GameSettings c = FusionConfig.get().game;
                    c.arenaDimension = p.level().dimension().location().toString();
                    c.arenaX = p.getX();
                    c.arenaY = p.getY();
                    c.arenaZ = p.getZ();
                    c.arenaSet = true;
                    FusionConfig.save();
                    ctx.getSource().sendSuccess(() -> Component.translatable("game.cobblemonfusion.arena.saved",
                            String.format(java.util.Locale.ROOT, "%.0f %.0f %.0f", c.arenaX, c.arenaY, c.arenaZ)), true);
                    return 1;
                }))
                .then(Commands.literal("tiktok")
                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, TikToks.ALL.size()))
                                .executes(ctx -> film(ctx.getSource(), FilmMode.begin(ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx, "numero"), false)))
                                .then(Commands.literal("suivre").executes(ctx -> film(ctx.getSource(), FilmMode.begin(
                                        ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "numero"), true)))))
                        .then(Commands.literal("paire").then(pokemon("tete").then(pokemon("corps").executes(ctx ->
                                film(ctx.getSource(), FilmMode.beginPair(ctx.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(ctx, "tete"), StringArgumentType.getString(ctx, "corps")))))))
                        .then(Commands.literal("stop").executes(ctx ->
                                FilmMode.stop(ctx.getSource().getPlayerOrException()) ? 1 : 0)))
                .then(Commands.literal("debug")
                        // Ce que donne le bloc visé pendant cette partie.
                        .then(Commands.literal("table").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            BlockState state = lookedBlock(p);
                            if (state == null) {
                                ctx.getSource().sendFailure(Component.translatable("debug.cobblemonfusion.no_block"));
                                return 0;
                            }
                            BlockTable.Entry e = BlockTable.get(state.getBlock());
                            StringBuilder items = new StringBuilder();
                            for (Item item : e.items()) items.append(item.getDescription().getString()).append(", ");
                            ctx.getSource().sendSuccess(() -> Component.translatable("debug.cobblemonfusion.table",
                                    state.getBlock().getName(), e.head().getTranslatedName(), e.body().getTranslatedName(),
                                    items.length() > 2 ? items.substring(0, items.length() - 2) : "-"), false);
                            return 1;
                        }))
                        // Fait sortir la fusion du bloc visé devant soi.
                        .then(Commands.literal("fusion").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            BlockState state = lookedBlock(p);
                            if (state == null) {
                                ctx.getSource().sendFailure(Component.translatable("debug.cobblemonfusion.no_block"));
                                return 0;
                            }
                            BlockTable.Entry e = BlockTable.get(state.getBlock());
                            var fusion = FusionFactory.create(e.head(), e.body(),
                                    FusionFactory.blockLevel(GameManager.random()), false);
                            FusionFactory.spawn(p.serverLevel(), fusion, inFront(p), p.position());
                            // Même mise en scène qu'en partie (particules + carte), pour la tester sans casser de blocs.
                            int rarity = FusionReveal.rarity(e.head(), e.body(), false);
                            FusionReveal.effects(p.serverLevel(), inFront(p), rarity);
                            FusionReveal.card(p, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),
                                    e.head(), e.body(), fusion, rarity, true);
                            return 1;
                        }))
                        .then(Commands.literal("boss").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            BossFusion.spawn(p.serverLevel(), BlockPos.containing(inFront(p)), p, GameManager.random());
                            return 1;
                        }))
                        .then(Commands.literal("duel").executes(ctx -> {
                            MidDuel.announce(ctx.getSource().getServer());
                            return 1;
                        }))
                        .then(Commands.literal("pantheon").executes(ctx -> {
                            Show.hall(ctx.getSource().getServer(), List.of(ctx.getSource().getPlayerOrException()));
                            return 1;
                        }))
                        .then(Commands.literal("seed")
                                .then(Commands.argument("graine", LongArgumentType.longArg()).executes(ctx -> {
                                    long seed = LongArgumentType.getLong(ctx, "graine");
                                    GameManager.forceSeed(seed);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("debug.cobblemonfusion.seed", seed), true);
                                    return 1;
                                })))));
    }

    private static int film(CommandSourceStack src, Component error) {
        if (error == null) return 1;
        src.sendFailure(error);
        return 0;
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> pokemon(String name) {
        return Commands.argument(name, StringArgumentType.word())
                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(FilmMode.names(), builder));
    }

    private static int team(CommandSourceStack src, ServerPlayer player, Teams.Side side) {
        Teams.choose(player, side);
        src.sendSuccess(() -> Component.translatable("team.cobblemonfusion.joined", player.getDisplayName(), side.displayName()), true);
        return 1;
    }

    private static BlockState lookedBlock(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(32));
        BlockHitResult hit = p.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockState state = p.level().getBlockState(hit.getBlockPos());
        return state.isAir() ? null : state;
    }

    private static Vec3 inFront(ServerPlayer p) {
        Vec3 look = p.getLookAngle();
        return p.position().add(look.x * 3, 0, look.z * 3);
    }
}
