package com.sincrown.sin;

import com.mojang.authlib.GameProfile;
import com.sincrown.pride.PrideItems;
import com.sincrown.registry.*;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.api.utils.datastructure.ParameterizedHashMap;
import yesman.epicfight.world.capabilities.item.CapabilityItem.WeaponCategories;
import static yesman.epicfight.world.capabilities.item.CapabilityItem.WeaponCategories.*;

@GameTestHolder
@PrefixGameTestTemplate(false)
public final class EpicCombatTests {
    @GameTest(template="bastion/mobs/empty", batch="epic_combat")
    public static void weaponContactFrames(GameTestHelper t) {
        var player = new FakePlayer(t.getLevel(), new GameProfile(UUID.randomUUID(), "BladeTest"));
        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        patch.toEpicFightMode(false);
        var arm = patch.getArmature();
        var weapons = java.util.Map.of("envy", EnvyItems.BLADE.get(), "wrath", WrathItems.AXE.get(),
                "greed", GreedItems.REAPER.get(), "gluttony", GluttonyItems.CLEAVER.get(),
                "sloth", SlothItems.BOW.get(), "lust", LustItems.WHIP.get(), "pride", PrideItems.BLADE.get());
        weapons.forEach((path, item) -> {
            var stack = item.getDefaultInstance();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            var motions = EpicFightCapabilities.getItemStackCapability(stack).getAutoAttackMotion(patch);
            t.assertTrue(motions.size() == 5, path + " requires three strikes, dash and air");
            for (int i = 0; i < 3; i++) {
                var motion = motions.get(i);
                var expected = com.sincrown.SinCrown.id("combat/" + path + "_" + (i + 1));
                t.assertTrue(motion.registryName().equals(expected), "wrong combo: " + expected);
                var attack = motion.get();
                var phase = attack.phases[0];
                var pose = attack.getPoseByTime(patch, (phase.preDelay + phase.contact) / 2, 1);
                var matrix = arm.getBoundTransformFor(pose, arm.searchJointByName("Tool_R"));
                var tip = yesman.epicfight.api.utils.math.OpenMatrix4f.transform(matrix,
                        new net.minecraft.world.phys.Vec3(0, 0, -1.9));
                t.assertTrue(Math.abs(tip.x) < .45 && tip.z < -2 && tip.y > 0 && tip.y < 2,
                        expected + " misses centerline: " + tip);
            }
        });
        t.succeed();
    }

    @GameTest(template="bastion/mobs/empty", batch="epic_combat")
    public static void comboInput(GameTestHelper t) {
        var p = new FakePlayer(t.getLevel(), new GameProfile(UUID.randomUUID(), "ComboTest"));
        SinEngine.select(p, SinType.WRATH);
        SinEngine.karma(p, SinType.WRATH, 1100, false);
        for (var skill : new String[]{"wrath_awakening", "blood_furnace", "blood_cleave"})
            t.assertTrue(SinEngine.unlock(p, SinType.WRATH, skill), skill);
        var patch = EpicFightCapabilities.getServerPlayerPatch(p);
        patch.toEpicFightMode(false);
        patch.playAnimationInstantly(Animations.SWORD_AUTO1);
        var locked = new EntityState(new ParameterizedHashMap<>());
        locked.getStateMap().put(EntityState.SKILL_EXECUTABLE, false);
        patch.updateEntityState(locked);
        EpicCombat.request(p, 1);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, EnvyItems.BLADE.get().getDefaultInstance());
        patch.updateEntityState(EntityState.DEFAULT_STATE);
        EpicCombat.tick(p);
        t.assertTrue(p.getHealth() == 20, "weapon change failed to cancel buffered input");
        patch.updateEntityState(locked);
        EpicCombat.request(p, 1);
        EpicCombat.request(p, 1);
        EpicCombat.tick(p);
        t.assertTrue(p.getHealth() == 20, "cast before recovery");
        patch.updateEntityState(EntityState.DEFAULT_STATE);
        EpicCombat.tick(p);
        t.assertTrue(p.getHealth() == 17, "buffered cast lost on recovery");
        t.succeed();
    }

    private static void weapon(GameTestHelper t, Item item, WeaponCategories expected) {
        var actual = EpicFightCapabilities.getItemStackCapability(item.getDefaultInstance()).getWeaponCategory();
        t.assertTrue(actual == expected, item + " expected " + expected + ", got " + actual);
    }

    @GameTest(template="bastion/mobs/empty", batch="epic_combat")
    public static void weaponStyles(GameTestHelper t) {
        weapon(t, EnvyItems.BLADE.get(), SWORD);
        weapon(t, WrathItems.AXE.get(), AXE);
        weapon(t, GreedItems.REAPER.get(), TACHI);
        weapon(t, GluttonyItems.CLEAVER.get(), GREATSWORD);
        weapon(t, SlothItems.BOW.get(), RANGED);
        weapon(t, LustItems.WHIP.get(), SWORD);
        weapon(t, PrideItems.BLADE.get(), LONGSWORD);
        t.succeed();
    }

    @GameTest(template="bastion/mobs/empty", batch="epic_combat")
    public static void focusValidation(GameTestHelper t) {
        var p = new FakePlayer(t.getLevel(), new GameProfile(UUID.randomUUID(), "FocusTest"));
        p.moveTo(t.absolutePos(new net.minecraft.core.BlockPos(1, 3, 1)), 0, 0);
        var target = EntityType.HUSK.create(t.getLevel());
        target.setPos(p.position().add(0, 0, 3));
        var patch = EpicFightCapabilities.getServerPlayerPatch(p);
        patch.toEpicFightMode(false);
        patch.setAttackTarget(target);
        t.assertTrue(EpicCombat.focus(p, 5) == target, "visible focus lost");
        t.assertTrue(EpicCombat.focus(p, 2) == null, "out of range focus");
        target.setPos(p.position().add(0, 0, -3));
        t.assertTrue(EpicCombat.focus(p, 5) == null, "rear focus");
        target.setPos(p.position().add(0, 0, 3));
        patch.toVanillaMode(false);
        t.assertTrue(EpicCombat.focus(p, 5) == null, "stale vanilla focus");
        t.succeed();
    }
}
