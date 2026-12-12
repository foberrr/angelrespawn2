package com.angelrespawn.mixin;

import com.angelrespawn.AngelRespawnClient;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides hotbar, hearts and crosshair during the cinematic. */
@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Inject(method = "renderMainHud", at = @At("HEAD"), cancellable = true, require = 0)
    private void angelrespawn$hideMain(CallbackInfo ci) {
        if (AngelRespawnClient.hidesHud()) ci.cancel();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
    private void angelrespawn$hideCrosshair(CallbackInfo ci) {
        if (AngelRespawnClient.hidesHud()) ci.cancel();
    }
}
