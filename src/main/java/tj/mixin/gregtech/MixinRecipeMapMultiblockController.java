package tj.mixin.gregtech;

import gregicadditions.Gregicality;
import gregtech.api.capability.IEnergyContainer;
import gregtech.api.capability.IMultipleTankHandler;
import gregtech.api.capability.impl.MultiblockRecipeLogic;
import gregtech.api.gui.Widget;
import gregtech.api.metatileentity.multiblock.RecipeMapMultiblockController;
import gregtech.api.recipes.RecipeMap;
import gregtech.common.ConfigHolder;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import tj.machines.controllers.GUIDisplayBuilder;
import tj.mui.widgets.impl.TJToggleButtonWidget;

import java.util.List;

import static tj.mui.TJGuiTextures.TOGGLE_POWER_BUTTON;

@Mixin(value = RecipeMapMultiblockController.class, remap = false)
public abstract class MixinRecipeMapMultiblockController extends MixinMultiblockWithDisplayBase {

    @Shadow
    protected IEnergyContainer energyContainer;

    @Shadow
    protected MultiblockRecipeLogic recipeMapWorkable;

    @Shadow
    public abstract IEnergyContainer getEnergyContainer();

    @Shadow
    protected IItemHandlerModifiable inputInventory;

    @Shadow
    protected IMultipleTankHandler inputFluidInventory;

    @Shadow
    protected IItemHandlerModifiable outputInventory;

    @Shadow
    protected IMultipleTankHandler outputFluidInventory;

    @Shadow
    @Final
    public RecipeMap<?> recipeMap;

    @Shadow
    public abstract IMultipleTankHandler getInputFluidInventory();

    public MixinRecipeMapMultiblockController(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Override
    protected void addMainDisplayTab(List<Widget> widgetGroup) {
        super.addMainDisplayTab(widgetGroup);
        widgetGroup.add(new TJToggleButtonWidget(175, 169, 18, 18, TOGGLE_POWER_BUTTON, this.recipeMapWorkable::isWorkingEnabled, this.recipeMapWorkable::setWorkingEnabled)
                .addHoverTooltip(false, "machine.universal.toggle.run.mode.disabled")
                .addHoverTooltip(true, "machine.universal.toggle.run.mode.enabled"));
    }

    @Override
    protected void configureDisplayText(GUIDisplayBuilder builder) {
        super.configureDisplayText(builder);
        if (!this.isStructureFormed()) return;
        builder.addVoltageInLine(this.energyContainer)
                .addEnergyInputLine(this.getEnergyContainer(), this.recipeMapWorkable.getRecipeEUt())
                .customLine(text -> {
                    if (ConfigHolder.debug_options_for_caching) {
                        text.addTextComponent(new TextComponentString(String.format("Cache size (%s) hit (%s) miss (%s)", this.recipeMapWorkable.previousRecipe.getCachedRecipeCount(), this.recipeMapWorkable.previousRecipe.getCacheHit(), this.recipeMapWorkable.previousRecipe.getCacheMiss()))
                                .setStyle(new Style().setColor(TextFormatting.WHITE)));
                    }
                }).addIsWorkingLine(this.recipeMapWorkable.isWorkingEnabled(), this.recipeMapWorkable.isActive(), this.recipeMapWorkable.getProgress(), this.recipeMapWorkable.getMaxProgress(), this.recipeMapWorkable.isHasProblems(), this.recipeMapWorkable.getHasProblemsReason(), 999)
                .addRecipeOutputLine(this.recipeMapWorkable, 1000);
    }

    @Override
    public String getJEIRecipeUid() {
        return Gregicality.MODID + ":" + this.recipeMap.getUnlocalizedName();
    }
}
