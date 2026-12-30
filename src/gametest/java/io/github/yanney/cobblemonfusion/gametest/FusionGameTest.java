package io.github.yanney.cobblemonfusion.gametest;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import io.github.yanney.cobblemonfusion.fusion.BlockTable;
import io.github.yanney.cobblemonfusion.fusion.BossFusion;
import io.github.yanney.cobblemonfusion.fusion.FrenchNames;
import io.github.yanney.cobblemonfusion.fusion.FusionFactory;
import io.github.yanney.cobblemonfusion.fusion.Fusions;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Les fusions sortent bien de Project Fusion, et les tables des blocs sont stables pendant une partie. */
public class FusionGameTest implements FabricGameTest {

    @GameTest(template = EMPTY_STRUCTURE, batch = "fusion")
    public void wildFusionIsCreatedBySpeciesPair(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Pokemon fusion = FusionFactory.create(PokemonSpecies.getByName("bulbasaur"),
                PokemonSpecies.getByName("charmander"), 10, false);
        helper.assertTrue(Fusions.isFusion(fusion), "Project Fusion n'a pas fusionné le Pokémon");
        helper.assertTrue(fusion.getLevel() == 10, "mauvais niveau : " + fusion.getLevel());
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, 2)));
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
        PokemonEntity entity = FusionFactory.spawn(level, fusion, at, null);
        helper.succeedWhen(() -> {
            helper.assertTrue(entity.isAlive(), "la fusion sauvage a disparu");
            helper.assertTrue(entity.getOwnerUUID() == null, "la fusion doit être sauvage");
            entity.discard();
        });
    }

    /** Une seule espèce refusée par Project Fusion, et un type de bloc ne donnerait rien de toute la partie. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "fusion_species", timeoutTicks = 200)
    public void everySpeciesCanBeHeadAndBody(GameTestHelper helper) {
        var partner = PokemonSpecies.getByName("ditto");
        java.util.List<String> refused = new java.util.ArrayList<>();
        for (var species : PokemonSpecies.getImplemented()) {
            try {
                Pokemon asHead = FusionFactory.create(species, partner, 10, false);
                Pokemon asBody = FusionFactory.create(partner, species, 10, false);
                if (Fusions.head(asHead).getSpecies() != species || Fusions.body(asBody).getSpecies() != species
                        || asBody.getCurrentHealth() != asBody.getMaxHealth() || asHead.getMoveSet().getMoves().isEmpty()) {
                    refused.add(species.getName());
                }
            } catch (RuntimeException e) {
                refused.add(species.getName() + " (" + e.getMessage() + ")");
            }
        }
        helper.assertTrue(refused.isEmpty(), "espèces impossibles à fusionner : " + refused);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fusion_names")
    public void fusionNameIsBuiltFromFrenchNames(GameTestHelper helper) {
        Pokemon fusion = FusionFactory.create(PokemonSpecies.getByName("applin"),
                PokemonSpecies.getByName("sandslash"), 10, false);
        String name = fusion.getDisplayName(false).getString();
        // Verpom + Sablaireau (et non Applin + Sandslash = « Appslash »).
        helper.assertTrue(name.equals("Verireau"), "nom de fusion inattendu : " + name);
        helper.assertTrue(FrenchNames.of("Mr. Mime").equals("M. Mime"), "Mr. Mime : " + FrenchNames.of("Mr. Mime"));
        helper.assertTrue(FrenchNames.of("Inconnu d'un add-on").equals("Inconnu d'un add-on"), "un nom inconnu doit rester");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fusion_table")
    public void blockTableIsStableForAGameSeed(GameTestHelper helper) {
        BlockTable.reset(42L);
        BlockTable.Entry first = BlockTable.get(Blocks.STONE);
        BlockTable.Entry again = BlockTable.get(Blocks.STONE);
        helper.assertTrue(first == again, "le même bloc doit donner la même fusion pendant une partie");
        BlockTable.reset(42L);
        BlockTable.Entry replay = BlockTable.get(Blocks.STONE);
        helper.assertTrue(first.head() == replay.head() && first.body() == replay.body(),
                "la même graine doit redonner la même table (parties rejouables)");
        helper.assertFalse(first.items().isEmpty(), "chaque bloc doit avoir au moins un objet bonus");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fusion_boss", timeoutTicks = 100)
    public void bossIsAGiantPersistentLegendaryFusion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
        var player = helper.makeMockServerPlayerInLevel();
        PokemonEntity boss = BossFusion.spawn(level, helper.absolutePos(new BlockPos(2, 2, 2)), player, new java.util.Random(7));
        helper.assertTrue(BossFusion.isBoss(boss.getPokemon()), "le boss n'est pas marqué");
        helper.assertTrue(Fusions.isFusion(boss.getPokemon()), "le boss doit être une fusion");
        helper.assertTrue(boss.getPokemon().getScaleModifier() > 1.5f, "le boss doit être géant");
        helper.assertTrue(boss.isPersistenceRequired(), "le boss peut disparaître tout seul");
        // La barre du HUD : seulement près du boss, avec le modèle de la fusion et tous ses PV.
        player.teleportTo(level, boss.getX(), boss.getY(), boss.getZ(), 0, 0);
        var bar = BossFusion.near(player).orElse(null);
        helper.assertTrue(bar != null && bar.health() == 1000 && bar.mon().dex() == 0, "barre de boss inattendue : " + bar);
        player.teleportTo(level, boss.getX() + 100, boss.getY(), boss.getZ(), 0, 0);
        helper.assertTrue(BossFusion.near(player).isEmpty(), "la barre doit disparaître loin du boss");
        boss.discard();
        level.getServer().getPlayerList().remove(player);
        helper.succeed();
    }
}
