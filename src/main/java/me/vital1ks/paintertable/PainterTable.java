 package me.vital1ks.paintertable;

import me.vital1ks.paintertable.image.MapArtImageService;
import me.vital1ks.paintertable.registry.ModBlockEntities;
import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModMenus;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

@Mod(PainterTable.MODID)
public class PainterTable {
    public static final String MODID = "paintertable";
    public static final Logger LOGGER = LogUtils.getLogger();

    public PainterTable(IEventBus modEventBus) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlocks.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);

        modEventBus.addListener(this::onCommonSetup);
        modEventBus.addListener(this::onBuildCreativeTab);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(MapArtImageService::initialize);
    }

    private void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ModBlocks.PAINTER_TABLE_ITEM.get());
        }
    }
}
