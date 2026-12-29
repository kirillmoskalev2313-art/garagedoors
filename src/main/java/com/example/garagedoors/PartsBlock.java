package com.example.garagedoors;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class PartsBlock extends Block {
    public enum Kind implements StringRepresentable {
        FRAME, WICKET, BOLT, LOCK_CLOSED, LOCK_OPEN, WLOCK_CLOSED, WLOCK_OPEN;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 3);
    public static final IntegerProperty Y = IntegerProperty.create("y", 0, 2);

    public PartsBlock(Properties p) {
        super(p);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(KIND, X, Y);
    }
}
