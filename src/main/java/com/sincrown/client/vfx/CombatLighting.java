package com.sincrown.client.vfx;

import com.lowdragmc.photon.client.light.FogProvider;
import com.lowdragmc.photon.client.light.FogVolume;
import com.lowdragmc.photon.client.light.LightProvider;
import com.lowdragmc.photon.client.light.PhotonLights;
import com.sincrown.client.vfx.SinCrownVfxEngine.Instance;
import com.sincrown.client.vfx.VfxTimeline.Shape;
import com.sincrown.config.SinCrownConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Providers borrow Photon pool entries only for the current frame. */
final class CombatLighting {
    private record Pulse(Vec3 pos, int tint, float power, float range, int duration, long start) {}
    private record Sample(Vec3 pos, int tint, float power, float range, boolean mist, double score) {}
    private static final List<Pulse> pulses = new ArrayList<>();
    private static final List<Sample> selected = new ArrayList<>(8);
    private static List<Instance> casts = List.of();
    private static long clock;
    private static boolean lighting, fog;
    private CombatLighting() {}

    static void flash(Vec3 pos, int tint, float power, float range, int duration) {
        if (pulses.size() >= 16) pulses.removeFirst();
        pulses.add(new Pulse(pos, tint, power, range, duration, clock));
    }

    static void tick(long now, List<Instance> live) {
        clock = now;
        casts = live;
        pulses.removeIf(p -> now - p.start >= p.duration);
        int q = SinCrownConfig.VFX_QUALITY.get();
        boolean on = (!live.isEmpty() || !pulses.isEmpty()) && q >= 2 && SinCrownConfig.VFX_LIGHTS.get()
                && PhotonLights.isEnabled() && !ShaderCompat.packActive();
        providers(on, on && volume(q) > 0);
    }

    static void clear() {
        providers(false, false);
        pulses.clear();
        selected.clear();
        casts = List.of();
        clock = 0;
    }

    private static void providers(boolean lights, boolean mist) {
        if (lights != lighting) {
            if (lights) PhotonLights.addProvider(LIGHTS); else PhotonLights.removeProvider(LIGHTS);
            lighting = lights;
        }
        if (mist != fog) {
            if (mist) PhotonLights.addFogProvider(FOG); else PhotonLights.removeFogProvider(FOG);
            fog = mist;
        }
    }

    private static float volume(int q) {
        return q >= 3 && PhotonLights.isVolumetricEnabled() ? SinCrownConfig.VFX_VOLUME.get().floatValue() : 0;
    }

    private static void offer(Vec3 camera, int limit, Vec3 pos, int tint, double power, float range,
                              boolean mist, int priority) {
        double distance = pos.distanceTo(camera);
        if (distance >= 32) return;
        power *= Math.min(1, (32-distance)/8);
        if (power < .15) return;
        double score = power * (1 + priority * .35) / (1 + distance * distance / 100);
        int i = 0;
        while (i < selected.size() && selected.get(i).score >= score) i++;
        if (i >= limit) return;
        if (selected.size() == limit) selected.removeLast();
        selected.add(i, new Sample(pos, tint, (float)power, range, mist, score));
    }

    // Either Photon pass can run first. Rank the same short list for both.
    private static void select(float partial, int q) {
        selected.clear();
        if (q < 2 || ShaderCompat.packActive() || ShaderCompat.shadowPass()) return;
        int limit = q == 4 ? 8 : q == 3 ? 5 : 2;
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for (var p : pulses) {
            double fade = Math.max(0, 1 - (clock - p.start + partial) / p.duration);
            offer(camera, limit, p.pos, p.tint, p.power * fade * fade, p.range, p.range >= 9, 4);
        }
        for (var fx : casts) {
            double t = (clock - fx.start() + partial) / fx.cue().ticks();
            if (t < 0 || t >= 1) continue;
            Shape shape = fx.cue().shape();
            boolean large = shape == Shape.CROWN || shape == Shape.VORTEX || shape == Shape.WAVE;
            Vec3 pos = fx.anchor();
            if (fx.length() > 0) {
                double head = shape == Shape.RETURN ? 1-t : t;
                var offset = new Vector3f(0, (float)(.23*Math.sin(Math.PI*head)), (float)(fx.length()*head));
                pos = pos.add(new Vec3(offset.rotate(fx.rotation())));
            } else if (shape != Shape.IMPACT) {
                pos = pos.add(0, fx.ultimate() ? 1 + Math.sin(Math.PI*t) : shape == Shape.WAVE ? .45 : 1, 0);
            }
            double power = fx.ultimate() ? 24*Math.exp(-Math.pow((t-.22)*10, 2)) + 12*Math.sin(Math.PI*t)
                    : (large ? 18 : 10) * Math.min(1, (1-t)*1.8);
            offer(camera, limit, pos, fx.tint(), power * (fx.local() ? 1 : .64),
                    fx.ultimate() ? 10 : large ? 7 : 4, large, fx.priority());
        }
    }

    private static final LightProvider LIGHTS = (sink, partial) -> {
        int q = SinCrownConfig.VFX_QUALITY.get();
        select(partial, q);
        float volume = volume(q);
        // Weight by emitted power so expiring dim lights do not cause exposure jumps.
        float total = 0;
        for (var s : selected) total += s.power;
        float exposure = (float)Math.sqrt(36 / Math.max(36, total));
        for (int i = 0; i < selected.size(); i++) {
            var s = selected.get(i);
            var rgb = Vec3.fromRGB24(s.tint);
            sink.next().at(s.pos.x, s.pos.y, s.pos.z).color((float)rgb.x, (float)rgb.y, (float)rgb.z)
                    .intensity(s.power * exposure).range(s.range).sourceRadius(.35f)
                    .shadows(q == 4 && i == 0).volumetric(volume * (s.mist ? .12f : .035f));
        }
    };

    private static final FogProvider FOG = (sink, partial) -> {
        int q = SinCrownConfig.VFX_QUALITY.get();
        float strength = volume(q);
        if (strength <= 0) return;
        select(partial, q);
        int remaining = q == 4 ? 2 : 1;
        for (var s : selected) {
            if (!s.mist) continue;
            var rgb = Vec3.fromRGB24(s.tint);
            float radius = s.range * .46f;
            sink.next().at(s.pos.x, s.pos.y, s.pos.z).shape(FogVolume.Shape.SPHERE)
                    .size(radius, radius*.54f, radius).edgeFalloff(.75f).noise(.28f, .65f)
                    .color((float)rgb.x, (float)rgb.y, (float)rgb.z).absorption(.12f)
                    .density(.035f * strength * Math.min(1, s.power / 24));
            if (--remaining == 0) break;
        }
    };
}
