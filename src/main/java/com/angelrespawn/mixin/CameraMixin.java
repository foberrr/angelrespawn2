package com.angelrespawn.mixin;

import com.angelrespawn.CinematicCamera;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void angelrespawn$cinematic(CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float td = mc.getRenderTickCounter().getTickDelta(false);
        CinematicCamera.Shot shot = CinematicCamera.compute(mc, td);
        if (shot == null) return;
        setPos(shot.pos().x, shot.pos().y, shot.pos().z);
        setRotation(shot.yaw(), shot.pitch());
    }
}
