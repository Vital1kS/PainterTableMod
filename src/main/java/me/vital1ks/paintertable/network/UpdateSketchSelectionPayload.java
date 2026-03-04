package me.vital1ks.paintertable.network;

import me.vital1ks.paintertable.PainterTable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record UpdateSketchSelectionPayload(int containerId, String selectionCsv) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<UpdateSketchSelectionPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PainterTable.MODID, "update_sketch_selection"));

    public static final StreamCodec<FriendlyByteBuf, UpdateSketchSelectionPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> {
            buffer.writeVarInt(payload.containerId);
            buffer.writeUtf(payload.selectionCsv, 2048);
        },
        buffer -> new UpdateSketchSelectionPayload(buffer.readVarInt(), buffer.readUtf(2048))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
