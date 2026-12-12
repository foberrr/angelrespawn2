package com.angelrespawn;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Director of the cinematic shots:
 *  1. low "reveal" angle looking up at the angel against the light
 *  2. rising orbit while she falls
 *  3. ground-level hero shot as she touches down
 *  4. landing shake, dolly-out, then glide back into the normal first-person view
 */
public final class CinematicCamera {
    public record Shot(Vec3d pos, float yaw, float pitch) {
    }

    private CinematicCamera() {
    }

    public static Shot compute(MinecraftClient mc, float td) {
        AngelRespawnClient.Phase ph = AngelRespawnClient.phase;
        if ((ph != AngelRespawnClient.Phase.DESCEND && ph != AngelRespawnClient.Phase.LAND)
                || mc.player == null || mc.world == null || !AngelConfig.get().cinematicCamera) {
            return null;
        }
        ClientPlayerEntity p = mc.player;
        Vec3d pp = p.getLerpedPos(td);
        Vec3d focus = pp.add(0, 1.0, 0);
        float tf = AngelRespawnClient.t + td;
        int gy = AngelRespawnClient.groundY;
        boolean landing = ph == AngelRespawnClient.Phase.LAND;
        double ang = AngelRespawnClient.baseAngle + ((landing ? AngelRespawnClient.descentTicks : 0) + tf) * 0.02;

        Vec3d camPos;
        if (!landing) {
            double h = pp.y - gy;
            double r, yo;
            if (tf < 28f) {
                float k = Fx.ease(tf / 28f);
                r = MathHelper.lerp(k, 7.5, 6.0);
                yo = MathHelper.lerp(k, -7.0, -3.0);
            } else {
                float k = Fx.ease((tf - 28f) / 36f);
                r = MathHelper.lerp(k, 6.0, 4.5);
                yo = MathHelper.lerp(k, -3.0, 1.5);
            }
            Vec3d orbit = focus.add(Math.cos(ang) * r, yo, Math.sin(ang) * r);
            Vec3d ground = new Vec3d(pp.x + Math.cos(ang) * 6.5, gy + 1.4, pp.z + Math.sin(ang) * 6.5);
            camPos = orbit.lerp(ground, Fx.ease((float) ((18.0 - h) / 10.0)));
        } else {
            float k = Fx.ease(tf / 50f);
            double r = MathHelper.lerp(k, 6.5, 5.0);
            camPos = new Vec3d(pp.x + Math.cos(ang) * r, gy + MathHelper.lerp(k, 1.4, 3.2), pp.z + Math.sin(ang) * r);
        }

        // keep the camera out of terrain
        var hit = mc.world.raycast(new RaycastContext(focus, camPos,
                RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, p));
        if (hit.getType() != HitResult.Type.MISS) {
            Vec3d back = focus.subtract(hit.getPos()).normalize().multiply(0.35);
            camPos = hit.getPos().add(back);
        }

        Vec3d look = focus.add(0, landing ? 0.2 : 0.0, 0);
        Vec3d d = look.subtract(camPos);
        double horiz = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, horiz));

        if (landing) {
            // impact shake
            float amp = (float) (3.0 * Math.exp(-tf / 8.0));
            yaw += MathHelper.sin(tf * 3.1f) * amp;
            pitch += MathHelper.cos(tf * 4.3f) * amp;
            // glide into the player's own eyes, so the switch back to first person is seamless
            float k2 = Fx.ease((tf - 38f) / 28f);
            if (k2 > 0f) {
                camPos = camPos.lerp(p.getCameraPosVec(td), k2);
                yaw = MathHelper.lerpAngleDegrees(k2, yaw, p.getYaw());
                pitch = MathHelper.lerp(k2, pitch, p.getPitch());
            }
        }
        return new Shot(camPos, yaw, pitch);
    }

    /** Extra field of view (degrees) added to the player's FOV setting. */
    public static float fovBoost(MinecraftClient mc, float td) {
        if (!AngelConfig.get().cinematicCamera || mc.player == null) return 0f;
        float tf = AngelRespawnClient.t + td;
        switch (AngelRespawnClient.phase) {
            case DESCEND: {
                float boost = 18f * (1f - Fx.ease(tf / 35f));
                double h = mc.player.getY() - AngelRespawnClient.groundY;
                float near = Fx.clamp01((float) ((16.0 - h) / 16.0));
                return boost - 8f * near; // slow push-in as she touches down
            }
            case LAND:
                return (float) (25.0 * Math.exp(-tf / 6.0)) - 8f * (1f - Fx.ease(tf / 30f));
            default:
                return 0f;
        }
    }
}
