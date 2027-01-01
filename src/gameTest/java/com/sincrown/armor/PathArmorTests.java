package com.sincrown.armor;

import com.mojang.authlib.GameProfile;
import com.sincrown.sin.*;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import static com.sincrown.sin.SinType.*;

@GameTestHolder
@PrefixGameTestTemplate(false)
public final class PathArmorTests {
    private static final String EMPTY = "bastion/mobs/empty";
    private static final class Wearer extends FakePlayer {
        Wearer(GameTestHelper t, SinType path) {
            super(t.getLevel(),new GameProfile(UUID.randomUUID(),"Armorer"));
            setPos(t.absolutePos(BlockPos.ZERO).above(12).getBottomCenter());
            t.assertTrue(SinEngine.select(this,path),"path selection");
            equip(path);
        }
        void equip(SinType path) {
            for (var entry : PathArmor.pieces()) {
                var item = entry.get();
                if (item.path == path) setItemSlot(item.getEquipmentSlot(),new ItemStack(item));
            }
        }
        Husk dummy(double x) {
            var target = EntityType.HUSK.create(serverLevel());
            target.setPos(position().add(x,0,3));
            target.setNoAi(true);
            target.getAttribute(Attributes.ARMOR).setBaseValue(0);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            target.setHealth(500);
            serverLevel().addFreshEntity(target);
            return target;
        }
        void swingAt(Husk mob) {
            attackStrengthTicker=25;
            mob.invulnerableTime=0;
            mob.hurt(damageSources().playerAttack(this),100);
        }
    }

    @GameTest(template=EMPTY,batch="armor")
    public static void wearableCatalog(GameTestHelper t) {
        for (var path : SinType.values()) {
            int defense=0;
            for (var entry : PathArmor.pieces()) {
                var item=entry.get();
                if (item.path!=path) continue;
                defense+=item.getDefense();
                var id=BuiltInRegistries.ITEM.getKey(item);
                t.assertTrue(t.getLevel().getRecipeManager().byKey(id).isPresent(),"missing recipe "+id);
                t.assertTrue(!item.getMaterial().value().repairIngredient().get().isEmpty(),"missing repair "+id);
            }
            t.assertTrue(defense==15,"defense "+path);
        }
        t.succeed();
    }

    @GameTest(template=EMPTY,batch="armor")
    public static void noForeignSetOrSwapRefund(GameTestHelper t) {
        var p=new Wearer(t,GLUTTONY);
        p.setHealth(8);
        p.equip(GREED);
        ArmorEffects.bite(p);
        t.assertTrue(p.getHealth()==8,"wrong set healed");
        p.equip(GLUTTONY);
        ArmorEffects.bite(p);
        p.equip(GREED);
        p.equip(GLUTTONY);
        ArmorEffects.bite(p);
        t.assertTrue(p.getHealth()==10,"bite swap cooldown");
        t.succeed();
    }

    @GameTest(template=EMPTY,batch="armor")
    public static void ricochetExcludesPrimary(GameTestHelper t) {
        var p=new Wearer(t,GREED);
        var mob=p.dummy(0);
        var other=p.dummy(1);
        try {
            p.swingAt(mob);
            t.assertTrue(Math.abs(other.getHealth()-494)<.01,"expected one capped ricochet, hp="+other.getHealth());
            p.swingAt(mob);
            t.assertTrue(other.getHealth()==494,"repeated ricochet during cooldown");
        } finally { mob.discard(); other.discard(); }
        t.succeed();
    }

    @GameTest(template=EMPTY,batch="armor")
    public static void echoBudgetIsPerWearer(GameTestHelper t) {
        var p=new Wearer(t,WRATH);
        var mob=p.dummy(0);
        var other=p.dummy(1);
        try {
            ArmorEffects.ignited(p);
            p.swingAt(mob);
            t.assertTrue(!mob.hurt(p.damageSources().playerAttack(p),9),"armor lowered the 100-point immunity threshold");
            p.swingAt(other);
            t.assertTrue(Math.abs(other.getHealth()-mob.getHealth()-4)<.01,"shared four-point budget: "+mob.getHealth()+" / "+other.getHealth());
        } finally { mob.discard(); other.discard(); }
        t.succeed();
    }
}
