package com.ahorcado.game;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class GameEvents {
    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) GameManager.I.tick(e.getServer());
    }

    @SubscribeEvent
    public void chat(ServerChatEvent e) {
        if (GameManager.I.onChat(e.getPlayer(), e.getRawText())) e.setCanceled(true);
    }

    @SubscribeEvent
    public void commands(RegisterCommandsEvent e) {
        AhorcadoCommand.register(e.getDispatcher());
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) GameManager.I.onLogin(sp);
    }
}
