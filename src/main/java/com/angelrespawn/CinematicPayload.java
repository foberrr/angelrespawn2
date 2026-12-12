package com.angelrespawn;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server -> the resurrected player: which cinematic stage to play. */
public record CinematicPayload(int phase, int groundY) implements CustomPayload {
    public static final int FADE = 0;
    public static final int DESCEND = 1;
    public static final int LAND = 2;

    public static final CustomPayload.Id<CinematicPayload> ID =
            new CustomPayload.Id<>(Identifier.of(AngelRespawn.MOD_ID, "cinematic"));

    public static final PacketCodec<RegistryByteBuf, CinematicPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.INTEGER, CinematicPayload::phase,
            PacketCodecs.INTEGER, CinematicPayload::groundY,
            CinematicPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
