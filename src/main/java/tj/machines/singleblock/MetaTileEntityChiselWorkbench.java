package tj.machines.singleblock;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import gregtech.api.capability.impl.NotifiableItemHandlerList;
import gregtech.api.capability.impl.NotifiableItemStackHandler;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.widgets.*;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntityHolder;
import gregtech.api.render.Textures;
import gregtech.common.sound.GTSoundEvents;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import tj.capability.impl.workable.ChiselWorkbenchWorkableHandler;
import tj.mui.TJGuiTextures;
import tj.mui.widgets.impl.*;
import tj.textures.TJTextures;
import tj.util.EnumFacingHelper;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;

import static gregtech.api.gui.GuiTextures.*;
import static gregtech.api.gui.GuiTextures.SLOT;
import static tj.mui.TJGuiTextures.TOGGLE_POWER_BUTTON;

public class MetaTileEntityChiselWorkbench extends TJTieredWorkableMetaTileEntity {

    private final ChiselWorkbenchWorkableHandler workableHandler = new ChiselWorkbenchWorkableHandler(this);
    private final ItemStackHandler ghostCircuitSlot = new NotifiableItemStackHandler(this, 1);
    private final ItemStackHandler ghostCircuitSlot1 = new NotifiableItemStackHandler(this, 1);
    private final IItemHandlerModifiable combinedInventory;
    private final int parallel;

    public MetaTileEntityChiselWorkbench(ResourceLocation metaTileEntityId, int tier) {
        super(metaTileEntityId, tier);
        this.parallel = this.getTier();
        this.combinedInventory = new NotifiableItemHandlerList(this, Arrays.asList(this.ghostCircuitSlot, this.ghostCircuitSlot1, this.importItems));
    }

    @Override
    public MetaTileEntity createMetaTileEntity(MetaTileEntityHolder holder) {
        return new MetaTileEntityChiselWorkbench(this.metaTileEntityId, this.getTier());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        super.addInformation(stack, player, tooltip, advanced);
        tooltip.add(I18n.format("tj.multiblock.parallel", this.parallel));
        tooltip.add(I18n.format("tj.multiblock.large_chisel_workbench.description"));
    }

    @Override
    public void update() {
        super.update();
        if (!this.getWorld().isRemote)
            this.workableHandler.update();
    }

    @Override
    protected IItemHandlerModifiable createImportItemHandler() {
        return new NotifiableItemStackHandler(this, 3);
    }

    @Override
    protected IItemHandlerModifiable createExportItemHandler() {
        return new NotifiableItemStackHandler(this, 4);
    }

