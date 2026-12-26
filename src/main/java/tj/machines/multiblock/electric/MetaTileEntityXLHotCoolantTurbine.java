package tj.machines.multiblock.electric;

import gregicadditions.Gregicality;
import gregtech.api.capability.IEnergyContainer;
import gregtech.api.capability.IMultipleTankHandler;
import gregtech.api.items.metaitem.MetaItem;
import gregtech.common.items.behaviors.TurbineRotorBehavior;
import net.minecraft.item.Item;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.*;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandlerModifiable;
import tj.TJValues;
import tj.mui.widgets.WidgetTabBuilder;
import tj.machines.controllers.GUIDisplayBuilder;
import tj.capability.IJEIExtentSync;
import tj.capability.IProgressBar;
import tj.capability.ProgressBar;
import tj.capability.impl.workable.XLHotCoolantTurbineWorkableHandler;
import tj.mui.TJGuiTextures;
import tj.mui.TJHorizontoalTabListRenderer;
import gregicadditions.GAConfig;
import gregicadditions.item.GAMetaItems;
import gregicadditions.item.metal.MetalCasing1;
import gregicadditions.machines.GATileEntities;
import gregicadditions.machines.multi.IMaintenance;
import gregicadditions.machines.multi.impl.HotCoolantRecipeLogic;
import gregicadditions.machines.multi.impl.MetaTileEntityRotorHolderForNuclearCoolant;
import gregicadditions.machines.multi.multiblockpart.MetaTileEntityMaintenanceHatch;
import gregicadditions.machines.multi.nuclear.MetaTileEntityHotCoolantTurbine;
import gregtech.api.capability.impl.FluidTankList;
import gregtech.api.capability.impl.ItemHandlerList;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.Widget;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntityHolder;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.multiblock.BlockPattern;
import gregtech.api.multiblock.FactoryBlockPattern;
import gregtech.api.multiblock.PatternMatchContext;
import gregtech.api.render.ICubeRenderer;
import gregtech.api.util.XSTR;
import gregtech.api.util.function.BooleanConsumer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Tuple;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;
import tj.mui.widgets.impl.*;
import tj.items.behaviours.TurbineUpgradeBehaviour;
import tj.items.handlers.FilteredItemStackHandler;
import tj.util.TJFluidUtils;
import tj.util.text.TextUtils;
import tj.util.TooltipHelper;

import javax.annotation.Nullable;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.*;
import java.util.function.UnaryOperator;

import static gregicadditions.capabilities.GregicAdditionsCapabilities.MAINTENANCE_HATCH;
import static gregicadditions.capabilities.MultiblockDataCodes.STORE_TAPED;
import static gregicadditions.client.ClientHandler.MARAGING_STEEL_250_CASING;
import static gregicadditions.item.GAMetaBlocks.METAL_CASING_1;
import static gregtech.api.gui.widgets.AdvancedTextWidget.withButton;
import static gregtech.api.metatileentity.multiblock.MultiblockAbility.*;
import static gregtech.api.multiblock.BlockPattern.RelativeDirection.*;
import static tj.mui.TJGuiTextures.*;
import static tj.mui.TJHorizontoalTabListRenderer.HorizontalStartCorner.LEFT;
import static tj.mui.TJHorizontoalTabListRenderer.VerticalLocation.BOTTOM;

public class MetaTileEntityXLHotCoolantTurbine extends MetaTileEntityHotCoolantTurbine implements IMaintenance, IProgressBar, IJEIExtentSync {

    private static final MultiblockAbility<?>[] ALLOWED_ABILITIES = {IMPORT_FLUIDS, EXPORT_FLUIDS, IMPORT_ITEMS, OUTPUT_ENERGY, MAINTENANCE_HATCH};
    public static final int BASE_PARALLEL = 12;
    public final MetaTileEntityHotCoolantTurbine.TurbineType turbineType;
    private IMultipleTankHandler exportFluidHandler;
    private ItemHandlerList importItemHandler;

    private int pageIndex;
    private final int pageSize = 10;
    private int parallels = BASE_PARALLEL;
    private XLHotCoolantTurbineWorkableHandler xlHotCoolantTurbineWorkableHandler;
    protected boolean doStructureCheck;
    private BooleanConsumer fastModeConsumer;

