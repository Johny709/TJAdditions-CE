package tj.items.behaviours;

import appeng.api.util.AEColor;
import appeng.tile.networking.TileCableBus;
import gregtech.api.GTValues;
import gregtech.api.block.machines.BlockMachine;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.Widget;
import gregtech.api.gui.widgets.LabelWidget;
import gregtech.api.gui.widgets.SliderWidget;
import gregtech.api.gui.widgets.tab.VerticalTabListRenderer;
import gregtech.api.items.gui.ItemUIFactory;
import gregtech.api.items.gui.PlayerInventoryHolder;
import gregtech.api.items.metaitem.stats.IItemColorProvider;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.common.ConfigHolder;
import gregtech.common.items.MetaItems;
import gregtech.common.items.behaviors.ColorSprayBehaviour;
import gregtech.common.sound.GTSoundEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.BlockStainedGlassPane;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import tj.items.TJMetaItems;
import tj.mui.TJGuiTextures;
import tj.mui.TJTextureArea;
import tj.mui.widgets.ButtonWidget;
import tj.mui.widgets.TJModularUI;
import tj.mui.widgets.impl.TJImageWidget;
import tj.mui.widgets.impl.TJLabelWidget;
import tj.util.TJItemUtils;

import java.awt.*;
import java.util.List;

import static gregtech.api.gui.widgets.tab.VerticalTabListRenderer.HorizontalLocation.LEFT;
import static gregtech.api.gui.widgets.tab.VerticalTabListRenderer.VerticalStartCorner.TOP;


public class CreativeSprayCanBehavior extends ColorSprayBehaviour implements IItemColorProvider, ItemUIFactory {

