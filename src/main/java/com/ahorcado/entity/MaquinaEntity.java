package com.ahorcado.entity;

import com.ahorcado.game.GameManager;
import com.ahorcado.net.ModNetwork;
import com.ahorcado.net.Packets;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.PacketDistributor;

public class MaquinaEntity extends StationEntity {
    public MaquinaEntity(EntityType<? extends MaquinaEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (!GameManager.I.canType(sp, this) && !(sp.hasPermissions(2) && !GameManager.I.isRunning())) {
            sp.displayClientMessage(Component.literal(GameManager.I.isRunning()
                    ? "Esta máquina es para los adivinos de su equipo."
                    : "La máquina de escribir solo se puede usar durante la partida."), true);
            return InteractionResult.CONSUME;
        }
        GameManager.I.sendPattern(sp);
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new Packets.OpenScreen(getId(), false));
        return InteractionResult.CONSUME;
    }
}
