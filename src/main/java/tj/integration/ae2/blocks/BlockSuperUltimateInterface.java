package tj.integration.ae2.blocks;

import appeng.api.config.Settings;
import appeng.api.config.Upgrades;
import appeng.block.misc.BlockInterface;
import appeng.core.Api;
import appeng.fluids.util.AEFluidInventory;
import com.circulation.random_complement.client.RCSettings;
import com.circulation.random_complement.common.interfaces.RCIConfigurableObject;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.Widget;
import gregtech.api.gui.widgets.LabelWidget;
import gregtech.api.gui.widgets.tab.VerticalTabListRenderer;
import gregtech.api.util.function.BooleanConsumer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandler;
import tj.blocks.block.TJBlocks;
import tj.mui.TJTextureArea;
import tj.mui.widgets.TJModularUI;
import tj.mui.widgets.WidgetTabBuilder;
import tj.integration.ae2.ISuperDualInterface;
import tj.integration.ae2.helpers.DualitySuperFluidInterface;
import tj.integration.ae2.helpers.DualitySuperInterface;
import tj.integration.ae2.helpers.IDualitySuperFluidInterface;
import tj.integration.ae2.tile.TileSuperUltimateInterface;
import tj.items.handlers.FilteredItemStackHandler;
import tj.mui.TJGuiTextures;
import tj.mui.TJGuiUtils;
import tj.mui.uifactory.TileEntityHolder;
import tj.mui.widgets.ButtonWidget;
import tj.mui.widgets.impl.*;
import tj.util.TJItemUtils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

import static gregtech.api.gui.widgets.tab.VerticalTabListRenderer.HorizontalLocation.RIGHT;
import static gregtech.api.gui.widgets.tab.VerticalTabListRenderer.VerticalStartCorner.TOP;

public class BlockSuperUltimateInterface extends BlockInterface {

    public static final DualitySuperInterface DUALITY_INSTANCE;
    public static final DualitySuperFluidInterface FLUID_DUALITY_INSTANCE;

    static {
        final TileSuperUltimateInterface dualInterface = new TileSuperUltimateInterface();
        DUALITY_INSTANCE = (DualitySuperInterface) dualInterface.getInterfaceDuality();
        FLUID_DUALITY_INSTANCE = (DualitySuperFluidInterface) dualInterface.getDualityFluidInterface();
    }

    public BlockSuperUltimateInterface() {
        this.setTileEntity(TileSuperUltimateInterface.class);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack is, World world, List<String> lines, ITooltipFlag advancedItemTooltips) {
        if (DUALITY_INSTANCE != null && FLUID_DUALITY_INSTANCE != null) {
            final DualitySuperInterface.DualityUpgradeInventory upgradeInventory = (DualitySuperInterface.DualityUpgradeInventory) DUALITY_INSTANCE.getInventoryByName("upgrades");
            lines.add(I18n.format("tile.me.super_interface.pattern_slots", DUALITY_INSTANCE.getPatterns().getSlots()));
            lines.add(I18n.format("tile.me.super_interface.storage_slots", DUALITY_INSTANCE.getStorage().getSlots()));
            lines.add(I18n.format("tile.me.super_interface.upgrade_slots", upgradeInventory.getSlots()));
            lines.add(I18n.format("tile.me.super_interface.upgrades_per_slot", upgradeInventory.getSlotLimit(0)));
            lines.add(I18n.format("tile.me.super_fluid_interface.fluid_tanks", FLUID_DUALITY_INSTANCE.getTanks().getSlots()));
            lines.add(I18n.format("tile.me.super_fluid_interface.upgrade_slots", FLUID_DUALITY_INSTANCE.getInventoryByName("upgrades").getSlots()));
        }
    }

    @Override
    public boolean canCreatureSpawn(@Nonnull IBlockState state,
                                    @Nonnull IBlockAccess world,
                                    @Nonnull BlockPos pos,
                                    @Nonnull EntityLiving.SpawnPlacementType type) {
        return false;
    }

