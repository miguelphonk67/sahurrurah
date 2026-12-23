package com.ahorcado.entity;

import com.ahorcado.game.GameManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.scores.PlayerTeam;

/**
 * Soga: clic derecho = el jugador entra al equipo vinculado, la soga se vuelve invisible y el jugador
 * queda congelado (sin moverse y sin poder salirse del equipo) hasta que empiece la partida o se reinicie.
 */
public class SogaEntity extends StationEntity {
    private static final EntityDataAccessor<Boolean> TAKEN = SynchedEntityData.defineId(SogaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ENABLED = SynchedEntityData.defineId(SogaEntity.class, EntityDataSerializers.BOOLEAN);
    private String holder = "";
    private boolean holding;

    public SogaEntity(EntityType<? extends SogaEntity> type, Level level) {
        super(type, level);
    }

    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(TAKEN, false); entityData.define(ENABLED, true); }
    public boolean isEnabled() { return entityData.get(ENABLED); }
    public void setEnabled(boolean v) { entityData.set(ENABLED, v); }
    public boolean isTaken() { return entityData.get(TAKEN); }
    @Override public boolean isPickable() { return !isTaken(); }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) return isEnabled() ? InteractionResult.SUCCESS : InteractionResult.PASS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        // OP + agachado (solo fuera de partida) = activar / desactivar la interacción de la soga
        if (sp.isShiftKeyDown() && sp.hasPermissions(2)) {
            if (GameManager.I.isRunning()) {
                sp.displayClientMessage(Component.literal("No se puede activar/desactivar la soga durante la partida."), true);
            } else {
                setEnabled(!isEnabled());
                sp.displayClientMessage(Component.literal(isEnabled() ? "Soga ACTIVADA." : "Soga DESACTIVADA."), true);
            }
            return InteractionResult.CONSUME;
        }
        if (!isEnabled()) return InteractionResult.PASS;      // desactivada: no reacciona a nada
        if (isTaken()) { sp.displayClientMessage(Component.literal("Esta soga ya está ocupada."), true); return InteractionResult.CONSUME; }
        if (GameManager.I.interactRope(sp, getTeamName())) {
            entityData.set(TAKEN, true);
            holder = sp.getScoreboardName();
            holding = true;
            sp.teleportTo((net.minecraft.server.level.ServerLevel) level(), getX(), getY(), getZ(), sp.getYRot(), sp.getXRot());
            freeze(sp);
            GameManager.I.runRopeCommands(sp, getTeamName());
        }
        return InteractionResult.CONSUME;
    }

    public static void freeze(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, -1, 255, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.JUMP, -1, 128, false, false, false));
    }

    public static void unfreeze(ServerPlayer p) {
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        p.removeEffect(MobEffects.JUMP);
    }

    /** Suelta al jugador (empieza la partida) pero la soga sigue "ocupada". */
    public void freeHolder(MinecraftServer s) {
        if (!holding) return;
        holding = false;
        ServerPlayer p = s.getPlayerList().getPlayerByName(holder);
        if (p != null) unfreeze(p);
    }

    /** La soga vuelve a aparecer y queda libre. */
    public void reset(MinecraftServer s) {
        freeHolder(s);
        entityData.set(TAKEN, false);
        holder = "";
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !holding || tickCount % 20 != 0) return;
        MinecraftServer s = level().getServer();
        ServerPlayer p = s.getPlayerList().getPlayerByName(holder);
        if (p == null) return;
        PlayerTeam pt = s.getScoreboard().getPlayerTeam(getTeamName());
        if (pt != null && (p.getTeam() == null || !p.getTeam().getName().equals(getTeamName())))
            s.getScoreboard().addPlayerToTeam(holder, pt);                // no puede salirse del equipo
        if (!p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) freeze(p);       // ni quitarse el freeze
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(TAKEN, t.getBoolean("Taken"));
        entityData.set(ENABLED, !t.contains("Enabled") || t.getBoolean("Enabled"));
        holder = t.getString("Holder");
        holding = t.getBoolean("Holding");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putBoolean("Taken", isTaken());
        t.putBoolean("Enabled", isEnabled());
        t.putString("Holder", holder);
        t.putBoolean("Holding", holding);
    }
}
