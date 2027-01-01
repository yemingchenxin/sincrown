package com.sincrown.sin;

import com.google.gson.Gson;
import com.sincrown.SinCrown;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.AnimationManager.AnimationRegistryEvent;
import yesman.epicfight.api.animation.property.AnimationProperty.AttackAnimationProperty;
import yesman.epicfight.api.animation.property.AnimationProperty.AttackPhaseProperty;
import yesman.epicfight.api.utils.math.ValueModifier;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.ComboAttackAnimation;
import yesman.epicfight.api.animation.types.MainFrameAnimation;
import yesman.epicfight.api.collider.MultiOBBCollider;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** The animation exporter writes the contact windows alongside the motion tracks. */
public final class SinCombos {
    private record Strike(String name, float start, float contact, float recovery, float speed, double reach) {}
    private record Chain(String item, List<Strike> strikes) {}
    private record WeaponMotions(List<Chain> chains) {}
    private record SkillMotions(List<String> actions) {}
    private static final Map<ResourceLocation, List<AnimationAccessor<ComboAttackAnimation>>> CHAINS = new HashMap<>();
    private static final Map<String, AnimationAccessor<MainFrameAnimation>> CASTS = new HashMap<>();
    private SinCombos() {}

    public static void register(AnimationRegistryEvent event) {
        event.newBuilder(SinCrown.MODID, builder -> {
            CHAINS.clear();
            try (var reader = new InputStreamReader(Objects.requireNonNull(
                    SinCombos.class.getResourceAsStream("/sincrown_combos.json")), StandardCharsets.UTF_8)) {
                for (var chain : new Gson().fromJson(reader, WeaponMotions.class).chains()) {
                    CHAINS.put(SinCrown.id(chain.item), chain.strikes.stream().map(s ->
                            builder.<ComboAttackAnimation>nextAccessor("combat/" + s.name, key -> {
                                var blade = new MultiOBBCollider(7, .36, .42, s.reach / 2, 0, 0, -s.reach / 2);
                                var attack = new ComboAttackAnimation(.08f, s.start, s.contact, s.recovery,
                                        blade, Armatures.BIPED.get().toolR, key, Armatures.BIPED);
                                attack.addProperty(AttackAnimationProperty.BASIS_ATTACK_SPEED, s.speed);
                                // The bow has no vanilla melee modifiers. Apply the bonus only to bow strikes.
                                if (chain.item.equals("stasis_bow")) {
                                    attack.addProperty(AttackPhaseProperty.DAMAGE_MODIFIER,
                                            ValueModifier.adder(s.name.endsWith("_3") ? 5 : 3));
                                }
                                return attack;
                            })).toList());
                }
            } catch (IOException ex) {
                throw new IllegalStateException("Cannot load SinCrown combo timings", ex);
            }
            CASTS.clear();
            try (var reader = new InputStreamReader(Objects.requireNonNull(
                    SinCombos.class.getResourceAsStream("/sincrown_skill_combos.json")), StandardCharsets.UTF_8)) {
                for (String id : new Gson().fromJson(reader, SkillMotions.class).actions()) {
                    CASTS.put(id, builder.nextAccessor("skills/" + id,
                            key -> new MainFrameAnimation(.05f, key, Armatures.BIPED)));
                }
            } catch (IOException ex) {
                throw new IllegalStateException("Cannot load SinCrown skill motions", ex);
            }
        });
    }

    // Epic Fight includes the caster and tracking players. Do not replace the server's
    // attack state or run a second collision pass for an already resolved skill.
    public static void playSkill(ServerPlayer player, String action) {
        var motion = CASTS.get(action);
        if (motion == null || !player.isAlive() || player.isRemoved()) return;
        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch != null) patch.playAnimationInClientSide(motion, 0);
    }

    public static List<AnimationAccessor<? extends AttackAnimation>> motions(PlayerPatch<?> patch,
            List<AnimationAccessor<? extends AttackAnimation>> original) {
        if (patch == null || original == null || original.size() < 3) return original;
        var item = patch.getOriginal().getMainHandItem().getItem();
        var chain = CHAINS.get(BuiltInRegistries.ITEM.getKey(item));
        if (chain == null) return original;
        // ComboAttacks reserves the last two entries for sprint and air attacks.
        return List.of(chain.get(0), chain.get(1), chain.get(2), original.get(original.size() - 2), original.getLast());
    }
}
