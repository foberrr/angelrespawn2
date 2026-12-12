package com.angelrespawn;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public class AngelRespawn implements ModInitializer {
    public static final String MOD_ID = "angelrespawn";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final class Session {
        int phase = CinematicPayload.FADE;
        int ticks = 0;
        int groundY = 0;
        int skyOffset = 0;
        double x, z;
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    @Override
    public void onInitialize() {
        AngelConfig.load();
        ModSounds.init();
        PayloadTypeRegistry.playS2C().register(CinematicPayload.ID, CinematicPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AngelStatePayload.ID, AngelStatePayload.CODEC);

        ServerLivingEntityEvents.ALLOW_DEATH.register(AngelRespawn::onAllowDeath);
        ServerTickEvents.END_SERVER_TICK.register(AngelRespawn::onServerTick);

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (SESSIONS.remove(handler.player.getUuid()) != null) {
                handler.player.setInvulnerable(false);
            }
        });
        // If someone quit mid-cinematic (or the server crashed), clear the leftover invulnerability.
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity p = handler.player;
            if (!SESSIONS.containsKey(p.getUuid()) && p.isInvulnerable() && !p.isCreative() && !p.isSpectator()) {
                p.setInvulnerable(false);
            }
        });
        LOGGER.info("Angel Respawn loaded. Heaven is open.");
    }

    // ------------------------------------------------------------------ death hook

    private static boolean onAllowDeath(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayerEntity player)) return true;
        AngelConfig cfg = AngelConfig.get();
        if (!cfg.enabled) return true;
        MinecraftServer server = player.getServer();
        if (server == null) return true;
        if (cfg.disableInHardcore && server.isHardcore()) return true;

        if (SESSIONS.containsKey(player.getUuid())) {
            // Lethal damage mid-cinematic (e.g. void): just heal.
            player.setHealth(player.getMaxHealth());
            return false;
        }
        begin(server, player, source);
        return false; // cancels the death -> the vanilla "You died!" screen never appears
    }

    private static void begin(MinecraftServer server, ServerPlayerEntity p, DamageSource source) {
        AngelConfig cfg = AngelConfig.get();
        if (cfg.broadcastDeathMessage) {
            server.getPlayerManager().broadcast(source.getDeathMessage(p), false);
        }
        ServerWorld w = p.getServerWorld();
        double x = p.getX(), y = p.getY(), z = p.getZ();
        w.spawnParticles(ParticleTypes.SOUL, x, y + 1.0, z, 25, 0.3, 0.6, 0.3, 0.05);
        w.spawnParticles(ParticleTypes.END_ROD, x, y + 1.0, z, 40, 0.3, 0.8, 0.3, 0.15);
        w.playSound(p, x, y, z, ModSounds.DEATH_ASCEND, SoundCategory.PLAYERS, 2.0f, 1.0f);

        if (!cfg.keepInventory) {
            p.getInventory().dropAll();
        }
        revive(p);
        p.stopRiding();
        p.setInvulnerable(true);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, cfg.fadeTicks + 10, 4, false, false, false));
        SESSIONS.put(p.getUuid(), new Session());
        ServerPlayNetworking.send(p, new CinematicPayload(CinematicPayload.FADE, 0));
    }

    private static void revive(ServerPlayerEntity p) {
        p.setHealth(p.getMaxHealth());
        p.extinguish();
        p.setAir(p.getMaxAir());
        p.getHungerManager().setFoodLevel(20);
        p.getHungerManager().setSaturationLevel(5.0f);
        p.fallDistance = 0;
    }

    // ------------------------------------------------------------------ session ticking

    private static void onServerTick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) return;
        Iterator<Map.Entry<UUID, Session>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Session> e = it.next();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
            if (p == null) {
                it.remove();
                continue;
            }
            if (tickSession(server, p, e.getValue())) {
                it.remove();
            }
        }
    }

    /** @return true when the session is over. */
    private static boolean tickSession(MinecraftServer server, ServerPlayerEntity p, Session s) {
        AngelConfig cfg = AngelConfig.get();
        s.ticks++;
        switch (s.phase) {
            case CinematicPayload.FADE -> {
                p.setInvulnerable(true);
                if (s.ticks >= cfg.fadeTicks) moveToSky(server, p, s);
            }
            case CinematicPayload.DESCEND -> {
                p.setInvulnerable(true);
                p.fallDistance = 0;
                if (p.getHealth() < p.getMaxHealth()) p.setHealth(p.getMaxHealth());

                if (s.ticks % 2 == 0) {
                    ServerWorld w = p.getServerWorld();
                    // trail behind the falling angel
                    w.spawnParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0, p.getZ(), 4, 0.4, 0.8, 0.4, 0.02);
                    // pillar of heavenly light from the sky down to the landing spot
                    w.spawnParticles(ParticleTypes.END_ROD, s.x, s.groundY + s.skyOffset / 2.0, s.z,
                            10, 0.3, s.skyOffset / 2.0, 0.3, 0.0);
                }
                boolean grounded = s.ticks > 20
                        && (p.isOnGround() || p.isTouchingWater() || p.getY() <= s.groundY + 0.6);
                if (grounded || s.ticks > 600) land(p, s);
            }
            case CinematicPayload.LAND -> {
                if (s.ticks >= cfg.landingHoldTicks) {
                    p.setInvulnerable(false);
                    broadcastAngel(server, p, false);
                    return true;
                }
            }
            default -> {
            }
        }
        return false;
    }

    private static void moveToSky(MinecraftServer server, ServerPlayerEntity p, Session s) {
        AngelConfig cfg = AngelConfig.get();
        // Respawn point: bed / anchor if it is in the Overworld, otherwise world spawn.
        ServerWorld world = server.getOverworld();
        BlockPos pos = world.getSpawnPos();
        BlockPos spawn = p.getSpawnPointPosition();
        if (spawn != null) {
            ServerWorld sw = server.getWorld(p.getSpawnPointDimension());
            if (sw != null && sw.getRegistryKey() == World.OVERWORLD) {
                world = sw;
                pos = spawn;
            }
        }

        int ground = world.getTopY(Heightmap.Type.MOTION_BLOCKING, pos.getX(), pos.getZ());
        int sky = Math.min(ground + cfg.skyHeight, world.getTopY() - 4);
        double x = pos.getX() + 0.5, z = pos.getZ() + 0.5;

        p.teleport(world, x, sky, z, p.getYaw(), 20.0f);
        p.setVelocity(Vec3d.ZERO);
        p.clearStatusEffects();
        revive(p);
        p.setInvulnerable(true);

        world.playSound(p, x, sky, z, ModSounds.CHOIR_DESCENT, SoundCategory.PLAYERS, 4.0f, 1.0f);
        world.playSound(p, x, sky, z, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 3.0f, 1.3f);

        s.phase = CinematicPayload.DESCEND;
        s.ticks = 0;
        s.groundY = ground;
        s.skyOffset = sky - ground;
        s.x = x;
        s.z = z;
        broadcastAngel(server, p, true);
        ServerPlayNetworking.send(p, new CinematicPayload(CinematicPayload.DESCEND, ground));
    }

    private static void land(ServerPlayerEntity p, Session s) {
        AngelConfig cfg = AngelConfig.get();
        s.phase = CinematicPayload.LAND;
        s.ticks = 0;
        revive(p);

        ServerWorld w = p.getServerWorld();
        double x = p.getX(), y = p.getY(), z = p.getZ();
        w.spawnParticles(ParticleTypes.END_ROD, x, y + 0.2, z, 80, 0.3, 0.1, 0.3, 0.35);
        w.spawnParticles(ParticleTypes.FIREWORK, x, y + 1.0, z, 40, 0.5, 0.8, 0.5, 0.12);
        // expanding ring of light (count 0 => the offsets act as a direction)
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI * 2 / 48;
            w.spawnParticles(ParticleTypes.END_ROD, x, y + 0.15, z, 0, Math.cos(a), 0.0, Math.sin(a), 0.45);
        }
        w.playSound(p, x, y, z, ModSounds.HOLY_IMPACT, SoundCategory.PLAYERS, 3.0f, 1.0f);
        w.playSound(p, x, y, z, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 1.5f, 0.8f);

        if (cfg.landingShockwave) {
            Box box = new Box(x - 8, y - 3, z - 8, x + 8, y + 5, z + 8);
            for (HostileEntity mob : w.getEntitiesByClass(HostileEntity.class, box, e -> e.isAlive())) {
                mob.takeKnockback(1.4, x - mob.getX(), z - mob.getZ());
                mob.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 100, 0, false, false, false));
            }
        }
        ServerPlayNetworking.send(p, new CinematicPayload(CinematicPayload.LAND, 0));
    }

    private static void broadcastAngel(MinecraftServer server, ServerPlayerEntity angel, boolean active) {
        AngelStatePayload payload = new AngelStatePayload(angel.getUuid(), active);
        for (ServerPlayerEntity other : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(other, payload);
        }
    }
}
