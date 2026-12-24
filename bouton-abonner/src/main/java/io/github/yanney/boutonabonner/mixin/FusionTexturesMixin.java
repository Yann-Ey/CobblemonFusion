package io.github.yanney.boutonabonner.mixin;

import com.arnau.fusionmon.client.texture.FusionTextures;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fusionmon repeint le corps d'une fusion avec les couleurs de la tête. Le bouton doit rester rouge (ou rose) pour
 * qu'on le reconnaisse, et un corps repeint par le bouton ne doit pas virer au gris quand on clique.
 */
@Mixin(value = FusionTextures.class, remap = false)
public abstract class FusionTexturesMixin {
    private static final String CLICKED = "_ok.png";

    @Inject(method = "recolored", at = @At("HEAD"), cancellable = true)
    private static void boutonabonner$keepColors(ResourceLocation target, ResourceLocation palette,
                                                 CallbackInfoReturnable<ResourceLocation> cir) {
        if (boutonabonner$isButton(target)) {
            cir.setReturnValue(target);
        } else if (boutonabonner$isButton(palette) && palette.getPath().endsWith(CLICKED)) {
            String path = palette.getPath();
            cir.setReturnValue(FusionTextures.recolored(target,
                    palette.withPath(path.substring(0, path.length() - CLICKED.length()) + ".png")));
        }
    }

    private static boolean boutonabonner$isButton(ResourceLocation texture) {
        return texture != null && texture.getNamespace().equals("boutonabonner");
    }
}
