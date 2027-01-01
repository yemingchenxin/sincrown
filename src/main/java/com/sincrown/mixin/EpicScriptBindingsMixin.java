package com.sincrown.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import java.nio.file.Files;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Epic Fight 21.18 exposes client-only method signatures to Rhino via these optional globals. */
@Pseudo
@Mixin(targets = "yesman.epicfight.compat.kubejs.EpicFightKubeJSPlugin", remap = false)
abstract class EpicScriptBindingsMixin {
    @WrapWithCondition(method = "registerBindings", at = @At(value = "INVOKE",
            target = "Ldev/latvian/mods/kubejs/script/BindingRegistry;add(Ljava/lang/String;Ljava/lang/Object;)V"), require = 0)
    private boolean sincrown$dedicatedBindings(@Coerce Object registry, String name, Object value) {
        if (FMLEnvironment.dist != Dist.DEDICATED_SERVER) return true;
        return switch (name) {
            case "EpicFightCapabilities", "PlayerPatch", "ServerPlayerPatch" ->
                    !Files.isRegularFile(FMLPaths.CONFIGDIR.get().resolve("sincrown-safe-epic-bindings.flag"));
            default -> true;
        };
    }
}
