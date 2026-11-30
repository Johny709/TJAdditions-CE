package tj.mui.widgets.impl;

import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.IRenderContext;
import gregtech.api.gui.resources.SizedTextureArea;
import gregtech.api.gui.resources.TextureArea;
import gregtech.api.util.Position;
import gregtech.api.util.Size;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import tj.mui.TJTextureArea;
import tj.mui.widgets.ButtonWidget;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class TJCycleButtonWidget<T extends Enum<T>> extends ButtonWidget<TJCycleButtonWidget<T>> {

    private final Int2ObjectMap<List<String>> cycleTooltips = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectMap<List<TextureArea>> cycleBackgroundTextures = new Int2ObjectOpenHashMap<>();
    private final List<TextureArea> cycleTextures = new ArrayList<>();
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
            this.cycleTooltips.put(i, new ArrayList<>());
            this.cycleBackgroundTextures.put(i, new ArrayList<>());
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

    public TJCycleButtonWidget<T> addCycleTextures(TextureArea... cycleTextures) {
        this.cycleTextures.addAll(Arrays.asList(cycleTextures));
        return this.thisWidget();
    }

    /**
     * These textures will be placed after {@link #addBackgroundTextures(TextureArea...)}, and {@link #addCycleTextures(TextureArea...)}
     * {@link #addHoverTooltip(String, Object)}, and {@link #addHoverTooltip(String)}
     * @param index these textures will be displayed if their cycle index is active or selected of this button
     */
    public TJCycleButtonWidget<T> addBackgroundTextures(int index, TextureArea... textures) {
        this.cycleBackgroundTextures.get(index).addAll(Arrays.asList(textures));
        return this.thisWidget();
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The text defined here will be placed after the ones in {@link #addHoverTooltip(TextFormatting, String, Object...)},
     * {@link #addHoverTooltip(String, Object)}, and {@link #addHoverTooltip(String)}
     * @param index these texts will be displayed if their cycle index is active or selected of this button
     */
    public TJCycleButtonWidget<T> addHoverTooltip(int index, String lang) {
        return this.addHoverTooltip(index, lang, new Object[0]);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The text defined here will be placed after the ones in {@link #addHoverTooltip(TextFormatting, String, Object...)},
     * {@link #addHoverTooltip(String, Object)}, and {@link #addHoverTooltip(String)}
     * @param index these texts will be displayed if their cycle index is active or selected of this button
     */
    public TJCycleButtonWidget<T> addHoverTooltip(int index, String lang, Object... args) {
        return this.addHoverTooltip(index, TextFormatting.WHITE, lang, args);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The text defined here will be placed after the ones in {@link #addHoverTooltip(TextFormatting, String, Object...)},
     * {@link #addHoverTooltip(String, Object)}, and {@link #addHoverTooltip(String)}
     * @param index these texts will be displayed if their cycle index is active or selected of this button
     */
    public TJCycleButtonWidget<T> addHoverTooltip(int index, TextFormatting textFormatting, String lang, Object... args) {
        if (isClientSide())
            lang = textFormatting.toString() + I18n.format(lang, args);
        this.cycleTooltips.get(index).add(lang);
        return this.thisWidget();
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void drawTooltips(int mouseX, int mouseY, List<String> tooltips) {
        super.drawTooltips(mouseX, mouseY, tooltips);
        tooltips.addAll(this.cycleTooltips.get(this.index));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInBackground(int mouseX, int mouseY, IRenderContext context) {
        super.drawInBackground(mouseX, mouseY, context);
        final Size size = this.getSize();
        final Position pos = this.getPosition();
        for (TextureArea textureArea : this.cycleTextures) {
            final double offsetY = 1.0 / this.cycles.size();
            if (textureArea instanceof SizedTextureArea) {
                ((SizedTextureArea) textureArea).drawHorizontalCutSubArea(pos.x, pos.y, size.width, size.height,
                        this.isMouseOverElement(mouseX, mouseY) ? 0.5 :
                                0.0, 0.5);
            } else textureArea.drawSubArea(pos.x, pos.y, size.width, size.height, 0.0, offsetY * this.index, 1.0, offsetY);
        }
        for (TextureArea textureArea : this.cycleBackgroundTextures.get(this.index)) {
            if (textureArea instanceof SizedTextureArea) {
                ((SizedTextureArea) textureArea).drawHorizontalCutSubArea(pos.x, pos.y, size.width, size.height,
                        this.isMouseOverElement(mouseX, mouseY) ? 0.5 :
                                0.0, 0.5);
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
