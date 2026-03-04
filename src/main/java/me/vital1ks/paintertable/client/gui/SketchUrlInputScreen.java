package me.vital1ks.paintertable.client.gui;

import me.vital1ks.paintertable.network.SubmitSketchUrlPayload;
import me.vital1ks.paintertable.network.SketchDownloadProgressPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

public class SketchUrlInputScreen extends Screen {
    private final InteractionHand hand;
    private EditBox nameBox;
    private EditBox urlBox;
    private Button createButton;
    private Button cancelButton;
    private boolean downloading;
    private int downloadProgress;
    private String requestId = "";
    private Component statusText;

    public SketchUrlInputScreen(InteractionHand hand) {
        super(Component.translatable("ui.paintertable.sketch_url.title"));
        this.hand = hand;
    }

    @Override
    protected void init() {
        super.init();
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        this.nameBox = new EditBox(this.font, centerX - 120, centerY - 24, 240, 20, Component.translatable("ui.paintertable.sketch_url.name_input"));
        this.nameBox.setMaxLength(128);
        this.addRenderableWidget(this.nameBox);

        this.urlBox = new EditBox(this.font, centerX - 120, centerY + 16, 240, 20, Component.translatable("ui.paintertable.sketch_url.input"));
        this.urlBox.setMaxLength(1024);
        this.urlBox.setFocused(true);
        this.addRenderableWidget(this.urlBox);
        this.setInitialFocus(this.urlBox);

        this.addRenderableWidget(
            this.createButton = Button.builder(Component.translatable("ui.paintertable.sketch_url.create"), b -> submit())
                .bounds(centerX - 120, centerY + 46, 116, 20)
                .build()
        );
        this.addRenderableWidget(
            this.cancelButton = Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(centerX + 4, centerY + 46, 116, 20)
                .build()
        );
        updateButtonsState();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.downloading && (keyCode == 256 || keyCode == 257 || keyCode == 335)) {
            return true;
        }
        if (keyCode == 257 || keyCode == 335) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void submit() {
        if (this.downloading) {
            return;
        }
        String url = this.urlBox == null ? "" : this.urlBox.getValue().trim();
        String name = this.nameBox == null ? "" : this.nameBox.getValue().trim();
        if (url.isEmpty()) {
            return;
        }
        this.requestId = UUID.randomUUID().toString();
        this.downloading = true;
        this.downloadProgress = 0;
        this.statusText = Component.translatable("ui.paintertable.sketch_url.downloading", this.downloadProgress);
        updateButtonsState();
        PacketDistributor.sendToServer(new SubmitSketchUrlPayload(this.hand, url, name, this.requestId));
    }

    public void handleDownloadProgress(SketchDownloadProgressPayload payload) {
        if (payload == null || !payload.requestId().equals(this.requestId)) {
            return;
        }
        this.downloadProgress = Math.max(0, Math.min(100, payload.progress()));
        if (payload.done()) {
            this.downloading = false;
            if (payload.success()) {
                onClose();
                return;
            }
            if (payload.message() != null && !payload.message().isBlank()) {
                this.statusText = Component.literal(payload.message());
            } else {
                this.statusText = Component.translatable("ui.paintertable.sketch_url.download_failed");
            }
            updateButtonsState();
            return;
        }
        this.statusText = Component.translatable("ui.paintertable.sketch_url.downloading", this.downloadProgress);
    }

    private void updateButtonsState() {
        if (this.createButton != null) {
            this.createButton.active = !this.downloading;
        }
        if (this.cancelButton != null) {
            this.cancelButton.active = !this.downloading;
        }
        if (this.urlBox != null) {
            this.urlBox.setEditable(!this.downloading);
        }
        if (this.nameBox != null) {
            this.nameBox.setEditable(!this.downloading);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return !this.downloading;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        guiGraphics.drawCenteredString(this.font, this.title, centerX, centerY - 54, 0xFFFFFF);
        guiGraphics.drawString(this.font, Component.translatable("ui.paintertable.sketch_url.name_caption"), centerX - 120, centerY - 34, 0xFFFFFF, true);
        guiGraphics.drawString(this.font, Component.translatable("ui.paintertable.sketch_url.url_caption"), centerX - 120, centerY + 6, 0xFFFFFF, true);
        if (this.statusText != null) {
            guiGraphics.drawCenteredString(this.font, this.statusText, centerX, centerY + 72, 0xA0A0A0);
        }
    }
}
