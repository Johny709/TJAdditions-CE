package tj.items.behaviours;

import gregtech.api.block.machines.BlockMachine;
import gregtech.api.gui.ModularUI;
import gregtech.api.items.gui.ItemUIFactory;
import gregtech.api.items.gui.PlayerInventoryHolder;
import gregtech.api.items.metaitem.MetaItem;
import gregtech.api.items.metaitem.stats.IItemBehaviour;
import gregtech.api.metatileentity.MetaTileEntity;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.*;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import tj.TJ;
import tj.TJValues;
import tj.capability.LinkEntity;
import tj.capability.LinkPos;
import tj.event.MTELinkEvent;
import tj.mui.widgets.impl.NewTextFieldWidget;
import tj.items.LinkingMode;
import tj.mui.widgets.impl.TJToggleButtonWidget;

import java.util.List;

import static gregtech.api.gui.GuiTextures.BORDERED_BACKGROUND;
import static gregtech.api.gui.GuiTextures.TOGGLE_BUTTON_BACK;
import static net.minecraft.util.EnumHand.MAIN_HAND;
import static net.minecraft.util.EnumHand.OFF_HAND;
import static tj.items.LinkingMode.*;

public class LinkingDeviceBehavior implements IItemBehaviour, ItemUIFactory {

    private static final ResourceLocation OVERRIDE_KEY_LOCATION = new ResourceLocation(TJ.MODID, "linking_mode");

