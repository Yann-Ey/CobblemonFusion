package io.github.yanney.cobblemonfusion.mixin;

import io.github.yanney.cobblemonfusion.fusion.FrenchNames;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Project Fusion compose le nom d'une fusion avec les noms anglais des deux espèces.
 * On lui donne les noms français : toutes ses fusions (sauvages, starter, duel, évolutions, Fuser) ont alors un nom français.
 */
@Pseudo
@Mixin(targets = "com.bigdadguys.projectfusion.FusionData", remap = false)
public abstract class FusionNameMixin {
    private static final String NAME = "fusedName(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;";

    @ModifyVariable(method = NAME, at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private static String cobblemonfusion$frenchHead(String head) {
        return FrenchNames.of(head);
    }

    @ModifyVariable(method = NAME, at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false)
    private static String cobblemonfusion$frenchBody(String body) {
        return FrenchNames.of(body);
    }
}
