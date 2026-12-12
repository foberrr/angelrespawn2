package com.angelrespawn;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class AngelRespawnClient implements ClientModInitializer {
    public enum Phase { IDLE, FADE, DESCEND, LAND }

    /** Current cinematic stage and the number of ticks spent in it. */
    public static Phase phase = Phase.IDLE;
    public static int t = 0;
    public static int descentTicks = 0;
    public static int groundY = 0;
    public static float baseAngle = 0f;
    /** Players that currently wear wings + halo -> world time when they became angels. */
    public static final Map<UUID, Long> ANGELS = new HashMap<>();

    private static boolean changedPerspective = false;
    private static Perspective savedPerspective = Perspective.FIRST_PERSON;
    private static boolean nearGroundCue = false;
    private static final Random RNG = new Random();

    private static final String[] SUBTITLES = {
            "Heaven wasn't ready for you yet",
            "The light sent you back",
            "A second chance, from above",
            "Rise once more",
            "Not today, Death"
    };

    public static boolean hidesHud() {
        return phase != Phase.IDLE && AngelConfig.get().hideHud;
    }

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(CinematicPayload.ID, (payload, context) -> {
            MinecraftClient mc = context.client();
            switch (payload.phase()) {
                case CinematicPayload.FADE -> startFade();
                case CinematicPayload.DESCEND -> startDescent(mc, payload.groundY());
                case CinematicPayload.LAND -> onLand(mc);
                default -> {
                }
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(AngelStatePayload.ID, (payload, context) -> {
            MinecraftClient mc = context.client();
            if (payload.active()) {
                ANGELS.put(payload.player(), mc.world != null ? mc.world.getTime() : 0L);
            } else {
                ANGELS.remove(payload.player());
            }
        });

        ClientTickEvents.START_CLIENT_TICK.register(AngelRespawnClient::onStartTick);
        ClientTickEvents.END_CLIENT_TICK.register(AngelRespawnClient::onEndTick);
        HudRenderCallback.EVENT.register(AngelHud::render);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            reset(client);
            ANGELS.clear();
        });
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
                (entityType, entityRenderer, registrationHelper, context) -> {
                    if (entityRenderer instanceof PlayerEntityRenderer playerRenderer) {
                        registrationHelper.register(new AngelWingsFeatureRenderer(playerRenderer));
                    }
                });
    }

    // ------------------------------------------------------------------ stages

    private static void startFade() {
        phase = Phase.FADE;
        t = 0;
        play(ModSounds.DEATH_ASCEND, 1.0f, 1.0f);
    }

    private static void startDescent(MinecraftClient mc, int ground) {
        phase = Phase.DESCEND;
        t = 0;
        groundY = ground;
        nearGroundCue = false;
        baseAngle = RNG.nextFloat() * MathHelper.TAU;
        if (!changedPerspective) {
            savedPerspective = mc.options.getPerspective();
            changedPerspective = true;
        }
        mc.options.setPerspective(Perspective.THIRD_PERSON_BACK); // so the model (wings!) is visible
        play(ModSounds.CHOIR_DESCENT, 1.0f, 0.9f);
        play(ModSounds.HARP_GLISS, 1.0f, 0.8f);
        play(SoundEvents.BLOCK_BEACON_ACTIVATE, 1.2f, 0.5f);
    }

    private static void onLand(MinecraftClient mc) {
        descentTicks = t;
        phase = Phase.LAND;
        t = 0;
        play(ModSounds.HOLY_IMPACT, 1.0f, 1.1f);
        play(ModSounds.WING_FLAP, 0.7f, 1.0f);
        play(SoundEvents.ITEM_TOTEM_USE, 1.2f, 0.4f);

        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (p != null && w != null) {
            w.addParticle(ParticleTypes.FLASH, p.getX(), p.getY() + 1.0, p.getZ(), 0, 0, 0);
            for (int i = 0; i < 60; i++) {
                double a = i * Math.PI * 2 / 60;
                w.addParticle(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.1, p.getZ(),
                        Math.cos(a) * 0.3, 0.03, Math.sin(a) * 0.3);
            }
        }
        mc.inGameHud.setTitleTicks(5, 45, 20);
        mc.inGameHud.setSubtitle(Text.literal(SUBTITLES[RNG.nextInt(SUBTITLES.length)]).formatted(Formatting.YELLOW));
        mc.inGameHud.setTitle(Text.literal("REBORN").formatted(Formatting.GOLD, Formatting.BOLD));
    }

    private static void reset(MinecraftClient mc) {
        restorePerspective(mc);
        phase = Phase.IDLE;
        t = 0;
    }

    private static void restorePerspective(MinecraftClient mc) {
        if (changedPerspective) {
            mc.options.setPerspective(savedPerspective);
            changedPerspective = false;
        }
    }

    // ------------------------------------------------------------------ ticking

    private static void onStartTick(MinecraftClient mc) {
        if (phase != Phase.DESCEND || mc.player == null || mc.isPaused()) return;
        ClientPlayerEntity p = mc.player;
        double height = p.getY() - groundY;
        // fast at the top, long gentle braking near the ground
        double speed = MathHelper.clamp(0.12 + 0.025 * height, 0.12, 0.9);
        speed *= Math.min(1.0, 0.25 + t / 10.0);
        p.setVelocity(0, -speed, 0);
        p.fallDistance = 0;
    }

    private static void onEndTick(MinecraftClient mc) {
        if (phase == Phase.IDLE) return;
        if (mc.player == null || mc.world == null) {
            reset(mc);
            return;
        }
        if (mc.isPaused()) return;
        t++;

        switch (phase) {
            case FADE -> {
                if (t > 300) reset(mc); // safety: server never answered
            }
            case DESCEND -> {
                spawnDescentFx(mc);
                if (t >= 6 && t % 16 == 6) {
                    play(ModSounds.WING_FLAP, 0.9f + RNG.nextFloat() * 0.2f, 0.7f);
                }
                double height = mc.player.getY() - groundY;
                if (!nearGroundCue && height < 16) {
                    nearGroundCue = true;
                    play(SoundEvents.BLOCK_BEACON_POWER_SELECT, 1.0f, 0.9f);
                }
                if (t > 600) reset(mc);
            }
            case LAND -> {
                int back = AngelConfig.get().cinematicCamera ? 68 : 40;
                if (t == back) restorePerspective(mc);
                if (t >= 72) reset(mc);
            }
            default -> {
            }
        }
    }

    private static void spawnDescentFx(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        double x = p.getX(), y = p.getY(), z = p.getZ();

        // falling feathers
        for (int i = 0; i < 3; i++) {
            w.addParticle(ParticleTypes.SNOWFLAKE,
                    x + (RNG.nextDouble() - 0.5) * 5, y + RNG.nextDouble() * 4 - 1, z + (RNG.nextDouble() - 0.5) * 5,
                    0, -0.04, 0);
        }
        // golden sparks swirling around the angel
        double spin = t * 0.5;
        for (int i = 0; i < 2; i++) {
            double a = spin + i * Math.PI;
            w.addParticle(ParticleTypes.END_ROD, x + Math.cos(a) * 0.9, y + 0.2 + RNG.nextDouble() * 1.6, z + Math.sin(a) * 0.9,
                    0, 0.02, 0);
        }
        // glitter shed from the wing tips
        double yaw = Math.toRadians(p.bodyYaw);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        for (int side = -1; side <= 1; side += 2) {
            if (RNG.nextBoolean()) continue;
            double th = 0.2 + RNG.nextDouble() * 1.3;
            double out = Math.sin(th) * 1.5;
            double up = 1.375 + Math.cos(th) * 1.5;
            double back = 0.2 + out * 0.45;
            w.addParticle(ParticleTypes.END_ROD,
                    x + rx * side * out - fx * back, y + up, z + rz * side * out - fz * back, 0, 0, 0);
        }
    }

    private static void play(SoundEvent e, float pitch, float volume) {
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(e, pitch, volume));
    }
}
