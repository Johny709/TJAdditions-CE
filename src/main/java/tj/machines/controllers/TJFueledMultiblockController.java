package tj.machines.controllers;

import gregicadditions.machines.GATileEntities;
import gregicadditions.machines.multi.GAFueledMultiblockController;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.Widget;
import gregtech.api.recipes.machines.FuelRecipeMap;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.HoverEvent;
import tj.TJValues;
import tj.capability.IJEIRecipeUID;
import tj.capability.IProgressBar;
import tj.capability.ProgressBar;
import tj.mui.TJGuiTextures;
import tj.mui.TJHorizontoalTabListRenderer;
import tj.mui.widgets.WidgetTabBuilder;
import tj.mui.widgets.impl.*;

import javax.annotation.OverridingMethodsMustInvokeSuper;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.List;
import java.util.Queue;
import java.util.function.UnaryOperator;

import static tj.mui.TJGuiTextures.*;
import static tj.mui.TJGuiTextures.TOGGLE_CAUTION_BUTTON;
import static tj.mui.TJGuiTextures.TOGGLE_POWER_BUTTON;
import static tj.mui.TJHorizontoalTabListRenderer.HorizontalStartCorner.LEFT;
import static tj.mui.TJHorizontoalTabListRenderer.VerticalLocation.BOTTOM;

public abstract class TJFueledMultiblockController extends GAFueledMultiblockController implements IJEIRecipeUID {

    protected Instant placedDown = Instant.now();
    protected boolean doStructureCheck;

    public TJFueledMultiblockController(ResourceLocation metaTileEntityId, FuelRecipeMap recipeMap, long maxVoltage) {
        super(metaTileEntityId, recipeMap, maxVoltage);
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
        this.addTabs(tabBuilder, entityPlayer);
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

    @OverridingMethodsMustInvokeSuper
    protected void addTabs(WidgetTabBuilder tabBuilder, EntityPlayer player) {
        tabBuilder.addTab("tj.multiblock.tab.display", this.getStackForm(), this::mainDisplayTab);
        tabBuilder.addTab("tj.multiblock.tab.maintenance", GATileEntities.MAINTENANCE_HATCH[0].getStackForm(), this::maintenanceDisplayTab);
    }

    @OverridingMethodsMustInvokeSuper
    protected void mainDisplayTab(List<Widget> widgetGroup) {
        widgetGroup.add(new ScrollingWidgetGroup<>(10, -11, 185, 140)
                .addSubWidget(new AdvancedDisplayWidget(0, 0, this::addDisplayText, 0xFFFFFF)
                        .addClickHandler(this::handleDisplayClick)
                        .setMaxWidthLimit(180))
                .setResetScrollOnSizeChange(true));
        widgetGroup.add(new TJToggleButtonWidget(175, 169, 18, 18, TOGGLE_POWER_BUTTON, this::isWorkingEnabled, this::setWorkingEnabled)
                .addHoverTooltip(false, "machine.universal.toggle.run.mode.disabled")
                .addHoverTooltip(true, "machine.universal.toggle.run.mode.enabled"));
        widgetGroup.add(new TJToggleButtonWidget(175, 133, 18, 18, TOGGLE_CAUTION_BUTTON, this::getDoStructureCheck, this::setDoStructureCheck)
                .addHoverTooltip(false, "machine.universal.toggle.check.mode.disabled")
                .addHoverTooltip(true, "machine.universal.toggle.check.mode.enabled"));
    }

    @OverridingMethodsMustInvokeSuper
    protected void maintenanceDisplayTab(List<Widget> widgetGroup) {
        widgetGroup.add(new ScrollingWidgetGroup<>(10, -11, 185, 140)
                .addSubWidget(new AdvancedDisplayWidget(0, 0, this::addMaintenanceDisplayText, 0xFFFFFF)
                        .setMaxWidthLimit(180))
                .setResetScrollOnSizeChange(true));
    }

    @OverridingMethodsMustInvokeSuper
    protected void addDisplayText(GUIDisplayBuilder builder) {
        if (!this.isStructureFormed()) {
            final ITextComponent tooltip = new TextComponentTranslation("gregtech.multiblock.invalid_structure.tooltip");
            tooltip.setStyle(new Style().setColor(TextFormatting.GRAY));
            builder.customLine(text -> text.addTextComponent(new TextComponentTranslation("gregtech.multiblock.invalid_structure")
                    .setStyle(new Style().setColor(TextFormatting.RED)
                            .setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, tooltip)))));
        }
    }

    @OverridingMethodsMustInvokeSuper
    protected void addMaintenanceDisplayText(GUIDisplayBuilder builder) {
        final Instant now = Instant.now();
        final SimpleDateFormat dateFormat = new SimpleDateFormat("E, MMMM d, yyyy hh:mm:ss aa");
        final long timeElapsed = now.getEpochSecond() - this.placedDown.getEpochSecond();
        builder.addTranslationLine("tj.multiblock.date.placed_down", dateFormat.format(Date.from(this.placedDown)))
                .addTranslationLine("tj.multiblock.date.ago", TJValues.thousandFormat.format(timeElapsed / 3600), TJValues.thousandFormat.format((timeElapsed % 3600) / 60), TJValues.thousandFormat.format(timeElapsed % 60))
                .addEmptyLine()
                .addMufflerDisplayLine(!this.hasMufflerHatch() || this.isMufflerFaceFree(), 999)
                .addMaintenanceDisplayLines(this.getProblems(), this.hasProblems(), 1000);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setLong("placedDownDate", this.placedDown.getEpochSecond());
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        if (data.hasKey("placedDownDate"))
            this.placedDown = Instant.ofEpochSecond(data.getLong("placedDownDate"));
    }

    public boolean isWorkingEnabled() {
        return this.workableHandler.isWorkingEnabled();
    }

    public void setWorkingEnabled(boolean isWorking) {
        this.workableHandler.setWorkingEnabled(isWorking);
    }

    protected boolean getDoStructureCheck() {
        if (this.isStructureFormed())
            this.doStructureCheck = false;
        return this.doStructureCheck;
    }

    protected void setDoStructureCheck(boolean check) {
        if (this.isStructureFormed()) {
            this.doStructureCheck = true;
            this.invalidateStructure();
            this.structurePattern = this.createStructurePattern();
        }
    }

    protected int getExtended() {
        return 0;
    }

    /**
     * Recipe Uid for JEI recipe click area.
     */
    @Override
    public String getRecipeUid() {
        return null;
    }
}
