package io.github.yanney.cobblemonfusion.mixin;

import io.github.yanney.cobblemonfusion.fusion.FrenchNames;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Fusionmon compose le nom d'une fusion avec les noms anglais des deux espèces (« Applin » + « Sandslash »).
 * On lui donne les noms français : toutes ses fusions (sauvages, starter, duel, évolutions) ont alors un nom français.
 */
@Pseudo
@Mixin(targets = "com.arnau.fusionmon.fusion.FusionCalculator", remap = false)
public abstract class FusionCalculatorMixin {
    @ModifyVariable(method = "name", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private static String cobblemonfusion$frenchHead(String head) {
        return FrenchNames.of(head);
    }

    @ModifyVariable(method = "name", at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false)
    private static String cobblemonfusion$frenchBody(String body) {
        return FrenchNames.of(body);
    }
}
