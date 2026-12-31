package tj.mui;

import appeng.core.Api;
import baubles.api.BaublesApi;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.widgets.*;
import gregtech.api.util.TextFormattingUtil;
import gregtech.api.util.function.BooleanConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import tj.TJValues;
import tj.integration.ae2.*;
import tj.items.handlers.FilteredItemStackHandler;
import tj.items.item.TJItems;
import tj.mui.widgets.ButtonWidget;
import tj.mui.widgets.TJModularUI;
import tj.mui.widgets.impl.*;
import tj.util.TJItemUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import java.awt.*;
import java.text.DecimalFormat;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Optional;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static gregtech.api.gui.GuiTextures.*;
import static gregtech.api.gui.resources.RenderUtil.setGlColorFromInt;


public final class TJGuiUtils {

    private TJGuiUtils() {}

    public static boolean isServer() {
        return FMLCommonHandler.instance().getEffectiveSide().isServer();
    }

    /**
     *
     * @param widgetGroup widget group for slots to get added to
     * @param inventoryPlayer inventory of player
     * @param x X position
     * @param y Y position
     * @param stacks the stacks used to open this GUI. this prevents the item being taken out from slot while GUI is open.
     * @return widget
     */
    public static WidgetGroup bindPlayerInventory(WidgetGroup widgetGroup, InventoryPlayer inventoryPlayer, int x, int y, ItemStack... stacks) {
        final IdentityHashMap<ItemStack, ItemStack> stackIdentityHashMap = new IdentityHashMap<>(Arrays.stream(stacks)
                .collect(Collectors.toMap(k -> k, v -> v)));
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                final ItemStack slotStack = inventoryPlayer.player.inventory.getStackInSlot(col + (row + 1) * 9);
                final boolean interact = slotStack.isEmpty() || !stackIdentityHashMap.containsKey(slotStack);
                widgetGroup.addWidget(new SlotWidget(inventoryPlayer, col + (row + 1) * 9, x + col * 18, y + row * 18, interact, interact)
                        .setBackgroundTexture(GuiTextures.SLOT)
                        .setLocationInfo(true, false));
            }
        }
        return bindPlayerHotbar(widgetGroup, inventoryPlayer, x, y + 58, stackIdentityHashMap);
    }

    private static WidgetGroup bindPlayerHotbar(WidgetGroup widgetGroup, InventoryPlayer inventoryPlayer, int x, int y, IdentityHashMap<ItemStack, ItemStack> stackIdentityHashMap) {
        for (int slot = 0; slot < 9; ++slot) {
            final ItemStack slotStack = inventoryPlayer.player.inventory.getStackInSlot(slot);
            final boolean interact = slotStack.isEmpty() || !stackIdentityHashMap.containsKey(slotStack);
            widgetGroup.addWidget(new SlotWidget(inventoryPlayer, slot, x + slot * 18, y, interact, interact)
                    .setBackgroundTexture(GuiTextures.SLOT)
                    .setLocationInfo(true, true));
        }
        return widgetGroup;
    }

    public static void drawFluidForGui(FluidStack contents, long fluidAmount, long tankCapacity, long startX, long startY, long widthT, long heightT) {
        widthT--;
        final Fluid fluid = contents.getFluid();
        final ResourceLocation fluidStill = fluid.getStill();
        final TextureAtlasSprite fluidStillSprite = Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(fluidStill.toString());
        final int fluidColor = fluid.getColor(contents);
        long scaledAmount = fluidAmount * widthT / Math.max(1, tankCapacity);
        if (fluidAmount > 0 && scaledAmount < 1) {
            scaledAmount = 1;
        }
        if (scaledAmount > widthT) {
            scaledAmount = widthT;
        }
        GlStateManager.enableBlend();
        Minecraft.getMinecraft().renderEngine.bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        setGlColorFromInt(fluidColor, 200);

        final long xTileCount = scaledAmount / 16;
        final long xRemainder = scaledAmount - xTileCount * 16;
        final long yTileCount = heightT / 16;
        final long yRemainder = heightT - yTileCount * 16;

        final long yStart = startY + heightT;

        for (long xTile = 0; xTile <= xTileCount; xTile++) {
            for (long yTile = 0; yTile <= yTileCount; yTile++) {
                final long width = xTile == xTileCount ? xRemainder : 16;
                final long height = yTile == yTileCount ? yRemainder : 16;
                final long x = startX + xTile * 16;
                final long y = yStart - (yTile + 1) * 16;
                if (width > 0 && height > 0) {
                    final long maskTop = 16 - height;
                    final long maskRight = 16 - width;

                    drawFluidTexture(x, y, fluidStillSprite, maskTop, maskRight, 0.0);
                }
            }
        }
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
    }

    private static void drawFluidTexture(double xCoord, double yCoord, TextureAtlasSprite textureSprite, long maskTop, long maskRight, double zLevel) {
        final double uMin = textureSprite.getMinU();
        double uMax = textureSprite.getMaxU();
        final double vMin = textureSprite.getMinV();
        double vMax = textureSprite.getMaxV();
        uMax = uMax - maskRight / 16.0 * (uMax - uMin);
        vMax = vMax - maskTop / 16.0 * (vMax - vMin);

        final Tessellator tessellator = Tessellator.getInstance();
        final BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(xCoord, yCoord + 16, zLevel).tex(uMin, vMax).endVertex();
        buffer.pos(xCoord + 16 - maskRight, yCoord + 16, zLevel).tex(uMax, vMax).endVertex();
        buffer.pos(xCoord + 16 - maskRight, yCoord + maskTop, zLevel).tex(uMax, vMin).endVertex();
        buffer.pos(xCoord, yCoord + maskTop, zLevel).tex(uMin, vMin).endVertex();
        tessellator.draw();
    }

    public static ItemStack getPatternMultiTool(EntityPlayer player) {
        return Optional.of(player.inventory.mainInventory)
                .map(inventory -> {
                    final ItemStack patternMultitool = TJItemUtils.getItemStackFromName("nae2:pattern_multiplier");
                    final ItemStack patternMultitool2 = TJItems.SUPER_PATTERN_MULTITOOL.maybeStack(1).orElse(ItemStack.EMPTY);
                    for (ItemStack stack : inventory)
                        if (stack.isItemEqual(patternMultitool) || stack.isItemEqual(patternMultitool2))
                            return stack;
                    final IItemHandlerModifiable baubleSlots = BaublesApi.getBaublesHandler(player);
                    for (int i = 0; i < baubleSlots.getSlots(); i++)
                        if (baubleSlots.getStackInSlot(i).isItemEqual(patternMultitool) || baubleSlots.getStackInSlot(i).isItemEqual(patternMultitool2))
                            return baubleSlots.getStackInSlot(i);
                    return ItemStack.EMPTY;
                }).get();
    }

    public static void createPatternMultiToolGUI(TJModularUI ui, ItemStack patternMultiTool, FilteredItemStackHandler multiUpgradeSlots, IItemHandler patternSlots, FilteredItemStackHandler multiPatternSlots, NBTTagCompound invTag) {
        if (!patternMultiTool.isEmpty()) {
            final boolean isUpgraded = patternMultiTool.isItemEqual(TJItems.SUPER_PATTERN_MULTITOOL.maybeStack(1).orElse(ItemStack.EMPTY));
            final SlotWidgetGroup multiPatternSlotGroup = new SlotWidgetGroup(-122, 14, 72, 162, 8, true)
                    .setItemStackTransfer(itemStack -> TJItemUtils.insertIntoItemHandler(patternSlots, itemStack, false))
                    .setItemHandler(multiPatternSlots);
            ui.widget(new TJImageWidget(-129, 0, 109, 222, GuiTextures.BORDERED_BACKGROUND))
                    .widget(new LabelWidget(-122, 4, "item.nae2.pattern_multiplier.name"))
                    .widget(new ButtonWidget<>(-122, 180, 18, 18, "*2", data ->
                            changePatternAmount(multiPatternSlots, multiPatternSlotGroup, m -> m * 2,
                                    () -> writePatternMultiToolToNBT(multiPatternSlots, invTag)))
                            .addHoverTooltip("gui.action.MULTIPLY_2.name")
                            .addHoverTooltip(TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.MULTIPLY_2.text"))
                    .widget(new ButtonWidget<>(-122, 198, 18, 18, "/2", data ->
                            changePatternAmount(multiPatternSlots, multiPatternSlotGroup, m -> m / 2,
                                    () -> writePatternMultiToolToNBT(multiPatternSlots, invTag)))
                            .addHoverTooltip("gui.action.DIVIDE_2.name")
                            .addHoverTooltip(TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.DIVIDE_2.text"))
                    .widget(new ButtonWidget<>(-104, 180, 18, 18, "*3", data ->
                            changePatternAmount(multiPatternSlots, multiPatternSlotGroup, m -> m * 3,
                                    () -> writePatternMultiToolToNBT(multiPatternSlots, invTag)))
                            .addHoverTooltip("gui.action.MULTIPLY_3.name")
                            .addHoverTooltip(TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.MULTIPLY_3.text"))
                    .widget(new ButtonWidget<>(-104, 198, 18, 18, "/3", data ->
                            changePatternAmount(multiPatternSlots, multiPatternSlotGroup, m -> m / 3,
                                    () -> writePatternMultiToolToNBT(multiPatternSlots, invTag)))
                            .addHoverTooltip("gui.action.DIVIDE_3.name")
                            .addHoverTooltip(TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.DIVIDE_3.text"))
                    .widget(new ButtonWidget<>(-86, 180, 18, 18, "+1", data ->
                            changePatternAmount(multiPatternSlots, multiPatternSlotGroup, m -> m + 1,
                                    () -> writePatternMultiToolToNBT(multiPatternSlots, invTag)))
                            .addHoverTooltip("gui.tooltips.appliedenergistics2.IncreaseByOne")
                            .addHoverTooltip(TextFormatting.GRAY, "gui.tooltips.appliedenergistics2.IncreaseByOneDesc"))
                    .widget(new ButtonWidget<>(-86, 198, 18, 18, "-1", data ->
                            changePatternAmount(multiPatternSlots, multiPatternSlotGroup, m -> m - 1,
                                    () -> writePatternMultiToolToNBT(multiPatternSlots, invTag)))
                            .addHoverTooltip("gui.tooltips.appliedenergistics2.DecreaseByOne")
                            .addHoverTooltip(TextFormatting.GRAY, "gui.tooltips.appliedenergistics2.DecreaseByOneDesc"))
                    .widget(new ButtonWidget<>(-68, 180, 36, 36, "X", data ->
                            clearPatterns(multiPatternSlots, () -> writePatternMultiToolToNBT(multiPatternSlots, invTag)))
                            .addHoverTooltip("nae2.pattern_multiplier.unencode")
                            .addHoverTooltip(TextFormatting.GRAY, "nae2.pattern_multiplier.unencode.desc"));
            if (isUpgraded) {
                multiPatternSlots.setSize(72);
                multiUpgradeSlots.setSize(7);
            }
            for (int i = 0; i < multiPatternSlots.getSlots(); i++) {
                final int index = i;
                multiPatternSlotGroup.addWidget(new AEPatternSlotWidget(multiPatternSlots, i, 18 * (i / 9), 18 * (i % 9))
                        .addBackgroundTextures(false, TJGuiTextures.BLANK_SLOT)
                        .addBackgroundTextures(true, GuiTextures.SLOT, TJGuiTextures.PATTERN_OVERLAY)
                        .setActiveSupplier(() -> index / 9 <= multiUpgradeSlots.getSlotsFilled())
                        .setSlotLocationInfo(true, false)
                        .setSlotGroup(multiPatternSlotGroup));
            }
            ui.widget(multiPatternSlotGroup);
            for (int i = 0; i < multiUpgradeSlots.getSlots(); i++) {
                ui.widget(new TJSlotWidget<>(multiUpgradeSlots, i, -46, 14 + (i * 18))
                        .addBackgroundTextures(GuiTextures.SLOT, TJGuiTextures.UPGRADE_OVERLAY));
            }
        } else {
            multiPatternSlots.setSize(0);
            multiUpgradeSlots.setSize(0);
        }
    }

    public static void writePatternMultiToolToNBT(IItemHandler itemHandler, NBTTagCompound compound) {
        final NBTTagList tagList = new NBTTagList();
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            final ItemStack stack = itemHandler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                final NBTTagCompound tagCompound = stack.serializeNBT();
                tagCompound.setInteger("Slot", i);
                tagList.appendTag(tagCompound);
            }
        }
        compound.setTag("Items", tagList);
    }

    public static void readPatternMultiToolNBT(IItemHandlerModifiable itemHandler, NBTTagList tagList) {
        for (int i = 0; i < tagList.tagCount(); i++) {
            final NBTTagCompound compound = tagList.getCompoundTagAt(i);
            if (compound.hasKey("Slot")) {
                final ItemStack patternStack = TJItemUtils.getItemStackFromName(compound.getString("id"), compound.getInteger("Count"), compound.getShort("Damage"));
                if (compound.hasKey("tag", Constants.NBT.TAG_COMPOUND))
                    patternStack.setTagCompound(compound.getCompoundTag("tag"));
                itemHandler.setStackInSlot(compound.getInteger("Slot"), patternStack);
            }
        }
    }

    public static void changePatternAmount(IItemHandler patternSlots, SlotWidgetGroup patternSlotWidgets, LongUnaryOperator multiplier, Runnable callback) {
        for (int i = 0; i < patternSlots.getSlots(); i++) {
            final ItemStack stack = patternSlots.getStackInSlot(i);
            final NBTTagCompound compound = stack.getTagCompound();
            if (stack.isEmpty() || compound == null) continue;
            final ResourceLocation resourcelocation = Item.REGISTRY.getNameForObject(stack.getItem());
            final String id = resourcelocation != null ? resourcelocation.toString() : "minecraft:air";
            final NBTTagList inputList = compound.getTagList(id.equals("ae2fc:dense_encoded_pattern") ? "Inputs" : "in", 10);
            final NBTTagList outputList = compound.getTagList(id.equals("ae2fc:dense_encoded_pattern") ? "Outputs" : "out", 10);
            final NBTTagList newInputList = new NBTTagList(), newOutputList = new NBTTagList();
            final Predicate<Boolean> setPatternInputs = simulate -> {
                for (int j = 0; j < inputList.tagCount(); j++) {
                    final NBTTagCompound patternCompound = inputList.getCompoundTagAt(j);
                    final long amount = patternCompound.hasKey("Cnt") ? patternCompound.getLong("Cnt") : patternCompound.getInteger("Count");
                    final long newAmount = multiplier.applyAsLong(amount);
                    if (patternCompound.isEmpty()) {
                        if (!simulate)
                            newInputList.appendTag(patternCompound);
                        continue;
                    }
                    if (newAmount > 0 && newAmount <= Integer.MAX_VALUE) {
                        if (!simulate) {
                            if (id.equals("ae2fc:dense_encoded_pattern")) {
                                patternCompound.setLong("Cnt", newAmount);
                            } else patternCompound.setInteger("Count", (int) newAmount);
                            newInputList.appendTag(patternCompound);
                        }
                    } else return false;
                }
                for (int j = 0; j < outputList.tagCount(); j++) {
                    final NBTTagCompound patternCompound = outputList.getCompoundTagAt(j);
                    final long amount = patternCompound.hasKey("Cnt") ? patternCompound.getLong("Cnt") : patternCompound.getInteger("Count");
                    final long newAmount = multiplier.applyAsLong(amount);
                    if (patternCompound.isEmpty()) {
                        if (!simulate)
                            newOutputList.appendTag(patternCompound);
                        continue;
                    }
                    if (newAmount > 0 && newAmount <= Integer.MAX_VALUE) {
                        if (!simulate) {
                            if (id.equals("ae2fc:dense_encoded_pattern")) {
                                patternCompound.setLong("Cnt", newAmount);
                            } else patternCompound.setInteger("Count", (int) newAmount);
                            newOutputList.appendTag(patternCompound);
                        }
                    } else return false;
                }
                if (!simulate) {
                    compound.setTag("in", newInputList);
                    compound.setTag("out", newOutputList);
                    if (id.equals("ae2fc:dense_encoded_pattern")) {
                        compound.setTag("Inputs", newInputList);
                        compound.setTag("Outputs", newOutputList);
                    }
                }
                return true;
            };
            if (setPatternInputs.test(true))
                setPatternInputs.test(false);
        }
        callback.run();
        patternSlotWidgets.getNativeWidgets().stream()
                .filter(widget -> widget instanceof TJSlotWidget<?>)
                .forEach(slot -> ((TJSlotWidget<?>) slot).forceUpdate());
    }

    public static void clearPatterns(IItemHandler patternSlots, Runnable callback) {
        for (int i = 0; i < patternSlots.getSlots(); i++) {
            ItemStack pattern = patternSlots.extractItem(i, Integer.MAX_VALUE, false);
            pattern = Api.INSTANCE.definitions().materials().blankPattern().maybeStack(pattern.getCount()).orElse(ItemStack.EMPTY);
            patternSlots.insertItem(i, pattern, false);
        }
        callback.run();
    }

    public static void updatePatterns(IItemHandler patternSlots) {
        final NonNullList<ItemStack> itemStacks = NonNullList.create();
        for (int i = 0; i < patternSlots.getSlots(); i++)
            itemStacks.add(patternSlots.extractItem(i, Integer.MAX_VALUE, false));
        for (int i = 0; i < patternSlots.getSlots(); i++)
            patternSlots.insertItem(i, itemStacks.get(i), false);
    }

    public static PanelWidgetGroup createPriorityPanel(IPrioritySetter config) {
        final NewTextFieldWidget<?> priorityTextField = new NewTextFieldWidget<>(27, 46, 141, 18,
                true, null, (text, id) -> config.setPriority(Long.parseLong(text)))
                .setValidator(TJValues::validatorAnyNumber)
                .setUpdateOnTyping(true)
                .setMaxStringLength(11);
        priorityTextField.setTextSupplier(() -> String.valueOf(config.getPriority()));
        final PanelWidgetGroup panelWidgetGroup = new PanelWidgetGroup(0, 0, 198, 100, GuiTextures.BORDERED_BACKGROUND);
        return panelWidgetGroup
                .addSubWidget(new LabelWidget(7, 7, "gui.appliedenergistics2.Priority"))
                .addSubWidget(priorityTextField)
                .addSubWidget(new ButtonWidget<>(182, 4, 12, 12, "", clickData -> panelWidgetGroup.closePanel())
                        .addHoverTooltip("tj.machine.universal.close_panel")
                        .addBackgroundTextures(GuiTextures.BUTTON_CLEAR_GRID))
                .addSubWidget(new ButtonWidget<>(7, 20, 31, 20, "+1", clickData ->
                        config.setPriority(config.getPriority() + 1L)))
                .addSubWidget(new ButtonWidget<>(43, 20, 38, 20, "+10", clickData ->
                        config.setPriority(config.getPriority() + 10L)))
                .addSubWidget(new ButtonWidget<>(86, 20, 45, 20, "+100", clickData ->
                        config.setPriority(config.getPriority() + 100L)))
                .addSubWidget(new ButtonWidget<>(136, 20, 52, 20, "+1000", clickData ->
                        config.setPriority(config.getPriority() + 1000L)))
                .addSubWidget(new ButtonWidget<>(7, 46, 18, 18, "*2", clickData ->
                        config.setPriority(config.getPriority() * 2L)))
                .addSubWidget(new ButtonWidget<>(7, 70, 31, 20, "-1", clickData ->
                        config.setPriority(config.getPriority() - 1L)))
                .addSubWidget(new ButtonWidget<>(43, 70, 38, 20, "-10", clickData ->
                        config.setPriority(config.getPriority() - 10L)))
                .addSubWidget(new ButtonWidget<>(86, 70, 45, 20, "-100", clickData ->
                        config.setPriority(config.getPriority() - 100L)))
                .addSubWidget(new ButtonWidget<>(136, 70, 52, 20, "-1000", clickData ->
                        config.setPriority(config.getPriority() - 1000L)))
                .addSubWidget(new ButtonWidget<>(170, 46, 18, 18, "/2", clickData ->
                        config.setPriority(config.getPriority() / 2)));
    }

    public static PanelWidgetGroup createTickPanel(ITickSetter config) {
        final NewTextFieldWidget<?> priorityTextField = new NewTextFieldWidget<>(27, 46, 141, 18,
                true, null, (text, id) -> config.setTickTime(Long.parseLong(text)))
                .setValidator(TJValues::validatorPositiveNumber)
                .setUpdateOnTyping(true)
                .setMaxStringLength(11);
        priorityTextField.setTextSupplier(() -> String.valueOf(config.getTickTime()));
        final PanelWidgetGroup panelWidgetGroup = new PanelWidgetGroup(0, 0, 198, 100, GuiTextures.BORDERED_BACKGROUND);
        return panelWidgetGroup
                .addSubWidget(new LabelWidget(7, 7, "machine.universal.ticks.operation"))
                .addSubWidget(priorityTextField)
                .addSubWidget(new ButtonWidget<>(182, 4, 12, 12, "", clickData -> panelWidgetGroup.closePanel())
                        .addHoverTooltip("tj.machine.universal.close_panel")
                        .addBackgroundTextures(GuiTextures.BUTTON_CLEAR_GRID))
                .addSubWidget(new ButtonWidget<>(7, 20, 31, 20, "+1", clickData ->
                        config.setTickTime(config.getTickTime() + 1L)))
                .addSubWidget(new ButtonWidget<>(43, 20, 38, 20, "+10", clickData ->
                        config.setTickTime(config.getTickTime() + 10L)))
                .addSubWidget(new ButtonWidget<>(86, 20, 45, 20, "+100", clickData ->
                        config.setTickTime(config.getTickTime() + 100L)))
                .addSubWidget(new ButtonWidget<>(136, 20, 52, 20, "+1000", clickData ->
                        config.setTickTime(config.getTickTime() + 1000L)))
                .addSubWidget(new ButtonWidget<>(7, 46, 18, 18, "*2", clickData ->
                        config.setTickTime(config.getTickTime() * 2L)))
                .addSubWidget(new ButtonWidget<>(7, 70, 31, 20, "-1", clickData ->
                        config.setTickTime(config.getTickTime() - 1L)))
                .addSubWidget(new ButtonWidget<>(43, 70, 38, 20, "-10", clickData ->
                        config.setTickTime(config.getTickTime() - 10L)))
                .addSubWidget(new ButtonWidget<>(86, 70, 45, 20, "-100", clickData ->
                        config.setTickTime(config.getTickTime() - 100L)))
                .addSubWidget(new ButtonWidget<>(136, 70, 52, 20, "-1000", clickData ->
                        config.setTickTime(config.getTickTime() - 1000L)))
                .addSubWidget(new ButtonWidget<>(170, 46, 18, 18, "/2", clickData ->
                        config.setTickTime(config.getTickTime() / 2)));
    }

    public static PanelWidgetGroup createThroughputPanel(IThroughputSetter config) {
        final NewTextFieldWidget<?> priorityTextField = new NewTextFieldWidget<>(27, 46, 141, 18,
                true, null, (text, id) -> config.setThroughput(Long.parseLong(text)))
                .setValidator(TJValues::validatorPositiveNumber)
                .setUpdateOnTyping(true)
                .setMaxStringLength(11);
        priorityTextField.setTextSupplier(() -> String.valueOf(config.getThroughput()));
        final PanelWidgetGroup panelWidgetGroup = new PanelWidgetGroup(0, 0, 198, 100, GuiTextures.BORDERED_BACKGROUND);
        return panelWidgetGroup
                .addSubWidget(new LabelWidget(7, 7, "tj.machine.universal.throughput.operation"))
                .addSubWidget(priorityTextField)
                .addSubWidget(new ButtonWidget<>(182, 4, 12, 12, "", clickData -> panelWidgetGroup.closePanel())
                        .addHoverTooltip("tj.machine.universal.close_panel")
                        .addBackgroundTextures(GuiTextures.BUTTON_CLEAR_GRID))
                .addSubWidget(new ButtonWidget<>(7, 20, 31, 20, "+1", clickData ->
                        config.setThroughput(config.getThroughput() + 1.0)))
                .addSubWidget(new ButtonWidget<>(43, 20, 38, 20, "+10", clickData ->
                        config.setThroughput(config.getThroughput() + 10.0)))
                .addSubWidget(new ButtonWidget<>(86, 20, 45, 20, "+100", clickData ->
                        config.setThroughput(config.getThroughput() + 100.0)))
                .addSubWidget(new ButtonWidget<>(136, 20, 52, 20, "+1000", clickData ->
                        config.setThroughput(config.getThroughput() + 1000.0)))
                .addSubWidget(new ButtonWidget<>(7, 46, 18, 18, "*2", clickData ->
                        config.setThroughput(config.getThroughput() * 2.0)))
                .addSubWidget(new ButtonWidget<>(7, 70, 31, 20, "-1", clickData ->
                        config.setThroughput(config.getThroughput() - 1.0)))
                .addSubWidget(new ButtonWidget<>(43, 70, 38, 20, "-10", clickData ->
                        config.setThroughput(config.getThroughput() - 10.0)))
                .addSubWidget(new ButtonWidget<>(86, 70, 45, 20, "-100", clickData ->
                        config.setThroughput(config.getThroughput() - 100.0)))
                .addSubWidget(new ButtonWidget<>(136, 70, 52, 20, "-1000", clickData ->
                        config.setThroughput(config.getThroughput() - 1000.0)))
                .addSubWidget(new ButtonWidget<>(170, 46, 18, 18, "/2", clickData ->
                        config.setThroughput(config.getThroughput() / 2.0)));
    }

    public static PanelWidgetGroup createItemConfigPanel(IItemConfigSetter config, SelectionWidgetGroup selectionWidgetGroup) {
        final NewTextFieldWidget<?> itemCountTextField = new NewTextFieldWidget<>(27, 46, 141, 18,
                true, null, (text, id) -> config.setItemCount(Long.parseLong(text), Integer.parseInt(id)))
                .setValidator(TJValues::validatorPositiveNumber)
                .setUpdateOnTyping(true)
                .setMaxStringLength(11);
        itemCountTextField.setTextSupplier(() -> String.valueOf(config.getItemCount((int) itemCountTextField.getTextIdLong())));
        final PanelWidgetGroup panelWidgetGroup = new PanelWidgetGroup(0, 0, 198, 100, GuiTextures.BORDERED_BACKGROUND);
        selectionWidgetGroup.setIndexListener((index, button) -> {
            if (index >= 0 && button == 0) {
                itemCountTextField.setTextIdLong(index);
                panelWidgetGroup.openPanel();
            } else panelWidgetGroup.closePanel();
        });
        return panelWidgetGroup.addSubWidget(new AdvancedTextWidget(7, 7, textList ->
                        textList.add(new TextComponentTranslation("tj.machine.universal.slot_amount.item", selectionWidgetGroup.getIndex())),
                        0x404040))
                .addSubWidget(itemCountTextField)
                .addSubWidget(new ButtonWidget<>(182, 4, 12, 12, "", clickData -> panelWidgetGroup.closePanel())
                        .addHoverTooltip("tj.machine.universal.close_panel")
                        .addBackgroundTextures(GuiTextures.BUTTON_CLEAR_GRID))
                .addSubWidget(new ButtonWidget<>(7, 20, 31, 20, "+1", clickData ->
                        config.setItemCount(config.getItemCount(selectionWidgetGroup.getIndex()) + 1,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(43, 20, 38, 20, "+10", clickData ->
                        config.setItemCount(config.getItemCount(selectionWidgetGroup.getIndex()) + 10,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(86, 20, 45, 20, "+100", clickData ->
                        config.setItemCount(config.getItemCount(selectionWidgetGroup.getIndex()) + 100,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(136, 20, 52, 20, "+1000", clickData ->
                        config.setItemCount(config.getItemCount(selectionWidgetGroup.getIndex()) + 1000,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(7, 46, 18, 18, "*2", clickData ->
                        config.setItemCount(config.getItemCount(selectionWidgetGroup.getIndex()) * 2L,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(7, 70, 31, 20, "-1", clickData ->
                        config.setItemCount(config.getItemCount(selectionWidgetGroup.getIndex()) - 1,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(43, 70, 38, 20, "-10", clickData ->
                        config.setItemCount(config.getItemCount(selectionWidgetGroup.getIndex()) - 10,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(86, 70, 45, 20, "-100", clickData ->
                        config.setItemCount(config.getItemCount(selectionWidgetGroup.getIndex()) - 100,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(136, 70, 52, 20, "-1000", clickData ->
                        config.setItemCount(config.getItemCount(selectionWidgetGroup.getIndex()) - 1000,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(170, 46, 18, 18, "/2", clickData ->
                        config.setItemCount(config.getItemCount(selectionWidgetGroup.getIndex()) / 2,
                                selectionWidgetGroup.getIndex())));
    }

    public static PanelWidgetGroup createFluidConfigPanel(IFluidConfigSetter config, SelectionWidgetGroup selectionWidgetGroup) {
        final NewTextFieldWidget<?> itemCountTextField = new NewTextFieldWidget<>(27, 46, 141, 18,
                true, null, (text, id) -> config.setFluidCount(Long.parseLong(text), Integer.parseInt(id)))
                .setValidator(TJValues::validatorPositiveNumber)
                .setUpdateOnTyping(true)
                .setMaxStringLength(11);
        itemCountTextField.setTextSupplier(() -> String.valueOf(config.getFluidCount((int) itemCountTextField.getTextIdLong())));
        final PanelWidgetGroup panelWidgetGroup = new PanelWidgetGroup(0, 0, 198, 100, GuiTextures.BORDERED_BACKGROUND);
        selectionWidgetGroup.setIndexListener((index, button) -> {
            if (index >= 0 && button == 0) {
                itemCountTextField.setTextIdLong(index);
                panelWidgetGroup.openPanel();
            } else panelWidgetGroup.closePanel();
        });
        return panelWidgetGroup.addSubWidget(new AdvancedTextWidget(7, 7, textList ->
                        textList.add(new TextComponentTranslation("tj.machine.universal.slot_amount.fluid", selectionWidgetGroup.getIndex())),
                        0x404040))
                .addSubWidget(itemCountTextField)
                .addSubWidget(new ButtonWidget<>(182, 4, 12, 12, "", clickData -> panelWidgetGroup.closePanel())
                        .addHoverTooltip("tj.machine.universal.close_panel")
                        .addBackgroundTextures(GuiTextures.BUTTON_CLEAR_GRID))
                .addSubWidget(new ButtonWidget<>(7, 20, 31, 20, "+1", clickData ->
                        config.setFluidCount(config.getFluidCount(selectionWidgetGroup.getIndex()) + 1,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(43, 20, 38, 20, "+10", clickData ->
                        config.setFluidCount(config.getFluidCount(selectionWidgetGroup.getIndex()) + 10,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(86, 20, 45, 20, "+100", clickData ->
                        config.setFluidCount(config.getFluidCount(selectionWidgetGroup.getIndex()) + 100,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(136, 20, 52, 20, "+1000", clickData ->
                        config.setFluidCount(config.getFluidCount(selectionWidgetGroup.getIndex()) + 1000,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(7, 46, 18, 18, "*2", clickData ->
                        config.setFluidCount(config.getFluidCount(selectionWidgetGroup.getIndex()) * 2L,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(7, 70, 31, 20, "-1", clickData ->
                        config.setFluidCount(config.getFluidCount(selectionWidgetGroup.getIndex()) - 1,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(43, 70, 38, 20, "-10", clickData ->
                        config.setFluidCount(config.getFluidCount(selectionWidgetGroup.getIndex()) - 10,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(86, 70, 45, 20, "-100", clickData ->
                        config.setFluidCount(config.getFluidCount(selectionWidgetGroup.getIndex()) - 100,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(136, 70, 52, 20, "-1000", clickData ->
                        config.setFluidCount(config.getFluidCount(selectionWidgetGroup.getIndex()) - 1000,
                                selectionWidgetGroup.getIndex())))
                .addSubWidget(new ButtonWidget<>(170, 46, 18, 18, "/2", clickData ->
                        config.setFluidCount(config.getFluidCount(selectionWidgetGroup.getIndex()) / 2,
                                selectionWidgetGroup.getIndex())));
    }

    public static PanelWidgetGroup createFailPanel(EntityPlayer player) {
        final PanelWidgetGroup failPanel = new PanelWidgetGroup(0, 61, 182, 40, BORDERED_BACKGROUND);
        failPanel.setOpenPanelListener(open -> {
            if (open)
                player.sendMessage(new TextComponentTranslation("metaitem.ender_cover.operation_false"));
        });
        failPanel.addWidget(new TJToggleButtonWidget(3, 19, 176, 18, () -> false, (BooleanConsumer) b -> failPanel.closePanel())
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("machine.universal.ok")));
        failPanel.addWidget(new AdvancedTextWidget(30, 4, textList ->
                textList.add(new TextComponentTranslation("metaitem.ender_cover.operation_false")), 0x404040));
        return failPanel;
    }

    public static PanelWidgetGroup createSearchFlagPanel(int[] patternFlags) {
        final PanelWidgetGroup widgetGroup = new PanelWidgetGroup(112, 47, 60, 92, BORDERED_BACKGROUND);
        widgetGroup.addWidget(new TJImageWidget(3, 71, 54, 18, DISPLAY));
        widgetGroup.addWidget(new AdvancedTextWidget(5, 76, textList ->
                textList.add(new TextComponentTranslation("string.regex.flag", TJValues.getFlags(patternFlags))), 0x404040));
        widgetGroup.addWidget(new ButtonWidget<>(44, 4, 12, 12, "", clickData -> widgetGroup.closePanel())
                .addHoverTooltip("tj.machine.universal.close_panel")
                .addBackgroundTextures(GuiTextures.BUTTON_CLEAR_GRID));
        widgetGroup.addWidget(new TJToggleButtonWidget(3, 20, 18, 18)
                .setToggleButtonResponder((pressed, s) -> patternFlags[0] = pressed ? Pattern.UNIX_LINES : 0)
                .addHoverTooltip("string.regex.pattern.unix_lines")
                .setButtonSupplier(() -> patternFlags[0] != 0)
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("string.regex.pattern.unix_lines.flag")));
        widgetGroup.addWidget(new TJToggleButtonWidget(21, 20, 18, 18)
                .setToggleButtonResponder((pressed, s) -> patternFlags[1] = pressed ? Pattern.CASE_INSENSITIVE : 0)
                .addHoverTooltip("string.regex.pattern.case_insensitive")
                .setButtonSupplier(() -> patternFlags[1] != 0)
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("string.regex.pattern.case_insensitive.flag")));
        widgetGroup.addWidget(new TJToggleButtonWidget(39, 20, 18, 18)
                .setToggleButtonResponder((pressed, s) -> patternFlags[2] = pressed ? Pattern.COMMENTS : 0)
                .addHoverTooltip("string.regex.pattern.comments")
                .setButtonSupplier(() -> patternFlags[2] != 0)
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("string.regex.pattern.comments.flag")));
        widgetGroup.addWidget(new TJToggleButtonWidget(3, 35, 18, 18)
                .setToggleButtonResponder((pressed, s) -> patternFlags[3] = pressed ? Pattern.MULTILINE : 0)
                .addHoverTooltip("string.regex.pattern.multiline")
                .setButtonSupplier(() -> patternFlags[3] != 0)
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("string.regex.pattern.multiline.flag")));
        widgetGroup.addWidget(new TJToggleButtonWidget(21, 35, 18, 18)
                .setToggleButtonResponder((pressed, s) -> patternFlags[4] = pressed ? Pattern.LITERAL : 0)
                .addHoverTooltip("string.regex.pattern.literal")
                .setButtonSupplier(() -> patternFlags[4] != 0)
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("string.regex.pattern.literal.flag")));
        widgetGroup.addWidget(new TJToggleButtonWidget(39, 35, 18, 18)
                .setToggleButtonResponder((pressed, s) -> patternFlags[5] = pressed ? Pattern.DOTALL : 0)
                .addHoverTooltip("string.regex.pattern.dotall")
                .setButtonSupplier(() -> patternFlags[5] != 0)
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("string.regex.pattern.dotall.flag")));
        widgetGroup.addWidget(new TJToggleButtonWidget(3, 53, 18, 18)
                .setToggleButtonResponder((pressed, s) -> patternFlags[6] = pressed ? Pattern.UNICODE_CASE : 0)
                .addHoverTooltip("string.regex.pattern.unicode_case")
                .setButtonSupplier(() -> patternFlags[6] != 0)
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("string.regex.pattern.unicode_case.flag")));
        widgetGroup.addWidget(new TJToggleButtonWidget(21, 53, 18, 18)
                .setToggleButtonResponder((pressed, s) -> patternFlags[7] = pressed ? Pattern.CANON_EQ : 0)
                .addHoverTooltip("string.regex.pattern.canon_eq")
                .setButtonSupplier(() -> patternFlags[7] != 0)
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("string.regex.pattern.canon_eq.flag")));
        widgetGroup.addWidget(new TJToggleButtonWidget(39, 53, 18, 18)
                .setToggleButtonResponder((pressed, s) -> patternFlags[8] = pressed ? Pattern.UNICODE_CHARACTER_CLASS : 0)
                .addHoverTooltip("string.regex.pattern.unicode_character_class")
                .setButtonSupplier(() -> patternFlags[8] != 0)
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("string.regex.pattern.unicode_character_class.flag")));
        return widgetGroup;
    }

    @SideOnly(Side.CLIENT)
    public static void draw(double x, double y, int width, int height, ResourceLocation imageLocation) {
        drawSubArea(x, y, width, height, 0.0, 0.0, 1.0, 1.0, imageLocation);
    }

    @SideOnly(Side.CLIENT)
    public static void drawSubArea(double x,
                                   double y,
                                   int width,
                                   int height,
                                   double drawnU,
                                   double drawnV,
                                   double drawnWidth,
                                   double drawnHeight,
                                   ResourceLocation imageLocation) {
        //sub area is just different width and height
        double imageU = 0.0 + (drawnU);
        double imageV = 0.0 + (drawnV);
        Minecraft.getMinecraft().renderEngine.bindTexture(imageLocation);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder bufferbuilder = tessellator.getBuffer();
        bufferbuilder.begin(7, DefaultVertexFormats.POSITION_TEX);
        bufferbuilder.pos(x, y + height, 0.0D).tex(imageU, imageV + drawnHeight).endVertex();
        bufferbuilder.pos(x + width, y + height, 0.0D).tex(imageU + drawnWidth, imageV + drawnHeight).endVertex();
        bufferbuilder.pos(x + width, y, 0.0D).tex(imageU + drawnWidth, imageV).endVertex();
        bufferbuilder.pos(x, y, 0.0D).tex(imageU, imageV).endVertex();
        tessellator.draw();
    }

    @SideOnly(Side.CLIENT)
    public static void drawItemStack(int x, int y, ItemStack itemStack, long amount) {
        drawItemStack(x, y, itemStack, amount, 18, 18, null);
    }

    @SideOnly(Side.CLIENT)
    public static void drawItemStack(int x, int y, ItemStack itemStack, long amount, int width, int height) {
        drawItemStack(x, y, itemStack, amount, width, height, null);
    }

    @SideOnly(Side.CLIENT)
    public static void drawItemStack(int x, int y, @Nonnull ItemStack itemStack, long amount, int width, int height, @Nullable String altTxt) {
        final Minecraft mc = Minecraft.getMinecraft();
        final RenderItem itemRender = mc.getRenderItem();
        final int prevAmount = itemStack.getCount();
        final double scaleWidth = width / 18.0;
        final double scaleHeight = height / 18.0;
        x = (int) Math.round((x + 1) / scaleWidth);
        y = (int) Math.round((y + 1) / scaleHeight);
        itemStack.setCount(1);
        GlStateManager.pushMatrix();
        GlStateManager.color(1F, 1F, 1F, 1F);
        RenderHelper.enableGUIStandardItemLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0f, 240.0f);
        GlStateManager.scale(scaleWidth, scaleHeight, 1);
        itemRender.renderItemAndEffectIntoGUI(itemStack, x, y);
        itemRender.renderItemOverlayIntoGUI(mc.fontRenderer, itemStack, x, y, altTxt);
        GlStateManager.disableDepth();
        GlStateManager.scale(0.6, 0.6, 1.2);
        GlStateManager.translate(4, 18, 0);
        if (amount > 1) {
            final FontRenderer fontRenderer = mc.fontRenderer;
            final String s = TextFormattingUtil.formatLongToCompactString(amount, 4);
            fontRenderer.drawStringWithShadow(s, x / 0.6f - fontRenderer.getStringWidth(s) + 21, y / 0.6f, 0xFFFFFF);
        }
        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
        itemStack.setCount(prevAmount);
    }

    @SideOnly(Side.CLIENT)
    public static void drawFluidStack(int x, int y, @Nullable FluidStack fluidStack, long amount) {
       drawFluidStack(x, y, fluidStack, amount, 18, 18);
    }

    @SideOnly(Side.CLIENT)
    public static void drawFluidStack(int x, int y, @Nullable FluidStack fluidStack, long amount, int width, int height) {
        final FontRenderer fontRenderer = Minecraft.getMinecraft().fontRenderer;
        GlStateManager.pushMatrix();
        if (fluidStack != null)
            TJGuiUtils.drawFluidForGui(fluidStack, amount, amount, x + 1, y + 1, width - 1, height - 2);
        GlStateManager.translate(width - 18, height - 18, 1);
        GlStateManager.scale(0.6, 0.6, 1.2);
        final String s = TextFormattingUtil.formatLongToCompactString(amount, 4) + "L";
        fontRenderer.drawStringWithShadow(s, (x + 6) / 0.6f - fontRenderer.getStringWidth(s) + 21, (y + 12) / 0.6f, 0xFFFFFF);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    @SideOnly(Side.CLIENT)
    public static Dimension getBarSize(String name,
                                       String progressStr,
                                       String maxProgressStr,
                                       String progressSuffixStr,
                                       String maxProgressSuffixStr,
                                       String decimalFormat) {
        final int text = Minecraft.getMinecraft().fontRenderer.getStringWidth(name + " ");
        final double progress = Double.parseDouble(progressStr);
        final double  maxProgress = Double.parseDouble(maxProgressStr);
        final DecimalFormat progressFormat = new DecimalFormat(decimalFormat);
        final String percentage = String.format("%s%%", TJValues.thousandFormat.format(progress / maxProgress * 100));
        final int progressWidth = Minecraft.getMinecraft().fontRenderer.getStringWidth(progressFormat.format(progress));
        final int slash = Minecraft.getMinecraft().fontRenderer.getStringWidth(" / ");
        final int maxProgressWidth = Minecraft.getMinecraft().fontRenderer.getStringWidth(progressFormat.format(maxProgress));
        final int colon = Minecraft.getMinecraft().fontRenderer.getStringWidth(" : ");
        final int percentageWidth = Minecraft.getMinecraft().fontRenderer.getStringWidth(percentage);
        final int progressSuffix = Minecraft.getMinecraft().fontRenderer.getStringWidth(progressSuffixStr);
        final int maxProgressSuffix = Minecraft.getMinecraft().fontRenderer.getStringWidth(maxProgressSuffixStr);
        return new Dimension(text + Math.max(50, progressWidth + progressSuffix + slash + maxProgressWidth + maxProgressSuffix + colon + percentageWidth),
                12);
    }

    @SideOnly(Side.CLIENT)
    public static void drawBar(int x,
                               int y,
                               String name,
                               String progressStr,
                               String maxProgressStr,
                               String progressSuffixStr,
                               String maxProgressSuffixStr,
                               int color,
                               String decimalFormat,
                               int nameColor) {
        final FontRenderer fontRenderer = Minecraft.getMinecraft().fontRenderer;
        final int offsetX = fontRenderer.getStringWidth(name + " ");
        final double progress = Double.parseDouble(progressStr);
        final double maxProgress = Double.parseDouble(maxProgressStr);
        final DecimalFormat progressFormat = new DecimalFormat(decimalFormat);
        final String percentage = String.format("%s%%", TJValues.thousandFormat.format(progress / maxProgress * 100));
        final int progressWidth = fontRenderer.getStringWidth(progressFormat.format(progress));
        final int slashWidth = fontRenderer.getStringWidth(" / ");
        final int maxProgressWidth = fontRenderer.getStringWidth(progressFormat.format(maxProgress));
        final int colonWidth = fontRenderer.getStringWidth(" : ");
        final int percentageWidth = fontRenderer.getStringWidth(percentage);
        final int progressSuffixWidth = fontRenderer.getStringWidth(progressSuffixStr);
        final int maxProgressSuffixWidth = fontRenderer.getStringWidth(maxProgressSuffixStr);
        final int totalLength = Math.max(50,
                progressWidth + progressSuffixWidth + slashWidth + maxProgressWidth + maxProgressSuffixWidth + colonWidth + percentageWidth + 6);
        final int barWidth = maxProgress == 0 ? 0 : (int) (totalLength * (progress / maxProgress));

        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F);
        TJGuiTextures.BASIC_BAR.draw(x + offsetX, y, totalLength, 12);
        Gui.drawRect(x + offsetX + 1,
                y + 1,
                Math.max(x + offsetX + 1, x + offsetX + barWidth - 1),
                y + 11, color);
        GlStateManager.enableBlend();
        fontRenderer.drawStringWithShadow(name, x, y + 2, nameColor);
        fontRenderer.drawStringWithShadow(progressFormat.format(progress), x + offsetX + 3, y + 2, 0xFFFFFF);
        fontRenderer.drawStringWithShadow(progressSuffixStr, x + offsetX + 3 + progressWidth, y + 2, 0xFFFFFF);
        fontRenderer.drawStringWithShadow(" / ", x + offsetX + 3 + progressWidth + progressSuffixWidth, y + 2, 0xFFFFFF);
        fontRenderer.drawStringWithShadow(progressFormat.format(maxProgress),
                x + offsetX + 3 + progressWidth + progressSuffixWidth + slashWidth, y + 2, 0xFFFFFF);
        fontRenderer.drawStringWithShadow(maxProgressSuffixStr,
                x + offsetX + 3 + progressWidth + progressSuffixWidth + slashWidth + maxProgressWidth, y + 2, 0xFFFFFF);
        fontRenderer.drawStringWithShadow(" : ",
                x + offsetX + 3 + progressWidth + progressSuffixWidth + slashWidth + maxProgressWidth + maxProgressSuffixWidth, y + 2, 0xFFFFFF);
        fontRenderer.drawStringWithShadow(percentage,
                x + offsetX + 3 + progressWidth + progressSuffixWidth + slashWidth + maxProgressWidth + maxProgressSuffixWidth + colonWidth,
                y + 2, 0xFFFFFF);
    }
}
