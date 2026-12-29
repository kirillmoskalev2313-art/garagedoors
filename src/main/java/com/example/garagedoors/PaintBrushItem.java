package com.example.garagedoors;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;

public class PaintBrushItem extends Item {
    public PaintBrushItem(Properties p) {
        super(p);
    }

    public static int color(ItemStack s) {
        return s.hasTag() && s.getTag().contains("color") ? s.getTag().getInt("color") : -1;
    }

    static Component colorName(int c) {
        return Component.translatable("color.minecraft." + DyeColor.byId(c).getName());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Screens.paint());
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        int c = color(s);
        tip.add(c < 0 ? Component.literal("ПКМ по воздуху: выбрать цвет") : colorName(c));
    }
}
