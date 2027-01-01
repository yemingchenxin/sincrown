package com.sincrown.sin;

import com.sincrown.data.SinData;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;

/** Server-side bridge; damage stays on the single NeoForge damage event path. */
public final class EpicCombat {
    private EpicCombat() {}

    private static final int BUFFER_TICKS = 4;
    private record Input(int slot, SinData.Binding binding, Item weapon, Level level, long deadline) {}
    private static final Supplier<AttachmentType<Optional<Input>>> PENDING = SinData.TYPES.register(
            "combo_input", () -> AttachmentType.builder(() -> Optional.<Input>empty()).build());

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.hasData(PENDING)) tick(player);
        });
    }

    private static boolean interrupted(ServerPlayerPatch patch) {
        return !patch.isEpicFightMode() || patch.isHoldingAny() || patch.getEntityState().hurt()
                || patch.getEntityState().knockDown();
    }

    private static boolean inCombo(ServerPlayerPatch patch) {
        var animation = patch.getAnimator().getPlayerFor(null).getAnimation().get().getRealAnimation();
        return animation != null && animation.get().isComboAttackAnimation();
    }

    // Keep only the last tap during a normal attack. Never queue an ultimate or a hold/release skill.
    public static void request(ServerPlayer player, int slot) {
        var binding = player.getData(SinData.PLAYER).binding(slot);
        if (binding == null || binding.source() == SinType.SLOTH) return;
        player.removeData(PENDING);
        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (slot < 4 && patch != null && !interrupted(patch) && !patch.getEntityState().canUseSkill()
                && inCombo(patch)) {
            player.setData(PENDING, Optional.of(new Input(slot, binding, player.getMainHandItem().getItem(),
                    player.level(), player.level().getGameTime() + BUFFER_TICKS)));
            return;
        }
        SinEngine.castWithFeedback(player, slot);
    }

    static void tick(ServerPlayer player) {
        var input = player.getData(PENDING).orElse(null);
        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (input == null || patch == null || interrupted(patch) || !player.isAlive() || player.isSpectator()
                || input.level != player.level() || !player.getMainHandItem().is(input.weapon)
                || !input.binding.equals(player.getData(SinData.PLAYER).binding(input.slot))
                || player.level().getGameTime() > input.deadline) {
            player.removeData(PENDING);
            return;
        }
        if (!patch.getEntityState().canUseSkill()) return;
        player.removeData(PENDING);
        SinEngine.castWithFeedback(player, input.slot);
    }

    public static boolean canCast(ServerPlayer player) {
        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        return patch == null || !patch.isEpicFightMode()
                || (patch.getEntityState().canUseSkill() && !patch.isHoldingAny());
    }

    // The client nominates the focus. Reject stale, obscured and out-of-cone targets.
    public static LivingEntity focus(ServerPlayer player, double reach) {
        var patch = EpicFightCapabilities.getServerPlayerPatch(player);
        if (patch == null || !patch.isEpicFightMode()) return null;
        var target = patch.getTarget();
        if (!SinTargets.canTarget(player, target) || !target.isPickable() || target.isInvisibleTo(player)
                || !player.hasLineOfSight(target)) return null;
        var offset = target.getBoundingBox().getCenter().subtract(player.getEyePosition());
        return offset.lengthSqr() <= reach * reach && player.getLookAngle().dot(offset.normalize()) >= .5
                ? target : null;
    }

    public static boolean chargedAttack(ServerPlayer player, DamageSource source) {
        if (!source.is(DamageTypes.PLAYER_ATTACK) || source.getDirectEntity() != player) return false;
        if (source instanceof EpicFightDamageSource epic) {
            var animation = epic.getAnimation();
            return animation != null && animation.get().isComboAttackAnimation();
        }
        return player.getAttackStrengthScale(.5f) >= .9f;
    }
}
