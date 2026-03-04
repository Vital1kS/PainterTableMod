package me.vital1ks.paintertable.network;

import me.vital1ks.paintertable.PainterTable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RenameSketchBookPayload(int containerId, String title) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RenameSketchBookPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PainterTable.MODID, "rename_sketch_book"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RenameSketchBookPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        RenameSketchBookPayload::containerId,
        ByteBufCodecs.stringUtf8(128),
        RenameSketchBookPayload::title,
        RenameSketchBookPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
