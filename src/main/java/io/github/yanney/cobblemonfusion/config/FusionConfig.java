package io.github.yanney.cobblemonfusion.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.github.yanney.cobblemonfusion.CobblemonFusion;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Réglages du mod, lus depuis config/cobblemonfusion.json (créé au premier lancement).
 * Tout l'équilibrage vit ici : aucun nombre magique dans le code de jeu.
 */
public class FusionConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static FusionConfig instance = new FusionConfig();

    public GameSettings game = new GameSettings();
    public BlockSettings blocks = new BlockSettings();
    public TwistSettings twists = new TwistSettings();

    /** Partie : durée, équipes, kit, arène. */
    public static class GameSettings {
        public int defaultMinutes = 60;
        public int minMinutes = 10;
        public int maxMinutes = 120;
        /** false = chacun pour soi (1 contre 1), true = deux équipes de 2 (2 contre 2). */
        public boolean teams = false;
        public boolean offerStarter = true;
        /** Le starter choisi est aussitôt fusionné avec une espèce tirée au sort. */
        public boolean fuseStarter = true;
        public boolean giveKit = true;
        public Map<String, Integer> starterKit = new LinkedHashMap<>(Map.of(
                "cobblemon:poke_ball", 10,
                "minecraft:bread", 16,
                "minecraft:wooden_pickaxe", 1));
        public boolean endOfGameStats = true;

        // Arène (reprise du mod gambling : même stade, recollé dans le ciel au-dessus de 0,0)
        public int arenaLevel = 50;
        public boolean healInArena = true;
        public int arenaCountdownSeconds = 10;
        public boolean useArenaStructure = true;
        /** Nom du fichier .nbt (sans extension) dans config/cobblemonfusion/arenas/ (ou celui du mod gambling). */
        public String arenaStructure = "arena";
        public int arenaStructureX = 0;
        public int arenaStructureY = -1;
        public int arenaStructureZ = 0;
        public String arenaDimension = "minecraft:overworld";
        public boolean arenaLights = true;
        public boolean autoBattle = true;
        /** Point d'arène manuel (/fusion setarena), utilisé si aucun stade n'est disponible. */
        public boolean arenaSet = false;
        public double arenaX, arenaY, arenaZ;
    }

    /** Ce qui sort des blocs cassés. */
    public static class BlockSettings {
        /** Chance qu'un bloc cassé fasse apparaître sa fusion (0 à 1). */
        public double pokemonChance = 0.25;
        /** Chance qu'un bloc cassé donne en plus son objet bonus (0 à 1). */
        public double itemChance = 0.35;
        /** Niveau des fusions sauvages qui sortent des blocs. */
        public int minLevel = 3;
        public int maxLevel = 12;
        /** Chance d'une fusion shiny (1 sur N). */
        public int shinyOneIn = 256;
        /** Une espèce légendaire/fabuleuse/ultra-chimère n'est tirée que dans cette proportion des tirages. */
        public double legendaryShare = 0.03;
        /** Nombre d'objets bonus différents par type de bloc (un est tiré à chaque casse). */
        public int itemsPerBlock = 2;
        /** Blocs qui ne donnent jamais rien (placés en masse, ou sans intérêt). */
        public List<String> excludedBlocks = new ArrayList<>(List.of(
                "minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern", "minecraft:large_fern",
                "minecraft:snow", "minecraft:torch", "minecraft:wall_torch", "minecraft:fire",
                "minecraft:scaffolding", "minecraft:seagrass", "minecraft:tall_seagrass"));
        /**
         * Objets bonus possibles, avec leur poids (plus le poids est haut, plus ils sont fréquents dans les tables).
         * Les identifiants inconnus (add-on absent) sont ignorés.
         */
        public Map<String, Integer> itemPool = new LinkedHashMap<>(defaultItemPool());

        private static Map<String, Integer> defaultItemPool() {
            Map<String, Integer> m = new LinkedHashMap<>();
            m.put("cobblemon:poke_ball", 30);
            m.put("cobblemon:great_ball", 18);
            m.put("cobblemon:ultra_ball", 9);
            m.put("cobblemon:quick_ball", 6);
            m.put("cobblemon:dusk_ball", 6);
            m.put("cobblemon:master_ball", 1);
            m.put("cobblemon:rare_candy", 10);
            m.put("cobblemon:exp_candy_m", 10);
            m.put("cobblemon:exp_candy_l", 5);
            m.put("cobblemon:potion", 12);
            m.put("cobblemon:super_potion", 8);
            m.put("cobblemon:revive", 6);
            m.put("cobblemon:fire_stone", 3);
            m.put("cobblemon:water_stone", 3);
            m.put("cobblemon:thunder_stone", 3);
            m.put("cobblemon:leaf_stone", 3);
            m.put("cobblemon:moon_stone", 3);
            m.put("cobblemon:link_cable", 2);
            m.put("cobblemon:leftovers", 2);
            m.put("cobblemon:choice_band", 2);
            m.put("cobblemon:choice_specs", 2);
            m.put("cobblemon:life_orb", 2);
            m.put("cobblemon:focus_sash", 2);
            m.put("minecraft:iron_ingot", 12);
            m.put("minecraft:gold_ingot", 6);
            m.put("minecraft:diamond", 3);
            m.put("minecraft:cooked_beef", 12);
            m.put("minecraft:oak_log", 12);
            m.put("minecraft:iron_pickaxe", 3);
            m.put("minecraft:diamond_pickaxe", 1);
            return m;
        }
    }

    /** Rebondissements validés par Yann : mini-duel à mi-partie et boss fusion géants. */
    public static class TwistSettings {
        public boolean midDuel = true;
        /** Moment du mini-duel, en pourcentage de la durée de la partie. */
        public int duelAtPercent = 50;
        /** Niveau des Pokémon pendant le mini-duel (rendu après le duel). */
        public int duelLevel = 30;
        public boolean bosses = true;
        /** Un bloc cassé sur N fait apparaître un boss fusion géant (à la place de sa fusion). */
        public int bossOneIn = 400;
        public int bossLevel = 70;
        public float bossScale = 3.0f;
        /** Multiplicateur du taux de capture des boss (0.05 = 20 fois plus dur). */
        public double bossCatchMultiplier = 0.05;
        /** Les boss capturés gardent des IV parfaits (« cheatés »). */
        public boolean bossPerfectIvs = true;
        /** Récompenses quand on bat un boss (un objet tiré au sort, quantité). */
        public Map<String, Integer> bossRewards = new LinkedHashMap<>(Map.of(
                "cobblemon:master_ball", 1,
                "cobblemon:rare_candy", 8,
                "cobblemon:ability_patch", 1,
                "minecraft:netherite_ingot", 2,
                "minecraft:enchanted_golden_apple", 2));
    }

    private void sanitize() {
        if (game == null) game = new GameSettings();
        if (blocks == null) blocks = new BlockSettings();
        if (twists == null) twists = new TwistSettings();
        game.minMinutes = Math.max(1, game.minMinutes);
        game.maxMinutes = Math.max(game.minMinutes, game.maxMinutes);
        game.defaultMinutes = Math.max(game.minMinutes, Math.min(game.maxMinutes, game.defaultMinutes));
        game.arenaLevel = clamp(game.arenaLevel, 1, 100);
        blocks.pokemonChance = clamp(blocks.pokemonChance, 0, 1);
        blocks.itemChance = clamp(blocks.itemChance, 0, 1);
        blocks.minLevel = clamp(blocks.minLevel, 1, 100);
        blocks.maxLevel = clamp(blocks.maxLevel, blocks.minLevel, 100);
        blocks.shinyOneIn = Math.max(1, blocks.shinyOneIn);
        blocks.legendaryShare = clamp(blocks.legendaryShare, 0, 1);
        blocks.itemsPerBlock = clamp(blocks.itemsPerBlock, 1, 8);
        if (blocks.excludedBlocks == null) blocks.excludedBlocks = new ArrayList<>();
        if (blocks.itemPool == null || blocks.itemPool.isEmpty()) blocks.itemPool = BlockSettings.defaultItemPool();
        twists.duelAtPercent = clamp(twists.duelAtPercent, 10, 90);
        twists.duelLevel = clamp(twists.duelLevel, 1, 100);
        twists.bossOneIn = Math.max(10, twists.bossOneIn);
        twists.bossLevel = clamp(twists.bossLevel, 1, 100);
        twists.bossScale = (float) clamp(twists.bossScale, 1, 6);
        twists.bossCatchMultiplier = clamp(twists.bossCatchMultiplier, 0.001, 1);
        if (twists.bossRewards == null) twists.bossRewards = new LinkedHashMap<>();
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public static FusionConfig get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(CobblemonFusion.MOD_ID + ".json");
    }

    public static void load() {
        Path p = path();
        try {
            if (Files.exists(p)) {
                try (Reader r = Files.newBufferedReader(p)) {
                    FusionConfig loaded = GSON.fromJson(r, FusionConfig.class);
                    if (loaded != null) instance = loaded;
                }
            }
            instance.sanitize();
            save();
        } catch (Exception e) {
            CobblemonFusion.LOGGER.error("Impossible de lire {}, valeurs par défaut utilisées", p, e);
            instance = new FusionConfig();
            instance.sanitize();
        }
    }

    /** Borne les valeurs puis enregistre (après un changement depuis le menu). */
    public static void applyAndSave() {
        instance.sanitize();
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(path().getParent());
            try (Writer w = Files.newBufferedWriter(path())) {
                GSON.toJson(instance, w);
            }
        } catch (Exception e) {
            CobblemonFusion.LOGGER.error("Impossible d'écrire la config", e);
        }
    }
}
