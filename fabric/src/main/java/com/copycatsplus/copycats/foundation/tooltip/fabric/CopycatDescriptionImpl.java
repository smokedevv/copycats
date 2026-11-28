package com.copycatsplus.copycats.foundation.tooltip.fabric;

import com.copycatsplus.copycats.foundation.tooltip.CopycatDescription;
import com.simibubi.create.foundation.event.entity.player.ItemTooltipEvent;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class CopycatDescriptionImpl extends CopycatDescription implements TooltipModifier {

    protected CopycatDescriptionImpl(Item item) {
        super(item);
    }

    @Override
    public void modify(ItemTooltipEvent context) {
        ItemStack stack = context.getItemStack();
        @SuppressWarnings("unchecked")
        List<net.minecraft.network.chat.Component> tooltip = (List<net.minecraft.network.chat.Component>) (List<?>) context.getToolTip();
        super.modify(stack.getItem(), tooltip);
    }

    @NotNull
    public static TooltipModifier create(ItemLike item) {
        return new CopycatDescriptionImpl(item.asItem());
    }
}
