package com.example.garagedoors;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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

import java.util.UUID;

/** Ворота 4x3: x - колонка, y - ряд. FACING - наружная сторона. */
public class GarageDoorBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty WICKET = BooleanProperty.create("wicket");
    public static final BooleanProperty LOCKED = BooleanProperty.create("locked");
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 3);
    public static final IntegerProperty Y = IntegerProperty.create("y", 0, 2);
    private static final double[] JAM = {0, 0.2, 0.45, 0.7}; // шанс заедания по уровню ржавчины

    public GarageDoorBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false)
                .setValue(WICKET, false).setValue(LOCKED, false).setValue(X, 0).setValue(Y, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, OPEN, WICKET, LOCKED, X, Y);
    }

    static BlockPos origin(BlockState s, BlockPos pos) {
        return pos.relative(s.getValue(FACING).getClockWise(), -s.getValue(X)).below(s.getValue(Y));
    }

    static BlockPos part(BlockState s, BlockPos origin, int x, int y) {
        return origin.relative(s.getValue(FACING).getClockWise(), x).above(y);
    }

    // ---------- установка и разрушение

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
    public void onRemove(BlockState s, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!now.is(this) && level.getBlockEntity(pos) instanceof GarageDoorEntity data) {
            for (int i = 0; i < 2; i++) {
                UUID lock = data.part(i).lock;
                if (lock != null) popResource(level, pos, CodedItem.with(GarageDoors.PADLOCK.get(), lock));
            }
        }
        super.onRemove(s, level, pos, now, moved);
    }

    // ---------- ржавчина

    @Override
    public void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        if (s.getValue(X) != 0 || s.getValue(Y) != 0
                || !(level.getBlockEntity(pos) instanceof GarageDoorEntity data)) return;
        boolean changed = false;
        for (int i = 0; i < 2; i++) {
            if (data.part(i).rust < 3 && random.nextInt(15) == 0) {
                data.part(i).rust++;
                changed = true;
            }
        }
        if (changed) data.sync();
    }

    // ---------- нажатия

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos o = origin(s, pos);
        if (!(level.getBlockEntity(o) instanceof GarageDoorEntity data)) return InteractionResult.PASS;
        boolean low = s.getValue(X) < 2;
        boolean leafOpen = s.getValue(OPEN);
        boolean wicketOpen = s.getValue(WICKET);
        Direction out = s.getValue(FACING);

        double dx = hit.getLocation().x - o.getX();
        double dz = hit.getLocation().z - o.getZ();
        double across = switch (out) { case SOUTH -> 1 - dx; case EAST -> dz; case WEST -> 1 - dz; default -> dx; };
        double depth = switch (out) { case SOUTH -> 1 - dz; case EAST -> 1 - dx; case WEST -> dx; default -> dz; };
        double px = across * 16, dp = depth * 16, py = (hit.getLocation().y - o.getY()) * 16;

        boolean wicket;
        if (!low && leafOpen) {
            double wx = 64 + dp;
            wicket = wx >= 40.9 && wx <= 57.1 && py >= 2 && py <= 41;
        } else {
            wicket = !low && ((wicketOpen && dp < -0.1) || (px >= 40.9 && px <= 57.1 && py >= 2 && py <= 41));
        }
        boolean outside = dp < 1.5;
        int i = wicket ? 1 : 0;
        GarageDoorEntity.Part part = data.part(i);
        ItemStack held = player.getItemInHand(hand);

        if (held.is(GarageDoors.WIRE_BRUSH.get())) {
            if (part.rust == 0) return message(player, "Здесь нет ржавчины");
            part.rust--;
            wear(player, hand, held);
            data.sync();
            sound(level, pos, SoundEvents.AXE_SCRAPE, 1F);
            return InteractionResult.CONSUME;
        }
        if (held.is(GarageDoors.PAINT_BRUSH.get())) {
            int color = PaintBrushItem.color(held);
            if (color < 0) return message(player, "Выберите цвет: ПКМ кисточкой по воздуху");
            part.color = color;
            part.rust = 0;
            wear(player, hand, held);
            data.sync();
            sound(level, pos, SoundEvents.SLIME_BLOCK_PLACE, 1.2F);
            return InteractionResult.CONSUME;
        }

        boolean closed = wicket ? !wicketOpen && !leafOpen : gateClosed(level, s, o);
        boolean padlock = held.is(GarageDoors.PADLOCK.get()), key = held.is(GarageDoors.KEY.get());
        boolean pick = held.is(GarageDoors.LOCKPICK.get());
        boolean remove = held.isEmpty() && player.isShiftKeyDown() && part.lock != null && outside;
        if (padlock || key || pick || remove) {
            if (!outside) return message(player, "Замок доступен только снаружи");
            if (padlock) {
                if (part.lock != null) return message(player, "Здесь уже висит замок");
                if (!closed) return message(player, "Сначала закройте дверь");
                UUID code = CodedItem.code(held);
                part.lock = code != null ? code : UUID.randomUUID();
                part.locked = false;
                if (!player.getAbilities().instabuild) held.shrink(1);
                data.sync();
                sound(level, pos, SoundEvents.CHAIN_PLACE, 1F);
                return message(player, "Замок повешен. Нажмите по нему пустым ключом, чтобы привязать ключ");
            }
            if (part.lock == null) return message(player, "Здесь нет навесного замка");
            if (key) {
                UUID code = CodedItem.code(held);
                if (code == null) {
                    if (part.locked) return message(player, "Привязать ключ можно только к открытому замку");
                    ItemStack bound = CodedItem.with(GarageDoors.KEY.get(), part.lock);
                    held.shrink(1);
                    if (held.isEmpty()) player.setItemInHand(hand, bound);
                    else if (!player.getInventory().add(bound)) player.drop(bound, false);
                    return message(player, "Ключ привязан к замку");
                }
                if (!code.equals(part.lock)) return message(player, "Ключ не подходит");
                if (!part.locked && !closed) return message(player, "Сначала закройте дверь");
                part.locked = !part.locked;
                data.sync();
                sound(level, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, 1.6F);
                return message(player, part.locked ? "Замок закрыт" : "Замок открыт");
            }
            if (pick) {
                if (!part.locked) return message(player, "Замок уже открыт");
                Net.openPick((ServerPlayer) player, pos, i, part.lock.getLeastSignificantBits());
                return InteractionResult.CONSUME;
            }
            if (part.locked) return message(player, "Сначала откройте замок ключом");
            player.setItemInHand(hand, CodedItem.with(GarageDoors.PADLOCK.get(), part.lock));
            part.lock = null;
            data.sync();
            sound(level, pos, SoundEvents.CHAIN_BREAK, 1F);
            return InteractionResult.CONSUME;
        }

        // засов изнутри
        if (!leafOpen && dp >= 2.9 && px >= 16 && px <= 36 && py >= 20 && py <= 29) {
            if (!gateClosed(level, s, o)) return message(player, "Сначала закройте обе створки");
            boolean lock = !s.getValue(LOCKED);
            for (int x = 0; x < 4; x++)
                for (int y = 0; y < 3; y++) set(level, part(s, o, x, y), LOCKED, lock);
            sound(level, pos, lock ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN, 1.3F);
            return InteractionResult.CONSUME;
        }

        if (wicket) return toggleWicket(level, pos, player, s, o, data);
        return toggleLeaf(level, pos, player, s, o, data, low);
    }

    private InteractionResult toggleWicket(Level level, BlockPos pos, Player player, BlockState s, BlockPos o,
                                           GarageDoorEntity data) {
        GarageDoorEntity.Part part = data.part(1);
        boolean open = !s.getValue(WICKET);
        boolean leafOpen = s.getValue(OPEN);
        Direction out = s.getValue(FACING);
        if (open) {
            if (part.locked) return message(player, "Калитка заперта на замок");
            if (jams(level, pos, player, part)) return InteractionResult.CONSUME;
            if (!leafOpen) {
                for (int y = 0; y < 3; y++)
                    if (!level.getBlockState(part(s, o, 3, y).relative(out)).canBeReplaced())
                        return message(player, "Калитке мешают блоки снаружи");
            }
        } else if (!leafOpen) {
            for (int x = 2; x < 4; x++)
                for (int y = 0; y < 3; y++)
                    if (blocked(level, s, part(s, o, x, y))) return InteractionResult.CONSUME;
        }
        for (int x = 2; x < 4; x++)
            for (int y = 0; y < 3; y++) set(level, part(s, o, x, y), WICKET, open);
        if (!leafOpen) {
            for (int y = 0; y < 3; y++) {
                BlockPos p = part(s, o, 3, y).relative(out);
                if (open) placeLeaf(level, p, out, 1, true, true);
                else removeLeaf(level, p);
            }
        }
        sound(level, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, 1F);
        return InteractionResult.CONSUME;
    }

    private InteractionResult toggleLeaf(Level level, BlockPos pos, Player player, BlockState s, BlockPos o,
                                         GarageDoorEntity data, boolean low) {
        GarageDoorEntity.Part part = data.part(0);
        boolean open = !s.getValue(OPEN);
        int first = low ? 0 : 2;
        int hingeX = low ? 0 : 3;
        Direction out = s.getValue(FACING);
        if (open) {
            if (s.getValue(LOCKED)) return message(player, "Ворота заперты на засов изнутри");
            if (part.locked) return message(player, "Ворота заперты на навесной замок");
            for (int y = 0; y < 3; y++)
                for (int d = 1; d <= 2; d++) {
                    BlockState there = level.getBlockState(part(s, o, hingeX, y).relative(out, d));
                    if (!there.canBeReplaced() && !there.is(GarageDoors.LEAF.get()))
                        return message(player, "Створке мешают блоки снаружи");
                }
            if (jams(level, pos, player, part)) return InteractionResult.CONSUME;
        } else {
            for (int x = first; x < first + 2; x++)
                for (int y = 0; y < 3; y++)
                    if (blocked(level, s, part(s, o, x, y))) return InteractionResult.CONSUME;
        }
        for (int y = 0; y < 3; y++) {
            for (int x = first; x < first + 2; x++) {
                set(level, part(s, o, x, y), OPEN, open);
                if (!low) set(level, part(s, o, x, y), WICKET, false); // калитка закрывается сама
            }
            for (int d = 1; d <= 2; d++) {
                BlockPos p = part(s, o, hingeX, y).relative(out, d);
                if (open) placeLeaf(level, p, out, d, !low, false);
                else removeLeaf(level, p);
            }
        }
        sound(level, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, 0.7F);
        return InteractionResult.CONSUME;
    }

    private static void placeLeaf(Level level, BlockPos p, Direction out, int depth, boolean high, boolean wicket) {
        level.setBlock(p, GarageDoors.LEAF.get().defaultBlockState()
                .setValue(GarageLeafBlock.FACING, out).setValue(GarageLeafBlock.DEPTH, depth)
                .setValue(GarageLeafBlock.HIGH, high).setValue(GarageLeafBlock.WICKET, wicket), 18);
    }

    private static void removeLeaf(Level level, BlockPos p) {
        if (level.getBlockState(p).is(GarageDoors.LEAF.get()))
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
    }

    private static boolean jams(Level level, BlockPos pos, Player player, GarageDoorEntity.Part part) {
        if (level.random.nextDouble() >= JAM[Math.max(0, Math.min(3, part.rust))]) return false;
        sound(level, pos, SoundEvents.GRINDSTONE_USE, 0.6F);
        message(player, "Заржавело и заело! Попробуйте ещё раз");
        return true;
    }

    private boolean gateClosed(Level level, BlockState s, BlockPos o) {
        return !level.getBlockState(part(s, o, 0, 0)).getOptionalValue(OPEN).orElse(false)
                && !level.getBlockState(part(s, o, 3, 0)).getOptionalValue(OPEN).orElse(false);
    }

    private static void wear(Player player, InteractionHand hand, ItemStack held) {
        held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
    }

    private static InteractionResult message(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
        return InteractionResult.CONSUME;
    }

    private void set(Level level, BlockPos p, BooleanProperty property, boolean value) {
        BlockState t = level.getBlockState(p);
        if (t.is(this)) level.setBlock(p, t.setValue(property, value), 18);
    }

    private static boolean blocked(Level level, BlockState s, BlockPos p) {
        AABB area = shape(s.getValue(FACING), 0, 0, 16, 3).bounds().move(p);
        return !level.getEntitiesOfClass(LivingEntity.class, area).isEmpty();
    }

    static void sound(Level level, BlockPos pos, SoundEvent sound, float pitch) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1F, pitch);
    }

    // ---------- форма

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
        if (s.getValue(OPEN)) return Shapes.empty();
        Direction f = s.getValue(FACING);
        int x = s.getValue(X), y = s.getValue(Y);
        VoxelShape door = shape(f, 0, 0, 16, 3);
        if (s.getValue(WICKET) && x >= 2) {
            int y0 = y == 0 ? 2 : 0, y1 = y == 2 ? 9 : 16;
            int a = x == 2 ? 9 : 0, b = x == 2 ? 16 : 9;
            door = x == 2 ? shape(f, 0, 0, 9, 3) : shape(f, 9, 0, 16, 3);
            if (y0 > 0) door = Shapes.or(door, shapeY(f, a, 0, 0, b, y0, 3));
            if (y1 < 16) door = Shapes.or(door, shapeY(f, a, y1, 0, b, 16, 3));
        }
        if (y == 1 && x == 1) return Shapes.or(door, shapeY(f, 0, 5, 3, 16, 11, 5));
        if (y == 1 && x == 2) return Shapes.or(door, shapeY(f, 0, 5, 3, 3, 11, 5));
        return door;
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
