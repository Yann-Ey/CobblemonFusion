package io.github.yanney.cobblemonfusion.client;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.client.gui.summary.widgets.ModelWidget;
import com.cobblemon.mod.common.pokemon.RenderablePokemon;
import com.cobblemon.mod.common.pokemon.Species;
import io.github.yanney.cobblemonfusion.fusion.FrenchNames;
import io.github.yanney.cobblemonfusion.network.ScenePayload.Mon;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Petits modèles 3D Cobblemon pour l'interface. Une fusion se dessine avec l'espèce du corps et les aspects
 * envoyés par le serveur : c'est Project Fusion qui transforme ces aspects en modèle fusionné.
 */
final class FusionModels {
    private FusionModels() {}

    /** Un modèle prêt à dessiner, ou null si l'espèce est inconnue ou si Cobblemon refuse (on retombe sur du texte). */
    static ModelWidget create(String speciesId, List<String> aspects, int w, int h, float scale) {
        try {
            Species species = species(speciesId);
            if (species == null) return null;
            Set<String> set = aspects == null ? Set.of() : new HashSet<>(aspects);
            RenderablePokemon renderable = new RenderablePokemon(species, set, ItemStack.EMPTY);
            return new ModelWidget(0, 0, w, h, renderable, scale, 325f, -4.0, false, false, 13);
        } catch (Throwable t) {
            return null;
        }
    }

    /** Dessine le modèle à (x, y) en le faisant tourner lentement ; false si le rendu a échoué. */
    static boolean draw(ModelWidget model, GuiGraphics g, int x, int y, float time, float partialTick) {
        if (model == null) return false;
        try {
            model.setX(x);
            model.setY(y);
            model.getRotationVector().y = 325f + time * 2.5f;
            model.render(g, -1000, -1000, partialTick);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static Species species(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : PokemonSpecies.getByIdentifier(rl);
    }

    /** Une espèce seule, telle que {@link PokeArt} sait la dessiner. */
    static Mon mon(String id) {
        Species s = species(id);
        ResourceLocation rl = s == null ? ResourceLocation.withDefaultNamespace("inconnu") : s.getResourceIdentifier();
        return new Mon(speciesName(id), rl, s == null ? 0 : s.getNationalPokedexNumber(), List.of(), 0);
    }

    static Component speciesName(String id) {
        Species s = species(id);
        return Component.literal(s == null ? id : FrenchNames.of(s.getName()));
    }
}
