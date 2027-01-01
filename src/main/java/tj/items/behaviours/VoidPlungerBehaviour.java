package tj.items.behaviours;

import gregtech.api.block.machines.BlockMachine;
import gregtech.api.capability.IMultipleTankHandler;
import gregtech.api.items.metaitem.MetaItem;
import gregtech.api.items.metaitem.stats.IItemBehaviour;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.multiblock.RecipeMapMultiblockController;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.*;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import tj.TJ;
import tj.capability.IMachineHandler;
import tj.util.TJItemUtils;
import tj.util.map.Strategies;
import tj.util.wrappers.GTFluidStackWrapper;
import tj.util.wrappers.GTItemStackWrapper;

import java.util.ArrayList;
import java.util.List;

public class VoidPlungerBehaviour implements IItemBehaviour {

    private static final ResourceLocation OVERRIDE_KEY_LOCATION = new ResourceLocation(TJ.MODID, "void_plunger");

    @Override
    public void onAddedToItem(MetaItem.MetaValueItem metaValueItem) {
        metaValueItem.getMetaItem().addPropertyOverride(OVERRIDE_KEY_LOCATION, (stack, world, entity) ->
                entity != null && stack.getOrCreateSubCompound("Plunger").getBoolean("Void") ? 1.0F : 0.0F);
    }

    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side, float hitX, float hitY, float hitZ, EnumHand hand) {
        final NBTTagCompound nbt = player.getHeldItem(hand).getOrCreateSubCompound("Plunger");
        final boolean voiding = nbt.getBoolean("Void");
        final MetaTileEntity metaTileEntity = BlockMachine.getMetaTileEntity(world, pos);
        if (!world.isRemote) {
            IItemHandlerModifiable importItems, exportItems;
            IMultipleTankHandler importFluids, exportFluids;
            if (metaTileEntity != null) {
                importItems = metaTileEntity.getImportItems();
                importFluids = metaTileEntity.getImportFluids();
                exportItems = metaTileEntity.getExportItems();
                exportFluids = metaTileEntity.getExportFluids();
            } else {
                player.sendMessage(new TextComponentTranslation("metaitem.void_plunger.message.fail"));
                return EnumActionResult.SUCCESS;
            }
            if (metaTileEntity instanceof RecipeMapMultiblockController) {
                RecipeMapMultiblockController controller = (RecipeMapMultiblockController) metaTileEntity;
                importItems = controller.getInputInventory();
                importFluids = controller.getInputFluidInventory();
                exportItems = controller.getOutputInventory();
                exportFluids = controller.getOutputFluidInventory();
            } else if (metaTileEntity instanceof IMachineHandler) {
                IMachineHandler controller = (IMachineHandler) metaTileEntity;
                importItems = controller.getImportItemInventory();
                importFluids = controller.getImportFluidTank();
                exportItems = controller.getExportItemInventory();
                exportFluids = controller.getExportFluidTank();
            }

            final ITextComponent importItemText = new TextComponentTranslation("metaitem.void_plunger.message.void.item.input");
            this.listItems(importItems, voiding, player).forEach(item -> importItemText.appendText("\n")
                    .appendSibling(new TextComponentString(item.getItemStack().getDisplayName())
                            .setStyle(new Style().setColor(TextFormatting.GOLD))
                            .appendText(" ").appendSibling(new TextComponentString(String.valueOf(item.getCountLong())))));

            final ITextComponent importFluidText = new TextComponentTranslation("metaitem.void_plunger.message.void.fluid.input");
            this.listFluids(importFluids).forEach(fluid -> importFluidText.appendText("\n")
                    .appendSibling(new TextComponentTranslation(fluid.getFluidStack().getUnlocalizedName())
                            .setStyle(new Style().setColor(TextFormatting.AQUA))
                            .appendText(" ").appendSibling(new TextComponentString(String.valueOf(fluid.getCountLong())))));

            final ITextComponent exportItemText = new TextComponentTranslation("metaitem.void_plunger.message.void.item.output");
            this.listItems(exportItems, voiding, player).forEach(item -> exportItemText.appendText("\n")
                    .appendSibling(new TextComponentString(item.getItemStack().getDisplayName())
                            .setStyle(new Style().setColor(TextFormatting.GOLD))
                            .appendText(" ").appendSibling(new TextComponentString(String.valueOf(item.getCountLong())))));

            final ITextComponent exportFluidText = new TextComponentTranslation("metaitem.void_plunger.message.void.fluid.output");
            this.listFluids(exportFluids).forEach(fluid -> exportFluidText.appendText("\n")
                    .appendSibling(new TextComponentTranslation(fluid.getFluidStack().getUnlocalizedName())
                            .setStyle(new Style().setColor(TextFormatting.AQUA))
                            .appendText(" ").appendSibling(new TextComponentString(String.valueOf(fluid.getCountLong())))));


            player.sendMessage(new TextComponentTranslation("metaitem.void_plunger.message.success")
                    .appendText("\n").appendSibling(importItemText)
                    .appendText("\n").appendSibling(importFluidText)
                    .appendText("\n").appendSibling(exportItemText)
                    .appendText("\n").appendSibling(exportFluidText));
        }
        return EnumActionResult.SUCCESS;
    }

    private List<GTItemStackWrapper> listItems(IItemHandlerModifiable itemHandler, boolean voiding, EntityPlayer player) {
        final Object2ObjectMap<ItemStack, GTItemStackWrapper> itemMap = new Object2ObjectOpenCustomHashMap<>(Strategies.ITEMSTACK_STRATEGY);
        for (int i = 0; i < itemHandler.getSlots(); i++) {
            final ItemStack stack = itemHandler.getStackInSlot(i).copy();
            if (stack.isEmpty()) continue;
            if (voiding) {
                itemMap.computeIfAbsent(stack, itemStack -> new GTItemStackWrapper(itemStack, 0))
                        .increment(stack.getCount());
                itemHandler.setStackInSlot(i, ItemStack.EMPTY);
            } else {
                final ItemStack extracted = itemHandler.extractItem(i, Integer.MAX_VALUE, false);
                final int extractedCount = extracted.getCount();
                final ItemStack inserted = TJItemUtils.insertInMainInventory(player.inventory, extracted);
                final int insertedCount = inserted.getCount();
                itemHandler.setStackInSlot(i, inserted);
                itemMap.computeIfAbsent(stack, itemStack -> new GTItemStackWrapper(itemStack, 0))
                        .increment(extractedCount - insertedCount);
            }
        }
        return new ArrayList<>(itemMap.values());
    }

    private List<GTFluidStackWrapper> listFluids(IMultipleTankHandler tanks) {
        final Object2ObjectMap<FluidStack, GTFluidStackWrapper> fluidMap = new Object2ObjectOpenHashMap<>();
        for (int i = 0; i < tanks.getTanks(); i++) {
            final FluidStack fluidStack = tanks.getTankAt(i).getFluid();
            if (fluidStack == null) continue;
            fluidMap.computeIfAbsent(fluidStack, fluidStack1 -> new GTFluidStackWrapper(fluidStack1, 0))
                    .increment(fluidStack.amount);
            tanks.getTankAt(i).drain(Integer.MAX_VALUE, true);
        }
        return new ArrayList<>(fluidMap.values());
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        NBTTagCompound nbt = player.getHeldItem(hand).getOrCreateSubCompound("Plunger");
        boolean voiding = nbt.getBoolean("Void");
        nbt.setBoolean("Void", !voiding);
        if (world.isRemote)
            player.sendMessage(new TextComponentTranslation("metaitem.void_plunger.mode", !voiding));
        return ActionResult.newResult(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }

    @Override
    public void addInformation(ItemStack itemStack, List<String> lines) {
        NBTTagCompound nbt = itemStack.getOrCreateSubCompound("Plunger");
        boolean voiding = nbt.getBoolean("Void");
        lines.add(I18n.format("metaitem.void_plunger.description"));
        lines.add(I18n.format("metaitem.void_plunger.mode", voiding));
    }
}
