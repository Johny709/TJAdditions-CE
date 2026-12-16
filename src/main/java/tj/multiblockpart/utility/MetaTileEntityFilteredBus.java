package tj.multiblockpart.utility;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import gregicadditions.machines.multi.multiblockpart.GAMetaTileEntityMultiblockPart;
import gregtech.api.capability.IInventoryNotifiable;
import gregtech.api.capability.impl.NotifiableItemStackHandler;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.widgets.SlotWidget;
import gregtech.api.gui.widgets.WidgetGroup;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntityHolder;
import gregtech.api.metatileentity.multiblock.IMultiblockAbilityPart;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.metatileentity.multiblock.MultiblockControllerBase;
import gregtech.api.render.Textures;
import gregtech.api.util.Position;
import gregtech.common.items.MetaItems;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import tj.TJValues;
import tj.mui.TJGuiTextures;
import tj.mui.TJTextureArea;
import tj.mui.widgets.impl.*;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

public class MetaTileEntityFilteredBus extends GAMetaTileEntityMultiblockPart implements IMultiblockAbilityPart<IItemHandlerModifiable> {

    private final ItemStackHandler filterInventory;
    private final boolean isOutput;
    private boolean bypassEmptySlots;

    public MetaTileEntityFilteredBus(ResourceLocation metaTileEntityId, int tier, boolean isOutput) {
        super(metaTileEntityId, tier);
        this.isOutput = isOutput;
        this.filterInventory = new ItemStackHandler(this.getTierSlots(tier));
        // reinitialize inventory because the value "tier" and "isOutput", which is being used in creation of item handlers is not initialized yet
        // to the correct value until sub constructor is called.
        this.initializeInventory();
    }

    @Override
    public MetaTileEntity createMetaTileEntity(MetaTileEntityHolder holder) {
        return new MetaTileEntityFilteredBus(this.metaTileEntityId, this.getTier(), this.isOutput);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        super.addInformation(stack, player, tooltip, advanced);
        tooltip.add(I18n.format("tj.machine.filtered_bus.description"));
        tooltip.add(I18n.format("machine.universal.slots", TJValues.thousandFormat.format(this.getTierSlots(this.getTier()))));
        tooltip.add(I18n.format("gregtech.universal.enabled"));
    }

    @Override
    public void update() {
        super.update();
        if (!this.getWorld().isRemote && this.getOffsetTimer() % 5 == 0) {
            if (this.isOutput) {
                this.pushItemsIntoNearbyHandlers(this.getFrontFacing());
            } else this.pullItemsFromNearbyHandlers(this.getFrontFacing());
        }
    }

