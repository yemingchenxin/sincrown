package com.sincrown.armor;

import com.sincrown.SinCrown;
import com.sincrown.data.SinData;
import com.sincrown.data.SinWorldData;
import com.sincrown.gluttony.GluttonyState;
import com.sincrown.lust.LustState;
import com.sincrown.lust.LustTransferDamage;
import com.sincrown.mixin.ArmorHitAccess;
import com.sincrown.registry.ModSounds;
import com.sincrown.sin.*;
import com.sincrown.sloth.SlothBow;
import com.sincrown.sloth.SlothState;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BowItem;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static com.sincrown.sin.SinType.*;
import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;

/** Transient state belongs to the wearer, never to a swappable stack. */
public final class ArmorEffects {
    private static final Supplier<AttachmentType<ArmorEffects>> STATE = SinData.TYPES.register("armor_effects",
            () -> AttachmentType.builder(ArmorEffects::new).build());
    private long bite, bloom, received, shell, guard, steady, fury, stolen, haste, poise, royal, volley;
    private long nextHaste, nextPoise, shieldUntil, outlineUntil;
    private UUID victim, last, lastMelee, outlined;
    private SinType main;
    private float absorption;
    private record Debit(long time, float points) {}
    private final EnumMap<SinType,Deque<Debit>> debits = new EnumMap<>(SinType.class);

