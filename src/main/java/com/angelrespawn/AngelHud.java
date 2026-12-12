package com.angelrespawn;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** 2D overlay: fade to black, letterbox, god rays, bloom glow, lens flares, holy flash. */
public final class AngelHud {
    private static final Identifier GLOW = Identifier.of(AngelRespawn.MOD_ID, "textures/gui/glow.png");
    private static final Identifier RING = Identifier.of(AngelRespawn.MOD_ID, "textures/gui/ring.png");

    private AngelHud() {
    }

    public static void render(DrawContext ctx, RenderTickCounter counter) {
        AngelRespawnClient.Phase phase = AngelRespawnClient.phase;
        if (phase == AngelRespawnClient.Phase.IDLE) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        AngelConfig cfg = AngelConfig.get();
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        float tf = AngelRespawnClient.t + counter.getTickDelta(false);

        float black = 0, bars = 0, rays = 0, white = 0, glow = 0;
        switch (phase) {
            case FADE -> {
                float fade = Math.max(8f, cfg.fadeTicks - 5f);
                float k = Fx.ease(tf / fade);
                black = k;
                bars = k;
                white = 0.35f * (1f - Fx.ease(tf / 8f)); // soul-leaving flash
            }
            case DESCEND -> {
                black = 1f - Fx.ease((tf - 2f) / 18f);
                bars = 1f;
                float k = Fx.ease((tf - 6f) / 20f);
                rays = k;
                glow = k;
                if (mc.player != null) {
                    float height = (float) (mc.player.getY() - AngelRespawnClient.groundY);
                    float near = Fx.clamp01((20f - height) / 20f);
                    rays = Math.min(1.5f, rays + near * 0.6f);
                    white = near * near * 0.55f;
                }
            }
            case LAND -> {
                white = Fx.clamp01(1f - tf / 35f);
                rays = Fx.clamp01(1f - tf / 70f) * 1.3f;
                glow = Fx.clamp01(1f - tf / 70f);
                bars = 1f - Fx.ease((tf - 45f) / 20f);
            }
            default -> {
            }
        }
        if (!cfg.godRays) {
            rays = 0;
        }

        // 1) warm light from above + god rays (alpha blended)
        if (glow > 0.01f) {
            ctx.fillGradient(0, 0, w, (int) (h * 0.75f), Fx.argb(glow * 0.55f, 0xFFE7A0), Fx.argb(0f, 0xFFE7A0));
            ctx.fill(0, 0, w, h, Fx.argb(glow * 0.10f, 0xFFF4D6));
        }
        drawRays(ctx, w, h, tf, rays);
        ctx.draw();

        // 2) additive bloom: a blinding sun at the top plus lens flares trailing across the screen
        if (rays > 0.02f) {
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
            float sx = w / 2f, sy = h * 0.04f;
            float pulse = 0.85f + 0.15f * MathHelper.sin(tf * 0.12f);
            texture(ctx, GLOW, sx, sy, h * 2.0f * pulse, Math.min(1f, rays * 0.85f));
            texture(ctx, GLOW, sx, sy, h * 0.7f, Math.min(1f, rays));
            float[] ks = {0.30f, 0.55f, 0.80f, 1.15f, 1.55f};
            float[] sizes = {0.22f, 0.34f, 0.16f, 0.45f, 0.28f};
            for (int i = 0; i < ks.length; i++) {
                float fx = sx + (w / 2f - sx) * ks[i];
                float fy = sy + (h / 2f - sy) * ks[i];
                texture(ctx, i % 2 == 0 ? RING : GLOW, fx, fy, h * sizes[i], Math.min(1f, rays) * 0.22f);
            }
            RenderSystem.defaultBlendFunc();
            ctx.draw();
        }

        // 3) flash, fade, letterbox
        if (white > 0.01f) ctx.fill(0, 0, w, h, Fx.argb(white, 0xFFFFFF));
        if (black > 0.01f) ctx.fill(0, 0, w, h, Fx.argb(black, 0x000000));
        if (bars > 0.01f) {
            int bh = (int) (h * 0.12f * bars);
            ctx.fill(0, 0, w, bh, 0xFF000000);
            ctx.fill(0, h - bh, w, h, 0xFF000000);
        }
    }

    private static void texture(DrawContext ctx, Identifier tex, float cx, float cy, float size, float alpha) {
        int s = Math.max(1, (int) size);
        ctx.setShaderColor(1f, 1f, 1f, Fx.clamp01(alpha));
        ctx.drawTexture(tex, (int) (cx - s / 2f), (int) (cy - s / 2f), s, s, 0f, 0f, 256, 256, 256, 256);
        ctx.setShaderColor(1f, 1f, 1f, 1f);
    }

    /** Swaying shafts of light fanning out from above the screen. */
    private static void drawRays(DrawContext ctx, int w, int h, float time, float intensity) {
        if (intensity < 0.02f) return;
        MatrixStack m = ctx.getMatrices();
        int beams = 15;
        int len = (int) (h * 1.8f);
        for (int i = 0; i < beams; i++) {
            float spread = -70f + i * (140f / (beams - 1));
            float angle = spread + MathHelper.sin(time * 0.035f + i * 1.7f) * 7f;
            float pulse = 0.55f + 0.45f * MathHelper.sin(time * 0.06f + i * 0.93f);
            float width = 6f + 14f * (0.5f + 0.5f * MathHelper.sin(i * 2.3f));

            m.push();
            m.translate(w / 2f, -h * 0.15f, 0f);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle));
            int soft = (int) (width * 3f);
            ctx.fillGradient(-soft, 0, soft, len,
                    Fx.argb(intensity * pulse * 0.10f, 0xFFE9B0), Fx.argb(0f, 0xFFE9B0));
            int core = (int) (width / 2f) + 1;
            ctx.fillGradient(-core, 0, core, len,
                    Fx.argb(intensity * pulse * 0.30f, 0xFFF6D8), Fx.argb(0f, 0xFFF6D8));
            m.pop();
        }
    }
}
