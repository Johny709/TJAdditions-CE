package tj.recipes;

import appeng.api.AEApi;
import appeng.core.Api;
import appeng.core.api.definitions.ApiBlocks;
import gregicadditions.GAEnums;
import gregicadditions.GAValues;
import gregicadditions.item.GAMetaBlocks;
import gregicadditions.item.GAMetaItems;
import gregicadditions.item.GATransparentCasing;
import gregicadditions.item.fusion.GAFusionCasing;
import gregicadditions.item.metal.MetalCasing1;
import gregicadditions.machines.GATileEntities;
import gregicadditions.recipes.helper.GACraftingComponents;
import gregtech.api.recipes.ModHandler;
import gregtech.api.recipes.ingredients.IntCircuitIngredient;
import gregtech.api.unification.material.type.Material;
import gregtech.api.unification.ore.OrePrefix;
import gregtech.api.unification.stack.UnificationEntry;
import gregtech.common.blocks.BlockMachineCasing;
import gregtech.common.blocks.BlockMultiblockCasing;
import gregtech.common.blocks.MetaBlocks;
import gregtech.common.items.MetaItems;
import gregtech.common.metatileentities.MetaTileEntities;
import gregtech.common.metatileentities.electric.MetaTileEntityAirCollector;
import gregtech.common.metatileentities.storage.MetaTileEntityQuantumTank;
import gregtech.loaders.recipe.CraftingComponent;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.IForgeRegistry;
import tj.TJ;
import tj.blocks.*;
import tj.blocks.block.TJBlocks;
import tj.items.item.TJItems;
import tj.machines.TJMetaTileEntities;
import tj.recipes.ct.*;
import tj.util.TJItemUtils;

import java.util.Arrays;

import static gregicadditions.GAMaterials.*;
import static gregicadditions.machines.GATileEntities.AIR_COLLECTOR;
import static gregicadditions.machines.GATileEntities.GA_HULLS;
import static gregtech.api.recipes.RecipeMaps.*;
import static gregtech.api.unification.material.MarkerMaterials.Tier.*;
import static gregtech.api.unification.material.Materials.*;
import static gregtech.api.unification.material.type.Material.MATERIAL_REGISTRY;
import static gregtech.common.metatileentities.MetaTileEntities.*;
import static tj.TJValues.CIRCUIT_TIERS;
import static tj.blocks.block.TJBlocks.*;
import static tj.items.TJMetaItems.*;
import static tj.items.item.TJItems.*;
import static tj.machines.TJMetaTileEntities.*;
import static tj.materials.TJMaterials.MATERIAL_TIER;

public final class RecipeInit {

    public static MetaTileEntityAirCollector[] AIR_COLLECTORS = {MetaTileEntities.AIR_COLLECTOR[3], AIR_COLLECTOR[4], AIR_COLLECTOR[5]};

    public static void init() {
        craftingRecipes();
        GreenhouseRecipes.init();
        AssemblerRecipes.init();
        AssemblyLineRecipes.init();
        RockBreakerRecipes.init();
        CokeOvenRecipes.init();
    }