    static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ArmorEffects::tick);
        bus.addListener((com.sincrown.api.event.SinPathChangeEvent e) -> {
            if (e.getPlayer().hasData(STATE)) of(e.getPlayer()).reset();
        });
        bus.addListener(EventPriority.LOWEST, ArmorEffects::protect);
        bus.addListener(EventPriority.LOWEST, ArmorEffects::hit);
        bus.addListener((LivingEquipmentChangeEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getFrom().getItem() instanceof PathArmor old
                    && e.getSlot() == old.getEquipmentSlot() && !e.getTo().is(old) && p.hasData(STATE)) {
                p.getData(STATE).reset();
            }
        });
    }

    private void reset() {
        last = lastMelee = victim = outlined = null;
        steady = fury = stolen = haste = poise = royal = outlineUntil = 0;
    }
    private static long now(ServerPlayer p) { return p.server.overworld().getGameTime(); }
    private static ArmorEffects of(ServerPlayer p) {
        var s = p.getData(STATE);
        var current = p.getData(SinData.PLAYER).main().orElse(null);
        if (s.main != current) { s.reset(); s.main = current; }
        return s;
    }
    private static boolean wears(ServerPlayer p, SinType path, int required) {
        for (var stack : p.getArmorSlots()) if (stack.getItem() instanceof PathArmor a && a.path == path
                && stack == p.getItemBySlot(a.getEquipmentSlot()) && --required == 0) return true;
        return false;
    }
    private static boolean full(ServerPlayer p, SinType path) {
        return wears(p,path,4) && of(p).main == path;
    }
    public static void stolen(ServerPlayer p, LivingEntity target) {
        if (!full(p,ENVY)) return;
        var s = of(p);
        s.victim = target.getUUID();
        s.stolen = now(p) + 80;
    }
    public static void ignited(ServerPlayer p) {
        if (full(p,WRATH)) of(p).fury = now(p) + 80;
    }
    public static boolean steady(ServerPlayer p) {
        return p.hasData(STATE) && of(p).steady > now(p) && full(p,SLOTH);
    }
    public static void bite(ServerPlayer p) {
        if (!full(p,GLUTTONY) || now(p) < of(p).bite) return;
        of(p).bite = now(p) + 120;
        float missing = Math.max(0, p.getMaxHealth() - p.getHealth());
        p.heal(Math.min(2, missing));
        if (missing < 2) GluttonyState.shield(p, 2 - missing);
    }
    public static void bloom(ServerPlayer p) {
        if (!full(p,LUST) || now(p) < of(p).bloom || p.getTeam() == null) return;
        long t = now(p);
        p.serverLevel().players().stream().filter(q -> q != p && q.isAlive() && !q.isSpectator() && p.isAlliedTo(q)
                && p.distanceToSqr(q) <= 64 && q.getAbsorptionAmount() < 2 && of(q).received <= t)
                .min(Comparator.comparingDouble(q -> q.getHealth() / q.getMaxHealth())).ifPresent(q -> {
                    of(p).bloom = of(q).received = t + 200;
                    of(q).shield(q,t);
                });
    }
    private void shield(ServerPlayer p, long t) {
        float add = 2 - p.getAbsorptionAmount();
        if (add <= 0) return;
        absorption += add;
        shieldUntil = t + 80;
        modifier(p, Attributes.MAX_ABSORPTION, "guard", absorption, ADD_VALUE);
        p.setAbsorptionAmount(2);
        p.serverLevel().sendParticles(ParticleTypes.GLOW,p.getX(),p.getY()+1,p.getZ(),10,.35,.4,.35,.02);
        ModSounds.cast(p.serverLevel(), p, 1.2f);
    }
    private static boolean charging(ServerPlayer p) {
        return SlothState.holding(p) || SlothBow.drawing(p) || p.isUsingItem() && p.getUseItem().getItem() instanceof BowItem;
    }
    private static void protect(LivingDamageEvent.Pre e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().getEntity() instanceof LivingEntity enemy
                && SinTargets.rewards(p,enemy) && e.getNewDamage() > 0 && full(p,SLOTH) && charging(p) && of(p).guard <= now(p)) {
            of(p).guard = now(p) + 240;
            of(p).steady = now(p) + 20;
            ModSounds.sloth(p,"mark");
            e.setNewDamage(Math.max(0, e.getNewDamage() - 2));
        }
    }
    private static void hurt(ServerPlayer p, LivingDamageEvent.Post e) {
        if (p.hasData(STATE)) {
            var s = of(p);
            s.absorption = Math.max(0, s.absorption - e.getReduction(net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.ABSORPTION));
        }
        if (!p.isAlive() || e.getNewDamage() <= 0 || !(e.getSource().getEntity() instanceof LivingEntity enemy)
                || !SinTargets.rewards(p,enemy)) return;
        long t = now(p);
        if (wears(p,WRATH,2) && of(p).nextPoise <= t) {
            of(p).nextPoise = t + 160;
            of(p).poise = t + 60;
        }
        if (wears(p,GLUTTONY,2) && p.getHealth() <= p.getMaxHealth() / 2 && of(p).shell <= t) {
            of(p).shell = t + 360;
            of(p).shield(p,t);
        }
    }
    public interface Direct {}
    private static void hit(LivingDamageEvent.Post e) {
        var target = e.getEntity();
        if (target instanceof ServerPlayer q) { hurt(q,e); return; }
        var src = e.getSource();
        if (!(src.getEntity() instanceof ServerPlayer p) || !SinDamage.positive(e.getNewDamage())
                || !SinTargets.rewards(p,target)) return;
        boolean melee = EpicCombat.chargedAttack(p,src);
        if (!melee && !(src instanceof CrossSkills.Impact || src instanceof SinDamage.VaultHit
                || src instanceof LustTransferDamage lust && lust.directSkill()
                || src instanceof Direct || src.is(com.sincrown.sloth.SlothDamage.PRESSURE))) return;
        long t = now(p);
        if (wears(p,ENVY,2)) {
            var s = of(p);
            if (target.getUUID().equals(s.last)) { s.outlined = s.last; s.outlineUntil = t + 20; }
            s.last = target.getUUID();
        }
        if (melee && wears(p,LUST,2)) {
            var s = of(p);
            if (target.getUUID().equals(s.lastMelee) && t >= s.nextHaste) {
                s.haste = t + 40;
                s.nextHaste = t + 160;
            }
            s.lastMelee = target.getUUID();
        }
        if (melee && wears(p,PRIDE,2)) of(p).royal = t + 60;
        var main = p.getData(SinData.PLAYER).main().orElse(null);
        if (main == null || !full(p,main)) return;
        var s = of(p);
        float amount = e.getNewDamage();
        if (melee && (main == GREED || main == PRIDE) && t >= s.volley) {
            s.volley(p,target,amount,t,main == PRIDE);
        } else if (target.isAlive()) {
            if (main == ENVY && t < s.stolen && target.getUUID().equals(s.victim)) s.echo(p,target,t,amount*.08f,7);
            if (main == WRATH && t < s.fury) s.echo(p,target,t,amount*.04f,4);
            if (main == LUST && LustState.of(p).get(target) != null) s.echo(p,target,t,amount*.06f,6);
        }
    }
    /** Settled damage passes through boss hurt/phase checks but never through combat scaling again. */
    public static final class Extra extends SinResonanceManager.ReactionDamage {
        private Extra(ServerPlayer p) { super(p.registryAccess().holderOrThrow(com.sincrown.envy.EnvyCombat.SHADOW), p, true); }
    }
    private static boolean extra(ServerPlayer p, LivingEntity m, float damage) {
        if (!SinTargets.canTarget(p,m) || !SinDamage.positive(damage)) return false;
        var src = new Extra(p);
        var access = (ArmorHitAccess)m;
        float threshold = access.sincrown$previousDamage();
        int frames = m.invulnerableTime;
        try {
            return m instanceof EnderDragon dragon ? dragon.hurt(dragon.head,src,damage) : m.hurt(src,damage);
        } finally {
            access.sincrown$previousDamage(threshold);
            if (m.invulnerableTime <= 20) m.invulnerableTime = frames;
        }
    }
    private void echo(ServerPlayer p, LivingEntity target, long t, float amount, int limit) {
        var window = debits.computeIfAbsent(main, k -> new ArrayDeque<>());
        while (!window.isEmpty() && window.peek().time <= t - 20) window.remove();
        float remaining = limit;
        for (var debit : window) remaining -= debit.points;
        float points = Math.min(remaining, amount);
        if (points <= 0 || !extra(p,target,points)) return;
        window.add(new Debit(t,points));
        p.serverLevel().sendParticles(main == ENVY ? ParticleTypes.GLOW : main == LUST ? ParticleTypes.CHERRY_LEAVES : ParticleTypes.FLAME,
                target.getX(),target.getY(.6),target.getZ(),4,.22,.25,.22,.02);
    }
    private void volley(ServerPlayer p, LivingEntity center, float amount, long t, boolean pride) {
        var mobs = p.serverLevel().getEntitiesOfClass(LivingEntity.class,center.getBoundingBox().inflate(5),
                m -> m != center && m.isAlive() && m.distanceToSqr(center) <= 25 && SinTargets.rewards(p,m)
                        && center.hasLineOfSight(m) && p.hasLineOfSight(m));
        if (mobs.isEmpty()) return;
        volley = t + (pride ? 40 : 60);
        int cap = pride ? 5 + Math.min(3,SinWorldData.get(p.server).cleared().size()/2) : 6;
        float damage = Math.min(cap,amount * (pride ? .30f : .25f));
        mobs.sort(Comparator.comparingDouble(m -> m.distanceToSqr(center)));
        for (var m : mobs.subList(0, Math.min(3,mobs.size()))) {
            if (!extra(p,m,damage)) continue;
            var start = center.getBoundingBox().getCenter();
            var step = m.getBoundingBox().getCenter().subtract(start).scale(.125);
            for (int i=1; i<=8; i++) {
                var pos = start.add(step.scale(i));
                p.serverLevel().sendParticles(pride ? ParticleTypes.END_ROD : ParticleTypes.WAX_ON,pos.x,pos.y,pos.z,1,0,0,0,0);
            }
        }
        if (pride) ModSounds.pride(p,"witness"); else ModSounds.greed(p,ModSounds.COIN);
    }
    private static void modifier(ServerPlayer p, Holder<Attribute> type, String key, double amount, AttributeModifier.Operation op) {
        var attr = p.getAttribute(type);
        var id = SinCrown.id("armor/" + key);
        var old = attr.getModifier(id);
        if (amount == 0) { if (old != null) attr.removeModifier(id); }
        else if (old == null || old.amount() != amount) attr.addOrUpdateTransientModifier(new AttributeModifier(id,amount,op));
    }
    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        long t = now(p);
        boolean active = p.isAlive() && !p.isSpectator();
        if (active && t % 4 == 0 && wears(p,GREED,2)) {
            for (var drop : p.serverLevel().getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(5))) {
                if (drop.hasPickUpDelay() || drop.distanceToSqr(p) > 25 || !drop.isAlive()
                        || drop.getTarget() != null && !drop.getTarget().equals(p.getUUID()) || !p.hasLineOfSight(drop)) continue;
                drop.setDeltaMovement(p.position().add(0,.5,0).subtract(drop.position()).normalize().scale(.38));
                drop.hurtMarked = true;
            }
        }
        boolean draw = active && wears(p,SLOTH,2) && charging(p);
        if (!draw && !p.hasData(STATE)) return;
        var s = of(p);
        if (!active) s.reset();
        if (s.shieldUntil != 0 && (s.absorption <= 0 || t >= s.shieldUntil || !active)) {
            p.setAbsorptionAmount(Math.max(0,p.getAbsorptionAmount() - s.absorption));
            s.absorption = 0;
            s.shieldUntil = 0;
            modifier(p,Attributes.MAX_ABSORPTION,"guard",0,ADD_VALUE);
        }
        modifier(p,Attributes.MOVEMENT_SPEED,"draw",draw && (SlothBow.drawing(p) || SlothState.stance(p) || p.isUsingItem()) ? .08 : 0,ADD_MULTIPLIED_TOTAL);
        modifier(p,Attributes.MOVEMENT_SPEED,"petals",t < s.haste ? .1 : 0,ADD_MULTIPLIED_BASE);
        modifier(p,Attributes.KNOCKBACK_RESISTANCE,"poise",t < s.poise ? .15 : t < s.royal ? .10 : 0,ADD_VALUE);
        if (t < s.outlineUntil && t % 4 == 0 && p.serverLevel().getEntity(s.outlined) instanceof LivingEntity m
                && m.isAlive() && !m.isInvisibleTo(p) && p.hasLineOfSight(m)) {
            var box = m.getBoundingBox();
            for (int i=0;i<8;i++) p.serverLevel().sendParticles(p,ParticleTypes.GLOW,false,
                    (i&1)==0 ? box.minX : box.maxX,(i&2)==0 ? box.minY : box.maxY,(i&4)==0 ? box.minZ : box.maxZ,1,0,0,0,0);
        }
    }
}
