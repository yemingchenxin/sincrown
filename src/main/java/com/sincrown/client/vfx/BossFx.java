package com.sincrown.client.vfx;

import com.google.common.collect.MapMaker;
import static com.sincrown.client.vfx.CombatLighting.flash;
import com.sincrown.config.SinCrownConfig;
import com.sincrown.banquet.StarEaterBeelzebub;
import com.sincrown.envy.FacelessMimic;
import com.sincrown.firmament.Lucifer;
import com.sincrown.fissure.BloodFurnaceBehemoth;
import com.sincrown.garden.Asmodeus;
import com.sincrown.slumber.Belphegor;
import com.sincrown.treasury.GildedSovereign;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class BossFx {
    private BossFx() {}
    private static final class State {
        int phase, tint, start=-1;
        long lastContact=Long.MIN_VALUE;
    }
    private static final Map<Entity,State> bosses=new MapMaker().weakKeys().makeMap();
    static void clear() { bosses.clear(); }

    public static void track(Entity entity) {
        switch(entity) {
            case FacelessMimic b -> phase(b,b.phase(),0x2ad69f);
            case StarEaterBeelzebub b -> phase(b,b.phase(),0xe3ca38);
            case GildedSovereign b -> phase(b,b.phase(),0xffac28);
            case Belphegor b -> phase(b,b.phase(),0x89cfff);
            case BloodFurnaceBehemoth b -> phase(b,b.phase(),0xff4328);
            case Asmodeus b -> phase(b,b.phase(),0xff4985);
            case Lucifer b -> phase(b,b.phase(),0xc192ff);
            default -> { }
        }
    }
    private static void phase(Entity boss,int phase,int tint) {
        State s=bosses.computeIfAbsent(boss,ignored->new State());
        if(s.phase!=phase) {
            s.start=s.phase>0 && phase>s.phase?boss.tickCount:-1;
            s.phase=phase;
            s.tint=tint;
        }
        int quality=SinCrownConfig.VFX_QUALITY.get();
        if(quality<2 || boss.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())>32*32) return;
        if(s.start>=0) {
            int age=boss.tickCount-s.start;
            if(age==0) flash(boss.position().add(0,1,0),tint,32,10,16);
            if(age==8 && phase>=3) flash(boss.position().add(0,3,0),0xa144ff,46,12,19);
        }
        long until;
        Vec3 point;
        if(boss instanceof StarEaterBeelzebub maw) {
            boolean sweep=maw.action()==StarEaterBeelzebub.Action.BITE_SWEEP;
            if(!sweep && maw.action()!=StarEaterBeelzebub.Action.ACID_SLAM) return;
            until=maw.ticksLeft()-maw.recoveryTicks();
            point=sweep?maw.position().add(maw.warningVector().scale(3.6)):maw.warningVector();
        } else if(boss instanceof Belphegor palm && !palm.paused() &&
                (palm.action()==Belphegor.Action.PRESS || palm.action()==Belphegor.Action.SMASH)) {
            until=palm.remaining()-(60-Belphegor.PALM_IMPACT);
            point=palm.warningPoint();
        } else return;
        if(until==6) flash(point.add(0,.65,0),0xff301a,9,5,6);
        // Client time can skip the exact impact tick when the server corrects its clock.
        if(until<=0 && until>=-2 && boss.tickCount-6L>s.lastContact) {
            s.lastContact=boss.tickCount;
            flash(point.add(0,1.2,0),tint,40,9,10);
            if(quality>=3 && boss instanceof Belphegor palm && palm.action()==Belphegor.Action.SMASH) {
                Vec3 offset=palm.halfX()>palm.halfZ()?new Vec3(11,0,0):new Vec3(0,0,11);
                for(int side=-1;side<=1;side+=2) flash(point.add(offset.scale(side)).add(0,1,0),tint,24,8,8);
            }
        }
    }

    static void render(RenderLevelStageEvent event,int quality) {
        if(bosses.isEmpty()) return;
        var mc=Minecraft.getInstance();
        var buffers=mc.renderBuffers().bufferSource();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var camera=event.getCamera().getPosition();
        boolean drawn=false;
        for(var entry:bosses.entrySet()) {
            Entity b=entry.getKey();
            if(b.level()!=mc.level || !b.isAlive() || b.distanceToSqr(camera)>48*48) continue;
            State s=entry.getValue();
            int q=b.distanceToSqr(camera)>24*24?1:quality;
            double t=(b.tickCount-s.start+partial)/32.;
            if(s.start>=0 && t>=0 && t<1) {
                BossArt.coronation(mesh(event,b.getPosition(partial)),t,s.tint,q,s.phase>=3);
                drawn=true;
            }
            if(b instanceof Belphegor palm && !palm.paused() &&
                    (palm.action()==Belphegor.Action.PRESS || palm.action()==Belphegor.Action.SMASH)) {
                double age=60-palm.remaining()+partial-Belphegor.PALM_IMPACT;
                var mesh=mesh(event,palm.warningPoint());
                if(palm.action()==Belphegor.Action.SMASH)
                    BossArt.smash(mesh,age,Belphegor.PALM_IMPACT,palm.halfX(),palm.halfZ(),s.tint,q);
                else BossArt.strike(mesh,age,Belphegor.PALM_IMPACT,Belphegor.PRESS_RADIUS,0,Math.PI,s.tint,q);
                drawn=true;
            } else if(b instanceof StarEaterBeelzebub maw) {
                boolean sweep=maw.action()==StarEaterBeelzebub.Action.BITE_SWEEP;
                if(!sweep && maw.action()!=StarEaterBeelzebub.Action.ACID_SLAM) continue;
                Vec3 v=maw.warningVector();
                double age=maw.recoveryTicks()-maw.ticksLeft()+partial;
                BossArt.strike(mesh(event,sweep?b.getPosition(partial):v),age,maw.impactTicks(),
                        sweep?StarEaterBeelzebub.BITE_RADIUS:StarEaterBeelzebub.SLAM_RADIUS,
                        sweep?Math.atan2(v.x,v.z):0,sweep?Math.acos(StarEaterBeelzebub.SWEEP_COS):Math.PI,s.tint,q);
                drawn=true;
            }
        }
        if(drawn) buffers.endBatch(CrownMaterials.GLOW);
    }

    private static VfxTimeline.Mesh mesh(RenderLevelStageEvent event,Vec3 origin) {
        var offset=origin.subtract(event.getCamera().getPosition());
        var pose=event.getPoseStack();
        pose.pushPose();
        pose.translate(offset.x,offset.y,offset.z);
        var matrix=pose.last().pose();
        pose.popPose();
        return SinCrownVfxEngine.mesh(Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(CrownMaterials.GLOW),matrix);
    }
}
