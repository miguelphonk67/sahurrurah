package com.ahorcado.block;

import com.ahorcado.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class AtrilBlockEntity extends BlockEntity {
    private String team = "";

    public AtrilBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.ATRIL_BE.get(), pos, state);
    }

    public String getTeamName() { return team; }

    public void setTeamName(String t) {
        team = t == null ? "" : t;
        setChanged();
    }

    @Override protected void saveAdditional(CompoundTag tag) { super.saveAdditional(tag); tag.putString("Team", team); }
    @Override public void load(CompoundTag tag) { super.load(tag); team = tag.getString("Team"); }
}
