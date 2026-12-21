package io.github.yanney.cobblemonfusion.fusion;

import com.arnau.fusionmon.fusion.FusionService;
import com.cobblemon.mod.common.CobblemonEntities;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Fabrique les fusions : tirage des espèces (légendaires rares) et création d'une fusion sauvage dans le monde.
 * La fusion elle-même (nom, types, stats, modèle) est entièrement faite par Fusionmon.
 */
public final class FusionFactory {
    /** Étiquettes Cobblemon des espèces « légendaires » au sens large (rares dans les tirages). */
    private static final Set<String> RARE_LABELS = Set.of("legendary", "mythical", "ultra_beast", "paradox");

    private static List<Species> common;
    private static List<Species> rare;

    private FusionFactory() {}

    private static void index() {
        if (common != null) return;
        common = new ArrayList<>();
        rare = new ArrayList<>();
        for (Species s : PokemonSpecies.getImplemented()) {
            boolean isRare = false;
            for (String label : s.getLabels()) if (RARE_LABELS.contains(label)) isRare = true;
            (isRare ? rare : common).add(s);
        }
        CobblemonFusion.LOGGER.info("Espèces tirables : {} communes, {} légendaires", common.size(), rare.size());
    }

    /** Une espèce au hasard ; une légendaire dans {@code legendaryShare} des tirages. */
    public static Species randomSpecies(Random random, double legendaryShare) {
        index();
        boolean pickRare = !rare.isEmpty() && (common.isEmpty() || random.nextDouble() < legendaryShare);
        List<Species> pool = pickRare ? rare : common;
        return pool.get(random.nextInt(pool.size()));
    }

    /** Légendaire, fabuleux, Ultra-Chimère ou paradoxe. */
    public static boolean isRare(Species species) {
        if (species == null) return false;
        for (String label : species.getLabels()) if (RARE_LABELS.contains(label)) return true;
        return false;
    }

    /** Comme {@link #randomSpecies}, mais jamais {@code other} : une espèce fusionnée avec elle-même ne se voit pas. */
    public static Species randomOther(Random random, double legendaryShare, Species other) {
        Species pick = randomSpecies(random, legendaryShare);
        for (int i = 0; i < 20 && pick == other; i++) pick = randomSpecies(random, legendaryShare);
        return pick;
    }

    /** Une espèce légendaire au hasard (boss), ou n'importe laquelle s'il n'y en a pas. */
    public static Species randomLegendary(Random random) {
        return randomSpecies(random, 1.0);
    }

    public static Species byId(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : PokemonSpecies.getByIdentifier(rl);
    }

    /** Crée la fusion tête × corps au niveau donné (pas encore dans le monde). */
    public static Pokemon create(ServerLevel level, Species head, Species body, int lvl, boolean shiny) {
        Pokemon fusion = head.create(lvl);
        Pokemon bodyPokemon = body.create(lvl);
        if (shiny) {
            fusion.setShiny(true);
            bodyPokemon.setShiny(true);
        }
        FusionService.makeFusion(level.registryAccess(), fusion, bodyPokemon, false, false);
        return fusion;
    }

    /** Fait apparaître un Pokémon sauvage à la position donnée, tourné vers {@code lookAt}. */
    public static PokemonEntity spawn(ServerLevel level, Pokemon pokemon, Vec3 pos, Vec3 lookAt) {
        PokemonEntity entity = new PokemonEntity(level, pokemon, CobblemonEntities.POKEMON);
        float yaw = lookAt == null ? 0f
                : (float) Math.toDegrees(Math.atan2(-(lookAt.x - pos.x), lookAt.z - pos.z));
        entity.moveTo(pos.x, pos.y, pos.z, yaw, 0f);
        level.addFreshEntity(entity);
        return entity;
    }

    /** Niveau d'une fusion sortie d'un bloc. */
    public static int blockLevel(Random random) {
        FusionConfig.BlockSettings b = FusionConfig.get().blocks;
        return b.minLevel + random.nextInt(b.maxLevel - b.minLevel + 1);
    }
}
