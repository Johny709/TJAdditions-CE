package tj;

import appeng.api.config.Upgrades;
import gregtech.api.GTValues;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.Mod.EventHandler;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import org.apache.logging.log4j.Logger;
import tj.blocks.TJMetaBlocks;
import tj.blocks.block.TJBlocks;
import tj.capability.TJSimpleCapabilityManager;
import tj.event.RenderEventHandler;
import tj.gui.GuiHandler;
import tj.integration.jei.TJChannelRegistry;
import tj.mui.uifactory.PlayerUIFactory;
import tj.mui.uifactory.TileEntityUIFactory;
import tj.integration.theoneprobe.TheOneProbeCompatibility;
import tj.items.TJCoverBehaviours;
import tj.items.item.TJItems;
import tj.machines.TJMetaTileEntities;
import tj.network.TJNetworkHandler;


@Mod(modid = TJ.MODID, name = TJ.NAME, version = TJ.VERSION, dependencies = "required-after:gregtech@[1.18.7,);" +
        "required-after:gtadditions@[0.26.5,)")
public class TJ {

    public static final String MODID = "tj";
    public static final String NAME = "TJ";
    public static final String VERSION = "2.13.0";

    @Mod.Instance(value = TJ.MODID)
    public static TJ INSTANCE;

    @SidedProxy(modId = MODID, clientSide = "tj.ClientProxy", serverSide = "tj.CommonProxy")
    public static CommonProxy proxy;

