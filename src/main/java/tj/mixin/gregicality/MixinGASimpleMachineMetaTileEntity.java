package tj.mixin.gregicality;

import gregicadditions.Gregicality;
import gregicadditions.machines.overrides.GASimpleMachineMetaTileEntity;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.widgets.DischargerSlotWidget;
import gregtech.api.gui.widgets.ImageWidget;
import gregtech.api.gui.widgets.ProgressWidget;
import gregtech.common.gui.widget.GhostCircuitWidget;
import gregtech.api.metatileentity.SimpleMachineMetaTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tj.TJConfig;
import tj.capability.IRecipeMap;
import tj.mui.TJGuiTextures;
import tj.mui.widgets.impl.*;
import tj.mixin.gregtech.IMixinAbstractRecipeLogic;
import tj.util.VoltageOverclock;
import tj.util.references.IntegerReference;

@Mixin(value = GASimpleMachineMetaTileEntity.class, remap = false)
public abstract class MixinGASimpleMachineMetaTileEntity extends MixinGAWorkableTieredMetaTileEntity {

    @Final
    @Shadow
    private ItemStackHandler chargerInventory;

    public MixinGASimpleMachineMetaTileEntity(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Shadow
    public abstract boolean isAutoOutputItems();

    @Shadow
    public abstract void setAutoOutputItems(boolean autoOutputItems);

    @Shadow
    public abstract boolean isAutoOutputFluids();

    @Shadow
    public abstract void setAutoOutputFluids(boolean autoOutputFluids);

    @Inject(method = "createGuiTemplate", at = @At("RETURN"), cancellable = true)
    private void injectCreateGUITemplate(EntityPlayer player, CallbackInfoReturnable<ModularUI.Builder> cir) {
        if (!TJConfig.machines.multiblockUIOverrides) return;
        RecipeOutputDisplayWidget displayWidget = new RecipeOutputDisplayWidget(77, 22, 21, 20)
                .setFluidOutputSupplier(((IMixinAbstractRecipeLogic) this.workable)::getFluidOutputs)
                .setItemOutputSupplier(((IMixinAbstractRecipeLogic) this.workable)::getItemOutputs)
                .setItemOutputInventorySupplier(this::getExportItems)
                .setFluidOutputTankSupplier(this::getExportFluids);
        final IntegerReference leftButtonStart = new IntegerReference(7);
        cir.setReturnValue(((IRecipeMap) this.workable.recipeMap).createUITemplateAdvanced(this.workable::getProgressPercent,
                this.importItems, this.exportItems, this.importFluids, this.exportFluids, displayWidget, (uiBuilder, offsetY) -> {
            if (this.workable.recipeMap instanceof SimpleMachineMetaTileEntity.RecipeMapWithConfigButton) {
                leftButtonStart.getAndIncrement(((SimpleMachineMetaTileEntity.RecipeMapWithConfigButton) workable.recipeMap).getLeftButtonOffset());
            }
            if (this.exportItems.getSlots() > 0) {
                uiBuilder.widget(new TJToggleButtonWidget(leftButtonStart.getAndIncrement(18), 26 + offsetY, 18, 18,
                        GuiTextures.BUTTON_ITEM_OUTPUT, this::isAutoOutputItems, this::setAutoOutputItems)
                        .addHoverTooltip(false, "gregtech.gui.item_auto_output.tooltip.disabled")
                        .addHoverTooltip(true, "gregtech.gui.item_auto_output.tooltip.enabled"));
            }
            if (this.exportFluids.getTanks() > 0) {
                uiBuilder.widget(new TJToggleButtonWidget(leftButtonStart.getAndIncrement(18), 26 + offsetY, 18, 18,
                        GuiTextures.BUTTON_FLUID_OUTPUT, this::isAutoOutputFluids, this::setAutoOutputFluids)
                        .addHoverTooltip(false, "gregtech.gui.fluid_auto_output.tooltip.disabled")
                        .addHoverTooltip(true, "gregtech.gui.fluid_auto_output.tooltip.enabled"));
            }
            uiBuilder.bindPlayerInventory(player.inventory, 48 + offsetY)
                    .widget(new ImageWidget(79, 42, 18, 18, GuiTextures.INDICATOR_NO_ENERGY)
                            .setPredicate(this.workable::isHasNotEnoughEnergy))
                    .widget(new ImageWidget(79, 60, 18, 18, GuiTextures.CAUTION_ICON)
                            .setHoverTooltip(this.workable::getHasProblemsReason)
                            .setPredicate(this.workable::isHasProblems))
                    .widget(new TJCycleButtonWidget<>(leftButtonStart.getAndIncrement(18), 26 + offsetY, 18, 18, VoltageOverclock.class,
                            () -> VoltageOverclock.values()[this.workable.getOverclockTier()],
                            voltage -> this.workable.setOverclockTier(Math.min(this.getTier() + 1, voltage.ordinal())))
                            .addHoverTooltip("gregtech.gui.overclock.description")
                            .addBackgroundTextures(TJGuiTextures.EMPTY_BUTTON))
                    .widget(new TJToggleButtonWidget(leftButtonStart.getAndIncrement(18), 26 + offsetY, 18, 18, GuiTextures.TOGGLE_BUTTON_BACK,
                            this.workable::isCheckOutputsFitBeforeStarting, this.workable::setCheckOutputsFitBeforeStarting)
                            .addHoverTooltip(false, "gregtech.multiblock.check_output_fit_before.disabled")
                            .addHoverTooltip(true, "gregtech.multiblock.check_output_fit_before.enabled"))
                    .widget(new GhostCircuitWidget(this.ghostCircuitInventory, 151, 26 + offsetY))
                    .image(-28, 0, 26, 104, GuiTextures.BORDERED_BACKGROUND)
                    .image(-28, 138, 26, 26, GuiTextures.BORDERED_BACKGROUND)
                    .image(-28, 108, 26, 26, GuiTextures.BORDERED_BACKGROUND)
                    .widget(new TJLabelWidget(7, -18, 162, 18, TJGuiTextures.MACHINE_LABEL_2, () -> Gregicality.MODID + ":"
                            + this.workable.recipeMap.getUnlocalizedName())
                            .setItemLabel(this.getStackForm()).setLocale(this.getMetaFullName()))
                    .widget(new TJProgressBarWidget(-24, 4, 18, 78, this.energyContainer::getEnergyStored,
                            this.energyContainer::getEnergyCapacity, ProgressWidget.MoveType.VERTICAL)
                            .setLocale("tj.multiblock.bars.energy", null)
                            .setBarTexture(TJGuiTextures.BAR_YELLOW)
                            .setTexture(TJGuiTextures.FLUID_BAR)
                            .setInverted(true))
                    .widget(new DischargerSlotWidget(this.chargerInventory, 0, -24, 82)
                            .setBackgroundTexture(GuiTextures.SLOT, GuiTextures.CHARGER_OVERLAY))
                    .widget(new TJToggleButtonWidget(-24, 142, 18, 18, TJGuiTextures.TOGGLE_POWER_BUTTON, this.workable::isWorkingEnabled,
                            this.workable::setWorkingEnabled)
                            .addHoverTooltip(false, "machine.universal.toggle.run.mode.disabled")
                            .addHoverTooltip(true, "machine.universal.toggle.run.mode.enabled"))
                    .widget(displayWidget);
        }));
    }
}
