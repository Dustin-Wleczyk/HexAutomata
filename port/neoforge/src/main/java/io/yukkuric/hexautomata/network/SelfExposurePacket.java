package io.yukkuric.hexautomata.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record SelfExposurePacket(int entityId) implements CustomPacketPayload {
    public static final Type<SelfExposurePacket> TYPE = new Type<>(Identifier.parse("hexautomata:player_exposure"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelfExposurePacket> STREAM_CODEC =
        StreamCodec.composite(ByteBufCodecs.INT, SelfExposurePacket::entityId, SelfExposurePacket::new);

    @Override
    public Type<SelfExposurePacket> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, STREAM_CODEC);
    }

    public static void send(ServerPlayer player) {
        if (player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SelfExposurePacket(player.getId()));
        }
    }
}