    @Override
    public boolean onActivated(final World world,
                               final BlockPos pos,
                               final EntityPlayer player,
                               final EnumHand hand,
                               final @Nullable ItemStack heldItem,
                               final EnumFacing side,
                               final float hitX,
                               final float hitY,
                               final float hitZ) {
        if (player.isSneaking()) {
            return false;
        }
        final TileSuperUltimateInterface superInterface = this.getTileEntity(world, pos);
        if (superInterface != null) {
            if (!world.isRemote) {
                superInterface.openUI(player, superInterface);
            }
            return true;
        }
        return false;
    }

    public static ModularUI createDualInterfaceGUI(TileEntityHolder holder, EntityPlayer player, ISuperDualInterface superDualInterface) {
        final DualitySuperInterface duality = (DualitySuperInterface) superDualInterface.getInterfaceDuality();
        final ItemStack patternMultiTool = TJGuiUtils.getPatternMultiTool(player);
        final NBTTagCompound compound = TJItemUtils.getCompoundFromStack(patternMultiTool);
        final NBTTagCompound invTag = compound.getCompoundTag("inv");
        final NBTTagCompound upgradeTag = compound.getCompoundTag("upgrades");
        final FilteredItemStackHandler multiPatternSlots = new FilteredItemStackHandler(null, 36, 64)
                .setItemStackPredicate((slot, itemStack) ->
                        itemStack.isItemEqual(Api.INSTANCE.definitions().materials().blankPattern().maybeStack(1).orElse(ItemStack.EMPTY)) ||
                        itemStack.isItemEqual(Api.INSTANCE.definitions().items().encodedPattern().maybeStack(1).orElse(ItemStack.EMPTY)) ||
                                itemStack.isItemEqual(TJItemUtils.getItemStackFromName("ae2fc:dense_encoded_pattern")));
        multiPatternSlots.setOnContentsChangedPost((slot, itemStack) -> TJGuiUtils.writePatternMultiToolToNBT(multiPatternSlots, invTag));
        final FilteredItemStackHandler multiUpgradeSlots = new FilteredItemStackHandler(null, 3, 1)
                .setItemStackPredicate((slot, itemStack) ->
                        itemStack.isItemEqual(Api.INSTANCE.definitions().materials().cardCapacity().maybeStack(1).orElse(ItemStack.EMPTY)));
        multiUpgradeSlots.setOnContentsChangedPost((slot, itemStack) -> TJGuiUtils.writePatternMultiToolToNBT(multiUpgradeSlots, upgradeTag));
        final WidgetTabBuilder tabBuilder = new WidgetTabBuilder()
                .setTabListRenderer(() -> new VerticalTabListRenderer(TOP, RIGHT))
                .addTab("tile.me.pattern_interface.name", TJBlocks.PATTERN_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                        widgets -> createPatternInterfaceTab(widgets, superDualInterface, multiPatternSlots))
                .addTab("tile.me.stocking_interface.name", TJBlocks.STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                        widgets -> createInterfaceTab(widgets, superDualInterface))
                .addTab("tile.me.stocking_fluid_interface.name", TJBlocks.STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                        widgets -> createFluidInterfaceTab(widgets, superDualInterface));
        final TJModularUI ui = TJModularUI.builder(holder, player);
        TJGuiUtils.createPatternMultiToolGUI(ui, patternMultiTool, multiUpgradeSlots, duality.getPatterns(), multiPatternSlots, invTag);
        final PanelWidgetGroup panelWidgetGroup = TJGuiUtils.createPriorityPanel(superDualInterface);
        final PanelWidgetGroup panelWidgetGroup1 = TJGuiUtils.createTickPanel(superDualInterface);
        return ui.setWidthHeight(176, 292)
                .image(209, 0, 32, 194, GuiTextures.BORDERED_BACKGROUND)
                .widget(new TJLabelWidget(7, -18, 162, 18, TJGuiTextures.MACHINE_LABEL_2)
                        .setItemLabel(superDualInterface.getItemStackRepresentation()).setLocale(superDualInterface.getItemStackRepresentation().getDisplayName()))
                .widget(new TJLabelWidget(4, 0, 162, 18, null)
                        .setDynamicLocale(superDualInterface::getCustomInventoryName)
                        .setCentered(false)
                        .setCanSlide(false))
                .widget(tabBuilder.build())
                .widget(new ButtonWidget<>(154, 0, 22, 22)
                        .addBackgroundTextures(TJGuiTextures.INTERFACE_SETTINGS_EDGE_RIGHT,
                                TJTextureArea.item(Api.INSTANCE.definitions().items().certusQuartzWrench().maybeStack(1).orElse(ItemStack.EMPTY)))
                        .addHoverTooltip("gui.appliedenergistics2.Priority")
                        .setButtonResponder(s -> {
                            if (panelWidgetGroup.isPanelOpen()) {
                                panelWidgetGroup.closePanel();
                            } else panelWidgetGroup.openPanel();
                        }))
                .widget(new ButtonWidget<>(132, 0, 22, 22)
                        .addBackgroundTextures(TJGuiTextures.INTERFACE_SETTINGS_LEFT, TJTextureArea.item(Items.CLOCK))
                        .addHoverTooltip("machine.universal.ticks.operation")
                        .setButtonResponder(s -> {
                            if (panelWidgetGroup1.isPanelOpen()) {
                                panelWidgetGroup1.closePanel();
                            } else panelWidgetGroup1.openPanel();
                        }))
                .widget(panelWidgetGroup)
                .widget(panelWidgetGroup1)
                .bindOpenListener(() -> {
                    if (!patternMultiTool.isEmpty()) {
                        TJGuiUtils.readPatternMultiToolNBT(multiPatternSlots, invTag.getTagList("Items", 10));
                        TJGuiUtils.readPatternMultiToolNBT(multiUpgradeSlots, upgradeTag.getTagList("Items", 10));
                        if (patternMultiTool.getTagCompound() == null || patternMultiTool.getTagCompound().isEmpty()) {
                            compound.setTag("inv", invTag);
                            compound.setTag("upgrades", upgradeTag);
                            patternMultiTool.setTagCompound(compound);
                        }
                    }
                }).bindPlayerInventory(patternMultiTool)
                .build();
    }

