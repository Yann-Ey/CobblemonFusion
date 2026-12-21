package io.github.yanney.cobblemonfusion.fusion;

import com.cobblemon.mod.common.pokemon.Species;
import io.github.yanney.cobblemonfusion.config.FusionConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Ce que donne chaque type de bloc pendant une partie : toujours la même fusion (tête × corps) et la même
 * petite liste d'objets bonus. Tiré au hasard au début de chaque partie à partir de sa graine : deux parties
 * différentes donnent des tables différentes, mais pendant une partie « la table de craft = telle fusion ».
 */
public final class BlockTable {
    /** Ce qu'un type de bloc donne pendant la partie. */
    public record Entry(Species head, Species body, List<Item> items) {}

    private static long seed;
    private static final Map<Block, Entry> CACHE = new HashMap<>();
    private static List<Item> itemPool;
    private static List<Integer> itemWeights;
    private static int totalWeight;

    private BlockTable() {}

    /** Nouvelle partie : nouvelle graine, toutes les tables sont retirées. */
    public static void reset(long newSeed) {
        seed = newSeed;
        CACHE.clear();
        itemPool = null;
    }

    public static long seed() {
        return seed;
    }

    public static Entry get(Block block) {
        return CACHE.computeIfAbsent(block, BlockTable::roll);
    }

    private static Entry roll(Block block) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        // Graine propre au bloc : la table ne dépend pas de l'ordre dans lequel les blocs sont cassés.
        Random random = new Random(seed * 31L + id.toString().hashCode());
        FusionConfig.BlockSettings cfg = FusionConfig.get().blocks;
        Species head = FusionFactory.randomSpecies(random, cfg.legendaryShare);
        Species body = FusionFactory.randomOther(random, cfg.legendaryShare, head);
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < cfg.itemsPerBlock; i++) {
            Item item = randomItem(random);
            if (item != null) items.add(item);
        }
        return new Entry(head, body, items);
    }

    private static void indexItems() {
        if (itemPool != null) return;
        itemPool = new ArrayList<>();
        itemWeights = new ArrayList<>();
        totalWeight = 0;
        for (Map.Entry<String, Integer> e : FusionConfig.get().blocks.itemPool.entrySet()) {
            ResourceLocation rl = ResourceLocation.tryParse(e.getKey());
            if (rl == null || e.getValue() == null || e.getValue() <= 0) continue;
            // Objet d'un add-on absent : ignoré plutôt que de donner de l'air.
            BuiltInRegistries.ITEM.getOptional(rl).ifPresent(item -> {
                itemPool.add(item);
                itemWeights.add(e.getValue());
                totalWeight += e.getValue();
            });
        }
    }

    /** Un objet au hasard selon les poids de la config, ou null si la liste est vide. */
    public static Item randomItem(Random random) {
        indexItems();
        if (totalWeight <= 0) return null;
        int r = random.nextInt(totalWeight);
        for (int i = 0; i < itemPool.size(); i++) {
            r -= itemWeights.get(i);
            if (r < 0) return itemPool.get(i);
        }
        return itemPool.get(itemPool.size() - 1);
    }

    /** Poids d'un objet dans la config (sert à donner plusieurs exemplaires des objets courants). */
    public static int weight(Item item) {
        indexItems();
        int i = itemPool.indexOf(item);
        return i < 0 ? 0 : itemWeights.get(i);
    }
}
