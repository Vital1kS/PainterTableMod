package me.vital1ks.paintertable;

import me.vital1ks.paintertable.menu.PainterTableScreen;
import me.vital1ks.paintertable.menu.SketchBookScreen;
import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModDataComponents;
import me.vital1ks.paintertable.registry.ModMenus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@Mod(value = PainterTable.MODID, dist = Dist.CLIENT)
public class PainterTableClient {
    public PainterTableClient(IEventBus modEventBus) {
        modEventBus.addListener(PainterTableClient::onRegisterScreens);
        NeoForge.EVENT_BUS.addListener(PainterTableClient::onItemTooltip);
    }

    private static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.PAINTER_TABLE.get(), PainterTableScreen::new);
        event.register(ModMenus.SKETCH_BOOK.get(), SketchBookScreen::new);
    }

    private static void onItemTooltip(ItemTooltipEvent event) {
        if (!event.getItemStack().is(ModBlocks.SKETCH.get())) {
            return;
        }
        String url = event.getItemStack().get(ModDataComponents.SKETCH_URL);
        if (url == null || url.isBlank()) {
            return;
        }

        if (Screen.hasShiftDown()) {
            event.getToolTip().add(Component.translatable("tooltip.paintertable.sketch_url_value", url).withStyle(ChatFormatting.GRAY));
        } else {
            event.getToolTip().add(Component.translatable("tooltip.paintertable.sketch_url_hold_shift").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
