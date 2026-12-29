package com.example.garagedoors;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
    public static final BooleanProperty WICKET = BooleanProperty.create("wicket");
    public static final BooleanProperty PANEL = BooleanProperty.create("panel"); // только для отрисовки калитки
    public static final BooleanProperty LOCKED = BooleanProperty.create("locked");
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 3);
    public static final IntegerProperty Y = IntegerProperty.create("y", 0, 2);

    public GarageDoorBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(OPEN, false).setValue(WICKET, false).setValue(PANEL, false).setValue(LOCKED, false).setValue(X, 0).setValue(Y, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, OPEN, WICKET, PANEL, LOCKED, X, Y);
    }

    static BlockPos origin(BlockState s, BlockPos pos) {
        return pos.relative(s.getValue(FACING).getClockWise(), -s.getValue(X)).below(s.getValue(Y));
    }

    static BlockPos part(BlockState s, BlockPos origin, int x, int y) {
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
        BlockPos o = origin(s, pos);
        boolean low = s.getValue(X) < 2;
        boolean leafOpen = s.getValue(OPEN);
        Direction out = s.getValue(FACING);

        double dx = hit.getLocation().x - o.getX();
        double dz = hit.getLocation().z - o.getZ();
        double across = switch (out) { case SOUTH -> 1 - dx; case EAST -> dz; case WEST -> 1 - dz; default -> dx; };
        double depth = switch (out) { case SOUTH -> 1 - dz; case EAST -> 1 - dx; case WEST -> dx; default -> dz; };
        double px = across * 16, py = (hit.getLocation().y - o.getY()) * 16;

        // замок: только изнутри
        if (!leafOpen && depth * 16 >= 2.9 && px >= 16 && px <= 36 && py >= 20 && py <= 29) {
            if (level.getBlockState(part(s, o, 0, 0)).getOptionalValue(OPEN).orElse(false)
                    || level.getBlockState(part(s, o, 3, 0)).getOptionalValue(OPEN).orElse(false))
                return message(player, "Сначала закройте обе створки");
            boolean lock = !s.getValue(LOCKED);
            for (int i = 0; i < 4; i++)
                for (int y = 0; y < 3; y++) set(level, part(s, o, i, y), LOCKED, lock);
            level.playSound(null, pos, lock ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN,
                    SoundSource.BLOCKS, 1F, 1.3F);
            return InteractionResult.CONSUME;
        }

        // калитка: на закрытой створке и на распахнутой
        double wx = leafOpen ? 64 + depth * 16 : px;
        if (!low && wx >= 40.9 && wx <= 57.1 && py >= 2 && py <= 41) {
            boolean open = !s.getValue(WICKET);
            if (open) {
                for (int y = 0; y < 3; y++) {
                    boolean free = leafOpen
                            ? free(level, part(s, o, 2, y).relative(out))
                            : free(level, part(s, o, 2, y).relative(out, -1))
                              && free(level, part(s, o, 3, y).relative(out, -1));
                    if (!free) return message(player, "Калитке что-то мешает");
                }
            } else if (!leafOpen) {
                for (int i = 2; i < 4; i++)
                    for (int y = 0; y < 3; y++)
                        if (blocked(level, s, part(s, o, i, y))) return InteractionResult.CONSUME;
            }
            for (int i = 2; i < 4; i++)
                for (int y = 0; y < 3; y++) set(level, part(s, o, i, y), WICKET, open);
            sound(level, pos, open);
            return InteractionResult.CONSUME;
        }

        boolean open = !leafOpen;
        if (open && s.getValue(LOCKED)) return message(player, "Ворота заперты на замок изнутри");
        int first = low ? 0 : 2;
        int hingeX = low ? 0 : 3;
        for (int y = 0; y < 3; y++) {
            if (open) {
                for (int d = 1; d <= 2; d++)
                    if (!level.getBlockState(part(s, o, hingeX, y).relative(out, d)).canBeReplaced())
                        return message(player, "Створке мешают блоки снаружи");
            } else {
                for (int i = first; i < first + 2; i++)
                    if (blocked(level, s, part(s, o, i, y))) return InteractionResult.CONSUME;
            }
        }
        for (int y = 0; y < 3; y++) {
            for (int i = first; i < first + 2; i++) {
                set(level, part(s, o, i, y), OPEN, open);
                if (!low) set(level, part(s, o, i, y), WICKET, false); // калитка закрывается сама
            }
            for (int d = 1; d <= 2; d++) {
                BlockPos p = part(s, o, hingeX, y).relative(out, d);
                if (open) {
                    level.setBlock(p, GarageDoors.LEAF.get().defaultBlockState()
                            .setValue(GarageLeafBlock.FACING, out)
                            .setValue(GarageLeafBlock.DEPTH, d)
                            .setValue(GarageLeafBlock.HIGH, !low), 18);
                } else if (level.getBlockState(p).is(GarageDoors.LEAF.get())) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
                }
            }
        }
        sound(level, pos, open);
        return InteractionResult.CONSUME;
    }

    private static InteractionResult message(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
        return InteractionResult.CONSUME;
    }

    private static boolean free(Level level, BlockPos p) {
        return level.getBlockState(p).canBeReplaced()
                && level.getEntitiesOfClass(LivingEntity.class, new AABB(p)).isEmpty();
    }

    private void set(Level level, BlockPos p, BooleanProperty property, boolean value) {
        BlockState t = level.getBlockState(p);
        if (t.is(this)) level.setBlock(p, t.setValue(property, value), 18);
    }

    private static boolean blocked(Level level, BlockState s, BlockPos p) {
        AABB area = shape(s.getValue(FACING), 0, 0, 16, 3).bounds().move(p);
        return !level.getEntitiesOfClass(LivingEntity.class, area).isEmpty();
    }

    private static void sound(Level level, BlockPos pos, boolean open) {
        level.playSound(null, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                SoundSource.BLOCKS, 1F, 0.7F);
    }

    /** Прямоугольник, заданный для FACING = NORTH, повёрнутый в нужную сторону. */
    static VoxelShape shape(Direction f, double x1, double z1, double x2, double z2) {
        return shapeY(f, x1, 0, z1, x2, 16, z2);
    }

    private static VoxelShape shapeY(Direction f, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (f) {
            case SOUTH -> box(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1);
            case EAST -> box(16 - z2, y1, x1, 16 - z1, y2, x2);
            case WEST -> box(z1, y1, 16 - x2, z2, y2, 16 - x1);
            default -> box(x1, y1, z1, x2, y2, z2);
        };
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction f = s.getValue(FACING);
        if (s.getValue(OPEN)) return Shapes.empty();
        int x = s.getValue(X), y = s.getValue(Y);
        VoxelShape door = doorShape(s, f, x, y);
        if (y == 1 && x == 1) return Shapes.or(door, shapeY(f, 0, 5, 3, 16, 11, 5));
        if (y == 1 && x == 2) return Shapes.or(door, shapeY(f, 0, 5, 3, 3, 11, 5));
        return door;
    }

    private static VoxelShape doorShape(BlockState s, Direction f, int x, int y) {
        if (s.getValue(WICKET) && x >= 2) {
            int y0 = y == 0 ? 2 : 0, y1 = y == 2 ? 9 : 16;
            int a = x == 2 ? 9 : 0, b = x == 2 ? 16 : 9;
            VoxelShape frame = x == 2 ? shape(f, 0, 0, 9, 3) : shape(f, 9, 0, 16, 3);
            if (y0 > 0) frame = Shapes.or(frame, shapeY(f, a, 0, 0, b, y0, 3));
            if (y1 < 16) frame = Shapes.or(frame, shapeY(f, a, y1, 0, b, 16, 3));
            if (x == 3) frame = Shapes.or(frame, shapeY(f, 6, y0, 3, 9, y1, 16));
            return frame;
        }
        return shape(f, 0, 0, 16, 3);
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
