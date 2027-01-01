package com.sincrown.mixin;

import com.sincrown.sin.SinCombos;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.item.WeaponCapability;

// Ranged weapons inherit the base implementation; melee weapons override it.
@Mixin(value = {CapabilityItem.class, WeaponCapability.class}, remap = false)
abstract class SinComboMixin {
    @Inject(method = "getAutoAttackMotion", at = @At("RETURN"), cancellable = true)
    private void sincrown$combo(PlayerPatch<?> patch,
            CallbackInfoReturnable<List<AnimationAccessor<? extends AttackAnimation>>> callback) {
        var original = callback.getReturnValue();
        var motions = SinCombos.motions(patch, original);
        if (motions != original) callback.setReturnValue(motions);
    }
}
