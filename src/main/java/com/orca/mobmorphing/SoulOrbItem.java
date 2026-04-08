package com.orca.mobmorphing;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

public class SoulOrbItem extends Item {

    public SoulOrbItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);

        if (!world.isClient() && user instanceof ServerPlayerEntity serverPlayer) {
            String mobType = getMobType(stack);

            if (mobType != null) {
                MobMorphing.morphPlayer(serverPlayer, mobType);
                stack.decrement(1);
                return TypedActionResult.success(stack);
            }
        }

        return TypedActionResult.pass(stack);
    }

    private String getMobType(ItemStack stack) {
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData != null) {
            NbtCompound nbt = customData.copyNbt();
            if (nbt.contains("MobType")) {
                return nbt.getString("MobType");
            }
        }
        return "generic";
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        String mobType = getMobType(stack);
        if (mobType != null) {
            tooltip.add(Text.literal("Soul of: " + mobType).formatted(Formatting.GRAY));
            tooltip.add(Text.literal("Right-click to transform!").formatted(Formatting.GOLD));
        }
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return true;
    }
}