    /**
     * This value stores whether each of the 5 maintenance problems have been fixed.
     * A value of 0 means the problem is not fixed, else it is fixed
     * Value positions correspond to the following from left to right: 0=Wrench, 1=Screwdriver, 2=Soft Hammer, 3=Hard Hammer, 4=Wire Cutter, 5=Crowbar
     */
    protected byte maintenance_problems;

    public static final XSTR XSTR_RAND = new XSTR();
    private int timeActive;
    private static final int minimumMaintenanceTime = 5184000; // 72 real-life hours = 5184000 ticks

    // Used for data preservation with Maintenance Hatch
    private boolean storedTaped = false;

    protected Instant placedDown = Instant.now();

    public MetaTileEntityXLHotCoolantTurbine(ResourceLocation metaTileEntityId, MetaTileEntityHotCoolantTurbine.TurbineType turbineType) {
        super(metaTileEntityId, turbineType,0,7);
        this.turbineType = turbineType;
        this.reinitializeStructurePattern();
    }

    @Override
    public MetaTileEntity createMetaTileEntity(MetaTileEntityHolder holder) {
        return new MetaTileEntityXLHotCoolantTurbine(this.metaTileEntityId, this.turbineType);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        tooltip.add(I18n.format("tj.multiblock.turbine.description"));
        tooltip.add(I18n.format("tj.multiblock.turbine.fast_mode.description"));
        TooltipHelper.shiftTextJEI(tooltip, tip -> {
            tip.add(I18n.format("tj.multiblock.universal.tooltip.1", this.turbineType.recipeMap.getLocalizedName()));
            tip.add(I18n.format("tj.multiblock.universal.tooltip.2", 12));
            tip.add(I18n.format("tj.multiblock.turbine.tooltip.efficiency"));
            tip.add(I18n.format("tj.multiblock.turbine.tooltip.efficiency.normal", (int) XLHotCoolantTurbineWorkableHandler.getTurbineBonus()));
            tip.add(I18n.format("tj.multiblock.turbine.tooltip.efficiency.fast", 100));
        });
    }

    @Override
    protected HotCoolantRecipeLogic createWorkable(long maxVoltage) {
        this.xlHotCoolantTurbineWorkableHandler = new XLHotCoolantTurbineWorkableHandler(this, this.recipeMap, this::getEnergyContainer, this::getImportFluidHandler, this::getExportFluidHandler);
        this.fastModeConsumer = xlHotCoolantTurbineWorkableHandler::setFastMode;
        return xlHotCoolantTurbineWorkableHandler;
    }

    @Override
    protected IItemHandlerModifiable createImportItemHandler() {
        return new FilteredItemStackHandler(this, 1, 1)
                .setItemStackPredicate((slot, stack) -> {
                    final Item item = stack.getItem();
                    if (item instanceof MetaItem<?>) {
                        final MetaItem<?>.MetaValueItem metaItem = ((MetaItem<?>) item).getItem(stack);
                        if (metaItem != null) {
                            return !metaItem.getAllStats().isEmpty() && metaItem.getAllStats().get(0) instanceof TurbineUpgradeBehaviour;
                        }
                    }
                    return false;
                }).setOnContentsChangedPost((slot, stack) -> {
                    this.parallels = 12;
                    Item item = stack.getItem();
                    if (item instanceof MetaItem<?>)
                        this.parallels += ((TurbineUpgradeBehaviour) ((MetaItem<?>) item).getItem(stack).getAllStats().get(0)).getExtraParallels();
                    this.writeCustomData(10, buf -> buf.writeInt(this.parallels));
                    if (this.isStructureFormed())
                        this.invalidateStructure();
                    this.structurePattern = this.createStructurePattern();
                    this.markDirty();
                });
    }

    @Override
    protected boolean checkStructureComponents(List<IMultiblockPart> parts, Map<MultiblockAbility<Object>, List<Object>> abilities) {
        boolean canForm = super.checkStructureComponents(parts, abilities);
        if (!canForm)
            return false;

        int maintenanceCount = abilities.getOrDefault(MAINTENANCE_HATCH, Collections.emptyList()).size();

        return maintenanceCount == 1;
    }