    public static Logger logger;

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        TJNetworkHandler.preInit();
        proxy.onPreLoad();
        PlayerUIFactory.INSTANCE.init();
        TileEntityUIFactory.INSTANCE.init();
        TJMetaBlocks.init();
        TJMetaTileEntities.init();
        TJSimpleCapabilityManager.init();
        TJChannelRegistry.init();
        logger = event.getModLog();
    }

    @EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.onLoad();
        NetworkRegistry.INSTANCE.registerGuiHandler(this, new GuiHandler());
        if (GTValues.isModLoaded(GTValues.MODID_TOP)) {
            logger.info("TheOneProbe found. Enabling integration...");
            TheOneProbeCompatibility.registerElements();
            TheOneProbeCompatibility.registerCompatibility();
        }
        TJCoverBehaviours.init();
    }

    @EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        proxy.onPostLoad();

        // Item Storage Cells
        Upgrades.FUZZY.registerItem(TJItems.ITEM_CELL_65536K, 1);
        Upgrades.INVERTER.registerItem(TJItems.ITEM_CELL_65536K, 1);
        Upgrades.STICKY.registerItem(TJItems.ITEM_CELL_65536K, 1);

        Upgrades.FUZZY.registerItem(TJItems.ITEM_CELL_262144K, 1);
        Upgrades.INVERTER.registerItem(TJItems.ITEM_CELL_262144K, 1);
        Upgrades.STICKY.registerItem(TJItems.ITEM_CELL_262144K, 1);

        Upgrades.FUZZY.registerItem(TJItems.ITEM_CELL_1048M, 1);
        Upgrades.INVERTER.registerItem(TJItems.ITEM_CELL_1048M, 1);
        Upgrades.STICKY.registerItem(TJItems.ITEM_CELL_1048M, 1);

        Upgrades.FUZZY.registerItem(TJItems.ITEM_CELL_DIGITAL_SINGULARITY, 1);
        Upgrades.INVERTER.registerItem(TJItems.ITEM_CELL_DIGITAL_SINGULARITY, 1);
        Upgrades.STICKY.registerItem(TJItems.ITEM_CELL_DIGITAL_SINGULARITY, 1);

        Upgrades.FUZZY.registerItem(TJItems.ITEM_BLOCK_CONTAINER_64K, 1);
        Upgrades.INVERTER.registerItem(TJItems.ITEM_BLOCK_CONTAINER_64K, 1);
        Upgrades.STICKY.registerItem(TJItems.ITEM_BLOCK_CONTAINER_64K, 1);

        Upgrades.FUZZY.registerItem(TJItems.ITEM_BLOCK_CONTAINER_65536K, 1);
        Upgrades.INVERTER.registerItem(TJItems.ITEM_BLOCK_CONTAINER_65536K, 1);
        Upgrades.STICKY.registerItem(TJItems.ITEM_BLOCK_CONTAINER_65536K, 1);

        Upgrades.FUZZY.registerItem(TJItems.ITEM_BLOCK_CONTAINER_SINGULARITY, 1);
        Upgrades.INVERTER.registerItem(TJItems.ITEM_BLOCK_CONTAINER_SINGULARITY, 1);
        Upgrades.STICKY.registerItem(TJItems.ITEM_BLOCK_CONTAINER_SINGULARITY, 1);

        // Fluid Storage Cells
        Upgrades.INVERTER.registerItem(TJItems.FLUID_CELL_65536K, 1);
        Upgrades.STICKY.registerItem(TJItems.FLUID_CELL_65536K, 1);

        Upgrades.INVERTER.registerItem(TJItems.FLUID_CELL_262144K, 1);
        Upgrades.STICKY.registerItem(TJItems.FLUID_CELL_262144K, 1);

        Upgrades.INVERTER.registerItem(TJItems.FLUID_CELL_1048M, 1);
        Upgrades.STICKY.registerItem(TJItems.FLUID_CELL_1048M, 1);

        Upgrades.INVERTER.registerItem(TJItems.FLUID_CELL_DIGITAL_SINGULARITY, 1);
        Upgrades.STICKY.registerItem(TJItems.FLUID_CELL_DIGITAL_SINGULARITY, 1);

        // Super Interfaces
        Upgrades.CAPACITY.registerItem(TJBlocks.SUPER_INTERFACE, 4);
        Upgrades.CAPACITY.registerItem(TJItems.PART_SUPER_INTERFACE, 4);
        Upgrades.PATTERN_EXPANSION.registerItem(TJBlocks.SUPER_INTERFACE, 7);
        Upgrades.PATTERN_EXPANSION.registerItem(TJItems.PART_SUPER_INTERFACE, 7);
        Upgrades.CRAFTING.registerItem(TJBlocks.SUPER_INTERFACE, 1);
        Upgrades.CRAFTING.registerItem(TJItems.PART_SUPER_INTERFACE, 1);

        Upgrades.CAPACITY.registerItem(TJBlocks.SUPER_FLUID_INTERFACE, 4);
        Upgrades.CAPACITY.registerItem(TJItems.PART_SUPER_FLUID_INTERFACE, 4);

        Upgrades.CAPACITY.registerItem(TJBlocks.SUPER_DUAL_INTERFACE, 4);
        Upgrades.CAPACITY.registerItem(TJItems.PART_SUPER_DUAL_INTERFACE, 4);
        Upgrades.PATTERN_EXPANSION.registerItem(TJBlocks.SUPER_DUAL_INTERFACE, 7);
        Upgrades.PATTERN_EXPANSION.registerItem(TJItems.PART_SUPER_DUAL_INTERFACE, 7);
        Upgrades.CRAFTING.registerItem(TJBlocks.SUPER_DUAL_INTERFACE, 1);
        Upgrades.CRAFTING.registerItem(TJItems.PART_SUPER_DUAL_INTERFACE, 1);

        Upgrades.CAPACITY.registerItem(TJBlocks.PATTERN_INTERFACE, 4);
        Upgrades.CAPACITY.registerItem(TJItems.PART_PATTERN_INTERFACE, 4);
        Upgrades.PATTERN_EXPANSION.registerItem(TJBlocks.PATTERN_INTERFACE, 31);
        Upgrades.PATTERN_EXPANSION.registerItem(TJItems.PART_PATTERN_INTERFACE, 31);

        Upgrades.CAPACITY.registerItem(TJBlocks.STOCKING_INTERFACE, 4);
        Upgrades.CAPACITY.registerItem(TJItems.PART_STOCKING_INTERFACE, 4);
        Upgrades.CRAFTING.registerItem(TJBlocks.STOCKING_INTERFACE, 1);
        Upgrades.CRAFTING.registerItem(TJItems.PART_STOCKING_INTERFACE, 1);

        Upgrades.CAPACITY.registerItem(TJBlocks.STOCKING_DUAL_INTERFACE, 4);
        Upgrades.CAPACITY.registerItem(TJItems.PART_STOCKING_DUAL_INTERFACE, 4);
        Upgrades.CRAFTING.registerItem(TJBlocks.STOCKING_DUAL_INTERFACE, 1);
        Upgrades.CRAFTING.registerItem(TJItems.PART_STOCKING_DUAL_INTERFACE, 1);

        Upgrades.CAPACITY.registerItem(TJBlocks.SUPER_ULTIMATE_INTERFACE, 4);
        Upgrades.CAPACITY.registerItem(TJItems.PART_SUPER_ULTIMATE_INTERFACE, 4);
        Upgrades.PATTERN_EXPANSION.registerItem(TJBlocks.SUPER_ULTIMATE_INTERFACE, 124);
        Upgrades.PATTERN_EXPANSION.registerItem(TJItems.PART_SUPER_ULTIMATE_INTERFACE, 124);
        Upgrades.CRAFTING.registerItem(TJBlocks.SUPER_ULTIMATE_INTERFACE, 1);
        Upgrades.CRAFTING.registerItem(TJItems.PART_SUPER_ULTIMATE_INTERFACE, 1);
    }

    @EventHandler
    public void onServerStopping(FMLServerStoppingEvent event) {
        RenderEventHandler.clear();
    }
}
