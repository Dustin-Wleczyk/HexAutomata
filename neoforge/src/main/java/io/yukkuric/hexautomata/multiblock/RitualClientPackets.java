package io.yukkuric.hexautomata.multiblock;

import io.yukkuric.hexautomata.interop.modonomicon.RitualGuideClient;
import net.minecraft.client.player.LocalPlayer;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = "hexautomata", value = Dist.CLIENT)
public final class RitualClientPackets {
    private RitualClientPackets() {}

    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(RitualPreviewPacket.TYPE, (message, context) -> {
            if (ModList.get().isLoaded("modonomicon")) {
                RitualGuideClient.show(message.position());
            } else if (context.player() instanceof LocalPlayer player) {
                player.sendOverlayMessage(RitualPreviewPacket.MISSING);
            }
        });
    }
}
