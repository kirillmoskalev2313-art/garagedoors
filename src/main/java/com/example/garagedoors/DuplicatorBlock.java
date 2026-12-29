package com.example.garagedoors;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class DuplicatorBlock extends Block {
    public DuplicatorBlock(Properties p) {
        super(p);
    }

    /** Номер слота с пустым ключом или -1. */
    static int blankKey(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(GarageDoors.KEY.get()) && CodedItem.code(s) == null) return i;
        }
        return -1;
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return box(0, 0, 0, 16, 10, 16);
    }

    @Override
    public InteractionResult use(BlockState s, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack held = player.getMainHandItem();
        if (!held.is(GarageDoors.KEY.get()) || CodedItem.code(held) == null)
            player.displayClientMessage(Component.literal("Возьмите в руку привязанный ключ"), true);
        else if (blankKey(player) < 0)
            player.displayClientMessage(Component.literal("Нужен пустой ключ в инвентаре"), true);
        else
            Net.openDuplicate((ServerPlayer) player, pos);
        return InteractionResult.CONSUME;
    }
}
