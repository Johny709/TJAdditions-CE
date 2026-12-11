package tj.mui.widgets.impl;

import com.mojang.realmsclient.gui.ChatFormatting;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.IRenderContext;
import gregtech.api.gui.Widget;
import gregtech.api.gui.igredient.IIngredientSlot;
import gregtech.api.recipes.CountableIngredient;
import gregtech.api.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.*;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Mouse;
import tj.TJ;
import tj.TJValues;
import tj.machines.controllers.GUIDisplayBuilder;
import tj.mui.TJGuiTextures;
import tj.mui.TJGuiUtils;
import tj.mui.widgets.TJWidget;
import tj.util.consumers.QuadConsumer;
import tj.util.consumers.TriConsumer;
import tj.util.text.TextUtils;
import tj.util.wrappers.GTFluidStackWrapper;
import tj.util.wrappers.GTItemStackWrapper;

import javax.annotation.Nonnull;
import java.awt.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * More advanced form of {@link gregtech.api.gui.widgets.AdvancedTextWidget} that can also display items {@link net.minecraft.item.ItemStack}
 * and fluids {@link net.minecraftforge.fluids.FluidStack}
 */
public class AdvancedDisplayWidget extends TJWidget<AdvancedDisplayWidget> implements IIngredientSlot {

    private final List<QuadConsumer<String, String, ClickData, EntityPlayer>> clickHandlers = new ArrayList<>();
    private final Consumer<GUIDisplayBuilder> textSupplier;
    private final int color;

    private List<TextComponentWrapper<?>> displayText = new ArrayList<>();
    private List<TextComponentWrapper<?>> hoverDisplayText;
    private String textId;
    private int maxWidthLimit;
    private int lastHoverX;
    private int lastHoverY;
    private int tick;

    @SideOnly(Side.CLIENT)
    private WrapScreen wrapScreen;

    public AdvancedDisplayWidget(int x, int y, Consumer<GUIDisplayBuilder> textSupplier, int color) {
        super(new Position(x, y), Size.ZERO);
        this.textSupplier = textSupplier;
        this.color = color;
    }

    public AdvancedDisplayWidget setMaxWidthLimit(int maxWidthLimit) {
        this.maxWidthLimit = maxWidthLimit;
        if (isClientSide()) {
            final Size size = this.updateComponentTextSize(this.displayText);
            if (this.getSize().getWidth() != size.getWidth() || this.getSize().getHeight() != size.getHeight())
                this.setSize(size);
        }
        return this;
    }

    public AdvancedDisplayWidget addClickHandler(BiConsumer<String, ClickData> clickHandler) {
        return this.addClickHandler((componentData, textId, clickData, player) ->
                clickHandler.accept(componentData, clickData));
    }

    public AdvancedDisplayWidget addClickHandler(TriConsumer<String, String, ClickData> clickHandler) {
        return this.addClickHandler((componentData, textId, clickData, player) ->
                clickHandler.accept(componentData, textId, clickData));
    }

    public AdvancedDisplayWidget addClickHandler(QuadConsumer<String, String, ClickData, EntityPlayer> clickHandler) {
        this.clickHandlers.add(clickHandler);
        return this.thisWidget();
    }

    public AdvancedDisplayWidget setTextId(String textId) {
        this.textId = textId;
        return this;
    }

    @SideOnly(Side.CLIENT)
    private void resizeWrapScreen() {
        if (sizes != null) {
            getWrapScreen().setWorldAndResolution(Minecraft.getMinecraft(), sizes.getScreenWidth(), sizes.getScreenHeight());
        }
    }

    @Override
    public void initWidget() {
        super.initWidget();
        if (isClientSide()) {
            resizeWrapScreen();
        }
    }

    @Override
    protected void onPositionUpdate() {
        super.onPositionUpdate();
        if (isClientSide()) {
            resizeWrapScreen();
        }
    }

