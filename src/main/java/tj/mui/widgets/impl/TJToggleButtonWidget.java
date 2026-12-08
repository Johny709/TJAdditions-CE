package tj.mui.widgets.impl;

import gregtech.api.gui.IRenderContext;
import gregtech.api.gui.resources.SizedTextureArea;
import gregtech.api.gui.resources.TextureArea;
import gregtech.api.util.Position;
import gregtech.api.util.Size;
import gregtech.api.util.function.BooleanConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import tj.mui.TextureAreaWrapper;
import tj.mui.widgets.ButtonWidget;
import tj.util.consumers.QuadConsumer;
import tj.util.references.IntegerReference;

import javax.annotation.Nonnull;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class TJToggleButtonWidget extends ButtonWidget<TJToggleButtonWidget> {

    private final Int2ObjectMap<Int2ObjectMap<TextureArea>> toggleBackgroundTextures = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectMap<Int2ObjectMap<String>> toggleTooltips = new Int2ObjectOpenHashMap<>();
    private BiConsumer<Boolean, String> toggleButtonResponder;
    private BooleanSupplier isPressedCondition;
    private BooleanConsumer buttonBoolResponder;
    private boolean isPressed;

    public TJToggleButtonWidget(int x, int y, int width, int height) {
        super(x, y, width, height);
        this.toggleTooltips.put(0, new Int2ObjectAVLTreeMap<>());
        this.toggleTooltips.put(1, new Int2ObjectAVLTreeMap<>());
        this.toggleBackgroundTextures.put(0, new Int2ObjectAVLTreeMap<>());
        this.toggleBackgroundTextures.put(1, new Int2ObjectAVLTreeMap<>());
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
     * Add textures to render in background. Last texture passed in will be rendered on top of all the others.
     * The order of calling these methods matters and determines the order the textures are rendered.
     * @param toggleTextures textures to display in background.
     */
    public TJToggleButtonWidget addToggleTextures(TextureArea... toggleTextures) {
        for (TextureArea textureArea : toggleTextures) {
            this.backgroundTextures.put(this.backgroundIndex++,
                    new TextureAreaWrapper(textureArea.imageLocation, textureArea.offsetX, textureArea.offsetY, textureArea.imageWidth, textureArea.imageHeight) {
                @Override
                public void draw(int x, int y, int width, int height, int mouseX, int mouseY) {
                    if (textureArea instanceof SizedTextureArea) {
                        ((SizedTextureArea) textureArea).drawHorizontalCutSubArea(x, y, width, height,
                                isMouseOverElement(mouseX, mouseY) ? 0.5 : 0.0,
                                0.5);
                    } else textureArea.drawSubArea(x, y, width, height, 0.0, isPressed ? 0.5 : 0.0, 1.0, 0.5);
                }
            });
        }
        return this.thisWidget();
    }

    /**
     * Add textures to render in background. Last texture passed in will be rendered on top of all the others.
     * The order of calling these methods matters and determines the order the textures are rendered.
     * @param active if set to true, then these textures will only be displayed if button is pressed.
     *               if set to false, then these textures will only be displayed if button is not pressed.
     * @param textureAreas textures to display in background.
     */
    public TJToggleButtonWidget addBackgroundTextures(boolean active, TextureArea... textureAreas) {
        final Int2ObjectMap<TextureArea> backgroundTextures = this.toggleBackgroundTextures.get(active ? 1 : 0);
        for (TextureArea textureArea : textureAreas) {
            backgroundTextures.put(this.backgroundIndex++,
                    new TextureAreaWrapper(textureArea.imageLocation, textureArea.offsetX, textureArea.offsetY, textureArea.imageWidth, textureArea.imageHeight) {
                @Override
                public void draw(int x, int y, int width, int height, int mouseX, int mouseY) {
                    if (textureArea instanceof SizedTextureArea) {
                        ((SizedTextureArea) textureArea).drawHorizontalCutSubArea(x, y, width, height,
                                isMouseOverElement(mouseX, mouseY) ? 0.5 : 0.0,
                                0.5);
                    } else textureArea.draw(x, y, width, height);
                }
            });
        }
        return this.thisWidget();
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     * @param active if set to true, then this text will only be displayed if button is pressed.
     *               if set to false, then this text will only be displayed if button is not pressed.
     */
    public TJToggleButtonWidget addHoverTooltip(boolean active, String lang) {
        return this.addHoverTooltip(active, lang, new Object[0]);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     * @param active if set to true, then this text will only be displayed if button is pressed.
     *               if set to false, then this text will only be displayed if button is not pressed.
     */
    public TJToggleButtonWidget addHoverTooltip(boolean active, String lang, Object... args) {
        return this.addHoverTooltip(active, TextFormatting.WHITE, lang, args);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     * @param active if set to true, then this text will only be displayed if button is pressed.
     *               if set to false, then this text will only be displayed if button is not pressed.
     */
    public TJToggleButtonWidget addHoverTooltip(boolean active, TextFormatting textFormatting, String lang, Object... args) {
        if (isClientSide())
            lang = textFormatting.toString() + I18n.format(lang, args);
        for (String text : lang.split("\\\\n"))
            this.toggleTooltips.get(active ? 1 : 0).put(this.tooltipIndex++, text);
        return this.thisWidget();
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void getTooltips(int mouseX, int mouseY, IntegerReference index, Int2ObjectMap<String> tooltips) {
        super.getTooltips(mouseX, mouseY, index, tooltips);
        tooltips.putAll(this.toggleTooltips.get(this.isPressed ? 1 : 0));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInBackground(int mouseX, int mouseY, IRenderContext context) {
        super.drawInBackground(mouseX, mouseY, context);
        final Size size = this.getSize();
        final Position pos = this.getPosition();
        if (this.isMouseOverElement(mouseX, mouseY))
            drawSelectionOverlay(pos.x, pos.y, size.width, size.height);
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void getBackgroundTextures(int mouseX, int mouseY, IntegerReference index, Int2ObjectMap<TextureArea> textures) {
        super.getBackgroundTextures(mouseX, mouseY, index, textures);
        textures.putAll(this.toggleBackgroundTextures.get(this.isPressed ? 1 : 0));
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
