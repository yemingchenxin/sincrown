package com.sincrown.armor;

import com.sincrown.SinCrown;
import com.sincrown.sin.SinType;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import static net.minecraft.world.item.ArmorItem.Type.*;

public final class PathArmor extends ArmorItem {
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, SinCrown.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SinCrown.MODID);
    private static final Map<Type,Integer> DEFENSE = Map.of(HELMET,2, CHESTPLATE,6, LEGGINGS,5, BOOTS,2);
    private static final List<Supplier<PathArmor>> PIECES = new ArrayList<>();
    public static List<Supplier<PathArmor>> pieces() { return Collections.unmodifiableList(PIECES); }
    public final SinType path;
    private final double speed;

    public static void register(IEventBus bus) {
        set(SinType.ENVY, "mirror_plate", 30,16,.0075,0);
        set(SinType.WRATH, "ashen_ingot", 36,10,0,.02f);
        set(SinType.GREED, "warden_ingot", 24,25,0,0);
        set(SinType.LUST, "porcelain_silk", 28,18,.01,0);
        set(SinType.SLOTH, "slumber_crystal", 32,15,0,.015f);
        set(SinType.GLUTTONY, "honey_chitin", 40,8,0,.025f);
        set(SinType.PRIDE, "marble_shard", 33,12,.005,.01f);
        MATERIALS.register(bus);
        ITEMS.register(bus);
        ArmorEffects.register();
    }

    private static void set(SinType path, String repair, int durability, int enchant, double speed, float resistance) {
        String id = path.getSerializedName();
        var material = MATERIALS.register(id, () -> new ArmorMaterial(DEFENSE, enchant, SoundEvents.ARMOR_EQUIP_NETHERITE,
                () -> Ingredient.of(BuiltInRegistries.ITEM.get(SinCrown.id(repair))),
                List.of(new ArmorMaterial.Layer(SinCrown.id(id))), 0, resistance));
        for (Type type : List.of(HELMET, CHESTPLATE, LEGGINGS, BOOTS)) {
            PIECES.add(ITEMS.register(id + "_" + type.getName(), () -> new PathArmor(material, type, path, durability, speed)));
        }
    }

    private PathArmor(Holder<ArmorMaterial> material, Type type, SinType path, int durability, double speed) {
        super(material, type, new Properties().durability(type.getDurability(durability)).rarity(Rarity.RARE));
        this.path = path;
        this.speed = speed;
    }

    @Override public ItemAttributeModifiers getDefaultAttributeModifiers() {
        var attributes = super.getDefaultAttributeModifiers();
        boolean luck = path == SinType.GREED;
        if (!luck && speed == 0) return attributes;
        return attributes.withModifierAdded(luck ? Attributes.LUCK : Attributes.MOVEMENT_SPEED,
                new AttributeModifier(SinCrown.id("armor/" + type.getName()), luck ? .25 : speed,
                        luck ? AttributeModifier.Operation.ADD_VALUE : AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                EquipmentSlotGroup.bySlot(getEquipmentSlot()));
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        String key = "armor.sincrown." + path.getSerializedName();
        lines.add(Component.translatable(key + ".pair").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(key + ".full").withStyle(ChatFormatting.GOLD));
    }
}
