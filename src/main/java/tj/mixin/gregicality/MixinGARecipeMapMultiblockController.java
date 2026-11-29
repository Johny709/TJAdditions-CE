package tj.mixin.gregicality;

import gregicadditions.capabilities.impl.GARecipeMapMultiblockController;
import gregtech.api.gui.Widget;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.recipes.CountableIngredient;
import gregtech.api.recipes.Recipe;
import gregtech.common.items.MetaItems;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tj.TJValues;
import tj.mui.widgets.WidgetTabBuilder;
import tj.machines.controllers.GUIDisplayBuilder;
import tj.mui.TJGuiTextures;
import tj.mui.widgets.impl.AdvancedDisplayWidget;
import tj.mixin.gregtech.MixinRecipeMapMultiblockController;
import tj.mui.widgets.impl.ScrollingWidgetGroup;
import tj.mui.widgets.impl.TJToggleButtonWidget;

import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static gregtech.api.gui.widgets.AdvancedTextWidget.withButton;
import static gregtech.api.gui.widgets.AdvancedTextWidget.withHoverTextTranslate;
import static tj.mui.TJGuiTextures.*;

@Mixin(value = GARecipeMapMultiblockController.class, remap = false)
public abstract class MixinGARecipeMapMultiblockController extends MixinRecipeMapMultiblockController {

    @Shadow
    @Final
    protected boolean canDistinct;

    @Shadow
    protected boolean isDistinct;

    @Shadow
    public abstract boolean hasMufflerHatch();

    @Shadow
    public abstract boolean isMufflerFaceFree();

    @Shadow
    public abstract byte getProblems();

    @Shadow
    public abstract boolean hasProblems();

    @Unique
    protected Instant placedDown = Instant.now();

