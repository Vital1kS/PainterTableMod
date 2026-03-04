package me.vital1ks.paintertable.item;

import me.vital1ks.paintertable.client.ClientSketchUi;
import me.vital1ks.paintertable.registry.ModBlocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class PencilItem extends Item {
    public PencilItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack usedStack = player.getItemInHand(hand);
        InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (!player.getItemInHand(otherHand).is(ModBlocks.DENSE_PAPER.get())) {
            return InteractionResultHolder.pass(usedStack);
        }

        if (level.isClientSide) {
            ClientSketchUi.open(hand);
            return InteractionResultHolder.success(usedStack);
        }

        return InteractionResultHolder.consume(usedStack);
    }
}
