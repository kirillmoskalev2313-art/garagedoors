package com.example.garagedoors;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Невидимый хитбокс открытой створки: по нему можно нажать и закрыть. */
public class GarageLeafBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 1, 2);
    public static final BooleanProperty HIGH = BooleanProperty.create("high");

    public GarageLeafBlock(Properties p) {
        super(p);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, DEPTH, HIGH);
    }

    private static BlockPos hinge(BlockState s, BlockPos pos) {
        return pos.relative(s.getValue(FACING), -s.getValue(DEPTH));
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        boolean high = s.getValue(HIGH);
        return GarageDoorBlock.shape(s.getValue(FACING), high ? 13 : 0, 0, high ? 16 : 3, 16);
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        BlockPos h = hinge(s, pos);
        BlockState door = level.getBlockState(h);
        if (!door.is(GarageDoors.DOOR.get())) return InteractionResult.PASS;
        return door.use(level, player, hand, hit.withPosition(h));
    }

    @Override
    public BlockState updateShape(BlockState s, Direction dir, BlockState other, LevelAccessor level,
                                  BlockPos pos, BlockPos otherPos) {
        if (dir == s.getValue(FACING).getOpposite()) {
            boolean ok = s.getValue(DEPTH) == 1 ? other.is(GarageDoors.DOOR.get()) : other.is(this);
            if (!ok) return Blocks.AIR.defaultBlockState();
        }
        return s;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
        BlockPos h = hinge(s, pos);
        BlockState door = level.getBlockState(h);
        if (!level.isClientSide && door.is(GarageDoors.DOOR.get())) {
            door.getBlock().playerWillDestroy(level, h, door, player);
            level.destroyBlock(h, !player.isCreative()); // предмет не теряется
        }
        super.playerWillDestroy(level, pos, s, player);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState s) {
        return new ItemStack(GarageDoors.DOOR_ITEM.get());
    }
}
