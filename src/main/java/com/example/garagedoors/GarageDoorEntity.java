package com.example.garagedoors;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class GarageDoorEntity extends BlockEntity {
    private float progress, previous;

    public GarageDoorEntity(BlockPos pos, BlockState state) {
        super(GarageDoors.DOOR_TILE.get(), pos, state);
        progress = previous = state.getValue(GarageDoorBlock.OPEN) ? 1F : 0F;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, GarageDoorEntity door) {
        door.previous = door.progress;
        float step = state.getValue(GarageDoorBlock.OPEN) ? 0.05F : -0.05F; // 1 секунда
        door.progress = Mth.clamp(door.progress + step, 0F, 1F);
    }

    public float progress(float partial) {
        return Mth.lerp(partial, previous, progress);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(3);
    }
}
