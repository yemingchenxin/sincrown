package com.sincrown.client.vfx;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import net.neoforged.fml.ModList;

/** Query the current pipeline, since our realms can use vanilla while a pack is selected. */
public final class ShaderCompat {
    private record Iris(Object api, Method pack, Method shadow) {}
    private static final boolean installed = ModList.get().isLoaded("iris");
    private static Iris iris;
    private static boolean failed;
    private ShaderCompat() {}

    public static boolean shadowPass() { return query(true); }
    static boolean packActive() { return query(false); }

    private static boolean query(boolean shadow) {
        if (!installed) return false;
        if (failed) return !shadow;
        try {
            if (iris == null) {
                var api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                iris = new Iris(api.getMethod("getInstance").invoke(null), api.getMethod("isShaderPackInUse"),
                        api.getMethod("isRenderingShadowPass"));
            }
            return (boolean)(shadow ? iris.shadow : iris.pack).invoke(iris.api);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            failed = true;
            LogUtils.getLogger().warn("Iris API unavailable; using basic combat materials", ex);
            return !shadow;
        }
    }
}
