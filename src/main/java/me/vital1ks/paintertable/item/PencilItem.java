package me.vital1ks.paintertable.item;

import me.vital1ks.paintertable.client.ClientSketchUi;
import me.vital1ks.paintertable.registry.ModBlocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public class PencilItem extends Item {
    public PencilItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (!player.getItemInHand(otherHand).is(ModBlocks.DENSE_PAPER.get())) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            ClientSketchUi.open(hand);
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.CONSUME;
    }
}
