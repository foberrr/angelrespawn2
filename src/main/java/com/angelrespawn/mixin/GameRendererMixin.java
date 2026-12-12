package com.angelrespawn.mixin;

import com.angelrespawn.CinematicCamera;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void angelrespawn$fov(CallbackInfoReturnable<Double> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float extra = CinematicCamera.fovBoost(mc, mc.getRenderTickCounter().getTickDelta(false));
        if (extra != 0f) {
            cir.setReturnValue(cir.getReturnValue() + extra);
        }
    }
}
