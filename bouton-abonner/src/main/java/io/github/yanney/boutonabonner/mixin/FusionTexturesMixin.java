package io.github.yanney.boutonabonner.mixin;

import com.bigdadguys.projectfusion.FusionData;
import com.bigdadguys.projectfusion.client.FusionTextures;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashSet;
import java.util.Set;

/**
 * Project Fusion repeint le corps d'une fusion avec les couleurs de la tête. Le bouton doit rester rouge (ou rose) pour
 * qu'on le reconnaisse, et un corps repeint par le bouton ne doit pas virer au gris quand on clique.
 */
@Mixin(value = FusionTextures.class, remap = false)
public abstract class FusionTexturesMixin {
    @Inject(method = "texture", at = @At("HEAD"), cancellable = true)
    private static void boutonabonner$keepColors(ResourceLocation species, ResourceLocation own, PosableState state,
                                                 CallbackInfoReturnable<ResourceLocation> cir) {
        if (own.getNamespace().equals("boutonabonner")) cir.setReturnValue(own);
    }

    @Redirect(method = {"texture", "painted"}, at = @At(value = "INVOKE",
            target = "Lcom/bigdadguys/projectfusion/FusionData$Head;aspects()Ljava/util/Set;"))
    private static Set<String> boutonabonner$keepPalette(FusionData.Head head) {
        Set<String> aspects = new HashSet<>(head.aspects());
        aspects.remove("bouton_enfonce");
        aspects.remove("bouton_clique");
        return aspects;
    }
}
