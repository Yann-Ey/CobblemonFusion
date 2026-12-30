package io.github.yanney.cobblemonfusion.client;

import com.bigdadguys.projectfusion.FusionData;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Nom d'une fusion vue dans le monde : le client ne connaît que son corps (l'espèce) et sa tête (un aspect). */
public final class FusionLabel {
    private FusionLabel() {}

    /**
     * Le nom de la fusion (ou son surnom), ou null si ce n'en est pas une. Le surnom compte aussi : Project Fusion y écrit
     * parfois le nom de la fusion, et Cobblemon afficherait alors « ??? » tant que l'espèce du corps est inconnue du Pokédex.
     */
    public static MutableComponent of(PokemonEntity entity) {
        if (FusionData.find(entity.getAspects()) == null) return null;
        Component nickname = entity.getEntityData().get(PokemonEntity.getNICKNAME());
        if (entity.getEntityData().get(PokemonEntity.getNICKNAME_VISIBLE()) && !nickname.getString().isEmpty()) return nickname.copy();
        String name = FusionData.fusedName(entity.getExposedSpecies(), entity.getAspects());
        return name == null || name.isEmpty() ? null : Component.literal(name);
    }
}
