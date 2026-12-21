package io.github.yanney.cobblemonfusion.client;

import com.arnau.fusionmon.fusion.FusionAspects;
import com.arnau.fusionmon.fusion.FusionCalculator;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Species;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Nom d'une fusion vue dans le monde : le client ne connaît que sa tête (l'espèce) et son corps (un aspect). */
public final class FusionLabel {
    private FusionLabel() {}

    /** Le nom de la fusion, ou null si ce n'en est pas une ou si son dresseur l'a surnommée. */
    public static MutableComponent of(PokemonEntity entity) {
        Component nickname = entity.getEntityData().get(PokemonEntity.getNICKNAME());
        if (entity.getEntityData().get(PokemonEntity.getNICKNAME_VISIBLE()) && !nickname.getString().isEmpty()) return null;
        for (String aspect : entity.getAspects()) {
            if (!aspect.startsWith(FusionAspects.BODY_SPECIES_PREFIX)) continue;
            Species body = PokemonSpecies.getByName(aspect.substring(FusionAspects.BODY_SPECIES_PREFIX.length()));
            if (body == null) return null;
            return Component.literal(FusionCalculator.name(entity.getExposedSpecies().getName(), body.getName()));
        }
        return null;
    }
}