    private static void createPatternInterfaceTab(List<Widget> tab, ISuperDualInterface superDualInterface, IItemHandler multiPatternSlots) {
        final DualitySuperInterface duality = (DualitySuperInterface) superDualInterface.getInterfaceDuality();
        final DualitySuperInterface.DualityUpgradeInventory upgradeHandler = (DualitySuperInterface.DualityUpgradeInventory) duality.getInventoryByName("upgrades");
        final SlotWidgetGroup patternScrollableSlotGroup = new SlotWidgetGroup(7, 34, 162, 162, 9)
                .setItemStackTransfer(itemStack -> TJItemUtils.insertIntoItemHandler(multiPatternSlots, itemStack, false))
                .setItemHandler(duality.getPatterns());
        for (int i = 0; i < duality.getPatterns().getSlots(); i++) {
            final int index = i;
            patternScrollableSlotGroup.addWidget(new AEPatternSlotWidget(duality.getPatterns(), i, 18 * (i % 9), 18 * (i / 9))
                    .setActiveSupplier(() -> index / 9 <= upgradeHandler.getInstalledUpgrades(Upgrades.PATTERN_EXPANSION))
                    .setActiveBackgroundTexture(GuiTextures.SLOT, TJGuiTextures.PATTERN_OVERLAY)
                    .setInactiveBackgroundTexture(TJGuiTextures.BLANK_SLOT)
                    .setSlotGroup(patternScrollableSlotGroup)
                    .setActiveInit(false));
        }
        final SlotWidgetGroup upgradeScrollableSlotGroup = new SlotWidgetGroup(216, 7, 18, 180, 1)
                .setItemHandler(upgradeHandler);
        for (int i = 0; i < upgradeHandler.getSlots(); i++) {
            upgradeScrollableSlotGroup.addWidget(new TJSlotWidget<>(upgradeHandler, i, 0, 18 * i)
                    .setActiveBackgroundTexture(GuiTextures.SLOT, TJGuiTextures.UPGRADE_OVERLAY)
                    .setSlotGroup(upgradeScrollableSlotGroup));
        }
        tab.add(upgradeScrollableSlotGroup);
        tab.add(patternScrollableSlotGroup);
        tab.add(new LabelWidget(7, 23, "gui.appliedenergistics2.Patterns"));
        tab.add(new TJToggleButtonWidget(-18, 8, 16, 16,
                () -> duality.getConfigManager().getSetting(Settings.BLOCK).ordinal() == 0, superDualInterface::setBlockingMode)
                .addHoverTooltip(false, "gui.tooltips.appliedenergistics2.InterfaceBlockingMode")
                .addHoverTooltip(true, "gui.tooltips.appliedenergistics2.InterfaceBlockingMode")
                .addHoverTooltip(false, TextFormatting.GRAY, "gui.tooltips.appliedenergistics2.NonBlocking")
                .addHoverTooltip(true, TextFormatting.GRAY, "gui.tooltips.appliedenergistics2.Blocking")
                .addToggleTextures(TJGuiTextures.TOGGLE_BLOCKING_MODE));
        tab.add(new TJCycleButtonWidget<>(-18, 26, 16, 16, Settings.UNLOCK.getPossibleValues(),
                () -> duality.getConfigManager().getSetting(Settings.UNLOCK), superDualInterface::setLockCrafting)
                .addHoverTooltip("gui.tooltips.appliedenergistics2.LockCraftingMode")
                .addHoverTooltip(0, TextFormatting.GRAY, "gui.tooltips.appliedenergistics2.LockCraftingModeNone")
                .addHoverTooltip(1, TextFormatting.GRAY, "gui.tooltips.appliedenergistics2.LockCraftingUntilRedstonePulse")
                .addHoverTooltip(2, TextFormatting.GRAY, "gui.tooltips.appliedenergistics2.LockCraftingWhileRedstoneHigh")
                .addHoverTooltip(3, TextFormatting.GRAY, "gui.tooltips.appliedenergistics2.LockCraftingWhileRedstoneLow")
                .addHoverTooltip(4, TextFormatting.GRAY, "gui.tooltips.appliedenergistics2.LockCraftingUntilResultReturned")
                .addCycleTextures(TJGuiTextures.CYCLE_LOCK_CRAFTING));
        tab.add(new TJToggleButtonWidget(-18, 44, 16, 16,
                () -> duality.getConfigManager().getSetting(Settings.INTERFACE_TERMINAL).ordinal() == 0, superDualInterface::setInterfaceTerminal)
                .addHoverTooltip(false, "item.appliedenergistics2.multi_part.interface_terminal.name")
                .addHoverTooltip(true, "item.appliedenergistics2.multi_part.interface_terminal.name")
                .addHoverTooltip(false, TextFormatting.GRAY, "gui.appliedenergistics2.InterfaceTerminalHint")
                .addHoverTooltip(true, TextFormatting.GRAY, "gui.appliedenergistics2.InterfaceTerminalHint")
                .addToggleTextures(TJGuiTextures.TOGGLE_INTERFACE_TERMINAL));
        tab.add(new TJToggleButtonWidget(-18, 62, 16, 16,
                () -> duality.getConfigManager().getSetting(Settings.OPERATION_MODE).ordinal() == 0, superDualInterface::setFluidPacket)
                .addHoverTooltip(false, "ae2fc.tooltip.real_fluid")
                .addHoverTooltip(true, "ae2fc.tooltip.fake_packet")
                .addHoverTooltip(false, TextFormatting.GRAY, "ae2fc.tooltip.real_fluid.hint")
                .addHoverTooltip(true, TextFormatting.GRAY, "ae2fc.tooltip.fake_packet.hint")
                .addToggleTextures(TJGuiTextures.TOGGLE_SEND_FLUID));
        tab.add(new TJToggleButtonWidget(-18, 80, 16, 16,
                () -> duality.getConfigManager().getSetting(Settings.LEVEL_TYPE).ordinal() == 0, superDualInterface::setSplittingItemsFluids)
                .addHoverTooltip(false, "ae2fc.tooltip.allow_splitting")
                .addHoverTooltip(true, "ae2fc.tooltip.allow_splitting")
                .addHoverTooltip(false, TextFormatting.GRAY, "ae2fc.tooltip.allow_splitting.hint")
                .addHoverTooltip(true, TextFormatting.GRAY, "ae2fc.tooltip.prevent_splitting.hint")
                .addToggleTextures(TJGuiTextures.TOGGLE_SPLITTING_ITEMS_FLUIDS));
        tab.add(new TJCycleButtonWidget<>(-18, 98, 16, 16, Settings.CONDENSER_OUTPUT.getPossibleValues(),
                () ->  duality.getConfigManager().getSetting(Settings.CONDENSER_OUTPUT), superDualInterface::setBlockModeEx)
                .addHoverTooltip(0, "ae2fc.tooltip.block_all")
                .addHoverTooltip(1, "ae2fc.tooltip.block_item")
                .addHoverTooltip(2, "ae2fc.tooltip.block_fluid")
                .addHoverTooltip(0, TextFormatting.GRAY, "ae2fc.tooltip.block_all.hint")
                .addHoverTooltip(1, TextFormatting.GRAY, "ae2fc.tooltip.block_item.hint")
                .addHoverTooltip(2, TextFormatting.GRAY, "ae2fc.tooltip.block_fluid.hint")
                .addCycleTextures(TJGuiTextures.CYCLE_BLOCKING_MODE_EX));
        tab.add(new TJToggleButtonWidget(-18, 116, 16, 16,
                () -> ((RCIConfigurableObject) duality).r$getConfigManager().getSetting(RCSettings.IntelligentBlocking).ordinal() == 0,
                superDualInterface::setIntelligentBlocking)
                .addHoverTooltip(false, "gui.intelligent_blocking.name")
                .addHoverTooltip(true, "gui.intelligent_blocking.name")
                .addHoverTooltip(false, TextFormatting.GRAY, "gui.intelligent_blocking.CLOSE.text")
                .addHoverTooltip(true, TextFormatting.GRAY, "gui.intelligent_blocking.OPEN.text")
                .addToggleTextures(TJGuiTextures.TOGGLE_BLOCKING_MODE));
        tab.add(new TJToggleButtonWidget(-18, 134, 16, 16,
                () -> false, (BooleanConsumer) bool -> TJGuiUtils.changePatternAmount(duality.getPatterns(), patternScrollableSlotGroup,
                m -> m * 2, () -> TJGuiUtils.updatePatterns(duality.getPatterns())))
                .addHoverTooltip(false, "gui.action.MULTIPLY_2.name")
                .addHoverTooltip(true, "gui.action.MULTIPLY_2.name")
                .addHoverTooltip(false, TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.MULTIPLY_2.text")
                .addHoverTooltip(true, TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.MULTIPLY_2.text")
                .addBackgroundTextures(TJGuiTextures.AE2_MULTIPLY2_BUTTON));
        tab.add(new TJToggleButtonWidget(-18, 152, 16, 16,
                () -> false, (BooleanConsumer) bool -> TJGuiUtils.changePatternAmount(duality.getPatterns(), patternScrollableSlotGroup,
                m -> m / 2, () -> TJGuiUtils.updatePatterns(duality.getPatterns())))
                .addHoverTooltip(false, "gui.action.DIVIDE_2.name")
                .addHoverTooltip(true, "gui.action.DIVIDE_2.name")
                .addHoverTooltip(false, TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.DIVIDE_2.text")
                .addHoverTooltip(true, TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.DIVIDE_2.text")
                .addBackgroundTextures(TJGuiTextures.AE2_DIVIDE2_BUTTON));
        tab.add(new TJToggleButtonWidget(-18, 170, 16, 16,
                () -> false, (BooleanConsumer) bool -> TJGuiUtils.changePatternAmount(duality.getPatterns(), patternScrollableSlotGroup,
                m -> m * 3, () -> TJGuiUtils.updatePatterns(duality.getPatterns())))
                .addHoverTooltip(false, "gui.action.MULTIPLY_3.name")
                .addHoverTooltip(true, "gui.action.MULTIPLY_3.name")
                .addHoverTooltip(false, TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.MULTIPLY_3.text")
                .addHoverTooltip(true, TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.MULTIPLY_3.text")
                .addBackgroundTextures(TJGuiTextures.AE2_MULTIPLY3_BUTTON));
        tab.add(new TJToggleButtonWidget(-18, 188, 16, 16,
                () -> false, (BooleanConsumer) bool -> TJGuiUtils.changePatternAmount(duality.getPatterns(), patternScrollableSlotGroup,
                m -> m / 3, () -> TJGuiUtils.updatePatterns(duality.getPatterns())))
                .addHoverTooltip(false, "gui.action.DIVIDE_3.name")
                .addHoverTooltip(true, "gui.action.DIVIDE_3.name")
                .addHoverTooltip(false, TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.DIVIDE_3.text")
                .addHoverTooltip(true, TextFormatting.GRAY, "gui.pattern_term.auto_fill_pattern.DIVIDE_3.text")
                .addBackgroundTextures(TJGuiTextures.AE2_DIVIDE3_BUTTON));
    }

    private static void createInterfaceTab(List<Widget> tab, ISuperDualInterface superDualInterface) {
        final DualitySuperInterface duality = (DualitySuperInterface) superDualInterface.getInterfaceDuality();
        final DualitySuperInterface.DualityUpgradeInventory upgradeHandler = (DualitySuperInterface.DualityUpgradeInventory) duality.getInventoryByName("upgrades");
        final SelectionWidgetGroup selectionWidgetGroup = new SelectionWidgetGroup(0, 0, 0, 0);
        final SlotWidgetGroup storageScrollableSlotGroup = new SlotWidgetGroup(7, 34, 162, 144, 9);
        for (int i = 0; i < duality.getConfig().getSlots(); i++) {
            final int x = 18 * (i % 9);
            final int y = 36 * (i / 9);
            final TJPhantomItemSlotWidget phantomItemSlotWidget = new TJPhantomItemSlotWidget(x, y, 18, 18, i, duality.getConfig())
                    .setBackgroundTextures(TJGuiTextures.SLOT_DOWN);
            storageScrollableSlotGroup.addWidget(phantomItemSlotWidget);
            selectionWidgetGroup.addSelectionBox(i, phantomItemSlotWidget);
        }
        final SlotWidgetGroup upgradeScrollableSlotGroup = new SlotWidgetGroup(216, 7, 18, 180, 1)
                .setItemHandler(upgradeHandler);
        for (int i = 0; i < upgradeHandler.getSlots(); i++) {
            upgradeScrollableSlotGroup.addWidget(new TJSlotWidget<>(upgradeHandler, i, 0, 18 * i)
                    .setActiveBackgroundTexture(GuiTextures.SLOT, TJGuiTextures.UPGRADE_OVERLAY)
                    .setSlotGroup(upgradeScrollableSlotGroup));
        }
        for (int i = 0; i < duality.getStorage().getSlots(); i++) {
            storageScrollableSlotGroup.addWidget(new TJSlotWidget<>(duality.getStorage(), i, 18 * (i % 9), 18 + 36 * (i / 9))
                    .setInactiveBackgroundTexture(GuiTextures.SLOT)
                    .setActiveBackgroundTexture(GuiTextures.SLOT));
        }
        tab.add(new LabelWidget(7, 181, "gui.appliedenergistics2.StoredItems"));
        tab.add(new LabelWidget(7, 23, "gui.appliedenergistics2.Config"));
        tab.add(new LabelWidget(7, 198, "container.inventory"));
        tab.add(upgradeScrollableSlotGroup);
        tab.add(storageScrollableSlotGroup);
        tab.add(selectionWidgetGroup);
        tab.add(new TJToggleButtonWidget(-18, 8, 16, 16, TJGuiTextures.TOGGLE_AUTO_PULL,
                () -> duality.getConfigManager().getSetting(Settings.PLACE_BLOCK).ordinal() == 0, superDualInterface::setItemAutoPull)
                .addHoverTooltip("tile.me.stocking_interface.auto_pull")
                .addHoverTooltip(TextFormatting.GRAY, "tile.me.stocking_interface.auto_pull.description",
                        superDualInterface.getInterfaceDuality().getConfig().getSlots()));
        tab.add(new TJToggleButtonWidget(-18, 26, 16, 16, TJGuiTextures.TOGGLE_BLOCKING_MODE,
                () -> duality.getConfigManager().getSetting(Settings.STICKY_MODE).ordinal() == 0, superDualInterface::setItemAutoPush)
                .addHoverTooltip("tile.me.stocking_interface.auto_push")
                .addHoverTooltip(TextFormatting.GRAY, "tile.me.stocking_interface.auto_push.description"));
        tab.add(TJGuiUtils.createItemConfigPanel(superDualInterface, selectionWidgetGroup));
    }

    private static void createFluidInterfaceTab(List<Widget> tab, ISuperDualInterface superDualInterface) {
        final DualitySuperFluidInterface duality = (DualitySuperFluidInterface) superDualInterface.getDualityFluidInterface();
        final IItemHandler upgradeHandler = duality.getInventoryByName("upgrades");
        final SlotWidgetGroup storageScrollableSlotGroup = new SlotWidgetGroup(7, 34, 162, 144, 9);
        for (int i = 0; i < duality.getConfig().getSlots(); i++) {
            final int index = i;
            storageScrollableSlotGroup.addWidget(new TJPhantomAEFluidSlotWidget(18 * (i % 9), 36 * (i / 9), 18, 18, i, duality.getConfig(),
                    fluidStack -> ((IDualitySuperFluidInterface) duality).onFluidInventoryHasChanged(duality.getConfig(), index,
                            null, null, null))
                    .setBackgroundTexture(TJGuiTextures.SLOT_DOWN));
        }
        for (int i = 0; i < upgradeHandler.getSlots(); i++) {
            tab.add(new TJSlotWidget<>(upgradeHandler, i, 216, 7 + (18 * i))
                    .setActiveBackgroundTexture(GuiTextures.SLOT, TJGuiTextures.UPGRADE_OVERLAY));
        }
        for (int i = 0; i < duality.getTanks().getSlots(); i++) {
            final int x = 18 * (i % 9);
            final int y = 18 + 36 * (i / 9);
            storageScrollableSlotGroup.addWidget(new AEFluidTankWidget((AEFluidInventory) duality.getTanks(), i, x, y, 18, 18)
                    .onContentsChanged(slot -> ((IDualitySuperFluidInterface) duality).onFluidInventoryHasChanged(duality.getTanks(), slot,
                            null, null, null))
                    .setBackgroundTextures(GuiTextures.SLOT));
        }
        tab.add(new LabelWidget(7, 181, "gui.appliedenergistics2.StoredFluids"));
        tab.add(new LabelWidget(7, 23, "gui.appliedenergistics2.Config"));
        tab.add(new LabelWidget(7, 198, "container.inventory"));
        tab.add(storageScrollableSlotGroup);
        tab.add(new TJToggleButtonWidget(-18, 8, 16, 16, TJGuiTextures.TOGGLE_AUTO_PULL,
                () -> duality.getConfigManager().getSetting(Settings.PLACE_BLOCK).ordinal() == 0, superDualInterface::setFluidAutoPull)
                .addHoverTooltip("tile.me.stocking_fluid_interface.auto_pull")
                .addHoverTooltip(TextFormatting.GRAY, "tile.me.stocking_fluid_interface.auto_pull.description",
                        superDualInterface.getDualityFluidInterface().getConfig().getSlots()));
        tab.add(new TJToggleButtonWidget(-18, 26, 16, 16, TJGuiTextures.TOGGLE_BLOCKING_MODE,
                () -> duality.getConfigManager().getSetting(Settings.STICKY_MODE).ordinal() == 0, superDualInterface::setFluidAutoPush)
                .addHoverTooltip("tile.me.stocking_fluid_interface.auto_push")
                .addHoverTooltip(TextFormatting.GRAY, "tile.me.stocking_fluid_interface.auto_push.description"));
    }
}