    public static void register(IForgeRegistry<IRecipe> recipes) {
        // ME super interface
        recipes.register(new ShapelessRecipes(resource("me.super_interface.block").toString(),
                TJBlocks.SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJItems.PART_SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.super_interface.block")));
        recipes.register(new ShapelessRecipes(resource("me.super_interface.part").toString(),
                TJItems.PART_SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.super_interface.part")));
        // ME super fluid interface
        recipes.register(new ShapelessRecipes(resource("me.super_fluid_interface.block").toString(),
                TJBlocks.SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJItems.PART_SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.super_fluid_interface.block")));
        recipes.register(new ShapelessRecipes(resource("me.super_fluid_interface.part").toString(),
                TJItems.PART_SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.super_fluid_interface.part")));
        // ME super dual interface
        recipes.register(new ShapelessRecipes(resource("me.super_dual_interface.block").toString(),
                TJBlocks.SUPER_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJItems.PART_SUPER_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.super_dual_interface.block")));
        recipes.register(new ShapelessRecipes(resource("me.super_dual_interface.part").toString(),
                TJItems.PART_SUPER_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.SUPER_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.super_dual_interface.part")));
        recipes.register(new ShapelessRecipes(resource("me.super_dual_interface").toString(),
                TJBlocks.SUPER_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                                TJItems.PART_SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY)),
                        Ingredient.fromStacks(TJBlocks.SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                                TJItems.PART_SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.super_dual_interface")));
        // ME stocking interface
        recipes.register(new ShapelessRecipes(resource("me.stocking_inteface.block").toString(),
                TJBlocks.STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJItems.PART_STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.stocking_interface.block")));
        recipes.register(new ShapelessRecipes(resource("me.stocking_interface.part").toString(),
                TJItems.PART_STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.stocking_interface.part")));
        // ME stocking fluid interface
        recipes.register(new ShapelessRecipes(resource("me.stocking_fluid_interface.block").toString(),
                TJBlocks.STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJItems.PART_STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.stocking_fluid_interface.block")));
        recipes.register(new ShapelessRecipes(resource("me.stocking_fluid_interface.part").toString(),
                TJItems.PART_STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.stocking_fluid_interface.part")));
        // ME stocking dual interface
        recipes.register(new ShapelessRecipes(resource("me.stocking_dual_interface.block").toString(),
                TJBlocks.STOCKING_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJItems.PART_STOCKING_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.stocking_dual_interface.block")));
        recipes.register(new ShapelessRecipes(resource("me.stocking_dual_interface.part").toString(),
                TJItems.PART_STOCKING_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.STOCKING_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.stocking_dual_interface.part")));
        recipes.register(new ShapelessRecipes(resource("me.stocking_dual_inteface").toString(),
                TJBlocks.STOCKING_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                                TJItems.PART_STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY)),
                        Ingredient.fromStacks(TJBlocks.STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                                TJItems.PART_STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.stocking_dual_interface")));
        // ME pattern interface
        recipes.register(new ShapelessRecipes(resource("me.pattern_interface.block").toString(),
                TJBlocks.PATTERN_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJItems.PART_PATTERN_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.pattern_interface.block")));
        recipes.register(new ShapelessRecipes(resource("me.pattern_interface.part").toString(),
                TJItems.PART_PATTERN_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.PATTERN_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.pattern_interface.part")));
        // ME super ultimate interface
        recipes.register(new ShapelessRecipes(resource("me.super_ultimate_interface.block").toString(),
                TJBlocks.SUPER_ULTIMATE_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJItems.PART_SUPER_ULTIMATE_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.super_ultimate_interface.block")));
        recipes.register(new ShapelessRecipes(resource("me.super_ultimate_interface.part").toString(),
                TJItems.PART_SUPER_ULTIMATE_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.SUPER_ULTIMATE_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName("me.super_ultimate_interface.part"));
        // ME dual interface v2
        recipes.register(new ShapelessRecipes(resource("me.dual_interface_v2.block").toString(),
                TJBlocks.DUAL_INTERFACE_V2.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJItems.PART_DUAL_INTERFACE_V2.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.dual_interface_v2.block")));
        recipes.register(new ShapelessRecipes(resource("me.dual_interface_v2.part").toString(),
                TJItems.PART_DUAL_INTERFACE_V2.maybeStack(1).orElse(ItemStack.EMPTY),
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.DUAL_INTERFACE_V2.maybeStack(1).orElse(ItemStack.EMPTY))))
                .setRegistryName(resource("me.dual_interface_v2.part")));
        recipes.register(new ShapedRecipes(resource("me.dual_interface_v2").toString(), 1, 2,
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJItemUtils.getItemStackFromName("ae2fc:dual_interface")),
                        Ingredient.fromStacks(TJItemUtils.getItemStackFromName("ae2fc:dual_interface"))),
                TJBlocks.DUAL_INTERFACE_V2.maybeStack(2).orElse(ItemStack.EMPTY))
                .setRegistryName(resource("me.dual_interface_v2")));
        recipes.register(new ShapedRecipes(resource("me.dual_interface_v2.back").toString(), 1, 2,
                NonNullList.from(Ingredient.EMPTY, Ingredient.fromStacks(TJBlocks.DUAL_INTERFACE_V2.maybeStack(1).orElse(ItemStack.EMPTY)),
                        Ingredient.fromStacks(TJBlocks.DUAL_INTERFACE_V2.maybeStack(1).orElse(ItemStack.EMPTY))),
                TJItemUtils.getItemStackFromName("ae2fc:dual_interface", 2))
                .setRegistryName(resource("me.dual_interface_v2.back")));
    }

    private static void craftingRecipes() {
        final ApiBlocks aeBlocks = Api.INSTANCE.definitions().blocks();
        final ItemStack[] aeCellParts = {MATERIAL_ITEM_CELL_65536K.maybeStack(1).orElse(null), MATERIAL_ITEM_CELL_262144K.maybeStack(1).orElse(null), MATERIAL_ITEM_CELL_1048M.maybeStack(1).orElse(null), MATERIAL_ITEM_CELL_DIGITAL_SINGULARITY.maybeStack(1).orElse(null),
            MATERIAL_FLUID_CELL_65536K.maybeStack(1).orElse(null), MATERIAL_FLUID_CELL_262144K.maybeStack(1).orElse(null), MATERIAL_FLUID_CELL_1048M.maybeStack(1).orElse(null), MATERIAL_FLUID_CELL_DIGITAL_SINGULARITY.maybeStack(1).orElse(null)};
        final ItemStack[] aeCells = {ITEM_CELL_65536K.maybeStack(1).orElse(null), ITEM_CELL_262144K.maybeStack(1).orElse(null), ITEM_CELL_1048M.maybeStack(1).orElse(null), ITEM_CELL_DIGITAL_SINGULARITY.maybeStack(1).orElse(null),
            FLUID_CELL_65536K.maybeStack(1).orElse(null), FLUID_CELL_262144K.maybeStack(1).orElse(null), FLUID_CELL_1048M.maybeStack(1).orElse(null), FLUID_CELL_DIGITAL_SINGULARITY.maybeStack(1).orElse(null)};
        ALLOY_SMELTER_RECIPES.recipeBuilder()
                .input(Items.CLAY_BALL)
                .input(Blocks.SAND)
                .outputs(MetaItems.COKE_OVEN_BRICK.getStackForm(2))
                .EUt(64)
                .duration(600)
                .buildAndRegister();
        ModHandler.addShapedRecipe("large_decay_chamber", LARGE_DECAY_CHAMBER.getStackForm(), "LCL", "FMF", "LCL",
                'L', new UnificationEntry(OrePrefix.plateDense, Lead),
                'C', CraftingComponent.CIRCUIT.getIngredient(6),
                'F', CraftingComponent.FIELD_GENERATOR.getIngredient(6),
                'M', GATileEntities.DECAY_CHAMBER[5].getMetaTileEntity().getStackForm());
        ModHandler.addShapedRecipe("large_alloy_smelter", LARGE_ALLOY_SMELTER.getStackForm(), "PCP", "WSW", "PCP",
                'P', new UnificationEntry(OrePrefix.plate, ZirconiumCarbide),
                'C', CraftingComponent.CIRCUIT.getIngredient(5),
                'W', new UnificationEntry(OrePrefix.cableGtOctal, Naquadah),
                'S', GATileEntities.ALLOY_SMELTER[4].getMetaTileEntity().getStackForm());
        ModHandler.addShapedRecipe("large_greenhouse", LARGE_GREENHOUSE.getStackForm(), "PCP", "RSR", "GCG",
                'P', new UnificationEntry(OrePrefix.plate, RhodiumPlatedPalladium),
                'G', new UnificationEntry(OrePrefix.gear, RhodiumPlatedPalladium),
                'C', CraftingComponent.CIRCUIT.getIngredient(6),
                'R', CraftingComponent.PUMP.getIngredient(6),
                'S', GATileEntities.GREEN_HOUSE[5].getMetaTileEntity().getStackForm());
        ModHandler.addShapedRecipe("large_architect_workbench", LARGE_ARCHITECT_WORKBENCH.getStackForm(), "GCG", "RSB", "GCG",
                'G', new UnificationEntry(OrePrefix.gear, Steel),
                'C', CraftingComponent.CIRCUIT.getIngredient(5),
                'R', CraftingComponent.ROBOT_ARM.getIngredient(5),
                'B', CraftingComponent.CONVEYOR.getIngredient(5),
                'S', ARCHITECT_WORKBENCH[4].getStackForm());
        ModHandler.addShapedRecipe("large_chisel_workbench", LARGE_CHISEL_WORKBENCH.getStackForm(), "GCG", "RSB", "GCG",
                'G', new UnificationEntry(OrePrefix.gear, MaragingSteel250),
                'C', CraftingComponent.CIRCUIT.getIngredient(5),
                'R', CraftingComponent.ROBOT_ARM.getIngredient(5),
                'B', CraftingComponent.CONVEYOR.getIngredient(5),
                'S', CHISEL_WORKBENCH[4].getStackForm());
        ModHandler.addShapedRecipe("processing_array", PROCESSING_ARRAY.getStackForm(), "RCR", "SHE", "CDC",
                'R', GACraftingComponents.ROBOT_ARM.getIngredient(4),
                'C', GACraftingComponents.CIRCUIT.getIngredient(5),
                'E', GACraftingComponents.EMITTER.getIngredient(4),
                'S', GACraftingComponents.SENSOR.getIngredient(4),
                'H', GACraftingComponents.HULL.getIngredient(4),
                'D', MetaItems.TOOL_DATA_ORB.getStackForm());
        ModHandler.addShapedRecipe("advanced_processing_array", ADVANCED_PROCESSING_ARRAY.getStackForm(), "RCR", "SHE", "CDC",
                'R', GACraftingComponents.ROBOT_ARM.getIngredient(5),
                'C', GACraftingComponents.CIRCUIT.getIngredient(6),
                'E', GACraftingComponents.EMITTER.getIngredient(5),
                'S', GACraftingComponents.SENSOR.getIngredient(5),
                'H', GACraftingComponents.HULL.getIngredient(5),
                'D', MetaItems.ENERGY_LAPOTRONIC_ORB2.getStackForm());
        ModHandler.addShapedRecipe("gauge_dropper", GAUGE_DROPPER.getStackForm(), "B  ", " SP", " PC",
                'S', GAMetaItems.ALUMINO_SILICATE_GLASS_TUBE.getStackForm(),
                'C', new UnificationEntry(OrePrefix.circuit, Basic),
                'P', new UnificationEntry(OrePrefix.plate, Steel),
                'B', new UnificationEntry(OrePrefix.bolt, Steel));
        for (int i = 0, tier = 1; i < ARCHITECT_WORKBENCH.length; i++, tier++) {
            ModHandler.addShapedRecipe("architect_workbench_" + GAValues.VN[tier].toLowerCase(), ARCHITECT_WORKBENCH[i].getStackForm(), "PAP", "CSC", "MWM",
                    'P', GACraftingComponents.PISTON.getIngredient(tier),
                    'A', TJItemUtils.getItemStackFromName("architecturecraft:sawbench"),
                    'S', tier == 14 ? HULL[9].getStackForm() : tier < 9 ? HULL[tier].getStackForm() : GA_HULLS[tier - 9].getStackForm(),
                    'C', GACraftingComponents.CIRCUIT.getIngredient(tier),
                    'W', GACraftingComponents.CABLE_SINGLE.getIngredient(tier),
                    'M', GACraftingComponents.MOTOR.getIngredient(tier));
        }
        for (int i = 0, tier = 1; i < CHISEL_WORKBENCH.length; i++, tier++) {
            ModHandler.addShapedRecipe("chisel_workbench_" + GAValues.VN[tier].toLowerCase(), CHISEL_WORKBENCH[i].getStackForm(), "CAC", "RSR", "GWG",
                    'R', GACraftingComponents.CONVEYOR.getIngredient(tier),
                    'A', TJItemUtils.getItemStackFromName("chisel:auto_chisel"),
                    'S', tier == 14 ? HULL[9].getStackForm() : tier < 9 ? HULL[tier].getStackForm() : GA_HULLS[tier - 9].getStackForm(),
                    'C', GACraftingComponents.CIRCUIT.getIngredient(tier),
                    'W', GACraftingComponents.CABLE_SINGLE.getIngredient(tier),
                    'G', GACraftingComponents.GEAR.getIngredient(tier));
        }
        for (int i = 0, tier = 1; i < ENCHANTER.length; i++, tier++) {
            ModHandler.addShapedRecipe("enchanter_" + GAValues.VN[tier].toLowerCase(), ENCHANTER[i].getStackForm(), "CEC", "PSP", "DWD",
                    'C', GACraftingComponents.CIRCUIT.getIngredient(tier),
                    'E', new ItemStack(Blocks.ENCHANTING_TABLE),
                    'S', tier == 14 ? HULL[9].getStackForm() : tier < 9 ? HULL[tier].getStackForm() : GA_HULLS[tier - 9].getStackForm(),
                    'P', GACraftingComponents.PUMP.getIngredient(tier),
                    'D', new UnificationEntry(OrePrefix.block, Diamond),
                    'W', GACraftingComponents.CABLE_SINGLE.getIngredient(tier));
        }
        ModHandler.addShapedRecipe("elite_large_miner", ELITE_LARGE_MINER.getStackForm(), "GCG", "THT", "SCS",
                'G', new UnificationEntry(OrePrefix.gear, Duranium),
                'C', CraftingComponent.CIRCUIT.getIngredient(7),
                'T', MetaItems.COMPONENT_GRINDER_TUNGSTEN.getStackForm(),
                'H', CraftingComponent.HULL.getIngredient(7),
                'S', CraftingComponent.SENSOR.getIngredient(7));
        ModHandler.addShapedRecipe("ultimate_large_miner", ULTIMATE_LARGE_MINER.getStackForm(), "GCG", "THT", "SCS",
                'G', new UnificationEntry(OrePrefix.gear, Seaborgium),
                'C', CraftingComponent.CIRCUIT.getIngredient(8),
                'T', MetaItems.COMPONENT_GRINDER_TUNGSTEN.getStackForm(),
                'H', CraftingComponent.HULL.getIngredient(8),
                'S', CraftingComponent.SENSOR.getIngredient(8));
        ModHandler.addShapedRecipe("world_destroyer", WORLD_DESTROYER.getStackForm(), "GCG", "DTD", "SCS",
                'G', new UnificationEntry(OrePrefix.gear, TungstenTitaniumCarbide),
                'C', CraftingComponent.CIRCUIT.getIngredient(5),
                'D', MetaItems.COMPONENT_GRINDER_TUNGSTEN.getStackForm(),
                'T', MetaTileEntities.BLOCK_BREAKER[3].getStackForm(),
                'S', CraftingComponent.SENSOR.getIngredient(5));
        ModHandler.addShapedRecipe("large_rock_breaker", LARGE_ROCK_BREAKER.getStackForm(), "PCP", "USU", "GBG",
                'P', CraftingComponent.PISTON.getIngredient(5),
                'C', CraftingComponent.CIRCUIT.getIngredient(5),
                'U', CraftingComponent.PIPE.getIngredient(5),
                'S', GATileEntities.ROCK_BREAKER[4].getStackForm(),
                'G', GAMetaBlocks.TRANSPARENT_CASING.getItemVariant(GATransparentCasing.CasingType.CHROME_GLASS),
                'B', MetaItems.COMPONENT_GRINDER_TUNGSTEN.getStackForm());
        ModHandler.addShapedRecipe("stainless_pipe_casing", TJMetaBlocks.PIPE_CASING.getItemVariant(BlockPipeCasings.PipeCasingType.STAINLESS_PIPE_CASING, 3), "PTP", "TFT", "PTP",
                'P', new UnificationEntry(OrePrefix.plate, StainlessSteel),
                'T', new UnificationEntry(OrePrefix.pipeMedium, StainlessSteel),
                'F', new UnificationEntry(OrePrefix.frameGt, StainlessSteel));
        ModHandler.addShapedRecipe("quad_quad_input_hatch", QUADRUPLE_QUADRUPLE_INPUT_HATCH.getStackForm(), "d", "S",
                'S', QUADRUPLE_QUADRUPLE_OUTPUT_HATCH.getStackForm());
        ModHandler.addShapedRecipe("quad_quad_output_hatch", QUADRUPLE_QUADRUPLE_OUTPUT_HATCH.getStackForm(), "d", "S",
                'S', QUADRUPLE_QUADRUPLE_INPUT_HATCH.getStackForm());
        ModHandler.addShapelessRecipe("bronze_solar_boiler", SOLAR_BOILER[0].getStackForm(), MetaTileEntities.STEAM_BOILER_SOLAR_BRONZE.getStackForm());
        ModHandler.addShapelessRecipe("bronze_coal_boiler", COAL_BOILER[0].getStackForm(), MetaTileEntities.STEAM_BOILER_COAL_BRONZE.getStackForm());
        ModHandler.addShapelessRecipe("bronze_fluid_boiler", FLUID_BOILER[0].getStackForm(), MetaTileEntities.STEAM_BOILER_LAVA_BRONZE.getStackForm());
        ModHandler.addShapedRecipe("steel_solar_boiler", SOLAR_BOILER[1].getStackForm(), "GGG", "SSS", "PBP",
                'G', Blocks.GLASS,
                'S', new UnificationEntry(GAEnums.GAOrePrefix.plateDouble, Silver),
                'P', new UnificationEntry(OrePrefix.pipeMedium, Steel),
                'B', MetaBlocks.MACHINE_CASING.getItemVariant(BlockMachineCasing.MachineCasingType.STEEL_BRICKS_HULL));
        ModHandler.addShapelessRecipe("steel_coal_boiler", COAL_BOILER[1].getStackForm(), MetaTileEntities.STEAM_BOILER_COAL_STEEL.getStackForm());
        ModHandler.addShapelessRecipe("steel_fluid_boiler", FLUID_BOILER[1].getStackForm(), MetaTileEntities.STEAM_BOILER_LAVA_STEEL.getStackForm());
        ModHandler.addShapedRecipe("lv_solar_boiler", SOLAR_BOILER[2].getStackForm(), "GGG", "SSS", "PBP",
                'G', Blocks.GLASS,
                'S', new UnificationEntry(GAEnums.GAOrePrefix.plateDouble, Silver),
                'P', new UnificationEntry(OrePrefix.pipeLarge, Steel),
                'B', MetaTileEntities.HULL[1].getStackForm());
        ModHandler.addShapedRecipe("lv_coal_boiler", COAL_BOILER[2].getStackForm(), "PPP", "PHP", "BFB",
                'P', new UnificationEntry(OrePrefix.plate, Steel),
                'H', MetaTileEntities.HULL[1].getStackForm(),
                'B', Blocks.BRICK_BLOCK,
                'F', Blocks.FURNACE);
        ModHandler.addShapedRecipe("lv_fluid_boiler", FLUID_BOILER[2].getStackForm(), "PPP", "GGG", "PHP",
                'P', new UnificationEntry(OrePrefix.plate, Steel),
                'G', Blocks.GLASS,
                'H', MetaTileEntities.HULL[1].getStackForm());
        for (int i = 0; i < AIR_COLLECTORS.length; i++) {
            ModHandler.addShapedRecipe("large_atmosphere_collector." + i, LARGE_ATMOSPHERE_COLLECTORS[i].getStackForm(), "CRC", "RSR", "PRP",
                    'C', CraftingComponent.CIRCUIT.getIngredient(5 + i),
                    'R', CraftingComponent.ROTOR.getIngredient(5 + i),
                    'S', AIR_COLLECTORS[i].getStackForm(),
                    'P', CraftingComponent.PIPE.getIngredient(5 + i));
        }
        final Material[] materials = {Duranium, Seaborgium, TungstenTitaniumCarbide, HeavyQuarkDegenerateMatter, Periodicium, Rutherfordium, Bohrium, Vibranium, Adamantium, Neutronium};
        for (Material material : materials) {
            ModHandler.addShapedRecipe(material.toString(), TJMetaBlocks.SOLID_CASING.getItemVariant(Arrays.stream(BlockSolidCasings.SolidCasingType.values())
                            .filter(block -> block.getName().equals(material.toString()))
                            .findFirst()
                            .orElse(null), 3), "PhP", "PFP", "PwP",
                    'P', new UnificationEntry(OrePrefix.plate, material),
                    'F', new UnificationEntry(OrePrefix.frameGt, material));
            ASSEMBLER_RECIPES.recipeBuilder()
                    .input(OrePrefix.plate, material, 6)
                    .input(OrePrefix.frameGt, material)
                    .notConsumable(new IntCircuitIngredient(0))
                    .outputs(TJMetaBlocks.SOLID_CASING.getItemVariant(Arrays.stream(BlockSolidCasings.SolidCasingType.values())
                            .filter(block -> block.getName().equals(material.toString()))
                            .findFirst()
                            .orElse(null), 3))
                    .duration(50)
                    .EUt(16)
                    .buildAndRegister();
        }
        ModHandler.addShapedRecipe("chaosalloy", TJMetaBlocks.SOLID_CASING.getItemVariant(BlockSolidCasings.SolidCasingType.CHAOS_ALLOY, 3), "PhP", "PFP", "PwP",
                'P', new UnificationEntry(OrePrefix.plate, MATERIAL_REGISTRY.getObject("chaosalloy")),
                'F', new UnificationEntry(OrePrefix.frameGt, MATERIAL_REGISTRY.getObject("chaos")));
        final MetaTileEntityQuantumTank[] superTanks = {QUANTUM_TANK[1], Super_tank[2], Super_tank[4]};
        final Material[] pipe = {StainlessSteel, Naquadah, TantalumHafniumSeaborgiumCarbide};
        for (int i = 0; i < STEAM_INPUT_FLUID_HATCH.length; i++) {
            final int tier = 3 + (3 * i);
            MetaTileEntityQuantumTank superTank = superTanks[i];
            ModHandler.addShapedRecipe("steam_input_hatch." + GAValues.VN[tier], STEAM_INPUT_FLUID_HATCH[i].getStackForm(), "DPD", "DSD", "DPD",
                    'D', new UnificationEntry(OrePrefix.plate, MATERIAL_TIER[tier]),
                    'P', new UnificationEntry(OrePrefix.pipeLarge, pipe[i]),
                    'S', superTank.getStackForm());
            ModHandler.addShapedRecipe("steam_output_hatch." + GAValues.VN[tier], STEAM_OUTPUT_FLUID_HATCH[i].getStackForm(), "DDD", "PSP", "DDD",
                    'D', new UnificationEntry(OrePrefix.plate, MATERIAL_TIER[tier]),
                    'P', new UnificationEntry(OrePrefix.pipeLarge, pipe[i]),
                    'S', superTank.getStackForm());
        }
        ModHandler.addShapedRecipe("linking_device", LINKING_DEVICE.getStackForm(), "SIS", "RLR", "CIC",
                'S', CraftingComponent.SENSOR.getIngredient(5),
                'I', new UnificationEntry(OrePrefix.cableGtSingle, IVSuperconductor),
                'R', new UnificationEntry(OrePrefix.ring, HSSE),
                'L', new UnificationEntry(OrePrefix.stickLong, Osmium),
                'C', CraftingComponent.CIRCUIT.getIngredient(6));
        ModHandler.addShapedRecipe("industrial_stean_engine", INDUSTRIAL_STEAM_ENGINE.getStackForm(), "PCP", "BHB", "GOG",
                'P', new UnificationEntry(OrePrefix.pipeLarge, Bronze),
                'C', CraftingComponent.CIRCUIT.getIngredient(2),
                'B', new UnificationEntry(OrePrefix.plate, Brass),
                'H', GAMetaBlocks.METAL_CASING_1.getItemVariant(MetalCasing1.CasingType.TUMBAGA),
                'G', new UnificationEntry(OrePrefix.gear, Bronze),
                'O', new UnificationEntry(OrePrefix.gear, Steel));
        ModHandler.addShapedRecipe("void_plunger", VOID_PLUNGER.getStackForm(), " OO", " SO", "S  ",
                'O', TJItemUtils.getItemStackFromName("enderio:block_reinforced_obsidian"),
                'S', new UnificationEntry(OrePrefix.stick, Steel));
        ModHandler.addShapedRecipe("nbt_reader", NBT_READER.getStackForm(), "PPP", "PCP", "PPP",
                'P', new ItemStack(Items.PAPER),
                'C', new UnificationEntry(OrePrefix.circuit, Basic));
        ModHandler.addShapedRecipe("rotor_holder_umv", ROTOR_HOLDER_UMV.getStackForm(), "MQM", "QHQ", "MQM",
                'M', new UnificationEntry(OrePrefix.gearSmall, MetastableHassium),
                'Q', new UnificationEntry(OrePrefix.gear, Quantum),
                'H', GATileEntities.GA_HULLS[3].getStackForm());
        ModHandler.addShapedRecipe("coolant_rotor_holder_umv", COOLANT_ROTOR_HOLDER_UMV.getStackForm(), "MVM", "VHV", "MVM",
                'M', new UnificationEntry(OrePrefix.gearSmall, MetastableOganesson),
                'V', new UnificationEntry(OrePrefix.gear, Vibranium),
                'H', GATileEntities.GA_HULLS[3].getStackForm());
        ModHandler.addShapedRecipe("remote_multiblock_controller", REMOTE_MULTIBLOCK_CONTROLLER.getStackForm(), "SCS", "EDE", "SES",
                'S', MetaItems.SENSOR_ZPM.getStackForm(),
                'E', MetaItems.EMITTER_ZPM.getStackForm(),
                'C', new UnificationEntry(OrePrefix.circuit, Superconductor),
                'D', GATileEntities.CENTRAL_MONITOR.getStackForm());
        ModHandler.addShapedRecipe("compressed_chest", COMPRESSED_CHEST.getStackForm(), "OCO", "PKP", "OCO",
                'O', new UnificationEntry(OrePrefix.block, Obsidian),
                'C', TJItemUtils.getItemStackFromName("actuallyadditions:block_giant_chest_large"),
                'K', TJItemUtils.getItemStackFromName("actuallyadditions:item_crate_keeper"),
                'P', CraftingComponent.PISTON.getIngredient(2));
        ModHandler.addShapedRecipe("compressed_crate", COMPRESSED_CRATE.getStackForm(), "OPO", "CKC", "OPO",
                'O', new UnificationEntry(OrePrefix.block, Obsidian),
                'C', TJItemUtils.getItemStackFromName("actuallyadditions:block_giant_chest_large"),
                'K', TJItemUtils.getItemStackFromName("actuallyadditions:item_crate_keeper"),
                'P', CraftingComponent.PISTON.getIngredient(2));
        ModHandler.addShapedRecipe("tj_toolbox", TOOLBOX.getStackForm(), "RCR", "PSP", "PPP",
                'R', new UnificationEntry(OrePrefix.stickLong, RedSteel),
                'C', new UnificationEntry(OrePrefix.circuit, Advanced),
                'S', STAINLESS_STEEL_CHEST.getStackForm(),
                'P', new UnificationEntry(OrePrefix.plate, RedSteel));
        ModHandler.addShapedRecipe("large_solar_boiler", LARGE_SOLAR_BOILER.getStackForm(), "WCW", "CSC", "WCW",
                'W', new UnificationEntry(OrePrefix.cableGtSingle, Tin),
                'C', new UnificationEntry(OrePrefix.circuit, Basic),
                'S', SOLAR_BOILER[2].getStackForm());
        ModHandler.addShapedRecipe("solar_collector", TJMetaBlocks.ABILITY_BLOCKS.getItemVariant(BlockAbility.AbilityType.SOLAR_COLLECTOR), "GGG", "DDD", "PSP",
                'G', new ItemStack(Blocks.GLASS),
                'D', new UnificationEntry(OrePrefix.plateDense, Silver),
                'P', new UnificationEntry(OrePrefix.pipeLarge, Steel),
                'S', HULL[1].getStackForm());
        ModHandler.addShapedRecipe("primitive_pump_casing", TJMetaBlocks.ABILITY_BLOCKS.getItemVariant(BlockAbility.AbilityType.PRIMITIVE_PUMP_CASING, 2), "   ", "SWS", "sCh",
                'W', new UnificationEntry(OrePrefix.plank, Wood),
                'S', new UnificationEntry(OrePrefix.screw, Iron),
                'C', new ItemStack(Blocks.STONE_SLAB, 1, 3));
        ModHandler.addShapedRecipe("primitive_water_pump", PRIMITIVE_WATER_PUMP.getStackForm(), "RMS", "BWd", "CLC",
                'M', new UnificationEntry(OrePrefix.pipeMedium, Wood),
                'L', new UnificationEntry(OrePrefix.pipeLarge, Wood),
                'W', new UnificationEntry(OrePrefix.plank, Wood),
                'S', new UnificationEntry(OrePrefix.screw, Iron),
                'B', new UnificationEntry(OrePrefix.rotor, Iron),
                'R', new UnificationEntry(OrePrefix.ring, Iron),
                'C', new ItemStack(Blocks.STONE_SLAB, 1, 3));
        ModHandler.addShapedRecipe("large_naming_machine", LARGE_NAMING_MACHINE.getStackForm(), "GPG", "CHC", "GAG",
                'C', GACraftingComponents.CIRCUIT.getIngredient(5),
                'P', GACraftingComponents.PISTON.getIngredient(5),
                'G', GACraftingComponents.GEAR.getIngredient(5),
                'H', NAMING_MACHINES[4].getStackForm(),
                'A', new ItemStack(Blocks.ANVIL));
        ModHandler.addShapedRecipe("heat_vent", TJMetaBlocks.ACTIVE_ABILITY_BLOCKS.getItemVariant(BlockActiveAbility.AbilityType.HEAT_VENT, 2), "TMT", "RLR", "TMT",
                'M', new UnificationEntry(GAEnums.GAOrePrefix.plateDouble, Molybdenum),
                'L', new UnificationEntry(OrePrefix.stick, Molybdenum),
                'T', new UnificationEntry(OrePrefix.plate, Tantalum),
                'R', new UnificationEntry(OrePrefix.rotor, Titanium));
        ModHandler.addShapedRecipe("large_super_fisher", LARGE_SUPER_FISHER.getStackForm(), "PRP", "DHD", "MCM",
                'D', GACraftingComponents.PLATE_DENSE.getIngredient(6),
                'R', GACraftingComponents.ROBOT_ARM.getIngredient(6),
                'C', GACraftingComponents.CIRCUIT.getIngredient(6),
                'M', GACraftingComponents.MOTOR.getIngredient(6),
                'P', GACraftingComponents.PUMP.getIngredient(6),
                'H', SUPER_FISHERS[5].getStackForm());
        ModHandler.addShapelessRecipe("tj_crafting_storage_65536k", CRAFTING_STORAGE_65536K.maybeStack(1).orElse(ItemStack.EMPTY), MATERIAL_ITEM_CELL_65536K.maybeStack(1).orElse(null), aeBlocks.craftingUnit().maybeStack(1).orElse(null));
        ModHandler.addShapelessRecipe("tj_crafting_storage_262144k", CRAFTING_STORAGE_262144K.maybeStack(1).orElse(ItemStack.EMPTY), MATERIAL_ITEM_CELL_262144K.maybeStack(1).orElse(null), aeBlocks.craftingUnit().maybeStack(1).orElse(null));
        ModHandler.addShapelessRecipe("tj_crafting_storage_1048m", CRAFTING_STORAGE_1048M.maybeStack(1).orElse(ItemStack.EMPTY), MATERIAL_ITEM_CELL_1048M.maybeStack(1).orElse(null), aeBlocks.craftingUnit().maybeStack(1).orElse(null));
        ModHandler.addShapelessRecipe("tj_crafting_storage_singularity", CRAFTING_STORAGE_SINGULARITY.maybeStack(1).orElse(ItemStack.EMPTY), MATERIAL_ITEM_CELL_DIGITAL_SINGULARITY.maybeStack(1).orElse(null), aeBlocks.craftingUnit().maybeStack(1).orElse(null));
        ModHandler.addShapelessRecipe("tj_item_block_container", ITEM_BLOCK_CONTAINER_64K.maybeStack(1).orElse(ItemStack.EMPTY), Api.INSTANCE.definitions().materials().cell1kPart().maybeStack(1).orElse(null), Api.INSTANCE.definitions().materials().emptyStorageCell().maybeStack(1).orElse(null), new ItemStack(Blocks.CHEST));
        ModHandler.addShapelessRecipe("tj_item_block_container.2", ITEM_BLOCK_CONTAINER_65536K.maybeStack(1).orElse(ItemStack.EMPTY), MATERIAL_ITEM_CELL_65536K.maybeStack(1).orElse(null), Api.INSTANCE.definitions().materials().emptyStorageCell().maybeStack(1).orElse(null), COMPRESSED_CHEST.getStackForm());
        ModHandler.addShapelessRecipe("tj_item_block_container.singularity", ITEM_BLOCK_CONTAINER_SINGULARITY.maybeStack(1).orElse(ItemStack.EMPTY), MATERIAL_ITEM_CELL_DIGITAL_SINGULARITY.maybeStack(1).orElse(null), Api.INSTANCE.definitions().materials().emptyStorageCell().maybeStack(1).orElse(null), INFINITY_CHEST.getStackForm());
        ModHandler.addShapelessRecipe("tj_super_interface", SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), PART_SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_super_interface_part", PART_SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_super_fluid_interface", SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), PART_SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_super_fluid_interface_part", PART_SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_super_dual_interface", SUPER_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), PART_SUPER_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_super_dual_interface_part", PART_SUPER_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), SUPER_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_super_dual_interface_2", SUPER_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), SUPER_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), SUPER_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_pattern_interface", PATTERN_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), PART_PATTERN_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_pattern_interface_part", PART_PATTERN_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), PATTERN_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_stocking_interface", STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), PART_STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_stocking_interface_part", PART_STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_stocking_fluid_interface", STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), PART_STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_stocking_fluid_interface_part", PART_STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_stocking_dual_interface", STOCKING_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), PART_STOCKING_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_stocking_dual_interface_part", PART_STOCKING_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), STOCKING_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_stocking_dual_interface_2", STOCKING_DUAL_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), STOCKING_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), STOCKING_FLUID_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_super_ultimate_interface", SUPER_ULTIMATE_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), PART_SUPER_ULTIMATE_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_super_ultimate_interface_part", PART_SUPER_ULTIMATE_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY), SUPER_ULTIMATE_INTERFACE.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapelessRecipe("tj_max_capacity_upgrade", new ItemStack(MAX_CAPACITY_UPGRADE), Api.INSTANCE.definitions().materials().advCard().maybeStack(1).orElse(ItemStack.EMPTY), INFINITY_CHEST.getStackForm());
        ModHandler.addShapelessRecipe("tj_max_capacity_upgrade_2", new ItemStack(MAX_CAPACITY_UPGRADE), Api.INSTANCE.definitions().materials().advCard().maybeStack(1).orElse(ItemStack.EMPTY), INFINITY_CRATE.getStackForm());
        ModHandler.addShapelessRecipe("tj_cell_terminal_2", TJItemUtils.getItemStackFromName("cellterminal:cell_terminal"), PART_CELL_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapedRecipe("tj_super_interface_terminal", WIRELESS_SUPER_INTERFACE_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY), " R ", " I ", " C ",
                'R', Api.INSTANCE.definitions().materials().wirelessReceiver().maybeStack(1).orElse(ItemStack.EMPTY),
                'I', PART_SUPER_INTERFACE_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY),
                'C', aeBlocks.energyCellDense().maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapedRecipe("tj_cell_terminal", WIRELESS_CELL_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY), " R ", " I ", " C ",
                'R', Api.INSTANCE.definitions().materials().wirelessReceiver().maybeStack(1).orElse(ItemStack.EMPTY),
                'C', aeBlocks.energyCellDense().maybeStack(1).orElse(ItemStack.EMPTY),
                'I', PART_CELL_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapedRecipe("tj_storage_bus_terminal", WIRELESS_STORAGE_BUS_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY), " R ", " I ", " C ",
                'R', Api.INSTANCE.definitions().materials().wirelessReceiver().maybeStack(1).orElse(ItemStack.EMPTY),
                'C', aeBlocks.energyCellDense().maybeStack(1).orElse(ItemStack.EMPTY),
                'I', PART_STORAGE_BUS_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapedRecipe("tj_super_fluid_interface_terminal", WIRELESS_SUPER_FLUID_INTERFACE_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY), " R ", " I ", " C ",
                'R', Api.INSTANCE.definitions().materials().wirelessReceiver().maybeStack(1).orElse(ItemStack.EMPTY),
                'I', PART_SUPER_FLUID_INTERFACE_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY),
                'C', aeBlocks.energyCellDense().maybeStack(1).orElse(ItemStack.EMPTY));
        ModHandler.addShapedRecipe("tj_fluid_storage_bus_terminal", WIRELESS_FLUID_STORAGE_BUS_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY), " R ", " I ", " C ",
                'R', Api.INSTANCE.definitions().materials().wirelessReceiver().maybeStack(1).orElse(ItemStack.EMPTY),
                'I', PART_FLUID_STORAGE_BUS_TERMINAL.maybeStack(1).orElse(ItemStack.EMPTY),
                'C', aeBlocks.energyCellDense().maybeStack(1).orElse(ItemStack.EMPTY));
        for (int i = 0; i < 2; i++) {
            ModHandler.addShapedRecipe("charcoal_pit." + i, i == 0 ? CHARCOAL_PIT.getStackForm() : CHARCOAL_PIT_ADVANCED.getStackForm(), "PRP", "PHP", "FFF",
                    'H', i == 0 ? MetaBlocks.MACHINE_CASING.getItemVariant(BlockMachineCasing.MachineCasingType.BRONZE_BRICKS_HULL) : MetaBlocks.MACHINE_CASING.getItemVariant(BlockMachineCasing.MachineCasingType.STEEL_BRICKS_HULL),
                    'P', new UnificationEntry(OrePrefix.plate, i == 0 ? Bronze : Steel),
                    'R', new UnificationEntry(OrePrefix.rotor, i == 0 ? Iron : Steel),
                    'F', new ItemStack(Items.FLINT));
        }
        for (int i = 0; i < 2; i++) {
            ModHandler.addShapedRecipe("filing_cabinet." + i, FILING_CABINET.getStackForm(), "NCN", "PSP", "NCN",
                    'N', new UnificationEntry(OrePrefix.plateDense, StainlessSteel),
                    'C', CraftingComponent.CIRCUIT.getIngredient(3),
                    'P', CraftingComponent.PISTON.getIngredient(3),
                    'S', i == 0 ? COMPRESSED_CHEST.getStackForm() : COMPRESSED_CRATE.getStackForm());
        }
        for (int i = 0, tier = 1; i < CRAFTER.length; i++, tier++) {
            final ItemStack craftingTable = new ItemStack(Blocks.CRAFTING_TABLE);
            ModHandler.addShapedRecipe("crafter_" + GAValues.VN[tier], CRAFTER[i].getStackForm(), "CTC", "RSR", "EWE",
                    'C', GACraftingComponents.CONVEYOR.getIngredient(tier),
                    'T', craftingTable,
                    'R', GACraftingComponents.ROBOT_ARM.getIngredient(tier),
                    'S', tier == 14 ? HULL[9].getStackForm() : tier < 9 ? HULL[tier].getStackForm() : GA_HULLS[tier - 9].getStackForm(),
                    'E', GACraftingComponents.CIRCUIT.getIngredient(tier),
                    'W', GACraftingComponents.CABLE_SINGLE.getIngredient(tier));
            ModHandler.addShapedRecipe("crafter_hatch_" + GAValues.VN[tier], CRAFTER_HATCHES[i].getStackForm(), " T ", " S ", "   ",
                    'T', craftingTable,
                    'S', CRAFTER[i].getStackForm());
        }
        for (int i = 0; i < FILTERED_INPUT_BUSES.length; i++) {
            final Object motor = i == 0 ? TJItemUtils.getItemStackFromName("contenttweaker:steammotor") : GACraftingComponents.MOTOR.getIngredient(i);
            ModHandler.addShapedRecipe("filtered_input_bus." + GAValues.VN[i], FILTERED_INPUT_BUSES[i].getStackForm(), " F ", "MHM", " F ",
                    'F', MetaItems.ITEM_FILTER.getStackForm(),
                    'H', ITEM_IMPORT_BUS[i].getStackForm(),
                    'M', motor);
            ModHandler.addShapedRecipe("filtered_output_bus." + GAValues.VN[i], FILTERED_OUTPUT_BUSES[i].getStackForm(), " F ", "MHM", " F ",
                    'F', MetaItems.ITEM_FILTER.getStackForm(),
                    'H', ITEM_EXPORT_BUS[i].getStackForm(),
                    'M', motor);
        }
        for (int i = 10; i < ITEM_IMPORT_BUS.length; i++) {
            ModHandler.addShapedRecipe("input_bus." + GAValues.VN[i], ITEM_IMPORT_BUS[i].getStackForm(), " C", " H",
                    'H', TJMetaTileEntities.getHull(i).getStackForm(),
                    'C', new ItemStack(Blocks.CHEST));
            ModHandler.addShapedRecipe("output_bus." + GAValues.VN[i], ITEM_EXPORT_BUS[i].getStackForm(), " H", " C",
                    'H', TJMetaTileEntities.getHull(i).getStackForm(),
                    'C', new ItemStack(Blocks.CHEST));
            ModHandler.addShapedRecipe("input_hatch." + GAValues.VN[i], FLUID_IMPORT_HATCH[i].getStackForm(), " G", " H",
                    'H', TJMetaTileEntities.getHull(i).getStackForm(),
                    'G', new ItemStack(Blocks.GLASS));
            ModHandler.addShapedRecipe("output_hatch." + GAValues.VN[i], FLUID_EXPORT_HATCH[i].getStackForm(), " H", " G",
                    'H', TJMetaTileEntities.getHull(i).getStackForm(),
                    'G', new ItemStack(Blocks.GLASS));
        }
        for (int i = 0; i < UNIVERSAL_CIRCUITS.length; i++) {
            ModHandler.addShapelessRecipe(GAValues.VN[i].toLowerCase() + "_universal_circuit", UNIVERSAL_CIRCUITS[i].getStackForm(), new UnificationEntry(OrePrefix.circuit, CIRCUIT_TIERS[i]));
            PACKER_RECIPES.recipeBuilder()
                    .input(OrePrefix.circuit, CIRCUIT_TIERS[i])
                    .notConsumable(new IntCircuitIngredient(0))
                    .outputs(UNIVERSAL_CIRCUITS[i].getStackForm())
                    .EUt(2)
                    .duration(20)
                    .buildAndRegister();
        }
        for (int i = 0; i < aeCells.length; i++) {
            ModHandler.addShapelessRecipe("ae_cell_simple." + aeCells[i].getTranslationKey(), aeCells[i], AEApi.instance().definitions().materials().emptyStorageCell().maybeStack(1).orElse(null), aeCellParts[i]);
            ModHandler.addShapedRecipe("ae_cell." + aeCells[i].getTranslationKey(), aeCells[i], "QRQ", "RCR", "III",
                    'Q', aeBlocks.quartzGlass().maybeStack(1).orElse(null),
                    'I', new ItemStack(Items.IRON_INGOT),
                    'R', new ItemStack(Items.REDSTONE),
                    'C', aeCellParts[i]);
        }
        for (int i = 0; i < 2; i++) {
            ASSEMBLER_RECIPES.recipeBuilder()
                    .circuitMeta(1)
                    .input(OrePrefix.circuit, CIRCUIT_TIERS[i + 9])
                    .input(OrePrefix.gemExquisite, Amethyst, 4)
                    .input(OrePrefix.plate, MATERIAL_TIER[i + 10], 4)
                    .inputs(GAMetaItems.UNSTABLE_STAR.getStackForm(), GAMetaItems.OPTICAL_PROCESSING_CORE.getStackForm(4), GAMetaItems.OPTICAL_SOC.getStackForm(16))
                    .outputs(i == 0 ? aeCellParts[0] : aeCellParts[4])
                    .duration(300).EUt(GAValues.VA[9])
                    .buildAndRegister();
        }
        for (int i = 0, tier = 1; i < ADVANCED_CHUNK_MINERS.length; i++, tier++) {
            ModHandler.addShapedRecipe("advanced_chunk_miner." + GAValues.VN[tier], ADVANCED_CHUNK_MINERS[i].getStackForm(), "SCS", "RHR", "BCB",
                    'B', tier > 4 ? MetaItems.COMPONENT_GRINDER_TUNGSTEN.getStackForm() : MetaItems.COMPONENT_GRINDER_DIAMOND.getStackForm(),
                    'C', GACraftingComponents.CIRCUIT.getIngredient(tier),
                    'S', GACraftingComponents.SENSOR.getIngredient(tier),
                    'R', GACraftingComponents.PISTON.getIngredient(tier),
                    'H', GACraftingComponents.HULL.getIngredient(tier));
        }
        for (int i = 0, tier = 1; i < NAMING_MACHINES.length; i++, tier++) {
            ModHandler.addShapedRecipe("naming_machine." + GAValues.VN[tier], NAMING_MACHINES[i].getStackForm(), "GPG", "CHC", "GAG",
                    'G', new UnificationEntry(OrePrefix.gearSmall, MATERIAL_TIER[tier]),
                    'C', GACraftingComponents.CIRCUIT.getIngredient(tier),
                    'P', GACraftingComponents.PISTON.getIngredient(tier),
                    'H', GACraftingComponents.HULL.getIngredient(tier),
                    'A', new ItemStack(Blocks.ANVIL));
        }
        for (int i = 0, tier = 1; i < SUPER_FISHERS.length; i++, tier++) {
            ModHandler.addShapedRecipe("super_fisher." + GAValues.VN[tier], SUPER_FISHERS[i].getStackForm(), "FRF", "PHP", "ECE",
                    'F', TJItemUtils.getItemStackFromName("minecraft:fishing_rod"),
                    'E', GACraftingComponents.CABLE_SINGLE.getIngredient(tier),
                    'R', GACraftingComponents.ROBOT_ARM.getIngredient(tier),
                    'C', GACraftingComponents.CIRCUIT.getIngredient(tier),
                    'P', GACraftingComponents.PLATE.getIngredient(tier),
                    'H', GACraftingComponents.HULL.getIngredient(tier));
        }
        for (int i = 0; i < 4; i++) {
            ItemStack aeCellParts2 = i == 0 ? TJItemUtils.getItemStackFromName("nae2:material", 3, 4) : aeCellParts[i - 1].copy();
            aeCellParts2.setCount(3);
            ASSEMBLER_RECIPES.recipeBuilder()
                    .circuitMeta(1)
                    .input(OrePrefix.circuit, CIRCUIT_TIERS[i + 9])
                    .input(OrePrefix.gemExquisite, Amethyst, 4)
                    .input(OrePrefix.plate, MATERIAL_TIER[i + 10], 4)
                    .inputs(aeCellParts2, GAMetaItems.OPTICAL_PROCESSING_CORE.getStackForm(4))
                    .outputs(aeCellParts[i])
                    .duration(300).EUt(GAValues.VA[Math.min(11, i + 9)])
                    .buildAndRegister();
            aeCellParts2 = i == 0 ? TJItemUtils.getItemStackFromName("nae2:material", 3, 8) : aeCellParts[i + 3].copy();
            aeCellParts2.setCount(3);
            ASSEMBLER_RECIPES.recipeBuilder()
                    .circuitMeta(1)
                    .input(OrePrefix.circuit, CIRCUIT_TIERS[i + 9])
                    .input(OrePrefix.gemExquisite, Amethyst, 4)
                    .input(OrePrefix.plate, MATERIAL_TIER[i + 10], 4)
                    .inputs(aeCellParts2, GAMetaItems.OPTICAL_PROCESSING_CORE.getStackForm(4))
                    .outputs(aeCellParts[i + 4])
                    .duration(300).EUt(GAValues.VA[Math.min(11, i + 9)])
                    .buildAndRegister();
        }
        for (int i = 1; i < BUFFERS.length; i++) {
            ModHandler.addShapedRecipe("gt_buffers." + GAValues.VN[i], BUFFERS[i].getStackForm(), "HP", "CY",
                    'Y', GACraftingComponents.CONVEYOR.getIngredient(i),
                    'C', GACraftingComponents.CIRCUIT.getIngredient(i),
                    'H', GACraftingComponents.HULL.getIngredient(i),
                    'P', GACraftingComponents.PUMP.getIngredient(i));
        }
        final BlockFusionGlass.GlassType[] fusionGlass = BlockFusionGlass.GlassType.values();
        final ItemStack[] fusionCasing = {MetaBlocks.MUTLIBLOCK_CASING.getItemVariant(BlockMultiblockCasing.MultiblockCasingType.FUSION_CASING), MetaBlocks.MUTLIBLOCK_CASING.getItemVariant(BlockMultiblockCasing.MultiblockCasingType.FUSION_CASING_MK2),
                GAMetaBlocks.FUSION_CASING.getItemVariant(GAFusionCasing.CasingType.FUSION_3), TJMetaBlocks.FUSION_CASING.getItemVariant(BlockFusionCasings.FusionType.FUSION_CASING_UHV),
                TJMetaBlocks.FUSION_CASING.getItemVariant(BlockFusionCasings.FusionType.FUSION_CASING_UEV)};
        for (int i = 0; i < fusionGlass.length; i++) {
            ModHandler.addShapelessRecipe("fusion_glass" + fusionCasing[i].getTranslationKey(), TJMetaBlocks.FUSION_GLASS.getItemVariant(fusionGlass[i]), fusionCasing[i], new ItemStack(Blocks.GLASS));
            ModHandler.addShapelessRecipe("fusion_casing" + fusionCasing[i].getTranslationKey(), fusionCasing[i], TJMetaBlocks.FUSION_GLASS.getItemVariant(fusionGlass[i]));
        }
        // temporary multiblocks
        ModHandler.addShapelessRecipe("tj_distillation_tower", TJMetaTileEntities.DISTILLATION_TOWER.getStackForm(), GATileEntities.DISTILLATION_TOWER.getStackForm());
        ModHandler.addShapelessRecipe("tj_distillation_tower.back", GATileEntities.DISTILLATION_TOWER.getStackForm(), TJMetaTileEntities.DISTILLATION_TOWER.getStackForm());
        ModHandler.addShapelessRecipe("tj_advanced_distillation_tower", ADVANCED_DISTILLATION_TOWER.getStackForm(), GATileEntities.ADVANCED_DISTILLATION_TOWER.getStackForm());
        ModHandler.addShapelessRecipe("tj_advanced_distillation_tower.back", GATileEntities.ADVANCED_DISTILLATION_TOWER.getStackForm(), ADVANCED_DISTILLATION_TOWER.getStackForm());
        ModHandler.addShapelessRecipe("tj_mega_distillation_tower", MEGA_DISTILLATION_TOWER.getStackForm(), GATileEntities.MEGA_DISTILLATION_TOWER.getStackForm());
        ModHandler.addShapelessRecipe("tj_mega_distillation_tower.back", GATileEntities.MEGA_DISTILLATION_TOWER.getStackForm(), MEGA_DISTILLATION_TOWER.getStackForm());
        ModHandler.addShapelessRecipe("tj_mega_blast_furnace", MEGA_BLAST_FURNACE.getStackForm(), GATileEntities.MEGA_BLAST_FURNACE.getStackForm());
        ModHandler.addShapelessRecipe("tj_mega_blast_furnace.back", GATileEntities.MEGA_BLAST_FURNACE.getStackForm(), MEGA_BLAST_FURNACE.getStackForm());
        ModHandler.addShapelessRecipe("tj_mega_vacuum_freezer", MEGA_VACUUM_FREEZER.getStackForm(), GATileEntities.MEGA_VACUUM_FREEZER.getStackForm());
        ModHandler.addShapelessRecipe("tj_mega_vacuum_freezer.back", GATileEntities.MEGA_VACUUM_FREEZER.getStackForm(), MEGA_VACUUM_FREEZER.getStackForm());
        final ItemStack cokeOven = TJItemUtils.getItemStackFromName("gregtech:machine", 1, 1000);
        ModHandler.addShapelessRecipe("tj_coke_oven", TJMetaTileEntities.COKE_OVEN.getStackForm(), cokeOven);
        ModHandler.addShapelessRecipe("tj_coke_oven.back", cokeOven, TJMetaTileEntities.COKE_OVEN.getStackForm());
        final ItemStack primitiveAlloy = TJItemUtils.getItemStackFromName("gregtech:machine", 1, 1002);
        ModHandler.addShapelessRecipe("tj_primitive_alloy", PRIMITIVE_ALLOY.getStackForm(), primitiveAlloy);
        ModHandler.addShapelessRecipe("tj_primitive_alloy.back", primitiveAlloy, PRIMITIVE_ALLOY.getStackForm());
        final ItemStack heatExchanger = TJItemUtils.getItemStackFromName("gregtech:machine", 1, 1003);
        ModHandler.addShapelessRecipe("tj_heat_exchanger", HEAT_EXCHANGER.getStackForm(), heatExchanger);
        ModHandler.addShapelessRecipe("tj_heat_exchanger.back", heatExchanger, HEAT_EXCHANGER.getStackForm());
        final ItemStack armorInfuser = TJItemUtils.getItemStackFromName("gregtech:machine", 1, 1004);
        ModHandler.addShapelessRecipe("tj_armor_infuser", ARMOR_INFUSER.getStackForm(), armorInfuser);
        ModHandler.addShapelessRecipe("tj_armor_infuser.back", armorInfuser, ARMOR_INFUSER.getStackForm());
        final ItemStack chaosReplicator = TJItemUtils.getItemStackFromName("gregtech:machine", 1, 1005);
        ModHandler.addShapelessRecipe("tj_chaos_replicator", CHAOS_REPLICATOR.getStackForm(), chaosReplicator);
        ModHandler.addShapelessRecipe("tj_chaos_replicator.back", chaosReplicator, CHAOS_REPLICATOR.getStackForm());
        final ItemStack dragonReplicator = TJItemUtils.getItemStackFromName("gregtech:machine", 1, 1006);
        ModHandler.addShapelessRecipe("tj_dragon_egg_replicator", DRAGON_REPLICATOR.getStackForm(), dragonReplicator);
        ModHandler.addShapelessRecipe("tj_dragon_egg_replicator.back", dragonReplicator, DRAGON_REPLICATOR.getStackForm());
        final ItemStack largePoweredSpawner = TJItemUtils.getItemStackFromName("gregtech:machine", 1, 4201);
        ModHandler.addShapelessRecipe("tj_large_powered_spawner", LARGE_POWERED_SPAWNER.getStackForm(), largePoweredSpawner);
        ModHandler.addShapelessRecipe("tj_large_powered_spawner.back", largePoweredSpawner, LARGE_POWERED_SPAWNER.getStackForm());
        final ItemStack largeVialProcessor = TJItemUtils.getItemStackFromName("gregtech:machine", 1, 4202);
        ModHandler.addShapelessRecipe("tj_large_vial_processor", LARGE_VIAL_PROCESSOR.getStackForm(), largeVialProcessor);
        ModHandler.addShapelessRecipe("tj_large_vial_processor.back", largeVialProcessor, LARGE_VIAL_PROCESSOR.getStackForm());
        ModHandler.addShapelessRecipe("tj_steam_grinder", STEAM_GRINDER.getStackForm(), GATileEntities.STEAM_GRINDER.getStackForm());
        ModHandler.addShapelessRecipe("tj_steam_grinder.back", GATileEntities.STEAM_GRINDER.getStackForm(), STEAM_GRINDER.getStackForm());
        ModHandler.addShapelessRecipe("tj_steam_oven", STEAM_OVEN.getStackForm(), GATileEntities.STEAM_OVEN.getStackForm());
        ModHandler.addShapelessRecipe("tj_steam_oven.back", GATileEntities.STEAM_OVEN.getStackForm(), STEAM_OVEN.getStackForm());
        ModHandler.addShapelessRecipe("tj_multi-smelter", MULTI_SMELTER.getStackForm(), GATileEntities.MULTI_FURNACE.getStackForm());
        ModHandler.addShapelessRecipe("tj_multi-smelter.back", GATileEntities.MULTI_FURNACE.getStackForm(), MULTI_SMELTER.getStackForm());
    }

    public static ItemStack getEnergyHatch(int tier, boolean isOutput) {
        switch (tier) {
            case 1:
            case 2:
            case 3:
            case 4:
            case 5:
            case 6:
            case 7:
            case 8: return isOutput ? MetaTileEntities.ENERGY_OUTPUT_HATCH[tier].getStackForm() : MetaTileEntities.ENERGY_INPUT_HATCH[tier].getStackForm();
            case 9:
            case 10:
            case 11:
            case 12:
            case 13: return isOutput ? GATileEntities.ENERGY_OUTPUT[tier - 9].getStackForm() : GATileEntities.ENERGY_INPUT[tier - 9].getStackForm();
            case 14: return isOutput ? MetaTileEntities.ENERGY_OUTPUT_HATCH[9].getStackForm() : MetaTileEntities.ENERGY_INPUT_HATCH[9].getStackForm();
            default: return isOutput ? MetaTileEntities.ENERGY_OUTPUT_HATCH[0].getStackForm() : MetaTileEntities.ENERGY_INPUT_HATCH[0].getStackForm();
        }
    }

    static ResourceLocation resource(String path) {
        return new ResourceLocation(TJ.MODID, path);
    }
}
