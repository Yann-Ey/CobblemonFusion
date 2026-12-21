package com.arnau.fusionmon.fusion;

import com.cobblemon.mod.common.pokemon.Pokemon;
import net.minecraft.core.RegistryAccess;

/** Copie minimale de l'API de Fusionmon (MPL-2.0) pour compiler hors ligne. Jamais dans le jar. */
public final class FusionData {
    private FusionData() {}

    public static boolean isFusion(Pokemon pokemon) {
        throw new UnsupportedOperationException("stub");
    }

    public static Pokemon readHead(Pokemon visible, RegistryAccess registryAccess) {
        throw new UnsupportedOperationException("stub");
    }

    public static Pokemon readBody(Pokemon visible, RegistryAccess registryAccess) {
        throw new UnsupportedOperationException("stub");
    }
}
