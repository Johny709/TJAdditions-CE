package tj.items.behaviours;

import appeng.api.util.AEColor;
import appeng.tile.networking.TileCableBus;
import gregtech.api.GTValues;
import gregtech.api.gui.ModularUI;
import gregtech.api.items.gui.ItemUIFactory;
import gregtech.api.items.gui.PlayerInventoryHolder;
import gregtech.api.items.metaitem.stats.IItemColorProvider;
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
import tj.mui.widgets.TJWidgetGroup;
import tj.mui.widgets.impl.TJLabelWidget;
import tj.util.TJItemUtils;

import java.util.List;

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
        final TJWidgetGroup<?> widgetGroup = new TJWidgetGroup<>(7, 7);
        for (int i = 0; i < MetaItems.SPRAY_CAN_DYES.length; i++) {
            final int index = i;
            final ItemStack sprayCan = MetaItems.SPRAY_CAN_DYES[i].getStackForm();
            widgetGroup.addWidget(new ButtonWidget<>(18 * (i % 9), 18 * (i / 9), 18, 18, "", clickData ->
                    TJItemUtils.getCompoundFromStack(creativeSprayCan).setInteger("SprayColor", EnumDyeColor.values()[index].getMetadata()))
                    .addBackgroundTextures(TJGuiTextures.EMPTY_BUTTON, TJTextureArea.item(sprayCan))
                    .addHoverTooltip(sprayCan.getDisplayName()));
        }
        return TJModularUI.builder(playerInventoryHolder, entityPlayer)
                .widget(new TJLabelWidget(7, -18, 162, 18, TJGuiTextures.MACHINE_LABEL_2)
                        .setItemLabel(TJMetaItems.CREATIVE_SPRAY_CAN.getStackForm()).setLocale("metaitem.creative_spray_can.name"))
                .widget(widgetGroup)
                .build();
    }

    @Override
    public boolean tryPaintBlock(World world, BlockPos pos, EnumFacing side, EntityPlayer player) {
        IBlockState blockState = world.getBlockState(pos);
        Block block = blockState.getBlock();
        final int meta = TJItemUtils.getCompoundFromStack(player.getHeldItemMainhand()).getInteger("SprayColor");
        final EnumDyeColor color = EnumDyeColor.byMetadata(meta);
        return block.recolorBlock(world, pos, side, color) || this.tryPaintSpecialBlock(world, pos, block, player, color);
    }

    private boolean tryPaintSpecialBlock(World world, BlockPos pos, Block block, EntityPlayer player, EnumDyeColor color) {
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
        final int meta = TJItemUtils.getCompoundFromStack(itemStack).getInteger("SprayColor");
        return EnumDyeColor.byMetadata(meta).colorValue;
    }

    @Override
    public void addInformation(ItemStack itemStack, List<String> lines) {
        final int meta = TJItemUtils.getCompoundFromStack(itemStack).getInteger("SprayColor");
        final EnumDyeColor color = EnumDyeColor.byMetadata(meta);
        lines.add(I18n.format("cover.creative.only"));
        lines.add(I18n.format("behaviour.paintspray." + color.getTranslationKey() + ".tooltip"));
        lines.add(I18n.format("metaitem.creative_spray_can.description"));
    }
}
