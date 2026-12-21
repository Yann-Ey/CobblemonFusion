package io.github.yanney.cobblemonfusion.client.mixin;

import com.cobblemon.mod.common.client.render.pokemon.PokemonRenderer;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import io.github.yanney.cobblemonfusion.client.FusionLabel;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Au-dessus d'une fusion, Cobblemon affiche « ??? » ou l'espèce de la tête : on affiche le nom de la fusion. */
@Mixin(value = PokemonRenderer.class, remap = false)
public abstract class PokemonRendererMixin {
    @Inject(method = "resolveBaseLabel", at = @At("RETURN"), cancellable = true, remap = false)
    private void cobblemonfusion$fusionName(PokemonEntity entity, CallbackInfoReturnable<MutableComponent> cir) {
        // Texte vide : le serveur a désactivé les étiquettes.
        if (cir.getReturnValue().getString().isEmpty()) return;
        MutableComponent name = FusionLabel.of(entity);
        if (name != null) cir.setReturnValue(name);
    }
}
