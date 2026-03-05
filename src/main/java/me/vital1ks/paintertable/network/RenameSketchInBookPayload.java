package me.vital1ks.paintertable.network;

import me.vital1ks.paintertable.PainterTable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RenameSketchInBookPayload(int containerId, String title) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RenameSketchInBookPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PainterTable.MODID, "rename_sketch_in_book"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RenameSketchInBookPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        RenameSketchInBookPayload::containerId,
        ByteBufCodecs.stringUtf8(128),
        RenameSketchInBookPayload::title,
        RenameSketchInBookPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
