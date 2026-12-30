package io.yukkuric.hexautomata.client;

import io.yukkuric.hexautomata.HexAutomata;
import io.yukkuric.hexautomata.network.SelfExposurePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = "hexautomata", value = Dist.CLIENT)
public final class SelfExposureClient {
    private SelfExposureClient() {}

    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(SelfExposurePacket.TYPE, (packet, context) -> context.enqueueWork(() -> {
            var client = Minecraft.getInstance();
            var level = client.level;
            if (level == null || !(level.getEntity(packet.entityId()) instanceof Player player)) return;
            client.particleEngine.createTrackingEmitter(player, ParticleTypes.TOTEM_OF_UNDYING, 30);
            level.playLocalSound(player.getX(), player.getY(), player.getZ(),
                SoundEvents.TOTEM_USE, player.getSoundSource(), 1f, 1f, false);
            if (player == client.player) {
                client.player.itemActivation().activate(HexAutomata.LOGO.get().getDefaultInstance(), player.getRandom());
            }
        }));
    }
}
