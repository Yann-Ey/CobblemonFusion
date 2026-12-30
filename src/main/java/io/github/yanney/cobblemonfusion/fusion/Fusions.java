package io.github.yanney.cobblemonfusion.fusion;

import com.bigdadguys.projectfusion.api.FusionApi;
import com.cobblemon.mod.common.pokemon.Pokemon;

/**
 * Seul point de contact avec Project Fusion côté serveur (son API publique). Vocabulaire du mod : le « corps » est l'espèce
 * du Pokémon (forme, niveau, IV) ; l'« âme », ici la tête, est rangée dans ses données et ses aspects.
 */
public final class Fusions {
    /** Talent et nature du corps, pas de méga ni d'autre forme de combat, attaques selon le niveau, PV au maximum. */
    private static final FusionApi.Options OPTIONS = new FusionApi.Options(false, false, false, false, true);

    private Fusions() {}

    public static boolean isFusion(Pokemon pokemon) {
        return FusionApi.isFusion(pokemon);
    }

    /** Le Pokémon qui donne la tête, ou null si ce n'est pas une fusion. */
    public static Pokemon head(Pokemon fusion) {
        return FusionApi.head(fusion);
    }

    /** Le Pokémon qui donne le corps, ou null si ce n'est pas une fusion. */
    public static Pokemon body(Pokemon fusion) {
        return FusionApi.body(fusion);
    }

    /** Un nouveau Pokémon, au niveau du corps. Project Fusion refuse une fusion, un œuf ou une méga comme partenaire. */
    public static Pokemon fuse(Pokemon head, Pokemon body) {
        Pokemon fusion = FusionApi.fuse(body, head, OPTIONS);
        if (fusion == null) throw new IllegalStateException(refusal(head, body));
        return fusion;
    }

    /** Transforme {@code body} lui-même en fusion. */
    public static void fuseInPlace(Pokemon head, Pokemon body) {
        if (!FusionApi.fuseInPlace(body, head, OPTIONS)) throw new IllegalStateException(refusal(head, body));
    }

    private static String refusal(Pokemon head, Pokemon body) {
        return "Project Fusion refuse " + head.getSpecies().getName() + " (" + FusionApi.problem(head) + ") + "
                + body.getSpecies().getName() + " (" + FusionApi.problem(body) + ")";
    }
}