    @Override
    protected void updateFormedValid() {
        super.updateFormedValid();
        if (this.isStructureFormed() && this.getOffsetTimer() % 100 == 0) {
            for (MetaTileEntityRotorHolderForNuclearCoolant rotorHolder : this.getAbilities(ABILITY_ROTOR_HOLDER)) {
                if (rotorHolder.hasRotorInInventory()) continue;
                final ItemStack rotorStack = this.checkAndConsumeItem();
                if (rotorStack != null) {
                    rotorHolder.getRotorInventory().setStackInSlot(0, rotorStack);
                    rotorHolder.markDirty();
                }
            }
        }
    }

    private ItemStack checkAndConsumeItem() {
        for (int slotIndex = 0; slotIndex < this.importItemHandler.getSlots(); slotIndex++) {
            final ItemStack stack = this.importItemHandler.getStackInSlot(slotIndex);
            final Item item = stack.getItem();
            if (item instanceof MetaItem<?>) {
                final MetaItem<?>.MetaValueItem metaItem = ((MetaItem<?>) item).getItem(stack);
                if (metaItem != null && !metaItem.getAllStats().isEmpty() && metaItem.getAllStats().get(0) instanceof TurbineRotorBehavior) {
                    this.importItemHandler.setStackInSlot(slotIndex, ItemStack.EMPTY);
                    this.markDirty();
                    return stack;
                }
            }
        }
        return null;
    }

    @Override
    protected ModularUI createUI(EntityPlayer entityPlayer) {
        int height = this.getExtended();
        int[][] barMatrix = null;
        height += this.getHolder().getMetaTileEntity() instanceof IProgressBar && (barMatrix = ((IProgressBar) this.getHolder().getMetaTileEntity()).getBarMatrix()) != null ? barMatrix.length * 10 : 0;
        final ModularUI.Builder builder = ModularUI.builder(GuiTextures.BORDERED_BACKGROUND, 200, 216);
        final WidgetTabBuilder tabBuilder = new WidgetTabBuilder()
                .setTabListRenderer(() -> new TJHorizontoalTabListRenderer(LEFT, BOTTOM))
                .setPosition(0, 1)
                .offsetPosition(0, height)
                .offsetY(132 - this.getExtended());
        builder.image(0, -20, 200, 237 + height, GuiTextures.BORDERED_BACKGROUND)
                .image(6, -14, 188, 145, MULTIBLOCK_DISPLAY_BASE)
                .widget(new TJLabelWidget(9, -38, 184, 18, MACHINE_LABEL_2, this::getRecipeUid)
                        .setItemLabel(this.getStackForm())
                        .setLocale(this.getMetaFullName()));
        this.addTabs(tabBuilder);
        if (barMatrix != null)
            this.addBars(barMatrix, builder);
        return builder.bindPlayerInventory(entityPlayer.inventory, GuiTextures.SLOT ,7, 134 + height)
                .widget(tabBuilder.build())
                .widget(tabBuilder.buildWidgetGroup())
                .widget(new AnimatedImageWidget(164, 102, 26, 26, 41, TJ_LOGO_ANIMATED))
                .build(this.getHolder(), entityPlayer);
    }

    private void addBars(int[][] barMatrix, ModularUI.Builder builder) {
        final Queue<UnaryOperator<ProgressBar.ProgressBarBuilder>> bars = new ArrayDeque<>();
        ((IProgressBar) this.getHolder().getMetaTileEntity()).getProgressBars(bars);
        for (int i = 0; i < barMatrix.length; i++) {
            final int[] column = barMatrix[i];
            for (int j = 0; j < column.length; j++) {
                final ProgressBar bar = bars.poll().apply(new ProgressBar.ProgressBarBuilder()).build();
                final int height = 188 / column.length;
                builder.widget(new TJProgressBarWidget(7 + (j * height), 132 + (i * 10), height, 10, bar.getProgress(), bar.getMaxProgress(), bar.isFluid())
                        .setActiveSupplier(this::isStructureFormed)
                        .addBackgroundTextures(TJGuiTextures.FLUID_BAR)
                        .setBarTexture(bar.getBarTexture())
                        .setBarLocale(bar.getLocale(), bar.getParams())
                        .setFluid(bar.getFluidStackSupplier())
                        .setColor(bar.getColor()));
            }
        }
    }