    @Override
    public void onAddedToItem(MetaItem.MetaValueItem metaValueItem) {
        metaValueItem.getMetaItem().addPropertyOverride(OVERRIDE_KEY_LOCATION, (stack, world, entity) ->
                entity != null ? stack.getOrCreateSubCompound("LinkMode").getInteger("Mode") : 0);
    }

    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos, EnumFacing side, float hitX, float hitY, float hitZ, EnumHand hand) {
        final ItemStack stack = player.getHeldItem(hand);
        NBTTagCompound nbt = stack.getOrCreateSubCompound("Link.XYZ");
        final NBTTagCompound promptNBT = stack.getOrCreateSubCompound("Prompt.XYZ");
        final NBTTagCompound modeNBT = stack.getOrCreateSubCompound("LinkMode");
        final LinkingMode linkingMode = modeNBT.hasKey("Mode") ? LinkingMode.values()[modeNBT.getInteger("Mode")] : BLOCK;
        final double x = nbt.hasKey("X") ? nbt.getDouble("X") : 0;
        final double y = nbt.hasKey("Y") ? nbt.getDouble("Y") : 0;
        final double z = nbt.hasKey("Z") ? nbt.getDouble("Z") : 0;
        final int linkI = nbt.hasKey("I") ? nbt.getInteger("I") : 0;
        String name = nbt.hasKey("Name") ? nbt.getString("Name") : "Null";
        final MetaTileEntity targetGTTE = BlockMachine.getMetaTileEntity(world, pos);
        final TileEntity targetTE = world.getTileEntity(pos);
        if (!world.isRemote && hand == MAIN_HAND) {
            if (!player.isSneaking()) {
                if (!name.equals("Null")) {
                    final WorldServer getWorld = nbt.hasKey("DimensionID") ? DimensionManager.getWorld(nbt.getInteger("DimensionID")) : (WorldServer) world;
                    final BlockPos worldPos = new BlockPos(x, y, z);
                    getWorld.getChunk(worldPos);
                    final MetaTileEntity linkedGTTE = BlockMachine.getMetaTileEntity(getWorld, worldPos);
                    if (linkedGTTE instanceof LinkPos && !(linkedGTTE instanceof LinkEntity) &&(linkingMode == BLOCK || linkingMode == BLOCK_PROMPT)) {
                        LinkPos linkPos = (LinkPos) linkedGTTE;
                        nbt.setInteger("Range", linkPos.getRange());
                        promptNBT.setInteger("world", world.provider.getDimension());
                        promptNBT.setInteger("x", pos.getX());
                        promptNBT.setInteger("y", pos.getY());
                        promptNBT.setInteger("z", pos.getZ());
                        promptNBT.setString("name", world.getBlockState(pos).getBlock().getLocalizedName());
                        stack.getTagCompound().setTag("Link.XYZ", linkPos.getLinkData());
                        if (targetTE != null) {
                            promptNBT.setInteger("x", targetTE.getPos().getX());
                            promptNBT.setInteger("y", targetTE.getPos().getY());
                            promptNBT.setInteger("z", targetTE.getPos().getZ());
                            name = targetTE.getBlockType().getLocalizedName();
                        }
                        if (targetGTTE != null) {
                            promptNBT.setInteger("x", targetGTTE.getPos().getX());
                            promptNBT.setInteger("y", targetGTTE.getPos().getY());
                            promptNBT.setInteger("z", targetGTTE.getPos().getZ());
                            name = targetGTTE.getStackForm().getDisplayName();
                        }
                        promptNBT.setString("name", name);
                        if (linkI > 0) {
                            for (int i = 0; i < 2; i++) {
                                for (int j = 0; j < linkPos.getPosSize(); j++) {
                                    final BlockPos targetPos = linkPos.getPos(j);
                                    if (i == 0 && targetPos != null && targetPos.getX() == promptNBT.getInteger("x") &&
                                            targetPos.getY() == promptNBT.getInteger("y") && targetPos.getZ() == promptNBT.getInteger("z")) {
                                        player.sendMessage(new TextComponentTranslation("metaitem.linking.device.message.occupied")
                                                .appendText(" ")
                                                .appendSibling(new TextComponentTranslation(linkedGTTE.getMetaFullName())
                                                        .setStyle(new Style().setColor(TextFormatting.YELLOW))));
                                        return EnumActionResult.SUCCESS;
                                    }
                                    if (i == 1 && targetPos == null) {
                                        promptNBT.setInteger("index", j);
                                        if (linkingMode == BLOCK_PROMPT) {
                                            PlayerInventoryHolder.openHandItemUI(player, hand);
                                            return EnumActionResult.SUCCESS;
                                        }
                                        if (this.inRange(nbt, promptNBT, player))
                                            this.setPos(nbt, promptNBT, player);
                                        break;
                                    }
                                }
                            }
                        } else player.sendMessage(new TextComponentTranslation("metaitem.linking.device.message.no_remaining"));
                        return EnumActionResult.SUCCESS;
                    }
                } else {
                    player.sendMessage(new TextComponentTranslation("metaitem.linking.device.message.nolink"));
                    return EnumActionResult.SUCCESS;
                }
            } else {
                if (targetGTTE instanceof LinkPos) {
                    final LinkPos linkPos = (LinkPos) targetGTTE;
                    boolean hasLink = false;
                    if (linkPos.getLinkData() == null) {
                        linkPos.setLinkData(nbt);
                        this.setLinkData(nbt, targetGTTE, linkPos);
                    } else {
                        nbt = linkPos.getLinkData();
                        player.getHeldItem(hand).getTagCompound().setTag("Link.XYZ", nbt);
                        hasLink = true;
                    }
                    final String worldName = world.provider.getDimensionType().getName();
                    final int worldID = world.provider.getDimension();
                    final ITextComponent textComponent = new TextComponentTranslation(hasLink ?
                            "metaitem.linking.device.message.link.continue" : "metaitem.linking.device.message.link",
                            targetGTTE.getStackForm().getDisplayName(), worldName, TJValues.thousandFormat.format(worldID),
                            TJValues.thousandFormat.format(targetGTTE.getPos().getX()), TJValues.thousandFormat.format(targetGTTE.getPos().getY()),
                            TJValues.thousandFormat.format(targetGTTE.getPos().getZ()));
                    player.sendMessage(textComponent
                            .appendText("\n")
                            .appendSibling(new TextComponentTranslation("metaitem.linking.device.message.remaining",
                            nbt.getInteger("I"))));
                } else {
                    player.sendMessage(new TextComponentTranslation("metaitem.linking.device.message.capable"));
                    return EnumActionResult.SUCCESS;
                }
                return EnumActionResult.SUCCESS;
            }
        }
        return EnumActionResult.PASS;
    }

    private void setLinkData(NBTTagCompound nbt, MetaTileEntity targetGTTE, LinkPos linkPos) {
        nbt.setString("Name", targetGTTE.getStackForm().getDisplayName());
        nbt.setDouble("X", targetGTTE.getPos().getX());
        nbt.setDouble("Y", targetGTTE.getPos().getY());
        nbt.setDouble("Z", targetGTTE.getPos().getZ());
        nbt.setInteger("I", linkPos.getPosSize());
        nbt.setInteger("Size", linkPos.getPosSize());
        nbt.setInteger("Range", linkPos.getRange());
        nbt.removeTag("DimensionID");
        if (linkPos.isInterDimensional())
            nbt.setInteger("DimensionID", linkPos.dimensionID());
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        final ItemStack stack = player.getHeldItem(hand);
        final NBTTagCompound nbt = stack.getOrCreateSubCompound("Link.XYZ");
        final NBTTagCompound promptNBT = stack.getOrCreateSubCompound("Prompt.XYZ");
        final NBTTagCompound modeNBT = stack.getOrCreateSubCompound("LinkMode");
        LinkingMode linkingMode = modeNBT.hasKey("Mode") ? LinkingMode.values()[modeNBT.getInteger("Mode")] : BLOCK;
        final double x = nbt.hasKey("X") ? nbt.getDouble("X") : 0;
        final double y = nbt.hasKey("Y") ? nbt.getDouble("Y") : 0;
        final double z = nbt.hasKey("Z") ? nbt.getDouble("Z") : 0;
        final int linkI = nbt.hasKey("I") ? nbt.getInteger("I") : 0;
        final String name = nbt.hasKey("Name") ? nbt.getString("Name") : "Null";
        if (!world.isRemote) {
            if (!name.equals("Null") && player.isSneaking() && hand == MAIN_HAND) {
                final WorldServer getWorld = nbt.hasKey("DimensionID") ? DimensionManager.getWorld(nbt.getInteger("DimensionID")) : (WorldServer) world;
                final BlockPos worldPos = new BlockPos(x, y, z);
                getWorld.getChunk(worldPos);
                final MetaTileEntity metaTileEntity = BlockMachine.getMetaTileEntity(getWorld, worldPos);
                if (metaTileEntity instanceof LinkEntity && (linkingMode == ENTITY || linkingMode == ENTITY_PROMPT)) {
                    final LinkEntity linkEntity = (LinkEntity) metaTileEntity;
                    promptNBT.setString("name", player.getName());
                    promptNBT.setInteger("world", world.provider.getDimension());
                    promptNBT.setInteger("x", player.getPosition().getX());
                    promptNBT.setInteger("y", player.getPosition().getY());
                    promptNBT.setInteger("z", player.getPosition().getZ());
                    player.getHeldItem(hand).getTagCompound().setTag("Link.XYZ", linkEntity.getLinkData());
                    if (linkI > 0) {
                        for (int i = 0; i < 2; i++) {
                            for (int j = 0; j < linkEntity.getPosSize(); j++) {
                                final Entity targetEntity = linkEntity.getEntity(j);
                                if (i == 0 && targetEntity != null && targetEntity.isEntityEqual(player)) {
                                    player.sendMessage(new TextComponentTranslation("metaitem.linking.device.message.occupied",
                                            targetEntity.getName()));
                                    return ActionResult.newResult(EnumActionResult.SUCCESS, player.getHeldItem(hand));
                                }
                                if (i == 1 && targetEntity == null) {
                                    if (linkingMode == ENTITY_PROMPT) {
                                        PlayerInventoryHolder.openHandItemUI(player, hand);
                                        return ActionResult.newResult(EnumActionResult.SUCCESS, player.getHeldItem(hand));
                                    } else if (this.inRange(nbt, promptNBT, player))
                                        this.setPos(nbt, promptNBT, player);
                                    break;
                                }
                            }
                        }
                    } else player.sendMessage(new TextComponentTranslation("metaitem.linking.device.message.no_remaining"));
                }
            } else if (hand == OFF_HAND) {
                int mode = linkingMode.ordinal();
                modeNBT.setInteger("Mode", ++mode > 3 ? 0 : mode);
                linkingMode = LinkingMode.values()[modeNBT.getInteger("Mode")];
                player.sendMessage(new TextComponentTranslation("metaitem.linking.device.message.mode",
                        new TextComponentTranslation(linkingMode.getMode())));
            }
        }
        return ActionResult.newResult(EnumActionResult.PASS, player.getHeldItem(hand));
    }

    @Override
    public void addInformation(ItemStack itemStack, List<String> lines) {
        final NBTTagCompound nbt = itemStack.getOrCreateSubCompound("Link.XYZ");
        final NBTTagCompound modeNBT = itemStack.getOrCreateSubCompound("LinkMode");
        final LinkingMode linkingMode = modeNBT.hasKey("Mode") ? LinkingMode.values()[modeNBT.getInteger("Mode")] : BLOCK;
        final double x = nbt.hasKey("X") ? nbt.getDouble("X") : 0;
        final double y = nbt.hasKey("Y") ? nbt.getDouble("Y") : 0;
        final double z = nbt.hasKey("Z") ? nbt.getDouble("Z") : 0;
        final int linkI = nbt.hasKey("I") ? nbt.getInteger("I") : 0;
        final int range = nbt.hasKey("Range") ? nbt.getInteger("Range") : 0;
        final int dimensionID = nbt.hasKey("DimensionID") ? nbt.getInteger("DimensionID") : 0;
        final String dimensionName = DimensionType.getById(dimensionID).getName();
        final String name = nbt.hasKey("Name") ? nbt.getString("Name") : "Null";
        lines.add(I18n.format("metaitem.linking.device.description"));
        lines.add(I18n.format("metaitem.linking.device.name", I18n.format(name)));
        lines.add(I18n.format("tj.machine.universal.linked.dimension", dimensionName, TJValues.thousandFormat.format(dimensionID)));
        lines.add(I18n.format("metaitem.linking.device.x", TJValues.thousandFormat.format(x)));
        lines.add(I18n.format("metaitem.linking.device.y", TJValues.thousandFormat.format(y)));
        lines.add(I18n.format("metaitem.linking.device.z", TJValues.thousandFormat.format(z)));
        lines.add(I18n.format("metaitem.linking.device.message.remaining", TJValues.thousandFormat.format(linkI)));
        lines.add(I18n.format("metaitem.linking.device.range", TJValues.thousandFormat.format(range)));
        lines.add(I18n.format("metaitem.linking.device.message.mode.description"));
        lines.add(I18n.format("metaitem.linking.device.message.mode", I18n.format(linkingMode.getMode())));
    }

    @Override
    public ModularUI createUI(PlayerInventoryHolder holder, EntityPlayer player) {
        final ItemStack stack = player.getHeldItem(MAIN_HAND);
        final NBTTagCompound promptNBT = stack.getOrCreateSubCompound("Prompt.XYZ");
        return ModularUI.builder(BORDERED_BACKGROUND, 176, 138)
                .widget(new NewTextFieldWidget<>(4, 14, 166, 18, true)
                        .setValidator(TJValues::validatorAny)
                        .setTextResponder((s, id) -> promptNBT.setString("name", s))
                        .setTextSupplier(() -> promptNBT.getString("name"))
                        .addHoverTooltip("metaitem.linking.device.set.name")
                        .setMaxStringLength(256)
                        .setUpdateOnTyping(true))
                .widget(new NewTextFieldWidget<>(4, 34, 166, 18, true)
                        .setValidator(TJValues::validatorAnyNumber)
                        .setTextResponder((s, id) -> promptNBT.setInteger("world", Integer.parseInt(s)))
                        .setTextSupplier(() -> String.valueOf(promptNBT.getInteger("world")))
                        .addHoverTooltip("metaitem.linking.device.set.world")
                        .setUpdateOnTyping(true)
                        .setMaxStringLength(9))
                .widget(new NewTextFieldWidget<>(4, 54, 166, 18, true)
                        .setValidator(TJValues::validatorAnyNumber)
                        .setTextResponder((s, id) -> promptNBT.setInteger("x", Integer.parseInt(s)))
                        .setTextSupplier(() -> String.valueOf(promptNBT.getInteger("x")))
                        .addHoverTooltip("metaitem.linking.device.set.x")
                        .setUpdateOnTyping(true)
                        .setMaxStringLength(9))
                .widget(new NewTextFieldWidget<>(4, 74, 166, 18, true)
                        .setValidator(TJValues::validatorAnyNumber)
                        .setTextResponder((s, id) -> promptNBT.setInteger("y", Integer.parseInt(s)))
                        .setTextSupplier(() -> String.valueOf(promptNBT.getInteger("y")))
                        .addHoverTooltip("metaitem.linking.device.set.y")
                        .setUpdateOnTyping(true)
                        .setMaxStringLength(9))
                .widget(new NewTextFieldWidget<>(4, 94, 166, 18, true)
                        .setValidator(TJValues::validatorAnyNumber)
                        .setTextResponder((s, id) -> promptNBT.setInteger("z", Integer.parseInt(s)))
                        .setTextSupplier(() -> String.valueOf(promptNBT.getInteger("z")))
                        .addHoverTooltip("metaitem.linking.device.set.z")
                        .setUpdateOnTyping(true)
                        .setMaxStringLength(9))
                .widget(new TJToggleButtonWidget(4, 114, 166, 18, TOGGLE_BUTTON_BACK, () -> false, (bool) -> {
                    if (this.inRange(stack.getOrCreateSubCompound("Link.XYZ"), promptNBT, player))
                        this.setPos(stack.getOrCreateSubCompound("Link.XYZ"), promptNBT, player);
                    player.closeScreen();
                })).label(60, 120, "metaitem.linking.device.set.position")
                .build(holder, player);
    }

    private boolean inRange(NBTTagCompound nbt, NBTTagCompound promptNBT, EntityPlayer player) {
        double x = nbt.hasKey("X") ? nbt.getDouble("X") : 0;
        double y = nbt.hasKey("Y") ? nbt.getDouble("Y") : 0;
        double z = nbt.hasKey("Z") ? nbt.getDouble("Z") : 0;
        int xDiff = (int) Math.abs(promptNBT.getInteger("x") - x);
        int yDiff = (int) Math.abs(promptNBT.getInteger("y") - y);
        int zDiff = (int) Math.abs(promptNBT.getInteger("z") - z);
        int targetRange = xDiff + yDiff + zDiff;
        int range = nbt.getInteger("Range");
        boolean inRange = range >= targetRange;
        if (!inRange)
            player.sendMessage(new TextComponentTranslation("metaitem.linking.device.message.far"));
        return inRange;
    }

    private void setPos(NBTTagCompound nbt, NBTTagCompound promptNBT, EntityPlayer player) {
        final World world = player.getEntityWorld();
        final BlockPos pos = new BlockPos(promptNBT.getInteger("x"), promptNBT.getInteger("y"), promptNBT.getInteger("z"));
        final double x = nbt.getDouble("X");
        final double y = nbt.getDouble("Y");
        final double z = nbt.getDouble("Z");
        final WorldServer getWorld = nbt.hasKey("DimensionID") ? DimensionManager.getWorld(nbt.getInteger("DimensionID")) : (WorldServer) world;
        final MetaTileEntity linkedGTTE = BlockMachine.getMetaTileEntity(getWorld, new BlockPos(x, y, z));
        final MetaTileEntity targetGTTE = BlockMachine.getMetaTileEntity(world, pos);
        if (linkedGTTE instanceof LinkPos && !MinecraftForge.EVENT_BUS.post(new MTELinkEvent(linkedGTTE, targetGTTE))) {
            final int linkI = nbt.getInteger("I");
            nbt.setInteger("I", linkI - 1);
            world.getChunk(pos);
            ((LinkPos) linkedGTTE).setPos(promptNBT.getString("name"), pos, player, player.getEntityWorld(), promptNBT.getInteger("index"));
            ((LinkPos) linkedGTTE).setLinkData(nbt);
            player.sendMessage(new TextComponentTranslation("metaitem.linking.device.message.success")
                    .appendText("\n")
                    .appendSibling(new TextComponentTranslation("metaitem.linking.device.message.remaining"))
                    .appendSibling(new TextComponentString(" " + nbt.getInteger("I"))));
        } else player.sendMessage(new TextComponentTranslation("metaitem.linking.device.message.fail"));
    }
}
