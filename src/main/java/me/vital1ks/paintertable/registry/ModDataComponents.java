package me.vital1ks.paintertable.registry;

import com.mojang.serialization.Codec;
import me.vital1ks.paintertable.PainterTable;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, PainterTable.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SKETCH_URL = DATA_COMPONENTS.registerComponentType(
        "sketch_url",
        builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.stringUtf8(1024))
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SKETCH_IMAGE_ID = DATA_COMPONENTS.registerComponentType(
        "sketch_image_id",
        builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.stringUtf8(64))
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SKETCH_WIDTH = DATA_COMPONENTS.registerComponentType(
        "sketch_width",
        builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SKETCH_HEIGHT = DATA_COMPONENTS.registerComponentType(
        "sketch_height",
        builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SKETCH_DITHER = DATA_COMPONENTS.registerComponentType(
        "sketch_dither",
        builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SKETCH_SELECTION = DATA_COMPONENTS.registerComponentType(
        "sketch_selection",
        builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.stringUtf8(2048))
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SKETCH_BOOK_PAGE = DATA_COMPONENTS.registerComponentType(
        "sketch_book_page",
        builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SKETCH_BOOK_TITLE = DATA_COMPONENTS.registerComponentType(
        "sketch_book_title",
        builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.stringUtf8(128))
    );

    private ModDataComponents() {
    }
}
