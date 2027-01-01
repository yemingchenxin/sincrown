package com.sincrown.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.sincrown.SinCrown;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** One complete perspective painting per landmark, like the ivory crown. */
class MonumentSky extends RiftSky {
    private final ResourceLocation texture;
    private final float yaw, elevation, radius;

    MonumentSky(String name, int yaw, int elevation, float radius) {
        super(name + "_sky");
        texture = SinCrown.id("textures/environment/%s_monument.png".formatted(name));
        this.yaw = (float)Math.toRadians(yaw);
        this.elevation = (float)Math.toRadians(elevation);
        this.radius = radius;
    }

    @Override void drawSkyObjects(Matrix4f view, Matrix4f projection, int ticks, float partial) {
        float phase = (Math.floorMod(ticks, 600) + partial) * (float)(Math.TAU / 600);
        float r = 48 * radius * (1 + .012f * (float)Math.sin(phase));
        var m = new Matrix4f(view).rotateY(yaw).rotateX(elevation);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, texture);
            var b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            b.addVertex(m,-r,r,-48).setUv(0,0);
            b.addVertex(m,r,r,-48).setUv(1,0);
            b.addVertex(m,r,-r,-48).setUv(1,1);
            b.addVertex(m,-r,-r,-48).setUv(0,1);
            BufferUploader.drawWithShader(b.buildOrThrow());
        } finally { RenderSystem.disableBlend(); }
    }
}
