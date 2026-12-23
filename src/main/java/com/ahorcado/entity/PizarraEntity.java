package com.ahorcado.entity;

import com.ahorcado.Board;
import com.ahorcado.game.GameManager;
import com.ahorcado.net.ModNetwork;
import com.ahorcado.net.Packets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.PacketDistributor;

import java.util.Arrays;

public class PizarraEntity extends StationEntity {
    private static final EntityDataAccessor<Boolean> ENABLED = SynchedEntityData.defineId(PizarraEntity.class, EntityDataSerializers.BOOLEAN);
    public final byte[] pixels = new byte[Board.W * Board.H];

    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(ENABLED, true); }
    public boolean isEnabled() { return entityData.get(ENABLED); }
    public void setEnabled(boolean v) { entityData.set(ENABLED, v); }

    public PizarraEntity(EntityType<? extends PizarraEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) return isEnabled() ? InteractionResult.SUCCESS : InteractionResult.PASS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        // OP + agachado (solo fuera de partida) = activar / desactivar la pizarra
        if (sp.isShiftKeyDown() && sp.hasPermissions(2)) {
            if (GameManager.I.isRunning()) {
                sp.displayClientMessage(Component.literal("No se puede activar/desactivar la pizarra durante la partida."), true);
            } else {
                setEnabled(!isEnabled());
                sp.displayClientMessage(Component.literal(isEnabled() ? "Pizarra ACTIVADA." : "Pizarra DESACTIVADA."), true);
            }
            return InteractionResult.CONSUME;
        }
        if (!isEnabled()) return InteractionResult.PASS;      // desactivada: no reacciona a nada
        if (!GameManager.I.canDraw(sp, this)) {
            sp.displayClientMessage(Component.literal("Solo el dibujante de este equipo puede usar la pizarra."), true);
            return InteractionResult.CONSUME;
        }
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new Packets.BoardFull(getId(), pixels));
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new Packets.OpenScreen(getId(), true));
        return InteractionResult.CONSUME;
    }

    /** Un jugador empieza a ver la entidad: mándale el dibujo actual. */
    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Packets.BoardFull(getId(), pixels));
    }

    public void clearAndSync() {
        Arrays.fill(pixels, (byte) 0);
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> this), new Packets.BoardFull(getId(), pixels));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(ENABLED, !t.contains("Enabled") || t.getBoolean("Enabled"));
        byte[] saved = t.getByteArray("Pixels");
        if (saved.length == pixels.length) System.arraycopy(saved, 0, pixels, 0, pixels.length);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putByteArray("Pixels", pixels);
        t.putBoolean("Enabled", isEnabled());
    }
}