    protected void addTabs(WidgetTabBuilder tabBuilder) {
        tabBuilder.addWidget(new TJSlotWidget<>(this.importItems, 0, 175, 191)
                .addBackgroundTextures(GuiTextures.SLOT, GuiTextures.TURBINE_OVERLAY));
        tabBuilder.addTab("tj.multiblock.tab.display", this.getStackForm(), this::mainDisplayTab);
        tabBuilder.addTab("tj.multiblock.tab.maintenance", GATileEntities.MAINTENANCE_HATCH[0].getStackForm(), maintenanceTab ->
                maintenanceTab.add(new ScrollingWidgetGroup<>(10, -11, 185, 140)
                        .addSubWidget(new AdvancedDisplayWidget(0, 0, this::addMaintenanceDisplayText, 0xFFFFFF)
                                .setMaxWidthLimit(180))
                        .setResetScrollOnSizeChange(true)));
        tabBuilder.addTab("tj.multiblock.tab.rotor", GAMetaItems.HUGE_TURBINE_ROTOR.getStackForm(), rotorTab ->
                rotorTab.add(new ScrollingWidgetGroup<>(10, -11, 187, 140)
                        .addSubWidget(new AdvancedDisplayWidget(0, 2, this::addRotorDisplayText, 0xFFFFFF)
                                .addClickHandler(this::handleRotorDisplayClick)
                                .setMaxWidthLimit(180))
                        .setResetScrollOnSizeChange(true)));
    }

    private void mainDisplayTab(List<Widget> widgetGroup) {
        widgetGroup.add(new ScrollingWidgetGroup<>(10, -11, 185, 140)
                .addSubWidget(new AdvancedDisplayWidget(0, 0, this::addDisplayText, 0xFFFFFF)
                        .addClickHandler(this::handleDisplayClick)
                        .setMaxWidthLimit(180))
                .setResetScrollOnSizeChange(true));
        widgetGroup.add(new TJToggleButtonWidget(175, 169, 18, 18, TJGuiTextures.TOGGLE_POWER_BUTTON, this::isWorkingEnabled, this::setWorkingEnabled)
                .addHoverTooltip(false, "machine.universal.toggle.run.mode.disabled")
                .addHoverTooltip(true, "machine.universal.toggle.run.mode.enabled"));
        widgetGroup.add(new TJToggleButtonWidget(175, 133, 18, 18, TJGuiTextures.TOGGLE_CAUTION_BUTTON, this::getDoStructureCheck, this::setDoStructureCheck)
                .addHoverTooltip(false, "machine.universal.toggle.check.mode.disabled")
                .addHoverTooltip(true, "machine.universal.toggle.check.mode.enabled"));
    }