    public MixinGARecipeMapMultiblockController(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Inject(method = "writeToNBT", at = @At("RETURN"))
    private void injectWriteToNBT(NBTTagCompound data, CallbackInfoReturnable<NBTTagCompound> cir) {
        data.setLong("placedDownDate", this.placedDown.getEpochSecond());
    }

    @Inject(method = "readFromNBT", at = @At("TAIL"))
    private void injectReadFromNBT(NBTTagCompound data, CallbackInfo ci) {
        if (data.hasKey("placedDownDate"))
            this.placedDown = Instant.ofEpochSecond(data.getLong("placedDownDate"));
    }

    @Override
    protected void addNewTabs(WidgetTabBuilder tabBuilder) {
        super.addNewTabs(tabBuilder);
        tabBuilder.addTab("tj.multiblock.tab.debug", MetaItems.WRENCH.getStackForm(), debugTab -> {
            debugTab.add(new TJToggleButtonWidget(175, 133, 18, 18, TOGGLE_RESET_BUTTON, () -> false, b -> this.recipeMapWorkable.previousRecipe.clear())
                    .addHoverTooltip("tj.multiblock.parallel.recipe.clear.disabled"));
            debugTab.add(new ScrollingWidgetGroup<>(10, -11, 185, 140)
                    .addSubWidget(new AdvancedDisplayWidget(0, 0, this::configureDebugDisplayText, 0xFFFFFF)
                            .setMaxWidthLimit(180))
                    .setResetScrollOnSizeChange(true));
        });
    }

    @Override
    protected void addMainDisplayTab(List<Widget> widgetGroup) {
        super.addMainDisplayTab(widgetGroup);
        if (this.canDistinct)
            widgetGroup.add(new TJToggleButtonWidget(175, 151, 18, 18, TJGuiTextures.TOGGLE_DISTINCT_BUTTON, () -> this.isDistinct, this::setDistinctMode)
                    .addHoverTooltip(false, "machine.universal.toggle.distinct.mode.disabled")
                    .addHoverTooltip(true, "machine.universal.toggle.distinct.mode.enabled"));
    }

    @Override
    protected void configureDisplayText(GUIDisplayBuilder builder) {
        super.configureDisplayText(builder);
        if (!this.isStructureFormed() || !this.canDistinct) return;
        final ITextComponent buttonText = new TextComponentTranslation("gtadditions.multiblock.universal.distinct");
        buttonText.appendText(" ");
        final ITextComponent button = withButton((this.isDistinct ? new TextComponentTranslation("gtadditions.multiblock.universal.distinct.yes")
                : new TextComponentTranslation("gtadditions.multiblock.universal.distinct.no")), "distinct");
        withHoverTextTranslate(button, "gtadditions.multiblock.universal.distinct.info");
        buttonText.appendSibling(button);
        builder.addTextComponent(buttonText);
    }

    @Override
    protected void configureMaintenanceDisplayText(GUIDisplayBuilder builder) {
        final Instant now = Instant.now();
        final SimpleDateFormat dateFormat = new SimpleDateFormat("E, MMMM d, yyyy hh:mm:ss aa");
        final long timeElapsed = now.getEpochSecond() - this.placedDown.getEpochSecond();
        builder.addTranslationLine("tj.multiblock.date.placed_down", dateFormat.format(Date.from(this.placedDown)))
                .addTranslationLine("tj.multiblock.date.ago", TJValues.thousandFormat.format(timeElapsed / 3600), TJValues.thousandFormat.format((timeElapsed % 3600) / 60), TJValues.thousandFormat.format(timeElapsed % 60))
                .addEmptyLine()
                .addMufflerDisplayLine(!this.hasMufflerHatch() || this.isMufflerFaceFree(), 999)
                .addMaintenanceDisplayLines(this.getProblems(), this.hasProblems(), 1000);
    }

    @Unique
    protected void configureDebugDisplayText(GUIDisplayBuilder builder) {
        builder.addTranslationLine("tj.multiblock.parallel.debug.cache.capacity", TJValues.thousandFormat.format(this.recipeMapWorkable.previousRecipe.getCachedRecipeCount()))
                .addTranslationLine(text -> text.setStyle(new Style().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentTranslation("tj.multiblock.parallel.debug.cache.hit.info")))),
                        "tj.multiblock.parallel.debug.cache.hit", TJValues.thousandFormat.format(this.recipeMapWorkable.previousRecipe.getCacheHit()))
                .addTranslationLine(text -> text.setStyle(new Style().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentTranslation("tj.multiblock.parallel.debug.cache.miss.info")))),
                        "tj.multiblock.parallel.debug.cache.miss", TJValues.thousandFormat.format(this.recipeMapWorkable.previousRecipe.getCacheMiss()))
                .addEmptyLine();
        int i = 1;
        for (Recipe recipe : ((Iterable<Recipe>) this.recipeMapWorkable.previousRecipe)) {
            builder.addTranslationLine("tj.multiblock.recipe_cache.slot", i++)
                    .addTranslationLine("tj.multiblock.recipe_cache.inputs");
            for (CountableIngredient ingredient : recipe.getInputs())
                builder.addIngredient(ingredient);
            for (FluidStack stack : recipe.getFluidInputs())
                builder.addFluidStack(stack);
            if (!recipe.getOutputs().isEmpty() || !recipe.getFluidOutputs().isEmpty())
                builder.addTranslationLine("tj.multiblock.recipe_cache.outputs");
            for (ItemStack stack : recipe.getOutputs())
                builder.addItemStack(stack);
            for (FluidStack stack : recipe.getFluidOutputs())
                builder.addFluidStack(stack);
            if (!recipe.getChancedOutputs().isEmpty())
                builder.addTranslationLine("tj.multiblock.recipe_cache.chanced_outputs");
            for (Recipe.ChanceEntry entry : recipe.getChancedOutputs())
                builder.addItemStack(entry.getItemStack());
        }
    }

    @Unique
    protected void setDistinctMode(boolean distinct) {
        final List<IItemHandlerModifiable> itemInputs = this.getAbilities(MultiblockAbility.IMPORT_ITEMS);
        if (itemInputs != null && !itemInputs.isEmpty()) {
            this.isDistinct = distinct;
            this.markDirty();
        }
    }
}
