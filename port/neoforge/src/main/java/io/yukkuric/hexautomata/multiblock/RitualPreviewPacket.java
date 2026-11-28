package io.yukkuric.hexautomata.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record RitualPreviewPacket(BlockPos position) implements CustomPacketPayload {
    public static final Type<RitualPreviewPacket> TYPE = new Type<>(
        Identifier.fromNamespaceAndPath("hexautomata", "show_multiblock"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RitualPreviewPacket> STREAM_CODEC =
        StreamCodec.composite(BlockPos.STREAM_CODEC, RitualPreviewPacket::position, RitualPreviewPacket::new);
    public static final Component MISSING = Component.translatable("hexautomata.ritual.missing");

    @Override public Type<RitualPreviewPacket> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, STREAM_CODEC);
    }

    public static void send(ServerPlayer player, BlockPos position) {
        if (player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, new RitualPreviewPacket(position));
        }
    }
}
