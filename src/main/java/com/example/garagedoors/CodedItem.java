package com.example.garagedoors;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/** Замок или ключ с кодом. */
public class CodedItem extends Item {
    public CodedItem(Properties p) {
        super(p);
    }

    @Nullable
    public static UUID code(ItemStack s) {
        return s.hasTag() && s.getTag().hasUUID("lock") ? s.getTag().getUUID("lock") : null;
    }

    public static ItemStack with(Item item, @Nullable UUID code) {
        ItemStack s = new ItemStack(item);
        if (code != null) s.getOrCreateTag().putUUID("lock", code);
        return s;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        UUID c = code(s);
        tip.add(Component.literal(c == null ? "Без кода" : "Код: " + c.toString().substring(0, 6))
                .withStyle(ChatFormatting.GRAY));
    }
}
