package com.ahorcado.client;

import com.ahorcado.AhorcadoMod;
import com.ahorcado.ModRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AhorcadoMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModRegistry.PIZARRA.get(), PizarraRenderer::new);
        e.registerEntityRenderer(ModRegistry.MAQUINA.get(), MaquinaRenderer::new);
        e.registerEntityRenderer(ModRegistry.SOGA.get(), SogaRenderer::new);
    }

    /** HUD siempre activo durante la partida (posición/escala solo desde ahorcado-client.toml). */
    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("ahorcado_hud", HudOverlay::render);
    }

    private ClientSetup() {}
}
