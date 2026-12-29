package com.example.garagedoors;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

public final class Net {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(GarageDoors.ID, "main"), () -> "1", "1"::equals, "1"::equals);
    /** Кто какую мини-игру сейчас проходит (проверка на сервере). */
    private static final Map<UUID, Open> SESSIONS = new HashMap<>();

    /** part: 0 - ворота, 1 - калитка, -1 - дубликатор. */
    public record Open(BlockPos pos, int part, long seed) {
        static void encode(Open m, FriendlyByteBuf b) {
            b.writeBlockPos(m.pos);
            b.writeInt(m.part);
            b.writeLong(m.seed);
        }

        static Open decode(FriendlyByteBuf b) {
            return new Open(b.readBlockPos(), b.readInt(), b.readLong());
        }

        static void handle(Open m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Screens.open(m)));
            ctx.get().setPacketHandled(true);
        }
    }

    public record Result(boolean success) {
        static void encode(Result m, FriendlyByteBuf b) {
            b.writeBoolean(m.success);
        }

        static Result decode(FriendlyByteBuf b) {
            return new Result(b.readBoolean());
        }

        static void handle(Result m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> finish(ctx.get().getSender(), m.success));
            ctx.get().setPacketHandled(true);
        }
    }

    public record Color(int color) {
        static void encode(Color m, FriendlyByteBuf b) {
            b.writeInt(m.color);
        }

        static Color decode(FriendlyByteBuf b) {
            return new Color(b.readInt());
        }

        static void handle(Color m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p == null || m.color < 0 || m.color > 15) return;
                for (InteractionHand hand : InteractionHand.values()) {
                    ItemStack s = p.getItemInHand(hand);
                    if (s.is(GarageDoors.PAINT_BRUSH.get())) {
                        s.getOrCreateTag().putInt("color", m.color);
                        return;
                    }
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    static void register() {
        CHANNEL.registerMessage(0, Open.class, Open::encode, Open::decode, Open::handle);
        CHANNEL.registerMessage(1, Result.class, Result::encode, Result::decode, Result::handle);
        CHANNEL.registerMessage(2, Color.class, Color::encode, Color::decode, Color::handle);
    }

    static void toServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    private static void open(ServerPlayer player, Open m) {
        SESSIONS.put(player.getUUID(), m);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), m);
    }

    static void openPick(ServerPlayer player, BlockPos pos, int part, long seed) {
        open(player, new Open(pos, part, seed));
    }

    static void openDuplicate(ServerPlayer player, BlockPos pos) {
        open(player, new Open(pos, -1, player.getRandom().nextLong()));
    }

    /** Отмычка: false - сломалась. Дубликатор: false - неудача. */
    private static void finish(ServerPlayer player, boolean success) {
        if (player == null) return;
        Open m = SESSIONS.get(player.getUUID());
        if (m == null || player.distanceToSqr(m.pos.getCenter()) > 64) return;
        SESSIONS.remove(player.getUUID());
        BlockState state = player.level().getBlockState(m.pos);

        if (m.part < 0) {
            ItemStack held = player.getMainHandItem();
            int slot = DuplicatorBlock.blankKey(player);
            if (!success || slot < 0 || !state.is(GarageDoors.DUPLICATOR.get())
                    || !held.is(GarageDoors.KEY.get()) || CodedItem.code(held) == null) return;
            ItemStack copy = CodedItem.with(GarageDoors.KEY.get(), CodedItem.code(held));
            player.getInventory().getItem(slot).shrink(1);
            if (!player.getInventory().add(copy)) player.drop(copy, false);
            GarageDoorBlock.sound(player.level(), m.pos, SoundEvents.ANVIL_USE, 1.6F);
            return;
        }

        ItemStack pick = player.getMainHandItem().is(GarageDoors.LOCKPICK.get())
                ? player.getMainHandItem() : player.getOffhandItem();
        if (!pick.is(GarageDoors.LOCKPICK.get()) || !state.is(GarageDoors.DOOR.get())) return;
        if (!success) {
            if (!player.getAbilities().instabuild) pick.shrink(1);
            GarageDoorBlock.sound(player.level(), m.pos, SoundEvents.ITEM_BREAK, 1F);
        } else if (player.level().getBlockEntity(GarageDoorBlock.origin(state, m.pos)) instanceof GarageDoorEntity d) {
            d.part(m.part).locked = false;
            d.sync();
            GarageDoorBlock.sound(player.level(), m.pos, SoundEvents.IRON_TRAPDOOR_OPEN, 1.5F);
        }
    }
}