    protected void addDisplayText(GUIDisplayBuilder builder) {
        if (this.isStructureFormed()) {
            builder.customLine(text -> {
                        text.addTranslationLine("machine.universal.consuming.seconds", TJValues.thousandFormat.format(this.xlHotCoolantTurbineWorkableHandler.getConsumption()),
                                this.xlHotCoolantTurbineWorkableHandler.getFuelName(),
                                TJValues.thousandFormat.format(this.xlHotCoolantTurbineWorkableHandler.getMaxProgress() / 20));
                        final FluidStack fuelStack = this.xlHotCoolantTurbineWorkableHandler.getFuelStack();
                        final int fuelAmount = fuelStack == null ? 0 : fuelStack.amount;

                        final ITextComponent fuelName = new TextComponentTranslation(fuelAmount == 0 ? "gregtech.fluid.empty" : fuelStack.getUnlocalizedName());
                        text.addTranslationLine("tj.multiblock.fuel_amount", TJValues.thousandFormat.format(fuelAmount), fuelName.getUnformattedText());

                        text.addTranslationLine("tj.multiblock.extreme_turbine.energy", TJValues.thousandFormat.format(this.xlHotCoolantTurbineWorkableHandler.getProduction()));

                        text.addTextComponent(new TextComponentTranslation("tj.multiblock.extreme_turbine.fast_mode").appendText(" ")
                                .appendSibling(this.xlHotCoolantTurbineWorkableHandler.isFastMode() ? withButton(new TextComponentTranslation("tj.multiblock.extreme_turbine.fast_mode.true"), "true")
                                        : withButton(new TextComponentTranslation("tj.multiblock.extreme_turbine.fast_mode.false"), "false")));
                    }).addIsWorkingLine(this.xlHotCoolantTurbineWorkableHandler.isWorkingEnabled(), this.xlHotCoolantTurbineWorkableHandler.isActive(), this.xlHotCoolantTurbineWorkableHandler.getProgress(), this.xlHotCoolantTurbineWorkableHandler.getMaxProgress())
                    .addRecipeInputLine(this.xlHotCoolantTurbineWorkableHandler)
                    .addRecipeOutputLine(this.xlHotCoolantTurbineWorkableHandler);
        } else {
            final ITextComponent tooltip = new TextComponentTranslation("gregtech.multiblock.invalid_structure.tooltip");
            tooltip.setStyle(new Style().setColor(TextFormatting.GRAY));
            builder.customLine(text -> text.addTextComponent(new TextComponentTranslation("gregtech.multiblock.invalid_structure")
                    .setStyle(new Style().setColor(TextFormatting.RED)
                            .setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, tooltip)))));
        }
    }

    protected void addMaintenanceDisplayText(GUIDisplayBuilder builder) {
        final Instant now = Instant.now();
        final SimpleDateFormat dateFormat = new SimpleDateFormat("E, MMMM d, yyyy hh:mm:ss aa");
        final long timeElapsed = now.getEpochSecond() - this.placedDown.getEpochSecond();
        builder.addTranslationLine("tj.multiblock.date.placed_down", dateFormat.format(Date.from(this.placedDown)))
                .addTranslationLine("tj.multiblock.date.ago", TJValues.thousandFormat.format(timeElapsed / 3600), TJValues.thousandFormat.format((timeElapsed % 3600) / 60), TJValues.thousandFormat.format(timeElapsed % 60))
                .addEmptyLine()
                .addMaintenanceDisplayLines(this.getProblems(), this.hasProblems(), 1000);
    }

    private void addRotorDisplayText(GUIDisplayBuilder builder) {
        builder.addTextComponent(new TextComponentString(":")
                .appendText(" ")
                .appendSibling(withButton(new TextComponentString("[<]"), "leftPage"))
                .appendText(" ")
                .appendSibling(withButton(new TextComponentString("[>]"), "rightPage")));
        final int rotorHolderSize = getAbilities(ABILITY_ROTOR_HOLDER).size();
        for (int i = this.pageIndex, rotorIndex = i + 1; i < this.pageIndex + this.pageSize; i++, rotorIndex++) {
            if (i < rotorHolderSize) {
                final MetaTileEntityRotorHolderForNuclearCoolant rotorHolder = this.getAbilities(ABILITY_ROTOR_HOLDER).get(i);

                final double durability = rotorHolder.getRotorDurability() * 100;
                final double efficiency = rotorHolder.getRotorEfficiency() * 100;

                final String colorText = !rotorHolder.hasRotorInInventory() ? "§f"
                        : durability > 25 ? "§a"
                        : durability > 10 ? "§e" : "§c";

                final String rotorName = rotorHolder.getRotorInventory().getStackInSlot(0).getDisplayName();
                final String shortRotorName = rotorName.length() > 26 ? rotorName.substring(0, 26) + "..." : rotorName;
                builder.addTextComponentWithHover(new TextComponentString("-")
                        .appendText(" ")
                        .appendSibling(new TextComponentString(colorText + "[" + rotorIndex + "] " + (shortRotorName.equals("Air") ? TextUtils.translate("tj.multiblock.extreme_turbine.insertrotor") : shortRotorName))), hoverBuilder -> hoverBuilder.addTranslationLine("tj.multiblock.extreme_turbine.name", new TextComponentTranslation(rotorHolder.getRotorInventory().getStackInSlot(0).getDisplayName().equals("Air") ?
                                "gregtech.multiblock.extreme_turbine.norotor" : rotorHolder.getRotorInventory().getStackInSlot(0).getDisplayName()))
                                .addTranslationLine("tj.multiblock.parallel.status", new TextComponentTranslation(rotorHolder.isFrontFaceFree() ? "tj.multiblock.extreme_turbine.obstructed.not"
                                        : "tj.multiblock.extreme_turbine.obstructed"))
                                .addTranslationLine("tj.multiblock.extreme_turbine.speed", TJValues.thousandFormat.format(rotorHolder.getCurrentRotorSpeed()), TJValues.thousandFormat.format(rotorHolder.getMaxRotorSpeed()))
                                .addTranslationLine("tj.multiblock.extreme_turbine.efficiency", TJValues.thousandFormat.format(efficiency))
                                .addTranslationLine("tj.multiblock.extreme_turbine.durability", TJValues.thousandFormat.format(durability))
                                .addItemStack(rotorHolder.getRotorInventory().getStackInSlot(0)));
            }
        }
    }

    private void handleRotorDisplayClick(String componentData, Widget.ClickData clickData) {
        if (componentData.equals("leftPage")) {
            if (this.pageIndex > 0)
                this.pageIndex -= this.pageSize;
        } else {
            if (this.pageIndex < this.getAbilities(ABILITY_ROTOR_HOLDER).size() - this.pageSize)
                this.pageIndex += this.pageSize;
        }
    }

    @Override
    protected void handleDisplayClick(String componentData, Widget.ClickData clickData) {
        this.fastModeConsumer.apply(componentData.equals("false"));
    }

    @Override
    protected BlockPattern createStructurePattern() {
        return this.turbineType == null ? null : this.getStructurePattern();
    }

    private BlockPattern getStructurePattern() {
        FactoryBlockPattern factoryPattern = FactoryBlockPattern.start(RIGHT, UP, BACK)
                .aisle("CCCCCCC", "CHHHHHC", "CHHHHHC", "CHHHHHC", "CHHHHHC", "CHHHHHC", "CCCCCCC")
                .aisle("CHHHHHC", "R#####R", "CCCCCCC", "HCCCCCH", "CCCCCCC", "R#####R", "CHHHHHC")
                .aisle("CHHHHHC", "CCCCCCC", "CCCCCCC", "HCCCCCH", "CCCCCCC", "CCCCCCC", "CHHHHHC");
        for (int i = 0; i < (this.parallels / 4) - 2; i++) {
            factoryPattern.aisle("CHHHHHC", "CCCCCCC", "CCCCCCC", "HCCCCCH", "CCCCCCC", "CCCCCCC", "CHHHHHC");
            factoryPattern.aisle("CHHHHHC", "R#####R", "CCCCCCC", "HCCCCCH", "CCCCCCC", "R#####R", "CHHHHHC");
            factoryPattern.aisle("CHHHHHC", "CCCCCCC", "CCCCCCC", "HCCCCCH", "CCCCCCC", "CCCCCCC", "CHHHHHC");
        }
        return factoryPattern.aisle("CHHHHHC", "CCCCCCC", "CCCCCCC", "HCCCCCH", "CCCCCCC", "CCCCCCC", "CHHHHHC")
                .aisle("CHHHHHC", "R#####R", "CCCCCCC", "HCCCCCH", "CCCCCCC", "R#####R", "CHHHHHC")
                .aisle("CCCCCCC", "CHHHHHC", "CHHHHHC", "CHHSHHC", "CHHHHHC", "CHHHHHC", "CCCCCCC")
                .where('S', this.selfPredicate())
                .where('#', isAirPredicate())
                .where('C', statePredicate(this.getCasingState()))
                .where('H', statePredicate(this.getCasingState()).or(abilityPartPredicate(ALLOWED_ABILITIES)).or(multiiPartPredicate()))
                .where('R', abilityPartPredicate(ABILITY_ROTOR_HOLDER))
                .build();
    }

    public IBlockState getCasingState() {
        return METAL_CASING_1.getState(MetalCasing1.CasingType.MARAGING_STEEL_250);
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart sourcePart) {
        return MARAGING_STEEL_250_CASING;
    }

    @Override
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        this.exportFluidHandler = new FluidTankList(true, this.getAbilities(EXPORT_FLUIDS));
        this.importItemHandler = new ItemHandlerList(this.getAbilities(IMPORT_ITEMS));
        if (this.getAbilities(MAINTENANCE_HATCH).isEmpty())
            return;
        MetaTileEntityMaintenanceHatch maintenanceHatch = this.getAbilities(MAINTENANCE_HATCH).get(0);
        if (maintenanceHatch.getType() == 2 || !GAConfig.GT5U.enableMaintenance) {
            this.maintenance_problems = 0b111111;
        } else {
            this.readMaintenanceData(maintenanceHatch);
            if (maintenanceHatch.getType() == 0 && storedTaped) {
                maintenanceHatch.setTaped(true);
                this.storeTaped(false);
            }
        }
    }

    @Override
    public void invalidateStructure() {
        super.invalidateStructure();
        this.importFluidHandler = new FluidTankList(true, Collections.emptyList());
        this.importItemHandler = new ItemHandlerList(Collections.emptyList());


        if (!this.getAbilities(ABILITY_ROTOR_HOLDER).isEmpty()) {
            super.invalidateStructure();
        }
    }

    @Override
    public void writeInitialSyncData(PacketBuffer buf) {
        super.writeInitialSyncData(buf);
        buf.writeByte(this.maintenance_problems);
        buf.writeInt(this.timeActive);
        buf.writeInt(this.parallels);
    }

    @Override
    public void receiveInitialSyncData(PacketBuffer buf) {
        super.receiveInitialSyncData(buf);
        this.maintenance_problems = buf.readByte();
        this.timeActive = buf.readInt();
        this.parallels = buf.readInt();
        this.structurePattern = this.createStructurePattern();
    }

    @Override
    public void receiveCustomData(int dataId, PacketBuffer buf) {
        super.receiveCustomData(dataId, buf);
        if (dataId == STORE_TAPED) {
            this.storedTaped = buf.readBoolean();
            this.scheduleRenderUpdate();
        } else if (dataId == 10) {
            this.parallels = buf.readInt();
            this.structurePattern = this.createStructurePattern();
            this.scheduleRenderUpdate();
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setByte("Maintenance", this.maintenance_problems);
        data.setInteger("ActiveTimer", this.timeActive);
        data.setInteger("parallels", this.parallels);
        data.setLong("placedDownDate", this.placedDown.getEpochSecond());
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        this.maintenance_problems = data.getByte("Maintenance");
        this.timeActive = data.getInteger("ActiveTimer");
        if (data.hasKey("parallels")) {
            this.parallels = data.getInteger("parallels");
            this.structurePattern = this.createStructurePattern();
        }
        if (data.hasKey("placedDownDate"))
            this.placedDown = Instant.ofEpochSecond(data.getLong("placedDownDate"));
    }

    public boolean isActive() {
        return this.isTurbineFaceFree() && this.xlHotCoolantTurbineWorkableHandler.isActive() && this.xlHotCoolantTurbineWorkableHandler.isWorkingEnabled();
    }

    public boolean isWorkingEnabled() {
        return this.xlHotCoolantTurbineWorkableHandler.isWorkingEnabled();
    }

    public void setWorkingEnabled(boolean isWorking) {
        this.xlHotCoolantTurbineWorkableHandler.setWorkingEnabled(isWorking);
    }


    @Override
    public boolean isTurbineFaceFree() {
        return true;
    }

    private boolean getDoStructureCheck() {
        if (isStructureFormed())
            this.doStructureCheck = false;
        return this.doStructureCheck;
    }

    private void setDoStructureCheck(boolean check) {
        if (isStructureFormed()) {
            this.doStructureCheck = true;
            this.invalidateStructure();
            this.structurePattern = this.createStructurePattern();
        }
    }

    @SideOnly(Side.CLIENT)
    public String getRecipeMapName() {
        return this.turbineType.recipeMap.getLocalizedName();
    }

    /**
     * Sets the maintenance problem corresponding to index to fixed
     *
     * @param index the index of the maintenance problem
     */
    public void setMaintenanceFixed(int index) {
        this.maintenance_problems |= 1 << index;
    }

    /**
     * Used to cause a single random maintenance problem
     */
    protected void causeProblems() {
        this.maintenance_problems &= ~(1 << ((int) (XSTR_RAND.nextFloat()*5)));
    }

    /**
     *
     * @return the byte value representing the maintenance problems
     */
    public byte getProblems() {
        return this.maintenance_problems;
    }

    /**
     *
     * @return the amount of maintenance problems the multiblock has
     */
    public int getNumProblems() {
        return 6 - Integer.bitCount(this.maintenance_problems);
    }

    /**
     *
     * @return whether the multiblock has any maintenance problems
     */
    public boolean hasProblems() {
        return this.maintenance_problems < 63;
    }

    /**
     * Used to calculate whether a maintenance problem should happen based on machine time active
     * @param duration duration in ticks to add to the counter of active time
     */

    public void calculateMaintenance(int duration) {
        MetaTileEntityMaintenanceHatch maintenanceHatch = getAbilities(MAINTENANCE_HATCH).get(0);
        if (maintenanceHatch.getType() == 2 || !GAConfig.GT5U.enableMaintenance) {
            return;
        }

        this.timeActive += duration;
        if (minimumMaintenanceTime - this.timeActive <= 0)
            if(XSTR_RAND.nextFloat() - 0.75f >= 0) {
                this.causeProblems();
                maintenanceHatch.setTaped(false);
            }
    }

    private void readMaintenanceData(MetaTileEntityMaintenanceHatch hatch) {
        if (hatch.hasMaintenanceData()) {
            Tuple<Byte, Integer> data = hatch.readMaintenanceData();
            this.maintenance_problems = data.getFirst();
            this.timeActive = data.getSecond();
        }
    }

    public void storeTaped(boolean isTaped) {
        this.storedTaped = isTaped;
        this.writeCustomData(STORE_TAPED, buf -> buf.writeBoolean(isTaped));
    }

    @Override
    public int[][] getBarMatrix() {
        return new int[2][1];
    }

    @Override
    public void getProgressBars(Queue<UnaryOperator<ProgressBar.ProgressBarBuilder>> bars) {
        bars.add(bar -> bar.setProgress(this.xlHotCoolantTurbineWorkableHandler::getEnergyStored).setMaxProgress(this.xlHotCoolantTurbineWorkableHandler::getEnergyCapacity)
                .setLocale("tj.multiblock.bars.energy")
                .setColor(0xFFF6FF00));
        bars.add(bar -> bar.setProgress(this::getFuelAmount).setMaxProgress(this::getFuelCapacity)
                .setLocale("tj.multiblock.bars.fuel").setParams(() -> new Object[]{this.xlHotCoolantTurbineWorkableHandler.getFuelName()})
                .setFluidStackSupplier(this.xlHotCoolantTurbineWorkableHandler::getFuelStack));
    }

    private long getFuelAmount() {
        return TJFluidUtils.getFluidAmountFromTanks(this.xlHotCoolantTurbineWorkableHandler.getFuelStack(), this.getImportFluidHandler());
    }

    private long getFuelCapacity() {
        return TJFluidUtils.getFluidCapacityFromTanks(this.xlHotCoolantTurbineWorkableHandler.getFuelStack(), this.getImportFluidHandler());
    }

    private IEnergyContainer getEnergyContainer() {
        return this.energyContainer;
    }

    private IMultipleTankHandler getImportFluidHandler() {
        return this.importFluidHandler;
    }

    private IMultipleTankHandler getExportFluidHandler() {
        return this.exportFluidHandler;
    }

    protected int getExtended() {
        return 0;
    }

    /**
     * Recipe Uid for JEI recipe click area.
     */
    public String getRecipeUid() {
        return Gregicality.MODID + ":" + this.recipeMap.getUnlocalizedName();
    }


    @Override
    public void setJEIPreviewLayer(int layer) {
        this.parallels = MathHelper.clamp(layer, this.getMinExtent(), this.getMaxExtent());
        this.structurePattern = this.createStructurePattern();
    }

    @Override
    public int getJEIPreviewLayer() {
        return this.parallels;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldPlaySound() {
        return this.isValid() && this.workableHandler.isActive() && this.isStructureFormed();
    }
}
