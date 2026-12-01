package tj.mui.widgets.impl;

import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.IRenderContext;
import gregtech.api.gui.resources.SizedTextureArea;
import gregtech.api.gui.resources.TextureArea;
import gregtech.api.util.Position;
import gregtech.api.util.Size;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import tj.mui.TJTextureArea;
import tj.mui.TextureAreaWrapper;
import tj.mui.widgets.ButtonWidget;
import tj.util.references.IntegerReference;

import java.util.EnumSet;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class TJCycleButtonWidget<T extends Enum<T>> extends ButtonWidget<TJCycleButtonWidget<T>> {

    private final Int2ObjectMap<Int2ObjectMap<String>> cycleTooltips = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectMap<Int2ObjectMap<TextureArea>> cycleBackgroundTextures = new Int2ObjectOpenHashMap<>();
    private final Supplier<? extends Enum<?>> cycleSupplier;
    private final EnumSet<? extends Enum<?>> cycles;
    private final Consumer<T> onCycle;
    private int index;

    public TJCycleButtonWidget(int x, int y, int width, int height, Class<T> cycles, Supplier<? extends Enum<?>> cycleSupplier, Consumer<T> onCycle) {
        this(x, y, width, height, EnumSet.allOf(cycles), cycleSupplier, onCycle);
    }

    public TJCycleButtonWidget(int x, int y, int width, int height, EnumSet<? extends Enum<?>> cycles, Supplier<? extends Enum<?>> cycleSupplier, Consumer<T> onCycle) {
        super(x, y, width, height);
        this.cycleSupplier = cycleSupplier;
        this.onCycle = onCycle;
        this.cycles = cycles;
        for (int i = 0; i < cycles.size(); i++) {
            this.cycleTooltips.put(i, new Int2ObjectAVLTreeMap<>());
            this.cycleBackgroundTextures.put(i, new Int2ObjectAVLTreeMap<>());
        }
        if (isClientSide()) {
            int i = 0;
            for (Enum<?> e : cycles) {
                if (e instanceof IStringSerializable) {
                    this.addHoverTooltip(i, ((IStringSerializable) e).getName());
                    this.addBackgroundTextures(i++, GuiTextures.VANILLA_BUTTON, TJTextureArea.lang(((IStringSerializable) e).getName()));
                }
            }
        }
    }


    /**
     * Add textures to render in background. Last texture passed in will be rendered on top of all the others.
     * The order of calling these methods matters and determines the order the textures are rendered.
     * @param cycleTextures textures to display in background.
     */
    public TJCycleButtonWidget<T> addCycleTextures(TextureArea... cycleTextures) {
        final double yOffset = 1.0 / this.cycles.size();
        for (TextureArea textureArea : cycleTextures) {
            this.backgroundTextures.put(this.backgroundIndex++,
                    new TextureAreaWrapper(textureArea.imageLocation, textureArea.offsetX, textureArea.offsetY, textureArea.imageWidth, textureArea.imageHeight) {
                @Override
                public void draw(int x, int y, int width, int height, int mouseX, int mouseY) {
                    if (textureArea instanceof SizedTextureArea) {
                        ((SizedTextureArea) textureArea).drawHorizontalCutSubArea(x, y, width, height,
                                isMouseOverElement(mouseX, mouseY) ? 0.5 : 0.0,
                                0.5);
                    } else textureArea.drawSubArea(x, y, width, height, 0.0, yOffset * index, 1.0, yOffset);
                }
            });
        }
        return this.thisWidget();
    }

    /**
     * Add textures to render in background. Last texture passed in will be rendered on top of all the others.
     * The order of calling these methods matters and determines the order the textures are rendered.
     * @param index these textures will be displayed if their cycle index is active or selected of this button
     * @param textures textures to display in background.
     */
    public TJCycleButtonWidget<T> addBackgroundTextures(int index, TextureArea... textures) {
        final Int2ObjectMap<TextureArea> backgroundTextures = this.cycleBackgroundTextures.get(index);
        for (TextureArea textureArea : textures) {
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
     * {@link #addHoverTooltip(String, Object)}, and {@link #addHoverTooltip(String)}
     * @param index these texts will be displayed if their cycle index is active or selected of this button
     */
    public TJCycleButtonWidget<T> addHoverTooltip(int index, String lang) {
        return this.addHoverTooltip(index, lang, new Object[0]);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     * {@link #addHoverTooltip(String, Object)}, and {@link #addHoverTooltip(String)}
     * @param index these texts will be displayed if their cycle index is active or selected of this button
     */
    public TJCycleButtonWidget<T> addHoverTooltip(int index, String lang, Object... args) {
        return this.addHoverTooltip(index, TextFormatting.WHITE, lang, args);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     * {@link #addHoverTooltip(String, Object)}, and {@link #addHoverTooltip(String)}
     * @param index these texts will be displayed if their cycle index is active or selected of this button
     */
    public TJCycleButtonWidget<T> addHoverTooltip(int index, TextFormatting textFormatting, String lang, Object... args) {
        if (isClientSide())
            lang = textFormatting.toString() + I18n.format(lang, args);
        this.cycleTooltips.get(index).put(this.tooltipIndex++, lang);
        return this.thisWidget();
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void getTooltips(int mouseX, int mouseY, IntegerReference index, Int2ObjectMap<String> tooltips) {
        super.getTooltips(mouseX, mouseY, index, tooltips);
        tooltips.putAll(this.cycleTooltips.get(this.index));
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
        textures.putAll(this.cycleBackgroundTextures.get(this.index));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (this.isActive && this.isMouseOverElement(mouseX, mouseY)) {
            this.playButtonClickSound();
            final int lastIndex = this.index;
            if (button == 0) {  // Left-Click
                this.index++;
            } else if (button == 1) { // Right-Click
                this.index--;
            }
            if (this.index >= this.cycles.size())
                this.index = 0;
            if (this.index < 0)
                this.index = this.cycles.size() - 1;
            if (lastIndex != this.index)
                this.writeClientAction(2, buffer -> buffer.writeInt(this.index));
            return true;
        }
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void readUpdateInfo(int id, PacketBuffer buffer) {
        super.readUpdateInfo(id, buffer);
        if (id == 4) {
            this.index = buffer.readInt();
        }
    }

    @Override
    public void handleClientAction(int id, PacketBuffer buffer) {
        super.handleClientAction(id, buffer);
        if (id == 2) {
            this.index = buffer.readInt();
            if (this.onCycle != null) {
                this.onCycle.accept((T) this.cycles.stream()
                        .filter(c -> c.ordinal() == this.index)
                        .findFirst()
                        .orElse(null));
            }
        }
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (this.cycleSupplier != null) {
            final int index = this.cycleSupplier.get().ordinal();
            if (index != this.index) {
                this.index = index;
                this.writeUpdateInfo(4, buffer -> buffer.writeInt(this.index));
            }
        }
    }
}
