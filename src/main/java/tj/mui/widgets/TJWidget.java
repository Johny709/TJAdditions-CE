package tj.mui.widgets;

import gregtech.api.gui.IRenderContext;
import gregtech.api.gui.Widget;
import gregtech.api.gui.resources.TextureArea;
import gregtech.api.util.Position;
import gregtech.api.util.Size;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import tj.mui.TextureAreaWrapper;
import tj.util.text.TextBuilder;
import tj.util.references.IntegerReference;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Has handling for active and inactive states. {@link #isVisible()} and {@link #isActive()} aren't necessarily the same thing.
 * {@link #isVisible()} can simply be used to make widget not be seen at all.
 * {@link #isActive()} means a widget can have a locked or unlocked state and can function differently depending on state,
 * such as showing different texture.
 */
public abstract class TJWidget<R extends TJWidget<R>> extends Widget {

    protected final List<TextureArea> foregroundTextures = new ArrayList<>();
    protected final Int2ObjectMap<TextureArea> backgroundTextures = new Int2ObjectAVLTreeMap<>();
    protected final Int2ObjectMap<String> tooltips = new Int2ObjectAVLTreeMap<>();
    protected Consumer<TextBuilder> clientTooltipBuilder;
    protected Consumer<TextBuilder> serverTooltipBuilder;
    protected TextBuilder fromServerTooltipBuilder;
    protected BooleanSupplier activeSupplier;
    protected boolean isActive = true;
    protected int backgroundIndex;
    protected int tooltipIndex;

    public TJWidget(Position selfPosition, Size size) {
        super(selfPosition, size);
        this.setVisible(true);
    }

    /**
     * Initially set the active state of this widget without sending packets.
     */
    public R setActiveInit(boolean isActive) {
        this.isActive = isActive;
        return this.thisWidget();
    }

    public R setActiveSupplier(BooleanSupplier activeSupplier) {
        this.activeSupplier = activeSupplier;
        return this.thisWidget();
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     */
    public R addHoverTooltip(String lang) {
        return this.addHoverTooltip(lang, new Object[0]);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     */
    public R addHoverTooltip(String lang, Object args) {
        return this.addHoverTooltip(TextFormatting.WHITE, lang, args);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     */
    public R addHoverTooltip(TextFormatting textFormatting, String lang, Object... args) {
        if (isClientSide())
            lang = textFormatting.toString() + I18n.format(lang, args);
        for (String text : lang.split("\\\\n"))
            this.tooltips.put(this.tooltipIndex++, text);
        return this.thisWidget();
    }

    /**
     * Show components when mouse is hovered over this widget. This allows for dynamic tooltips that updates every tick.
     * @param textBuilder new builder will be created every tick.
     * @param side if set to {@link Side#CLIENT}, text will be retrieved dynamically from client side and no syncing is required.
     *             if set to {@link Side#SERVER}, text will be retrieved dynamically from server side and will send packets to be synced in client side.
     */
    public R setDynamicHoverTooltip(Side side, Consumer<TextBuilder> textBuilder) {
        if (side == Side.CLIENT) {
            this.clientTooltipBuilder = textBuilder;
        } else this.serverTooltipBuilder = textBuilder;
        return this.thisWidget();
    }

    /**
     * Add textures to render in foreground. Last texture passed in will be rendered on top of all the others.
     * @param foregroundTextures textures
     */
    public R addForegroundTextures(TextureArea... foregroundTextures) {
        this.foregroundTextures.addAll(Arrays.asList(foregroundTextures));
        return this.thisWidget();
    }

    /**
     * Add textures to render in background. Last texture passed in will be rendered on top of all the others.
     * The order of calling these methods matters and determines the order the textures are rendered.
     * @param backgroundTextures textures to display in background.
     */
    public R addBackgroundTextures(TextureArea... backgroundTextures) {
        for (TextureArea textureArea : backgroundTextures) {
            this.backgroundTextures.put(this.backgroundIndex++,
                    new TextureAreaWrapper(textureArea.imageLocation, textureArea.offsetX, textureArea.offsetY, textureArea.imageWidth, textureArea.imageHeight) {
                @Override
                public void draw(int x, int y, int width, int height, int mouseX, int mouseY) {
                    textureArea.draw(x, y, width, height);
                }
            });
        }
        return this.thisWidget();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInForeground(int mouseX, int mouseY) {
        final Size size = this.getSize();
        final Position pos = this.getPosition();
        for (TextureArea textureArea : this.foregroundTextures)
            textureArea.draw(pos.x, pos.y, size.width, size.height);
        if (this.isMouseOverElement(mouseX, mouseY)) {
            final Int2ObjectAVLTreeMap<String> tooltips = new Int2ObjectAVLTreeMap<>(this.tooltips);
            this.getTooltips(mouseX, mouseY, new IntegerReference(this.tooltipIndex), tooltips);
            this.drawHoveringText(ItemStack.EMPTY, new ArrayList<>(tooltips.values()), 300, mouseX, mouseY);
        }
    }

    @SideOnly(Side.CLIENT)
    protected void getTooltips(int mouseX, int mouseY, IntegerReference index, Int2ObjectMap<String> tooltips) {
        if (this.clientTooltipBuilder != null) {
            final TextBuilder textBuilder = new TextBuilder();
            this.clientTooltipBuilder.accept(textBuilder);
            for (String tooltip : textBuilder.build())
                for (String text : tooltip.split("\\\\n"))
                    tooltips.put(index.getAndIncrement(1), text);
        }
        if (this.fromServerTooltipBuilder != null) {
            for (String tooltip : this.fromServerTooltipBuilder.build())
                for (String text : tooltip.split("\\\\n"))
                    tooltips.put(index.getAndIncrement(1), text);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInBackground(int mouseX, int mouseY, IRenderContext context) {
        final Size size = this.getSize();
        final Position pos = this.getPosition();
        GlStateManager.color(1, 1, 1, 1);
        final Int2ObjectMap<TextureArea> textures = new Int2ObjectAVLTreeMap<>(this.backgroundTextures);
        this.getBackgroundTextures(mouseX, mouseY, new IntegerReference(this.backgroundIndex), textures);
        for (TextureArea textureArea : textures.values()) {
            if (textureArea instanceof TextureAreaWrapper)
                ((TextureAreaWrapper) textureArea).draw(pos.x, pos.y, size.width, size.height, mouseX, mouseY);
        }
    }

    @SideOnly(Side.CLIENT)
    protected void getBackgroundTextures(int mouseX, int mouseY, IntegerReference index, Int2ObjectMap<TextureArea> textures) {}

    @Override
    public void handleClientAction(int id, PacketBuffer buffer) {
        if (id == 10)
            this.isActive = buffer.readBoolean();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void readUpdateInfo(int id, PacketBuffer buffer) {
        if (id == 10) {
            this.isActive = buffer.readBoolean();
        } else if (id == 11) {
            this.fromServerTooltipBuilder = TextBuilder.readFromBuffer(buffer);
        }
    }

    @Override
    public void detectAndSendChanges() {
        if (this.activeSupplier != null) {
            final boolean isActive = this.activeSupplier.getAsBoolean();
            if (isActive != this.isActive) {
                this.isActive = isActive;
                this.writeUpdateInfo(10, buffer -> buffer.writeBoolean(this.isActive));
            }
        }
        if (this.serverTooltipBuilder != null) {
            final TextBuilder textBuilder = new TextBuilder();
            this.serverTooltipBuilder.accept(textBuilder);
            this.writeUpdateInfo(11, textBuilder::writeToBuffer);
        }
    }

    public void setActive(boolean isActive) {
        this.isActive = isActive;
        if (isClientSide()) {
            this.writeClientAction(10, buffer -> buffer.writeBoolean(this.isActive));
        } else this.writeUpdateInfo(10, buffer -> buffer.writeBoolean(this.isActive));
    }

    public boolean isActive() {
        return this.isActive;
    }

    /**
     * To remove unchecked cast warnings spam.
     * @return this widget object.
     */
    protected R thisWidget() {
        return (R) this;
    }
}
