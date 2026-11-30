package tj.mui.widgets.impl;

import gregtech.api.gui.IRenderContext;
import gregtech.api.gui.resources.SizedTextureArea;
import gregtech.api.gui.resources.TextureArea;
import gregtech.api.util.Position;
import gregtech.api.util.Size;
import gregtech.api.util.function.BooleanConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import tj.mui.widgets.ButtonWidget;
import tj.util.consumers.QuadConsumer;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class TJToggleButtonWidget extends ButtonWidget<TJToggleButtonWidget> {

    private final Int2ObjectMap<List<TextureArea>> toggleBackgroundTextures = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectMap<List<String>> toggleTooltips = new Int2ObjectOpenHashMap<>();
    private final List<TextureArea> toggleTextures = new ArrayList<>();
    private BiConsumer<Boolean, String> toggleButtonResponder;
    private BooleanSupplier isPressedCondition;
    private BooleanConsumer buttonBoolResponder;
    private boolean isPressed;

    public TJToggleButtonWidget(int x, int y, int width, int height) {
        super(x, y, width, height);
        this.toggleTooltips.put(0, new ArrayList<>());
        this.toggleTooltips.put(1, new ArrayList<>());
        this.toggleBackgroundTextures.put(0, new ArrayList<>());
        this.toggleBackgroundTextures.put(1, new ArrayList<>());
    }

    public TJToggleButtonWidget(int x, int y, int width, int height, BooleanSupplier isPressedCondition, BooleanConsumer buttonBoolResponder) {
        this(x, y, width, height);
        this.isPressedCondition = isPressedCondition;
        this.buttonBoolResponder = buttonBoolResponder;
    }

    public TJToggleButtonWidget(int x, int y, int width, int height, BooleanSupplier isPressedCondition, Consumer<String> buttonResponder) {
        this(x, y, width, height);
        this.isPressedCondition = isPressedCondition;
        this.buttonResponder = buttonResponder;
    }

    public TJToggleButtonWidget(int x, int y, int width, int height, BooleanSupplier isPressedCondition, BiConsumer<Boolean, String> toggleButtonResponder) {
        this(x, y, width, height);
        this.isPressedCondition = isPressedCondition;
        this.toggleButtonResponder = toggleButtonResponder;
    }

    public TJToggleButtonWidget(int x, int y, int width, int height, BooleanSupplier isPressedCondition, QuadConsumer<String, Integer, Integer, Integer> textResponderWithMouse) {
        this(x, y, width, height);
        this.isPressedCondition = isPressedCondition;
        this.textResponderWithMouse = textResponderWithMouse;
    }

    public TJToggleButtonWidget(int x, int y, int width, int height, TextureArea toggleTexture, BooleanSupplier isPressedCondition, BooleanConsumer buttonBoolResponder) {
        this(x, y, width, height);
        this.isPressedCondition = isPressedCondition;
        this.buttonBoolResponder = buttonBoolResponder;
        this.addToggleTextures(toggleTexture);
    }

    /**
     * Supplier to get the state of button.
     * @param isPressedCondition is button pressed
     */
    @Nonnull
    public TJToggleButtonWidget setButtonSupplier(BooleanSupplier isPressedCondition) {
        this.isPressedCondition = isPressedCondition;
        return this.thisWidget();
    }

    /**
     * Set responder for when this button gets pressed. This respond with the state of button and buttonId.
     * @param toggleButtonResponder buttonId ->
     */
    public TJToggleButtonWidget setToggleButtonResponder(BiConsumer<Boolean, String> toggleButtonResponder) {
        this.toggleButtonResponder = toggleButtonResponder;
        return this.thisWidget();
    }

    /**
     * These textures will be placed after {@link #addBackgroundTextures(TextureArea...)}
     */
    public TJToggleButtonWidget addToggleTextures(TextureArea... toggleTextures) {
        this.toggleTextures.addAll(Arrays.asList(toggleTextures));
        return this.thisWidget();
    }

    /**
     * These textures will be placed after {@link #addBackgroundTextures(TextureArea...)}, and {@link #addToggleTextures(TextureArea...)}
     * @param active if set to true, then these textures will only be displayed if button is pressed.
     *               if set to false, then these textures will only be displayed if button is not pressed.
     * @param textureAreas the textures to display.
     */
    public TJToggleButtonWidget addBackgroundTextures(boolean active, TextureArea... textureAreas) {
        this.toggleBackgroundTextures.get(active ? 1 : 0).addAll(Arrays.asList(textureAreas));
        return this.thisWidget();
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The text defined here will be placed after the ones in {@link #addHoverTooltip(TextFormatting, String, Object...)},
     * {@link #addHoverTooltip(String, Object)}, {@link #addHoverTooltip(String)}
     * @param active if set to true, then this text will only be displayed if button is pressed.
     *               if set to false, then this text will only be displayed if button is not pressed.
     */
    public TJToggleButtonWidget addHoverTooltip(boolean active, String lang) {
        return this.addHoverTooltip(active, lang, new Object[0]);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The text defined here will be placed after the ones in {@link #addHoverTooltip(TextFormatting, String, Object...)},
     * {@link #addHoverTooltip(String, Object)}, and {@link #addHoverTooltip(String)}
     * @param active if set to true, then this text will only be displayed if button is pressed.
     *               if set to false, then this text will only be displayed if button is not pressed.
     */
    public TJToggleButtonWidget addHoverTooltip(boolean active, String lang, Object... args) {
        return this.addHoverTooltip(active, TextFormatting.WHITE, lang, args);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The text defined here will be placed after the ones in {@link #addHoverTooltip(TextFormatting, String, Object...)},
     * {@link #addHoverTooltip(String, Object)}, {@link #addHoverTooltip(String)}
     * @param active if set to true, then this text will only be displayed if button is pressed.
     *               if set to false, then this text will only be displayed if button is not pressed.
     */
    public TJToggleButtonWidget addHoverTooltip(boolean active, TextFormatting textFormatting, String lang, Object... args) {
        if (isClientSide())
            lang = textFormatting.toString() + I18n.format(lang, args);
        this.toggleTooltips.get(active ? 1 : 0).add(lang);
        return this.thisWidget();
    }


    @Override
    @SideOnly(Side.CLIENT)
    protected void drawTooltips(int mouseX, int mouseY, List<String> tooltips) {
        super.drawTooltips(mouseX, mouseY, tooltips);
        tooltips.addAll(this.toggleTooltips.get(this.isPressed ? 1 : 0));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInBackground(int mouseX, int mouseY, IRenderContext context) {
        final Size size = this.getSize();
        final Position pos = this.getPosition();
        super.drawInBackground(mouseX, mouseY, context);
        for (TextureArea textureArea : this.toggleTextures) {
            if (textureArea instanceof SizedTextureArea) {
                ((SizedTextureArea) textureArea).drawHorizontalCutSubArea(pos.x, pos.y, size.width, size.height,
                        this.isMouseOverElement(mouseX, mouseY) ? 0.5 : 0.0,
                        0.5);
            } else
                textureArea.drawSubArea(pos.x, pos.y, size.width, size.height, 0.0, this.isPressed ? 0.5 : 0.0, 1.0, 0.5);
        }
        for (TextureArea textureArea : this.toggleBackgroundTextures.get(this.isPressed ? 1 : 0)) {
            if (textureArea instanceof SizedTextureArea) {
                ((SizedTextureArea) textureArea).drawHorizontalCutSubArea(pos.x, pos.y, size.width, size.height,
                        this.isMouseOverElement(mouseX, mouseY) ? 0.5 : 0.0,
                        0.5);
            } else textureArea.draw(pos.x, pos.y, size.width, size.height);
        }
        if (this.isMouseOverElement(mouseX, mouseY))
            drawSelectionOverlay(pos.getX(), pos.getY(), size.getWidth(), size.getHeight());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (this.isActive && this.isMouseOverElement(mouseX, mouseY)) {
            this.playButtonClickSound();
            this.isPressed = !this.isPressed;
            this.writeClientAction(2, buffer -> {
                buffer.writeString(this.buttonId != null ? this.buttonId : "");
                buffer.writeBoolean(this.isPressed);
                buffer.writeInt(mouseX);
                buffer.writeInt(mouseY);
                buffer.writeInt(button);
            });
            return true;
        }
        return false;
    }

    @Override
    public void handleClientAction(int id, PacketBuffer buffer) {
        super.handleClientAction(id, buffer);
        if (id == 2) {
            final String buttonId = buffer.readString(Short.MAX_VALUE);
            this.isPressed = buffer.readBoolean();
            final int mouseX = buffer.readInt();
            final int mouseY = buffer.readInt();
            final int button = buffer.readInt();
            if (this.buttonBoolResponder != null)
                this.buttonBoolResponder.apply(this.isPressed);
            if (this.buttonResponder != null)
                this.buttonResponder.accept(buttonId);
            if (this.toggleButtonResponder != null)
                this.toggleButtonResponder.accept(this.isPressed, buttonId);
            if (this.textResponderWithMouse != null)
                this.textResponderWithMouse.accept(buttonId, mouseX, mouseY, button);
        }
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (this.isPressedCondition != null) {
            boolean isPressed = this.isPressedCondition.getAsBoolean();
            if (this.isPressed != isPressed) {
                this.isPressed = isPressed;
                this.writeUpdateInfo(4, buffer -> buffer.writeBoolean(this.isPressed));
            }
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void readUpdateInfo(int id, PacketBuffer buffer) {
        super.readUpdateInfo(id, buffer);
        if (id == 4)
            this.isPressed = buffer.readBoolean();
    }
}