    @Override
    protected IItemHandlerModifiable createImportItemHandler() {
        return this.isOutput ? super.createImportItemHandler() : new NotifiableItemStackHandler(this, this.getTierSlots(this.getTier())) {
            @Override
            @Nonnull
            public ItemStack getStackInSlot(int slot) {
                final ItemStack slotStack = super.getStackInSlot(slot);
                final ItemStack filterStack = filterInventory.getStackInSlot(slot);
                return filterStack.isEmpty() || ItemHandlerHelper.canItemStacksStackRelaxed(slotStack, filterStack) ? slotStack : ItemStack.EMPTY;
            }

            @Override
            @Nonnull
            public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
                final ItemStack filterStack = filterInventory.getStackInSlot(slot);
                if ((bypassEmptySlots && filterStack.isEmpty()) || ItemHandlerHelper.canItemStacksStackRelaxed(stack, filterStack))
                    return super.insertItem(slot, stack, simulate);
                return stack;
            }
        };
    }

    @Override
    protected IItemHandlerModifiable createExportItemHandler() {
        return this.isOutput ? new NotifiableItemStackHandler(this, this.getTierSlots(this.getTier())) {
            @Override
            @Nonnull
            public ItemStack getStackInSlot(int slot) {
                final ItemStack slotStack = super.getStackInSlot(slot);
                final ItemStack filterStack = filterInventory.getStackInSlot(slot);
                return filterStack.isEmpty() || ItemHandlerHelper.canItemStacksStackRelaxed(slotStack, filterStack) ? slotStack : ItemStack.EMPTY;
            }

            @Override
            @Nonnull
            public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
                final ItemStack filterStack = filterInventory.getStackInSlot(slot);
                if ((bypassEmptySlots && filterStack.isEmpty()) || ItemHandlerHelper.canItemStacksStackRelaxed(stack, filterStack))
                    return super.insertItem(slot, stack, simulate);
                return stack;
            }
        } : super.createExportItemHandler();
    }

    @Override
    protected ModularUI createUI(EntityPlayer player) {
        final int startX = Math.max(7, 79 - (9 * (this.getTier() - 1)));
        final IItemHandlerModifiable itemHandler = this.isOutput ? this.getExportItems() : this.getImportItems();
        final ButtonPopUpWidget<?> popUpWidget = new ButtonPopUpWidget<>(0, 0, 0, 0)
                .addPopup(widgetGroup -> {
                    final WidgetGroup slotGroup = new WidgetGroup(new Position(0, 7));
                    SlotWidgetGroup slotScrollGroup = new SlotWidgetGroup(0, 7, 188, 180, 10);
                    for (int i = 0; i < itemHandler.getSlots(); i++) {
                        final SlotWidget slotWidget = new SlotWidget(itemHandler, i, startX + (18 * (i % Math.min(10, this.getTier() + 1))), 18 * (i / Math.min(10, this.getTier() + 1)))
                                .setBackgroundTexture(GuiTextures.SLOT);
                        if (this.getTier() > 9)
                            slotScrollGroup.addWidget(slotWidget);
                        else slotGroup.addWidget(slotWidget);
                    }
                    widgetGroup.addWidget(this.getTier() > 9 ? slotScrollGroup : slotGroup);
                    return false;
                }).addPopup(new TJToggleButtonWidget(172, 113 + Math.min(144, 18 * (this.getTier() - 1)), 18, 18)
                        .addBackgroundTextures(TJTextureArea.item(MetaItems.ITEM_FILTER.getStackForm()))
                        .addToggleTextures(GuiTextures.TOGGLE_BUTTON_BACK), widgetGroup -> {
                    final WidgetGroup slotGroup = new WidgetGroup(new Position(0, 7));
                    final SlotWidgetGroup slotScrollGroup = new SlotWidgetGroup(0, 7, 188, 180, 10);
                    for (int i = 0; i < this.filterInventory.getSlots(); i++) {
                        final TJPhantomItemSlotWidget slotWidget = new TJPhantomItemSlotWidget(startX + (18 * (i % Math.min(10, this.getTier() + 1))), 18 * (i / Math.min(10, this.getTier() + 1)), 18, 18, i, this.filterInventory)
                                .addBackgroundTextures(GuiTextures.SLOT, GuiTextures.FILTER_SLOT_OVERLAY);
                        if (this.getTier() > 9)
                            slotScrollGroup.addWidget(slotWidget);
                        else slotGroup.addWidget(slotWidget);
                    }
                    widgetGroup.addWidget(this.getTier() > 9 ? slotScrollGroup : slotGroup);
                    return false;
                });
        return ModularUI.builder(GuiTextures.BACKGROUND, 196, 137 + Math.min(144, 18 * (this.getTier() - 1)))
                .widget(new TJLabelWidget(7, -18, 178, 18, TJGuiTextures.MACHINE_LABEL)
                        .setItemLabel(this.getStackForm()).setLocale(this.getMetaFullName()))
                .widget(new TJToggleButtonWidget(172, 91 + Math.min(144, 18 * (this.getTier() - 1)), 18, 18, TJGuiTextures.OUTPUT_BUTTON, () -> this.bypassEmptySlots, this::setBypassEmptySlots)
                        .addHoverTooltip(false, "cover.filter.blacklist.enabled")
                        .addHoverTooltip(true, "machine.universal.toggle.bypass_empty_slots.enabled"))
                .widget(popUpWidget)
                .bindPlayerInventory(player.inventory, 55 + Math.min(144, 18 * (this.getTier() - 1)))
                .build(this.getHolder(), player);
    }

    @Override
    public MultiblockAbility<IItemHandlerModifiable> getAbility() {
        return this.isOutput ? MultiblockAbility.EXPORT_ITEMS : MultiblockAbility.IMPORT_ITEMS;
    }

    @Override
    public void registerAbilities(List<IItemHandlerModifiable> list) {
        list.add(this.isOutput ? this.getExportItems() : this.getImportItems());
    }

    @Override
    public void addToMultiBlock(MultiblockControllerBase controllerBase) {
        super.addToMultiBlock(controllerBase);
        if (this.importItems instanceof IInventoryNotifiable)
            ((IInventoryNotifiable) this.importItems).addMetaTileEntityToNotifiable(controllerBase);
        if (this.exportItems instanceof IInventoryNotifiable)
            ((IInventoryNotifiable) this.exportItems).addMetaTileEntityToNotifiable(controllerBase);
    }

    @Override
    public void removeFromMultiBlock(MultiblockControllerBase controllerBase) {
        super.removeFromMultiBlock(controllerBase);
        if (this.importItems instanceof IInventoryNotifiable)
            ((IInventoryNotifiable) this.importItems).removeMetaTileEntityFromNotifiable(controllerBase);
        if (this.exportItems instanceof IInventoryNotifiable)
            ((IInventoryNotifiable) this.exportItems).removeMetaTileEntityFromNotifiable(controllerBase);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntity(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        super.renderMetaTileEntity(renderState, translation, pipeline);
        if (this.isOutput) {
            Textures.ITEM_OUTPUT_OVERLAY.renderSided(this.getFrontFacing(), renderState, translation, pipeline);
            Textures.ITEM_HATCH_OUTPUT_OVERLAY.renderSided(this.getFrontFacing(), renderState, translation, pipeline);
            Textures.PIPE_OUT_OVERLAY.renderSided(this.getFrontFacing(), renderState, translation, pipeline);
        } else {
            Textures.ITEM_HATCH_INPUT_OVERLAY.renderSided(this.getFrontFacing(), renderState, translation, pipeline);
            Textures.PIPE_IN_OVERLAY.renderSided(this.getFrontFacing(), renderState, translation, pipeline);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setTag("filterInventory", this.filterInventory.serializeNBT());
        data.setBoolean("bypassEmpty", this.bypassEmptySlots);
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        this.filterInventory.deserializeNBT(data.getCompoundTag("filterInventory"));
        this.bypassEmptySlots = data.getBoolean("bypassEmpty");
    }

    public void setBypassEmptySlots(boolean bypassEmptySlots) {
        this.bypassEmptySlots = bypassEmptySlots;
        this.markDirty();
    }

    private int getTierSlots(int tier) {
        tier++;
        return tier * tier;
    }
}
