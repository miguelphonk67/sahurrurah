package com.ahorcado.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

/** Item que coloca la estación mirando hacia el jugador (con giro libre, p. ej. en diagonal). */
public class StationItem extends Item {
    private final Supplier<? extends EntityType<? extends StationEntity>> type;
    private final float snapDeg;

    public StationItem(Supplier<? extends EntityType<? extends StationEntity>> type, float snapDeg, Properties props) {
        super(props);
        this.type = type;
        this.snapDeg = snapDeg;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        StationEntity e = type.get().create(level);
        if (e == null) return InteractionResult.FAIL;
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        Player player = ctx.getPlayer();
        float yaw = player != null ? player.getYRot() + 180f : 0f;
        if (snapDeg > 0f) yaw = Math.round(yaw / snapDeg) * snapDeg;   // 0 = giro exacto del jugador
        e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
        level.addFreshEntity(e);
        if (player == null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
