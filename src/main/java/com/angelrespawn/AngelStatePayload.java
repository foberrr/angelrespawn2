package com.angelrespawn;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

import java.util.UUID;

/** Server -> everyone: this player is (no longer) an angel, so wings + halo get drawn. */
public record AngelStatePayload(UUID player, boolean active) implements CustomPayload {
    public static final CustomPayload.Id<AngelStatePayload> ID =
            new CustomPayload.Id<>(Identifier.of(AngelRespawn.MOD_ID, "angel_state"));

    public static final PacketCodec<RegistryByteBuf, AngelStatePayload> CODEC = PacketCodec.tuple(
            Uuids.PACKET_CODEC, AngelStatePayload::player,
            PacketCodecs.BOOL, AngelStatePayload::active,
            AngelStatePayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
