package me.vital1ks.paintertable;

import me.vital1ks.paintertable.menu.PainterTableScreen;
import me.vital1ks.paintertable.registry.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@Mod(value = PainterTable.MODID, dist = Dist.CLIENT)
public class PainterTableClient {
    public PainterTableClient(IEventBus modEventBus) {
        modEventBus.addListener(PainterTableClient::onRegisterScreens);
    }

    private static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.PAINTER_TABLE.get(), PainterTableScreen::new);
    }
}