    @Override
    public void detectAndSendChanges() {
        boolean areEqual = true;
        final GUIDisplayBuilder displayBuilder = new GUIDisplayBuilder(false);
        this.textSupplier.accept(displayBuilder);
        final List<TextComponentWrapper<?>> displayText = displayBuilder.getTextComponentWrappers();
        if (this.displayText != null && this.displayText.size() == displayText.size()) {
            for (int i = 0; i < displayText.size(); i++) {
                final TextComponentWrapper<?> textComponentWrapper = displayText.get(i);
                if (!textComponentWrapper.equals(this.displayText.get(i).getValue())) {
                    areEqual = false;
                    break;
                }
                final List<TextComponentWrapper<?>> hoverDisplayText = this.displayText.get(i).getAdvancedHoverComponent();
                final List<TextComponentWrapper<?>> innerDisplayText = textComponentWrapper.getAdvancedHoverComponent();
                if (hoverDisplayText != null && hoverDisplayText.size() == innerDisplayText.size()) {
                    for (int j = 0; j < innerDisplayText.size(); j++) {
                        final TextComponentWrapper<?> innerTextComponentWrapper = innerDisplayText.get(j);
                        if (!innerTextComponentWrapper.equals(hoverDisplayText.get(j).getValue())) {
                            areEqual = false;
                            break;
                        }
                    }
                }
            }
        } else areEqual = false;
        if (areEqual) return;
        this.displayText = displayText;
        this.writeUpdateInfo(1, buffer -> this.writeToBuffer(this.displayText, buffer));
    }

    private void writeToBuffer(List<TextComponentWrapper<?>> displayText, PacketBuffer buffer) {
        buffer.writeInt(displayText.size());
        for (TextComponentWrapper<?> textComponentWrapper : displayText) {
            if (textComponentWrapper.getValue() instanceof GTItemStackWrapper) {
                buffer.writeByte(1);
                ((GTItemStackWrapper) textComponentWrapper.getValue()).writeToBuffer(buffer);
            } else if (textComponentWrapper.getValue() instanceof GTFluidStackWrapper) {
                buffer.writeByte(2);
                ((GTFluidStackWrapper) textComponentWrapper.getValue()).writeToBuffer(buffer);
            } else if (textComponentWrapper.getValue() instanceof CountableIngredient) {
                final CountableIngredient ingredient = (CountableIngredient) textComponentWrapper.getValue();
                buffer.writeByte(3);
                buffer.writeInt(ingredient.getCount());
                buffer.writeInt(ingredient.getIngredient().getMatchingStacks().length);
                for (ItemStack stack : ingredient.getIngredient().getMatchingStacks())
                    buffer.writeItemStack(stack);
            } else if (textComponentWrapper.getValue() instanceof ITextComponent) {
                buffer.writeByte(4);
                buffer.writeString(ITextComponent.Serializer.componentToJson((ITextComponent) textComponentWrapper.getValue()));
            }
            buffer.writeInt(textComponentWrapper.getPriority());
            buffer.writeBoolean(textComponentWrapper.getAdvancedHoverComponent() != null);
            if (textComponentWrapper.getAdvancedHoverComponent() != null) {
                this.writeToBuffer(textComponentWrapper.getAdvancedHoverComponent(), buffer);
            }
        }
    }

