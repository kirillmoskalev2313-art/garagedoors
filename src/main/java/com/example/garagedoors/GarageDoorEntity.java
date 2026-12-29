package com.example.garagedoors;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class GarageDoorEntity extends BlockEntity {
    private float leaf, leafOld, wicket, wicketOld, bolt, boltOld;

    public GarageDoorEntity(BlockPos pos, BlockState s) {
        super(GarageDoors.DOOR_TILE.get(), pos, s);
        leaf = leafOld = s.getValue(GarageDoorBlock.OPEN) ? 1F : 0F;
        wicket = wicketOld = s.getValue(GarageDoorBlock.WICKET) ? 1F : 0F;
        bolt = boltOld = s.getValue(GarageDoorBlock.LOCKED) ? 1F : 0F;
    }

    public static void tick(Level level, BlockPos pos, BlockState s, GarageDoorEntity d) {
        d.leafOld = d.leaf;
        d.wicketOld = d.wicket;
        d.boltOld = d.bolt;
        boolean wicketOpen = s.getValue(GarageDoorBlock.WICKET);
        d.wicket = Mth.approach(d.wicket, wicketOpen ? 1F : 0F, 0.1F);
        d.bolt = Mth.approach(d.bolt, s.getValue(GarageDoorBlock.LOCKED) ? 1F : 0F, 0.1F);
        if (wicketOpen || d.wicket == 0F) // сначала закрывается калитка, потом движется створка
            d.leaf = Mth.approach(d.leaf, s.getValue(GarageDoorBlock.OPEN) ? 1F : 0F, 0.05F);
    }

    public float leaf(float partial) {
        return Mth.lerp(partial, leafOld, leaf);
    }

    public float wicket(float partial) {
        return Mth.lerp(partial, wicketOld, wicket);
    }

    public float bolt(float partial) {
        return Mth.lerp(partial, boltOld, bolt);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(5);
    }
}
