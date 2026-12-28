package com.example.garagedoors;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ворота 4x3: x - колонка, y - ряд. FACING - наружная сторона. */
public class GarageDoorBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 3);
    public static final IntegerProperty Y = IntegerProperty.create("y", 0, 2);

    public GarageDoorBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(OPEN, false).setValue(X, 0).setValue(Y, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, OPEN, X, Y);
    }

    private static BlockPos origin(BlockState s, BlockPos pos) {
        return pos.relative(s.getValue(FACING).getClockWise(), -s.getValue(X)).below(s.getValue(Y));
    }

    private static BlockPos part(BlockState s, BlockPos origin, int x, int y) {
        return origin.relative(s.getValue(FACING).getClockWise(), x).above(y);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(X, 1);
        BlockPos o = origin(s, ctx.getClickedPos());
        for (int x = 0; x < 4; x++)
            for (int y = 0; y < 3; y++) {
                BlockPos p = part(s, o, x, y);
                if (p.getY() >= ctx.getLevel().getMaxBuildHeight()
                        || !ctx.getLevel().getBlockState(p).canBeReplaced(ctx)) return null;
            }
        return s;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity who, ItemStack stack) {
        BlockPos o = origin(s, pos);
        for (int x = 0; x < 4; x++)
            for (int y = 0; y < 3; y++) {
                BlockPos p = part(s, o, x, y);
                if (!p.equals(pos)) level.setBlock(p, s.setValue(X, x).setValue(Y, y), 3);
            }
    }

    @Override
    public BlockState updateShape(BlockState s, Direction dir, BlockState other, LevelAccessor level,
                                  BlockPos pos, BlockPos otherPos) {
        Direction right = s.getValue(FACING).getClockWise();
        int x = s.getValue(X), y = s.getValue(Y);
        boolean needed = (dir == right && x < 3) || (dir == right.getOpposite() && x > 0)
                || (dir == Direction.UP && y < 2) || (dir == Direction.DOWN && y > 0);
        return needed && !other.is(this) ? Blocks.AIR.defaultBlockState() : s;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
        BlockPos o = origin(s, pos);
        if (!level.isClientSide && player.isCreative() && !o.equals(pos) && level.getBlockState(o).is(this))
            level.setBlock(o, Blocks.AIR.defaultBlockState(), 35);
        super.playerWillDestroy(level, pos, s, player);
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        boolean open = !s.getValue(OPEN);
        BlockPos o = origin(s, pos);
        if (!open) { // не закрываем, если в проёме кто-то стоит
            for (int x = 0; x < 4; x++)
                for (int y = 0; y < 3; y++) {
                    BlockPos p = part(s, o, x, y);
                    AABB area = shape(s.getValue(FACING), 0, 0, 16, 3).bounds().move(p);
                    if (!level.getEntitiesOfClass(LivingEntity.class, area).isEmpty())
                        return InteractionResult.CONSUME;
                }
        }
        for (int x = 0; x < 4; x++)
            for (int y = 0; y < 3; y++) {
                BlockPos p = part(s, o, x, y);
                BlockState t = level.getBlockState(p);
                if (t.is(this)) level.setBlock(p, t.setValue(OPEN, open), 18);
            }
        level.playSound(null, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                SoundSource.BLOCKS, 1F, 0.7F);
        return InteractionResult.CONSUME;
    }

    /** Прямоугольник, заданный для FACING = NORTH, повёрнутый в нужную сторону. */
    private static VoxelShape shape(Direction f, double x1, double z1, double x2, double z2) {
        return switch (f) {
            case SOUTH -> box(16 - x2, 0, 16 - z2, 16 - x1, 16, 16 - z1);
            case EAST -> box(16 - z2, 0, x1, 16 - z1, 16, x2);
            case WEST -> box(z1, 0, 16 - x2, z2, 16, 16 - x1);
            default -> box(x1, 0, z1, x2, 16, z2);
        };
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction f = s.getValue(FACING);
        if (!s.getValue(OPEN)) return shape(f, 0, 0, 16, 3);
        if (s.getValue(X) == 0) return shape(f, 0, 0, 3, 16);
        if (s.getValue(X) == 3) return shape(f, 13, 0, 16, 16);
        return Shapes.empty();
    }

    @Override
    public RenderShape getRenderShape(BlockState s) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
        return new GarageDoorEntity(pos, s);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        if (!level.isClientSide || type != GarageDoors.DOOR_TILE.get()) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<GarageDoorEntity>) GarageDoorEntity::tick;
    }
}
