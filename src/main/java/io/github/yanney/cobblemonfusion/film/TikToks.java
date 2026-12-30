package io.github.yanney.cobblemonfusion.film;

import java.util.List;

/** Les dix TikToks de Yann : l'accroche, trois paires « tête corps », puis la fin avec le bouton s'abonner. */
public final class TikToks {
    /** Le bouton de l'add-on « Bouton S'abonner » : rouge (S'ABONNER) ou rose (SUIVRE). */
    static final String SUBSCRIBE = "abonnetoi", FOLLOW = "suismoi";

    public record Pair(String head, String body) {}

    public record TikTok(String hook, List<Pair> pairs) {}

    /** Le petit est en tête quand le corps doit garder ses muscles ou sa taille (2, 7 et 8). */
    public static final List<TikTok> ALL = List.of(
            of("J'ai fusionné les Pokémon les plus nuls avec les plus forts.",
                    "caterpie mewtwo", "sunkern hooh", "magikarp rayquaza", "magikarp abonnetoi"),
            of("J'ai fusionné les Pokémon les plus minis avec les plus géants.",
                    "pichu snorlax", "diglett onix", "joltik wailord", "abonnetoi wailord"),
            of("J'ai fusionné les Pokémon les plus mignons avec les plus flippants.",
                    "togepi gengar", "jigglypuff chandelure", "mimikyu pichu", "togepi abonnetoi"),
            of("J'ai fusionné les Pokémon les plus lents avec les plus rapides.",
                    "slakoth electrode", "shuckle jolteon", "slowpoke ninjask", "slowpoke abonnetoi"),
            of("J'ai fusionné les Pokémon les plus bêtes avec les plus intelligents.",
                    "psyduck metagross", "bidoof mewtwo", "slowpoke alakazam", "psyduck abonnetoi"),
            of("J'ai fusionné les Pokémon les plus moches avec les plus beaux.",
                    "muk gardevoir", "weezing ninetales", "trubbish milotic", "trubbish abonnetoi"),
            of("J'ai fusionné les Pokémon les plus musclés avec les plus mignons.",
                    "jigglypuff machamp", "pikachu conkeldurr", "togepi machamp", "abonnetoi machamp"),
            of("J'ai fusionné les Pokémon les plus lourds avec les plus légers.",
                    "hoppip metagross", "joltik snorlax", "gastly aggron", "abonnetoi aggron"),
            of("J'ai fusionné les starters de Kanto entre eux.",
                    "squirtle charmander", "charizard venusaur", "blastoise charizard", "abonnetoi charizard"),
            of("J'ai fusionné les évolutions d'Évoli entre elles.",
                    "vaporeon flareon", "sylveon jolteon", "espeon umbreon", "eevee abonnetoi"));

    private TikToks() {}

    private static TikTok of(String hook, String... pairs) {
        return new TikTok(hook, java.util.Arrays.stream(pairs).map(p -> p.split(" ")).map(p -> new Pair(p[0], p[1])).toList());
    }
}