    private void readFromBuffer(List<TextComponentWrapper<?>> displayText, PacketBuffer buffer) {
        final int count = buffer.readInt();
        for (int i = 0; i < count; i++) {
            TextComponentWrapper<?> componentWrapper = null;
            switch (buffer.readByte()) {
                case 1:
                    displayText.add(componentWrapper = new TextComponentWrapper<>(GTItemStackWrapper.readFromBuffer(buffer)).setPriority(buffer.readInt()));
                    break;
                case 2:
                    displayText.add(componentWrapper = new TextComponentWrapper<>(GTFluidStackWrapper.readFromBuffer(buffer)).setPriority(buffer.readInt()));
                    break;
                case 3:
                    final int count1 = buffer.readInt();
                    final int size = buffer.readInt();
                    final List<ItemStack> stacks = new ArrayList<>();
                    try {
                        for (int j = 0; j < size; j++) {
                            final ItemStack stack = buffer.readItemStack();
                            stack.setCount(Math.max(1, count1));
                            stacks.add(stack);
                        }
                    } catch (IOException e) {
                        TJ.logger.info(e.getMessage());
                    }
                    displayText.add(componentWrapper = new TextComponentWrapper<>(stacks).setPriority(buffer.readInt()));
                    break;
                case 4:
                    displayText.add(componentWrapper = new TextComponentWrapper<>(ITextComponent.Serializer.jsonToComponent(buffer.readString(Short.MAX_VALUE))).setPriority(buffer.readInt()));
                    break;
            }
            if (buffer.readBoolean()) {
                List<TextComponentWrapper<?>> componentWrappers = new ArrayList<>();
                this.readFromBuffer(componentWrappers, buffer);
                componentWrappers = this.formatDisplayText(componentWrappers);
                if (componentWrapper != null)
                    componentWrapper.setAdvancedHoverComponent(componentWrappers);
            }
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void updateScreen() {
        this.tick++;
        if (!this.isShiftDown() && this.hoverDisplayText != null) {
            this.hoverDisplayText = null;
            this.lastHoverX = 0;
            this.lastHoverY = 0;
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void readUpdateInfo(int id, PacketBuffer buffer) {
        if (id == 1) {
            this.displayText.clear();
            this.readFromBuffer(this.displayText, buffer);
            this.displayText = this.formatDisplayText(this.displayText);
            final Size size = this.updateComponentTextSize(this.displayText);
            if (this.getSize().getWidth() != size.getWidth() || this.getSize().getHeight() != size.getHeight())
                this.setSize(size);
        }
    }

    @Override
    public void handleClientAction(int id, PacketBuffer buffer) {
        super.handleClientAction(id, buffer);
        if (id == 1) {
            final EntityPlayer player = this.gui.entityPlayer;
            final ClickData clickData = ClickData.readFromBuf(buffer);
            final String textId = buffer.readString(Short.MAX_VALUE);
            final String componentData = buffer.readString(128);
            for (QuadConsumer<String, String, ClickData, EntityPlayer> clickHandler : this.clickHandlers) {
                clickHandler.accept(componentData, textId, clickData, player);
            }
        }
    }

    @SideOnly(Side.CLIENT)
    private Size updateComponentTextSize(List<TextComponentWrapper<?>> displayText) {
        int slot = 0;
        int totalHeight = 0;
        int maxStringWidth = 0;
        boolean stackApplied = false;
        final FontRenderer fontRenderer = Minecraft.getMinecraft().fontRenderer;
        for (TextComponentWrapper<?> component : displayText) {
            if (component.getValue() instanceof ITextComponent) {
                if (stackApplied) {
                    stackApplied = false;
                    totalHeight += 20;
                }
                maxStringWidth = Math.max(maxStringWidth, fontRenderer.getStringWidth(TextUtils.getFormattedText((ITextComponent) component.getValue()) + TextFormatting.RESET));
                totalHeight += 11;
            } else {
                if (slot++ > 8 || !stackApplied) {
                    slot = 0;
                    if (stackApplied)
                        totalHeight += 18;
                } else maxStringWidth = MathHelper.clamp(maxStringWidth + 3, 0, Integer.MAX_VALUE);
                stackApplied = true;
            }
        }
        if (stackApplied)
            totalHeight += 20;
        return new Size(maxStringWidth, totalHeight);
    }

    @Override
    protected void onSizeUpdate() {
        if (this.uiAccess != null) {
            this.uiAccess.notifySizeChange();
        }
    }

    @SideOnly(Side.CLIENT)
    private List<TextComponentWrapper<?>> formatDisplayText(List<TextComponentWrapper<?>> displayText) {
        final FontRenderer fontRenderer = Minecraft.getMinecraft().fontRenderer;
        final int maxTextWidthResult = this.maxWidthLimit == 0 ? Integer.MAX_VALUE : this.maxWidthLimit;
        return displayText.stream()
                .flatMap(component -> component.getValue() instanceof ITextComponent ? TextUtils.splitTextComponent((ITextComponent) component.getValue(), maxTextWidthResult, fontRenderer).stream()
                        .map(component2 -> new TextComponentWrapper<>(component2).setPriority(component.getPriority()).setAdvancedHoverComponent(component.getAdvancedHoverComponent()))
                        : Stream.of(component))
                .sorted(Comparator.comparingInt(TextComponentWrapper::getPriority))
                .collect(Collectors.toList());
    }

    @SideOnly(Side.CLIENT)
    private boolean handleCustomComponentClick(ITextComponent textComponent) {
        final Style style = textComponent.getStyle();
        if (style.getClickEvent() != null) {
            final ClickEvent clickEvent = style.getClickEvent();
            final String componentText = clickEvent.getValue();
            if (clickEvent.getAction() == ClickEvent.Action.OPEN_URL && componentText.startsWith("@!")) {
                final String rawText = componentText.substring(2);
                final ClickData clickData = new ClickData(Mouse.getEventButton(), isShiftDown(), isCtrlDown());
                writeClientAction(1, buf -> {
                    clickData.writeToBuf(buf);
                    buf.writeString(this.textId != null ? this.textId : "");
                    buf.writeString(rawText);
                });
                return true;
            }
        }
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        final TextComponentWrapper<?> textComponent = this.getTextUnderMouse(mouseX, mouseY, this.hoverDisplayText != null ? this.hoverDisplayText : this.displayText, this.hoverDisplayText != null);
        if (textComponent != null && textComponent.getValue() instanceof ITextComponent) {
            if (this.handleCustomComponentClick((ITextComponent) textComponent.getValue()) || this.getWrapScreen().handleComponentClick((ITextComponent) textComponent.getValue())) {
                this.playButtonClickSound();
                return true;
            }
        }
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInBackground(int mouseX, int mouseY, IRenderContext context) {
        this.drawDisplayText(this.getPosition().getX(), this.getPosition().getY(), this.displayText);
    }

    @SideOnly(Side.CLIENT)
    private void drawDisplayText(int x, int y, List<TextComponentWrapper<?>> displayText) {
        final FontRenderer fontRenderer = Minecraft.getMinecraft().fontRenderer;
        int slot = 0;
        int widthApplied = 0, heightApplied = 0;
        boolean stackApplied = false;
        for (TextComponentWrapper<?> component : displayText) {
            if (component.getValue() instanceof ITextComponent) {
                if (stackApplied) {
                    stackApplied = false;
                    widthApplied = 0;
                    heightApplied += 20;
                }
                fontRenderer.drawString(TextUtils.getFormattedText((ITextComponent) component.getValue()) + TextFormatting.RESET, x + widthApplied, y + heightApplied, color);
                heightApplied += 11;
            } else {
                if (slot++ > 8 || !stackApplied) {
                    slot = 0;
                    widthApplied = 0;
                    if (stackApplied)
                        heightApplied += 18;
                } else widthApplied += 18;
                stackApplied = true;
                if (component.getValue() instanceof GTItemStackWrapper) {
                    GuiTextures.SLOT.draw(x + widthApplied, y + heightApplied, 18, 18);
                    final GTItemStackWrapper itemStackWrapper = (GTItemStackWrapper) component.getValue();
                    TJGuiUtils.drawItemStack(x + widthApplied, y + heightApplied, itemStackWrapper.getItemStack(), itemStackWrapper.getCountLong());
                } else if (component.getValue() instanceof List<?>) {
                    GuiTextures.SLOT.draw(x + widthApplied, y + heightApplied, 18, 18);
                    Widget.drawItemStack(this.getItemStackOreDict((List<ItemStack>) component.getValue()), x + widthApplied + 1, y + heightApplied + 1, null);
                } else {
                    final GTFluidStackWrapper fluidStackWrapper = (GTFluidStackWrapper) component.getValue();
                    GuiTextures.FLUID_SLOT.draw(x + widthApplied, y + heightApplied, 18, 18);
                    TJGuiUtils.drawFluidStack(x + widthApplied, y + heightApplied, fluidStackWrapper.getFluidStack(), fluidStackWrapper.getCountLong());
                }
            }
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInForeground(int mouseX, int mouseY) {
        final boolean hovering = this.hoverDisplayText != null;
        final TextComponentWrapper<?> component = this.getTextUnderMouse(mouseX, mouseY, hovering ? this.hoverDisplayText : this.displayText, hovering);
        if (this.hoverDisplayText == null) {
            this.lastHoverX = mouseX;
            this.lastHoverY = mouseY;
            if (this.isShiftDown() && component != null)
                this.hoverDisplayText = component.getAdvancedHoverComponent();
        } else this.hoverDisplayText = this.getTextUnderMouse(this.lastHoverX, this.lastHoverY, this.displayText, false).getAdvancedHoverComponent();
        final List<TextComponentWrapper<?>> displayText = hovering ? this.hoverDisplayText
                : component != null && component.getAdvancedHoverComponent() != null && !component.getAdvancedHoverComponent().isEmpty() ? component.getAdvancedHoverComponent()
                : null;
        if (displayText != null) {
            final Size size = this.updateComponentTextSize(displayText);
            TJGuiTextures.TOOLTIP_BOX.draw(this.lastHoverX, this.lastHoverY, size.getWidth() + 7, size.getHeight() + 5);
            this.drawDisplayText(this.lastHoverX + 4, this.lastHoverY + 4, displayText);
        }
        if (component == null) return;
        if (component.getValue() instanceof ITextComponent) {
            this.getWrapScreen().handleComponentHover((ITextComponent) component.getValue(), mouseX, mouseY);
        } else if (component.getValue() instanceof TextComponentWrapper<?>) {
            TextComponentWrapper<?> subComponent = (TextComponentWrapper<?>) component.getValue();
            this.getWrapScreen().handleComponentHover((ITextComponent) subComponent.getValue(), mouseX, mouseY);
        }
    }

    @Override
    public Rectangle toRectangleBox() {
        return new Rectangle(this.getPosition().getX(), this.getPosition().getY(), this.maxWidthLimit, this.getSize().getHeight());
    }

    public String getTextId() {
        return this.textId;
    }

    @SideOnly(Side.CLIENT)
    private WrapScreen getWrapScreen() {
        if (this.wrapScreen == null)
            this.wrapScreen = new WrapScreen();
        return this.wrapScreen;
    }

    @SideOnly(Side.CLIENT)
    protected TextComponentWrapper<?> getTextUnderMouse(int mouseX, int mouseY, List<TextComponentWrapper<?>> displayText, boolean hover) {
        final FontRenderer fontRenderer = Minecraft.getMinecraft().fontRenderer;
        int slot = 0;
        int lastHeight = 0, lastWidth = 0;
        int heightApplied = 0, widthApplied = 0;
        boolean stackApplied = false;
        int x = this.getPosition().getX();
        int y = this.getPosition().getY();
        if (hover) {
            x += this.lastHoverX - x;
            y += this.lastHoverY - y;
        }
        for (TextComponentWrapper<?> component : displayText) {
            if (component.getValue() instanceof ITextComponent) {
                slot = 0;
                heightApplied += 11;
                if (stackApplied) {
                    stackApplied = false;
                    heightApplied += 2;
                }
                if (mouseY >= y + lastHeight && mouseY <= y + heightApplied) {
                    int currentOffset = 0;
                    final int mouseOffset = mouseX - x;
                    for (ITextComponent lineComponent : (ITextComponent) component.getValue()) {
                        currentOffset += fontRenderer.getStringWidth(lineComponent.getUnformattedComponentText());
                        if (currentOffset >= mouseOffset) {
                            return new TextComponentWrapper<>(lineComponent).setAdvancedHoverComponent(component.getAdvancedHoverComponent());
                        }
                    }
                }
            } else {
                if (slot++ > 8 || !stackApplied) {
                    slot = 0;
                    lastWidth = 0;
                    widthApplied = 0;
                    heightApplied += 18;
                } else lastHeight -= 18;
                stackApplied = true;
                widthApplied += 18;
                if (mouseX >= x + lastWidth && mouseX <= x + widthApplied && mouseY >= y + lastHeight && mouseY <= y + heightApplied) {
                    if (component.getValue() instanceof GTItemStackWrapper || component.getValue() instanceof List<?>) {
                        final ItemStack itemStack = component.getValue() instanceof GTItemStackWrapper ? ((GTItemStackWrapper) component.getValue()).getItemStack() :
                                this.getItemStackOreDict((List<ItemStack>) component.getValue());
                        final long count = component.getValue() instanceof GTItemStackWrapper ? ((GTItemStackWrapper) component.getValue()).getCountLong() : itemStack.getCount();
                        final List<String> tooltip = getItemToolTip(itemStack);
                        String name = itemStack.getDisplayName();
                        final ITextComponent hoverComponent = new TextComponentString("");
                        if (tooltip != null && !tooltip.isEmpty()) {
                            name = tooltip.get(0);
                            for (int j = 1; j < tooltip.size(); j++)
                                hoverComponent.appendText("\n" + tooltip.get(j));
                        }
                        return new TextComponentWrapper<>(new TextComponentWrapper<>(new TextComponentString("")
                                .setStyle(new Style().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentString(name)
                                        .appendSibling(hoverComponent)
                                        .appendText("\n" + I18n.format("tj.machine.universal.item_amount", TJValues.thousandFormat.format(count)))))))
                                .setAdvancedHoverComponent(Collections.singletonList(new TextComponentWrapper<>(itemStack))))
                                .setAdvancedHoverComponent(component.getAdvancedHoverComponent());
                    } else {
                        final GTFluidStackWrapper fluidStackWrapper = (GTFluidStackWrapper) component.getValue();
                        // Add chemical formula tooltip
                        String formula = FluidTooltipUtil.getFluidTooltip(fluidStackWrapper.getFluidStack());
                        formula = formula == null || formula.isEmpty() ? "" : "\n" + formula;
                        return new TextComponentWrapper<>(new TextComponentWrapper<>(new TextComponentString("")
                                .setStyle(new Style().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentString(fluidStackWrapper.getFluidStack().getLocalizedName())
                                        .appendText(ChatFormatting.GRAY + formula)
                                        .appendText("\n" + I18n.format("tj.machine.universal.fluid_amount", TJValues.thousandFormat.format(fluidStackWrapper.getCountLong())))))))
                                .setAdvancedHoverComponent(Collections.singletonList(new TextComponentWrapper<>(fluidStackWrapper.getFluidStack()))))
                                .setAdvancedHoverComponent(component.getAdvancedHoverComponent());
                    }
                }
            }
            lastWidth = widthApplied;
            lastHeight = heightApplied;
        }
        return null;
    }

    @Override
    public Object getIngredientOverMouse(int mouseX, int mouseY) {
        if (!this.isMouseOverElement(mouseX, mouseY))
            return null;
        final TextComponentWrapper<?> component = this.getTextUnderMouse(mouseX, mouseY, this.hoverDisplayText != null ? this.hoverDisplayText : this.displayText, this.hoverDisplayText != null);
        if (!(component instanceof TextComponentWrapper<?>) || !(component.getValue() instanceof TextComponentWrapper<?>))
            return null;
        final TextComponentWrapper<?> subComponent = (TextComponentWrapper<?>) component.getValue();
        if (subComponent.getAdvancedHoverComponent().isEmpty())
            return null;
        return subComponent.getAdvancedHoverComponent().get(0).getValue();
    }

    private ItemStack getItemStackOreDict(List<ItemStack> stacks) {
        final int index = Math.min(stacks.size() - 1, this.tick % (stacks.size() * 20) / 20);
        return stacks.get(index);
    }

    public static ITextComponent withButton(ITextComponent textComponent, String componentData) {
        Style style = textComponent.getStyle();
        style.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, "@!" + componentData));
        style.setColor(TextFormatting.YELLOW);
        return textComponent;
    }

    public static ITextComponent withButton(ITextComponent textComponent, String componentData, TextFormatting textFormatting) {
        Style style = textComponent.getStyle();
        style.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, "@!" + componentData));
        style.setColor(textFormatting);
        return textComponent;
    }

    /**
     * Used to call mc-related chat component handling code,
     * for example component hover rendering and default click handling
     */
    @SideOnly(Side.CLIENT)
    private static class WrapScreen extends GuiScreen {
        @Override
        public void handleComponentHover(@Nonnull ITextComponent component, int x, int y) {
            super.handleComponentHover(component, x, y);
        }

        @Override
        public boolean handleComponentClick(@Nonnull ITextComponent component) {
            return super.handleComponentClick(component);
        }

        @Override
        protected void drawHoveringText(@Nonnull List<String> textLines, int x, int y, @Nonnull FontRenderer font) {
            GuiUtils.drawHoveringText(textLines, x, y, width, height, 256, font);
        }
    }

    public static final class TextComponentWrapper<T> {

        private final T value;
        private int priority;
        private List<TextComponentWrapper<?>> advancedHoverComponent;

        public TextComponentWrapper(T value) {
            this.value = value;
        }

        public TextComponentWrapper<T> setPriority(int priority) {
            this.priority = priority;
            return this;
        }

        public TextComponentWrapper<T> setAdvancedHoverComponent(List<TextComponentWrapper<?>> advancedHoverComponent) {
            this.advancedHoverComponent = advancedHoverComponent;
            return this;
        }

        public T getValue() {
            return this.value;
        }

        public int getPriority() {
            return this.priority;
        }

        public List<TextComponentWrapper<?>> getAdvancedHoverComponent() {
            return this.advancedHoverComponent;
        }

        @Override
        public boolean equals(Object obj) {
            return super.equals(obj) || this.getValue().equals(obj);
        }
    }
}
