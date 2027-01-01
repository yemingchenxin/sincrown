package com.sincrown.client;

import com.sincrown.armor.PathArmor;
import com.sincrown.sin.SinType;
import java.util.EnumMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Vanilla pose and slot visibility are copied by ClientHooks, including armor stands. */
final class PathArmorModels implements IClientItemExtensions {
    private final EnumMap<SinType,HumanoidModel<?>> outer = new EnumMap<>(SinType.class);
    private final HumanoidModel<?> inner = bake(null);

    static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new PathArmorModels(), PathArmor.pieces().stream().map(s -> s.get()).toArray(PathArmor[]::new));
    }

    private static HumanoidModel<?> bake(SinType path) {
        var mesh = HumanoidModel.createMesh(new CubeDeformation(path == null ? .5f : 1f),0);
        if (path != null) ArmorRelief.apply(path,mesh.getRoot());
        return new HumanoidModel<>(LayerDefinition.create(mesh,64,64).bakeRoot());
    }

    @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack,
            EquipmentSlot slot, HumanoidModel<?> original) {
        if (slot == EquipmentSlot.LEGS) return inner;
        return outer.computeIfAbsent(((PathArmor)stack.getItem()).path,PathArmorModels::bake);
    }
}
