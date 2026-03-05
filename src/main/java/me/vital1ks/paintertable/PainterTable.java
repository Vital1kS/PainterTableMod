package me.vital1ks.paintertable;

import me.vital1ks.paintertable.config.PainterTableConfig;
import me.vital1ks.paintertable.image.MapArtImageService;
import me.vital1ks.paintertable.network.SketchDownloadProgressHandler;
import me.vital1ks.paintertable.network.SketchDownloadProgressPayload;
import me.vital1ks.paintertable.network.SketchBookPayloadHandler;
import me.vital1ks.paintertable.network.SketchPayloadHandler;
import me.vital1ks.paintertable.network.SubmitSketchUrlPayload;
import me.vital1ks.paintertable.network.RenameSketchBookPayload;
import me.vital1ks.paintertable.network.RenameSketchInBookPayload;
import me.vital1ks.paintertable.network.SketchSelectionPayloadHandler;
import me.vital1ks.paintertable.network.UpdateSketchSelectionPayload;
import me.vital1ks.paintertable.registry.ModBlockEntities;
import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModCreativeTabs;
import me.vital1ks.paintertable.registry.ModDataComponents;
import me.vital1ks.paintertable.registry.ModMenus;
import me.vital1ks.paintertable.registry.ModRecipes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

@Mod(PainterTable.MODID)
public class PainterTable {
    public static final String MODID = "paintertable";
    public static final Logger LOGGER = LogUtils.getLogger();

    public PainterTable(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlocks.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.COMMON, PainterTableConfig.SPEC);

        modEventBus.addListener(this::onCommonSetup);
        modEventBus.addListener(this::onRegisterPayloads);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(MapArtImageService::initialize);
    }

    private void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(SubmitSketchUrlPayload.TYPE, SubmitSketchUrlPayload.STREAM_CODEC, SketchPayloadHandler::handleSubmitSketchUrl);
        registrar.playToServer(
            UpdateSketchSelectionPayload.TYPE,
            UpdateSketchSelectionPayload.STREAM_CODEC,
            SketchSelectionPayloadHandler::handleUpdateSketchSelection
        );
        registrar.playToServer(
            RenameSketchBookPayload.TYPE,
            RenameSketchBookPayload.STREAM_CODEC,
            SketchBookPayloadHandler::handleRenameSketchBook
        );
        registrar.playToServer(
            RenameSketchInBookPayload.TYPE,
            RenameSketchInBookPayload.STREAM_CODEC,
            SketchBookPayloadHandler::handleRenameSketchInBook
        );
        registrar.playToClient(
            SketchDownloadProgressPayload.TYPE,
            SketchDownloadProgressPayload.STREAM_CODEC,
            SketchDownloadProgressHandler::handleSketchDownloadProgress
        );
    }
}