    @Override
    protected ModularUI createUI(EntityPlayer player) {
        final RecipeOutputDisplayWidget displayWidget = new RecipeOutputDisplayWidget(77, 21, 21, 20)
                .setFluidOutputSupplier(this.workableHandler::getFluidOutputs)
                .setItemOutputSupplier(this.workableHandler::getItemOutputs)
                .setItemOutputInventorySupplier(this::getExportItems)
                .setFluidOutputTankSupplier(this::getExportFluids);
        final ModularUI.Builder builder = ModularUI.builder(BORDERED_BACKGROUND, 176, 166);
        for (int i = 0; i < this.exportItems.getSlots(); i++) {
            builder.widget(new SlotWidget(this.exportItems, i, 105 + (18 * (i % 2)), 22 + (18 * (i / 2)), true, false)
                            .setBackgroundTexture(SLOT))
                    .widget(new RecipeOutputSlotWidget(i, 105 + (18 * (i % 2)), 22 + (18 * (i / 2)), 18, 18, displayWidget::getItemOutputAt, null));
        }
        return builder.image(-28, 0, 26, 104, BORDERED_BACKGROUND)
                .image(-28, 138, 26, 26, BORDERED_BACKGROUND)
                .widget(new TJLabelWidget(7, -18, 162, 18, TJGuiTextures.MACHINE_LABEL_2, this::getRecipeUid)
                        .setItemLabel(this.getStackForm()).setLocale(this.getMetaFullName()))
                .widget(new TJProgressBarWidget(-24, 4, 18, 78, this.energyContainer::getEnergyStored, this.energyContainer::getEnergyCapacity, ProgressWidget.MoveType.VERTICAL)
                        .setLocale("tj.multiblock.bars.energy", null)
                        .setBarTexture(TJGuiTextures.BAR_YELLOW)
                        .setTexture(TJGuiTextures.FLUID_BAR)
                        .setInverted(true))
                .widget(new ProgressWidget(this.workableHandler::getProgressPercent, 77, 21, 21, 20, PROGRESS_BAR_ARROW, ProgressWidget.MoveType.HORIZONTAL))
                .widget(new SlotWidget(this.importItems, 0, 16, 22, true, true)
                        .setBackgroundTexture(SLOT, INT_CIRCUIT_OVERLAY))
                .widget(new SlotWidget(this.importItems, 1, 34, 22, true, true)
                        .setBackgroundTexture(SLOT, INT_CIRCUIT_OVERLAY))
                .widget(new SlotWidget(this.importItems, 2, 52, 22, true, true)
                        .setBackgroundTexture(SLOT, MOLD_OVERLAY))
                .widget(new DischargerSlotWidget(this.chargerInventory, 0, -24, 82)
                        .setBackgroundTexture(SLOT, CHARGER_OVERLAY))
                .widget(new AdvancedGhostCircuitWidget(this.ghostCircuitSlot, 133, 62)
                        .addSelectorPanel(builder::widget))
                .widget(new AdvancedGhostCircuitWidget(this.ghostCircuitSlot1, 151, 62)
                        .addSelectorPanel(builder::widget))
                .widget(new TJToggleButtonWidget(-24, 142, 18, 18, TOGGLE_POWER_BUTTON, this.workableHandler::isWorkingEnabled, this.workableHandler::setWorkingEnabled)
                        .addHoverTooltip(false, "machine.universal.toggle.run.mode.disabled")
                        .addHoverTooltip(true, "machine.universal.toggle.run.mode.enabled"))
                .widget(new TJToggleButtonWidget(7, 62, 18, 18, BUTTON_ITEM_OUTPUT, this::isAutoOutputItems, this::setItemAutoOutput)
                        .addHoverTooltip(false, "gregtech.gui.item_auto_output.tooltip.disabled")
                        .addHoverTooltip(true, "gregtech.gui.item_auto_output.tooltip.enabled"))
                .widget(new TJToggleButtonWidget(25, 62, 18, 18, BUTTON_FLUID_OUTPUT, this::isAutoOutputFluids, this::setFluidAutoOutput)
                        .addHoverTooltip(false, "gregtech.gui.fluid_auto_output.tooltip.disabled")
                        .addHoverTooltip(true, "grgetech.gui.fluid_auto_output.toolitp.enabled"))
                .widget(new TJImageWidget(79, 42, 18, 18, INDICATOR_NO_ENERGY)
                        .setPredicate(this.workableHandler::hasNotEnoughEnergy))
                .widget(new TJImageWidget(79, 60, 18, 18, GuiTextures.CAUTION_ICON)
                        .setHoverTooltip(this.workableHandler::getHasProblemReason)
                        .setPredicate(this.workableHandler::isHasProblems))
                .bindPlayerInventory(player.inventory)
                .widget(displayWidget)
                .build(this.getHolder(), player);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntity(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        super.renderMetaTileEntity(renderState, translation, pipeline);
        TJTextures.TJ_ASSEMBLER_OVERLAY.render(renderState, translation, pipeline, this.frontFacing, this.workableHandler.isActive(), this.workableHandler.isHasProblems(), this.workableHandler.isWorkingEnabled());
        TJTextures.CHISEL.renderSided(this.frontFacing.getOpposite(), renderState, translation, pipeline);
        TJTextures.CHISEL.renderSided(EnumFacingHelper.getLeftFacingFrom(this.frontFacing), renderState, translation, pipeline);
        TJTextures.CHISEL.renderSided(EnumFacingHelper.getRightFacingFrom(this.frontFacing), renderState, translation, pipeline);
        Textures.PIPE_OUT_OVERLAY.renderSided(this.getOutputFacing(), renderState, translation, pipeline);
        if (this.isAutoOutputItems())
            Textures.ITEM_OUTPUT_OVERLAY.renderSided(this.getOutputFacing(), renderState, translation, pipeline);
        if (this.isAutoOutputFluids())
            Textures.FLUID_OUTPUT_OVERLAY.renderSided(this.getOutputFacing(), renderState, translation, pipeline);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setTag("ghostCircuit", this.ghostCircuitSlot.serializeNBT());
        data.setTag("ghostCircuit1", this.ghostCircuitSlot1.serializeNBT());
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        this.ghostCircuitSlot.deserializeNBT(data.getCompoundTag("ghostCircuit"));
        this.ghostCircuitSlot1.deserializeNBT(data.getCompoundTag("ghostCircuit1"));
    }

    @Override
    public IItemHandlerModifiable getImportItemInventory() {
        return this.combinedInventory;
    }

    @Override
    public int getParallel() {
        return this.parallel;
    }

    @Override
    public String getRecipeUid() {
        return "chisel.chiseling";
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldPlaySound() {
        return this.isValid() && workableHandler.isActive() && workableHandler.isWorkingEnabled();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public SoundEvent getSound() {
        return GTSoundEvents.CUT;
    }
}
