package io.github.yanney.cobblemonfusion.film;

import com.bigdadguys.projectfusion.FuserBlock;
import com.bigdadguys.projectfusion.FuserBlockEntity;
import com.bigdadguys.projectfusion.Look;
import com.bigdadguys.projectfusion.ProjectFusion;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Le Fuser de Project Fusion commandé sans son écran. Son API publique ne couvre pas la machine : lancer et vider
 * passent par ses méthodes internes, cherchées par leur nom (à revérifier à chaque nouvelle version, voir FilmGameTest).
 */
final class FuserMachine {
    private static final int SIDE = 4, HEIGHT = 6, DEPTH = 4, FRONT = 9, SEARCH = 16;
    private static final Method START = method("start"), RESET = method("reset"), CHANGED = method("changed");

    private FuserMachine() {}

    /** Le Fuser le plus proche du joueur, ou null. */
    static BlockPos near(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos at = player.blockPosition(), best = null;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-SEARCH, -5, -SEARCH), at.offset(SEARCH, 5, SEARCH))) {
            BlockState state = level.getBlockState(pos);
            if (!FuserBlock.isFuser(state)) continue;
            BlockPos core = FuserBlock.corePos(pos, state);
            if (entity(level, core) != null && (best == null || core.distSqr(at) < best.distSqr(at))) best = core.immutable();
        }
        return best;
    }

    /** Pose un Fuser tourné vers le joueur, à 9 blocs devant lui, ou renvoie null s'il n'y a pas la place. */
    static BlockPos build(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Direction facing = player.getDirection().getOpposite();
        for (int dy : new int[]{0, -1, 1, -2, 2}) {
            BlockPos core = player.blockPosition().relative(player.getDirection(), FRONT).above(dy);
            if (!level.getBlockState(core.below()).blocksMotion() || !free(level, core, facing)) continue;
            BlockState state = ProjectFusion.FUSER.defaultBlockState().setValue(FuserBlock.FACING, facing);
            level.setBlockAndUpdate(core, state);
            ProjectFusion.FUSER.setPlacedBy(level, core, state, player, new ItemStack(ProjectFusion.FUSER));
            return entity(level, core) == null ? null : core;
        }
        return null;
    }

    private static boolean free(ServerLevel level, BlockPos core, Direction facing) {
        for (int side = -SIDE; side <= SIDE; side++) {
            for (int up = 0; up < HEIGHT; up++) {
                for (int back = 0; back < DEPTH; back++) {
                    BlockState state = level.getBlockState(cell(core, facing, side, up, -back));
                    if (!state.canBeReplaced() || !state.getFluidState().isEmpty()) return false;
                }
            }
        }
        return true;
    }

    /** Enlève les herbes et les fleurs entre la machine et le joueur : elles cachent les petites fusions. */
    static void mow(ServerLevel level, BlockPos core) {
        Direction facing = facing(level, core);
        for (int side = -SIDE; side <= SIDE; side++) {
            for (int front = 1; front < FRONT + 3; front++) {
                // De haut en bas : la moitié basse d'une herbe haute emporterait l'autre en lâchant des graines.
                for (int up = 3; up >= -2; up--) {
                    BlockPos pos = cell(core, facing, side, up, front);
                    BlockState state = level.getBlockState(pos);
                    if (!state.isAir() && !state.blocksMotion() && state.getFluidState().isEmpty()
                            && (state.canBeReplaced() || state.is(net.minecraft.tags.BlockTags.FLOWERS))) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                    }
                }
            }
        }
    }

    private static BlockPos cell(BlockPos core, Direction facing, int side, int up, int front) {
        return core.relative(facing.getClockWise(), side).above(up).relative(facing, front);
    }

    static FuserBlockEntity entity(ServerLevel level, BlockPos core) {
        return FuserBlock.entity(level, core, level.getBlockState(core));
    }

    static Direction facing(ServerLevel level, BlockPos core) {
        return level.getBlockState(core).getValue(FuserBlock.FACING);
    }

    /** Montre les deux Pokémon dans les cuves, sans lancer la fusion ({@code null} : cuves vides). */
    static void show(ServerLevel level, BlockPos core, Pokemon head, Pokemon body) {
        FuserBlockEntity.preview(level, core, body, head);
    }

    static void start(FuserBlockEntity fuser, ServerPlayer player, Pokemon head, Pokemon body) {
        // Talent et nature du corps, toutes les attaques, rien à rembourser, apparence normale.
        call(START, fuser, player, body, head, 0, 0, true, new JsonObject(), Look.parse(""));
    }

    /** Vide la machine sans rendre les Pokémon : ils n'existent que pour le tournage. */
    static void empty(ServerLevel level, BlockPos core, FuserBlockEntity fuser) {
        call(RESET, fuser);
        call(CHANGED, fuser);
        FuserBlock.refresh(level, core);
    }

    private static Method method(String name) {
        for (Method m : FuserBlockEntity.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) {
                m.setAccessible(true);
                return m;
            }
        }
        throw new IllegalStateException("Project Fusion a changé : FuserBlockEntity." + name + " est introuvable");
    }

    private static void call(Method method, Object target, Object... args) {
        try {
            method.invoke(target, args);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Le Fuser refuse " + method.getName(), e);
        }
    }
}
