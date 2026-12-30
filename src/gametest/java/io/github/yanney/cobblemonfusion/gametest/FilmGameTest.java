package io.github.yanney.cobblemonfusion.gametest;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import io.github.yanney.cobblemonfusion.film.FilmMode;
import io.github.yanney.cobblemonfusion.fusion.Fusions;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Mode tournage : un appui charge la machine, le suivant fait sortir la fusion, sans rien d'autre à faire. */
public class FilmGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "tournage", timeoutTicks = 400)
    public void oneKeyFusesThePair(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Au-dessus des autres structures : la machine fait 9 blocs de large.
        BlockPos at = helper.absolutePos(new BlockPos(0, 0, 0)).above(40);
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, 0, -4), at.offset(6, 0, 14))) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.teleportTo(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 0, 0);
        var error = FilmMode.beginPair(player, "chenipan", "mewtwo");
        helper.assertTrue(error == null, "tournage refusé : " + error);
        AABB area = new AABB(at).inflate(20);
        FilmMode.press(player, false);
        helper.assertTrue(shown(level, area).isEmpty(), "rien ne doit sortir avant la fusion");
        FilmMode.press(player, false);
        FilmMode.press(player, false);
        helper.succeedWhen(() -> {
            List<PokemonEntity> out = shown(level, area);
            helper.assertTrue(out.size() == 1, "fusions sorties : " + out.size());
            var fusion = out.getFirst().getPokemon();
            helper.assertTrue(Fusions.isFusion(fusion), "ce n'est pas une fusion");
            helper.assertTrue(Fusions.head(fusion).getSpecies().getName().equals("Caterpie")
                    && Fusions.body(fusion).getSpecies().getName().equals("Mewtwo"), "tête et corps inversés");
            FilmMode.press(player, true);
            helper.assertTrue(shown(level, area).isEmpty(), "refaire doit enlever la fusion exposée");
            FilmMode.stop(player);
            level.getServer().getPlayerList().remove(player);
        });
    }

    private static List<PokemonEntity> shown(ServerLevel level, AABB area) {
        return level.getEntitiesOfClass(PokemonEntity.class, area, e -> !e.isRemoved());
    }
}
