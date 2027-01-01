package com.sincrown.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A secondary hit must not lower the damage threshold of the current immunity window. */
@Mixin(LivingEntity.class)
public interface ArmorHitAccess {
    @Accessor("lastHurt") float sincrown$previousDamage();
    @Accessor("lastHurt") void sincrown$previousDamage(float amount);
}
