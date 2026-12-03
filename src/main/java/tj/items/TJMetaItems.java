package tj.items;

import gregtech.api.items.armor.ArmorMetaItem;
import gregtech.api.items.metaitem.MetaItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.List;

public final class TJMetaItems {

    public static List<MetaItem<?>> ITEMS = MetaItem.getMetaItems();

    public static ArmorMetaItem<?>.ArmorMetaValueItem MODULAR_ARMOR_HEAD;
    public static ArmorMetaItem<?>.ArmorMetaValueItem MODULAR_ARMOR_CHEST;
    public static ArmorMetaItem<?>.ArmorMetaValueItem MODULAR_ARMOR_LEGS;
    public static ArmorMetaItem<?>.ArmorMetaValueItem MODULAR_ARMOR_BOOTS;

    public static MetaItem<?>.MetaValueItem CONVEYOR_MODULE_ULV;
    public static MetaItem<?>.MetaValueItem ELECTRIC_MOTOR_ULV;
    public static MetaItem<?>.MetaValueItem ELECTRIC_PISTON_ULV;
    public static MetaItem<?>.MetaValueItem ELECTRIC_PUMP_ULV;
    public static MetaItem<?>.MetaValueItem EMITTER_ULV;
    public static MetaItem<?>.MetaValueItem FIELD_GENERATOR_ULV;
    public static MetaItem<?>.MetaValueItem FLUID_REGULATOR_ULV;
    public static MetaItem<?>.MetaValueItem ROBOT_ARM_ULV;
    public static MetaItem<?>.MetaValueItem SENSOR_ULV;

    public static MetaItem<?>.MetaValueItem CREATIVE_SPRAY_CAN;
    public static MetaItem<?>.MetaValueItem GAUGE_DROPPER;
    public static MetaItem<?>.MetaValueItem TOOLBOX;
    public static MetaItem<?>.MetaValueItem CREATIVE_FLUID_COVER;
    public static MetaItem<?>.MetaValueItem CREATIVE_ITEM_COVER;
    public static MetaItem<?>.MetaValueItem CREATIVE_ENERGY_COVER;
    public static MetaItem<?>.MetaValueItem VOID_ITEM_COVER;
    public static MetaItem<?>.MetaValueItem VOID_FLUID_COVER;
    public static MetaItem<?>.MetaValueItem VOID_ENERGY_COVER;
    public static MetaItem<?>.MetaValueItem VOID_ADVANCED_ITEM_COVER;
    public static MetaItem<?>.MetaValueItem VOID_ADVANCED_FLUID_COVER;
    public static MetaItem<?>.MetaValueItem VOID_ADVANCED_ENERGY_COVER;
    public static MetaItem<?>.MetaValueItem LINKING_DEVICE;
    public static MetaItem<?>.MetaValueItem VOID_PLUNGER;
    public static MetaItem<?>.MetaValueItem NBT_READER;
    public static MetaItem<?>.MetaValueItem FLUID_REGULATOR_UHV;
    public static MetaItem<?>.MetaValueItem FLUID_REGULATOR_UEV;
    public static MetaItem<?>.MetaValueItem FLUID_REGULATOR_UIV;
    public static MetaItem<?>.MetaValueItem FLUID_REGULATOR_UMV;
    public static MetaItem<?>.MetaValueItem FLUID_REGULATOR_UXV;
    public static MetaItem<?>.MetaValueItem FLUID_REGULATOR_MAX;
    public static MetaItem<?>.MetaValueItem REMOTE_MULTIBLOCK_CONTROLLER;

    public static final MetaItem<?>.MetaValueItem[] UNIVERSAL_CIRCUITS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] ENDER_FLUID_COVERS = new MetaItem.MetaValueItem[12];
    public static final MetaItem<?>.MetaValueItem[] ENDER_ITEM_COVERS = new MetaItem.MetaValueItem[12];
    public static final MetaItem<?>.MetaValueItem[] ENDER_ENERGY_COVERS = new MetaItem.MetaValueItem[12];
    public static final MetaItem<?>.MetaValueItem[] TURBINE_UPGRADES = new MetaItem.MetaValueItem[6];
    public static final MetaItem<?>.MetaValueItem[] DUAL_COVERS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] CONTROLLABLE_DUAL_COVERS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] MOTORS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] PUMPS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] CONVEYORS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] PISTONS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] ROBOT_ARMS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] FIELD_GENERATORS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] EMITTERS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] SENSORS = new MetaItem.MetaValueItem[15];
    public static final MetaItem<?>.MetaValueItem[] FLUID_REGULATORS = new MetaItem.MetaValueItem[15];

    public static void init() {
        TJMetaItem1 item = new TJMetaItem1();
        item.setRegistryName("meta_item");
        TJArmorMetaItem1 item1 = new TJArmorMetaItem1();
        item1.setRegistryName("armor_meta_item");
    }

    public static void registerOreDict() {
        for (MetaItem<?> item : ITEMS) {
            if (item instanceof TJMetaItem1) {
                ((TJMetaItem1) item).registerOreDict();
            }
        }
    }

    @SideOnly(Side.CLIENT)
    public static void registerModels() {
        MinecraftForge.EVENT_BUS.register(TJMetaItems.class);
        for (MetaItem<?> item : ITEMS) {
            item.registerModels();
        }
    }
}
