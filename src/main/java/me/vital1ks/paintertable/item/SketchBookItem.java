package me.vital1ks.paintertable.item;

import me.vital1ks.paintertable.menu.SketchBookMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class SketchBookItem extends Item {
    public SketchBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        SketchBookData.setCurrentPage(stack, SketchBookData.getCurrentPage(stack));
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(
                new SimpleMenuProvider(
                    (syncId, inventory, owner) -> new SketchBookMenu(syncId, inventory, hand),
                    Component.translatable("container.paintertable.sketch_book")
                ),
                buffer -> buffer.writeEnum(hand)
            );
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