    public CreativeSprayCanBehavior() {
        super(MetaItems.SPRAY_EMPTY.getStackForm(), Integer.MAX_VALUE, 0);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (!world.isRemote && hand == EnumHand.MAIN_HAND)
            PlayerInventoryHolder.openHandItemUI(player, hand);
        return ActionResult.newResult(EnumActionResult.SUCCESS, player.getHeldItemMainhand());
    }

    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side, float hitX, float hitY, float hitZ, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!player.canPlayerEdit(pos, side, stack)) {
            return EnumActionResult.FAIL;
        }

        if (player.isSneaking()) {
            this.paintConnectedBlocks(world, pos,side, ConfigHolder.SprayCanOptions.paintRange, player);
        } else this.tryPaintBlock(world, pos,side, player);

        world.playSound(player, pos, GTSoundEvents.SPRAY_CAN, SoundCategory.PLAYERS,1F,1F);
        return EnumActionResult.SUCCESS;
    }

    @Override
    public ModularUI createUI(PlayerInventoryHolder playerInventoryHolder, EntityPlayer entityPlayer) {
        final ItemStack creativeSprayCan = entityPlayer.getHeldItemMainhand();
        return TJModularUI.builder(playerInventoryHolder, entityPlayer)
                .widget(new TJLabelWidget(7, -18, 162, 18, TJGuiTextures.MACHINE_LABEL_2)
                        .setItemLabel(TJMetaItems.CREATIVE_SPRAY_CAN.getStackForm()).setLocale("metaitem.creative_spray_can.name"))
                .tabs(tabBuilder -> tabBuilder.setTabListRenderer(() -> new VerticalTabListRenderer(TOP, LEFT))
                        .addTab("metaitem.creative_spray_can.select_color", MetaItems.INFINITY_SPRAY_CAN.getStackForm(),
                                tab -> this.createSelectColorTab(tab, creativeSprayCan))
                        .addTab("metaitem.creative_spray_can.custom_color", creativeSprayCan,
                                tab -> this.createCustomColorTab(tab, creativeSprayCan)))
                .bindPlayerInventory(creativeSprayCan)
                .build();
    }

    private void createSelectColorTab(List<Widget> tab, ItemStack creativeSprayCan) {
        tab.add(new LabelWidget(7, 7, "metaitem.creative_spray_can.select_color"));
        for (int i = 0; i < MetaItems.SPRAY_CAN_DYES.length; i++) {
            final int index = i;
            final int x = 18 * (i % 9) + 7;
            final int y = 18 * (i / 9) + 20;
            final ItemStack sprayCan = MetaItems.SPRAY_CAN_DYES[i].getStackForm();
            tab.add(new ButtonWidget<>(x, y, 18, 18, "", clickData -> {
                creativeSprayCan.getOrCreateSubCompound("sprayColorRGB").setBoolean("enabled", false);
                TJItemUtils.getCompoundFromStack(creativeSprayCan).setInteger("SprayColor", EnumDyeColor.values()[index].getMetadata());
            }).addBackgroundTextures(TJGuiTextures.EMPTY_BUTTON, TJTextureArea.item(sprayCan))
                    .addHoverTooltip(sprayCan.getDisplayName()));
        }
    }

    private void createCustomColorTab(List<Widget> tab, ItemStack creativeSprayCan) {
        final NBTTagCompound compound = creativeSprayCan.getOrCreateSubCompound("sprayColorRGB");
        tab.add(new TJImageWidget(0, 0, 269, 82, GuiTextures.BORDERED_BACKGROUND));
        tab.add(new LabelWidget(7, 7, "metaitem.creative_spray_can.custom_color"));
        tab.add(new SliderWidget("", 7, 20, 255, 18, 0, 255, compound.getShort("red"), responder -> {
            compound.setBoolean("enabled", true);
            compound.setShort("red", (short) responder);
        }));
        tab.add(new SliderWidget("", 7, 40, 255, 18, 0, 255, compound.getShort("green"), responder -> {
            compound.setBoolean("enabled", true);
            compound.setShort("green", (short) responder);
        }));
        tab.add(new SliderWidget("", 7, 60, 255, 18, 0, 255, compound.getShort("blue"), responder -> {
            compound.setBoolean("enabled", true);
            compound.setShort("blue", (short) responder);
        }));

    }

    @Override
    public boolean tryPaintBlock(World world, BlockPos pos, EnumFacing side, EntityPlayer player) {
        IBlockState blockState = world.getBlockState(pos);
        Block block = blockState.getBlock();
        final int meta = TJItemUtils.getCompoundFromStack(player.getHeldItemMainhand()).getInteger("SprayColor");
        final EnumDyeColor color = EnumDyeColor.byMetadata(meta);
        int rgb = -1;
        final NBTTagCompound compoundRGB = player.getHeldItemMainhand().getOrCreateSubCompound("sprayColorRGB");
        if (compoundRGB.getBoolean("enabled")) {
            final int red = compoundRGB.getShort("red");
            final int green = compoundRGB.getShort("green");
            final int blue = compoundRGB.getShort("blue");
            rgb = (red << 16) | (green << 8) | blue;
        }
        return this.tryPaintSpecialBlock(world, pos, block, player, color, rgb) || block.recolorBlock(world, pos, side, color);
    }

    private boolean tryPaintSpecialBlock(World world, BlockPos pos, Block block, EntityPlayer player, EnumDyeColor color, int rgb) {
        if (block == Blocks.GLASS) {
            IBlockState newBlockState = Blocks.STAINED_GLASS.getDefaultState()
                    .withProperty(BlockStainedGlass.COLOR, color);
            world.setBlockState(pos, newBlockState);
            return true;
        }
        if (block == Blocks.GLASS_PANE) {
            IBlockState newBlockState = Blocks.STAINED_GLASS_PANE.getDefaultState()
                    .withProperty(BlockStainedGlassPane.COLOR, color);
            world.setBlockState(pos, newBlockState);
            return true;
        }
        final MetaTileEntity metaTileEntity = BlockMachine.getMetaTileEntity(world, pos);
        if (metaTileEntity != null && metaTileEntity.getPaintingColor() != rgb && rgb >= 0) {
            metaTileEntity.setPaintingColor(rgb);
            return true;
        }
        if (Loader.isModLoaded(GTValues.MODID_AE2)) {
            TileEntity te = world.getTileEntity(pos);
            if (te instanceof TileCableBus) {
                if (((TileCableBus) te).getColor().ordinal() != color.ordinal()) {
                    ((TileCableBus) te).recolourBlock(null, AEColor.values()[color.ordinal()], player);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public int getItemStackColor(ItemStack itemStack, int i) {
        final NBTTagCompound compoundRGB = itemStack.getOrCreateSubCompound("sprayColorRGB");
        if (compoundRGB.getBoolean("enabled")) {
            final int red = compoundRGB.getShort("red");
            final int green = compoundRGB.getShort("green");
            final int blue = compoundRGB.getShort("blue");
            return (red << 16) | (green << 8) | blue;
        }
        final int meta = TJItemUtils.getCompoundFromStack(itemStack).getInteger("SprayColor");
        return EnumDyeColor.byMetadata(meta).colorValue;
    }

    @Override
    public void addInformation(ItemStack itemStack, List<String> lines) {
        final int meta = TJItemUtils.getCompoundFromStack(itemStack).getInteger("SprayColor");
        final EnumDyeColor color = EnumDyeColor.byMetadata(meta);
        final NBTTagCompound compoundRGB = itemStack.getOrCreateSubCompound("sprayColorRGB");
        lines.add(I18n.format("cover.creative.only"));
        lines.add(I18n.format("metaitem.creative_spray_can.description"));
        lines.add(I18n.format("behaviour.paintspray." + color.getTranslationKey() + ".tooltip"));
        lines.add(I18n.format("metaitem.creative_spray_can.custom_colors"));
        lines.add(I18n.format("metaitem.creative_spray_can.custom_colors.red", compoundRGB.getShort("red")));
        lines.add(I18n.format("metaitem.creative_spray_can.custom_colors.green", compoundRGB.getShort("green")));
        lines.add(I18n.format("metaitem.creative_spray_can.custom_colors.blue", compoundRGB.getShort("blue")));
    }
}
