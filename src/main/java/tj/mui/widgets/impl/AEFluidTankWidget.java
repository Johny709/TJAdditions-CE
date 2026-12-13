package tj.mui.widgets.impl;

import appeng.api.storage.data.IAEFluidStack;
import appeng.fluids.util.AEFluidInventory;
import appeng.fluids.util.AEFluidStack;
import gregtech.api.gui.IRenderContext;
import gregtech.api.gui.igredient.IIngredientSlot;
import gregtech.api.gui.resources.TextureArea;
import gregtech.api.util.*;
import gregtech.common.ConfigHolder;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fluids.*;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import tj.TJ;
import tj.mui.TJGuiUtils;
import tj.mui.widgets.TJWidget;
import tj.util.TJItemUtils;
import tj.util.references.IntegerReference;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

public class AEFluidTankWidget extends TJWidget<AEFluidTankWidget> implements IIngredientSlot {

    private final AEFluidInventory fluidTank;
    private final int slotIndex;
    private IntConsumer onContentsChanged;
    private IAEFluidStack iaeFluidStack;
    private int capacity;
    private int amount;

    public AEFluidTankWidget(AEFluidInventory fluidTank, int slotIndex, int x, int y, int width, int height) {
        super(new Position(x, y), new Size(width, height));
        this.fluidTank = fluidTank;
        this.slotIndex = slotIndex;
    }

    public AEFluidTankWidget onContentsChanged(IntConsumer onContentsChanged) {
        this.onContentsChanged = onContentsChanged;
        return this;
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void getTooltips(int mouseX, int mouseY, IntegerReference index, Int2ObjectMap<String> tooltips) {
        super.getTooltips(mouseX, mouseY, index, tooltips);
        if (this.amount > 0 && this.iaeFluidStack != null) {
            tooltips.put(index.getAndIncrement(1), this.iaeFluidStack.getFluidStack().getLocalizedName());
            // Add chemical formula tooltip
            final String formula = FluidTooltipUtil.getFluidTooltip(this.iaeFluidStack.getFluidStack());
            tooltips.put(index.getAndIncrement(1), formula == null || formula.isEmpty() ? "" : "§7" + formula);
        }
        tooltips.put(index.getAndIncrement(1), I18n.format("gregtech.fluid.amount", this.amount, this.capacity));
        tooltips.put(index.getAndIncrement(1), ""); //add empty line to separate things
        tooltips.put(index.getAndIncrement(1), I18n.format(ConfigHolder.newTankFilling ? "gregtech.fluid.click_to_fill.new" : "gregtech.fluid.click_to_fill"));
        tooltips.put(index.getAndIncrement(1), I18n.format(ConfigHolder.newTankFilling ? "gregtech.fluid.click_to_fill.shift.new" : "gregtech.fluid.click_to_fill.shift"));
        tooltips.put(index.getAndIncrement(1), ""); //add empty line to separate things
        tooltips.put(index.getAndIncrement(1), I18n.format(ConfigHolder.newTankFilling ? "gregtech.fluid.click_to_empty.new" : "gregtech.fluid.click_to_empty"));
        tooltips.put(index.getAndIncrement(1), I18n.format(ConfigHolder.newTankFilling ? "gregtech.fluid.click_to_empty.shift.new" : "gregtech.fluid.click_to_empty.shift"));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInBackground(int mouseX, int mouseY, IRenderContext context) {
        super.drawInBackground(mouseX, mouseY, context);
        final Size size = this.getSize();
        final Position pos = this.getPosition();
        if (this.amount > 0 && this.iaeFluidStack != null)
            TJGuiUtils.drawFluidStack(pos.x, pos.y, this.iaeFluidStack.getFluidStack(), this.amount);
        if (this.isMouseOverElement(mouseX, mouseY))
            drawSelectionOverlay(pos.x + 1, pos.y + 1, size.width - 2, size.height - 2);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (!this.isActive || !this.isMouseOverElement(mouseX, mouseY))
            return false;
        final ItemStack itemStack = this.gui.entityPlayer.inventory.getItemStack();
        final IFluidHandlerItem fluidHandlerItem = itemStack.getCapability(CapabilityFluidHandler.FLUID_HANDLER_ITEM_CAPABILITY, null);
        if (fluidHandlerItem == null)
            return false;
        this.playButtonClickSound();
        final boolean shiftClick = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
        if (button == 0 || button == 1) { // Left-Click and Right-Click
            this.writeClientAction(1, buffer -> {
                buffer.writeItemStack(itemStack);
                buffer.writeBoolean(shiftClick);
                buffer.writeBoolean(ConfigHolder.newTankFilling);
                buffer.writeInt(button == 0 ? 1 : 2);
            });
        }
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void readUpdateInfo(int id, PacketBuffer buffer) {
        super.readUpdateInfo(id, buffer);
        try {
            switch (id) {
                case 1: this.gui.entityPlayer.inventory.setItemStack(buffer.readItemStack());
                    break;
                case 2: this.iaeFluidStack = AEFluidStack.fromPacket(buffer);
                    break;
                case 3: this.capacity = buffer.readInt();
                    break;
                case 4: this.iaeFluidStack = null;
                    break;
                case 5: this.amount = buffer.readInt();
            }
        } catch (IOException e) {
            TJ.logger.info(e.getMessage());
        }
    }

    @Override
    public void handleClientAction(int id, PacketBuffer buffer) {
        super.handleClientAction(id, buffer);
        try {
            if (id != 1) return;
            ItemStack itemStack = buffer.readItemStack();
            final int size = buffer.readBoolean() ? itemStack.getCount() : 1;
            final boolean advanced = buffer.readBoolean();
            int type = buffer.readInt();
            if (!this.isActive) return;
            final int tankCapacity = this.fluidTank.getTankProperties()[0].getCapacity();
            final IFluidHandlerItem fluidHandlerItem = itemStack.getCapability(CapabilityFluidHandler.FLUID_HANDLER_ITEM_CAPABILITY, null);
            if (fluidHandlerItem == null) return;
            if (!advanced && this.getFluidAmount(this.slotIndex) > 0)
                type = 2;
            if (type == 1) {
                for (int i = 0; i < size; i++) {
                    final FluidStack fluidContained = FluidUtil.getFluidContained(itemStack);
                    if (fluidContained == null) return;
                    final int toDrain = (int) Math.min(fluidContained.amount, tankCapacity - this.getFluidAmount(this.slotIndex));
                    final FluidStack bucketFluid = this.getFluidStack(this.slotIndex);
                    final FluidActionResult fluidActionResult = FluidUtil.tryEmptyContainer(itemStack, new FluidTank(bucketFluid, tankCapacity), toDrain, this.gui.entityPlayer, false);
                    if (fluidActionResult == FluidActionResult.FAILURE) break;
                    if (itemStack.getCount() > (advanced ? 1 : 0)) {
                        if (!TJItemUtils.insertInMainInventory(this.gui.entityPlayer.inventory, fluidActionResult.getResult()).isEmpty()) break;
                        itemStack.shrink(1);
                    } else itemStack = fluidActionResult.getResult();
                    FluidUtil.tryEmptyContainer(itemStack, new FluidTank(bucketFluid, tankCapacity), toDrain, this.gui.entityPlayer, true);
                    FluidStack fluidStack = this.getFluidStack(this.slotIndex);
                    if (fluidStack == null) {
                        fluidStack = new FluidStack(fluidContained.getFluid(), toDrain);
                    } else fluidStack.amount += toDrain;
                    this.iaeFluidStack = AEFluidStack.fromFluidStack(fluidStack);
                    this.fluidTank.setFluidInSlot(this.slotIndex, this.iaeFluidStack.copy());
                }
            } else if (type == 2) {
                this.iaeFluidStack = this.fluidTank.getFluidInSlot(this.slotIndex);
                if (this.iaeFluidStack == null) return;
                for (int i = 0; i < size; i++) {
                    final FluidStack fluidContained = FluidUtil.getFluidContained(itemStack);
                    final int bucketCapacity = fluidHandlerItem.getTankProperties()[0].getCapacity();
                    final int toFill = (int) Math.min(this.getFluidAmount(this.slotIndex), bucketCapacity - (fluidContained != null ? fluidContained.amount : 0));
                    final FluidStack tankFluid = this.getFluidStack(this.slotIndex);
                    final IFluidHandler tank = new FluidTank(tankFluid, tankCapacity);
                    final FluidActionResult fluidActionResult = FluidUtil.tryFillContainer(itemStack, tank, toFill, this.gui.entityPlayer, false);
                    if (fluidActionResult == FluidActionResult.FAILURE) break;
                    if (itemStack.getCount() > (advanced ? 1 : 0)) {
                        if (!TJItemUtils.insertInMainInventory(this.gui.entityPlayer.inventory, fluidActionResult.getResult()).isEmpty()) break;
                        itemStack.shrink(1);
                    } else itemStack = fluidActionResult.getResult();
                    FluidUtil.tryFillContainer(itemStack, tank, toFill, this.gui.entityPlayer, true);
                    if (tank.getTankProperties()[0].getContents() == null || (this.iaeFluidStack.getStackSize() - toFill) < 1) {
                        this.iaeFluidStack = null;
                    } else this.iaeFluidStack.setStackSize(this.iaeFluidStack.getStackSize() - toFill);
                    this.fluidTank.setFluidInSlot(this.slotIndex, this.iaeFluidStack != null ? this.iaeFluidStack.copy() : null);
                }
            }
            this.gui.entityPlayer.inventory.setItemStack(itemStack);
            this.writeUpdateInfo(1, buffer1 -> buffer1.writeItemStack(this.gui.entityPlayer.inventory.getItemStack()));
            if (this.onContentsChanged != null)
                this.onContentsChanged.accept(this.slotIndex);
        } catch (IOException e) {
            TJ.logger.info(e.getMessage());
        }
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        final IAEFluidStack iaeFluidStack = this.fluidTank.getFluidInSlot(this.slotIndex);
        if (iaeFluidStack != null) {
            if (iaeFluidStack != this.iaeFluidStack) {
                this.iaeFluidStack = iaeFluidStack;
                this.writeUpdateInfo(2, buffer -> {
                    try {
                        this.iaeFluidStack.writeToPacket(buffer);
                    } catch (IOException e) {
                        TJ.logger.info(e.getMessage());
                    }
                });
            }
        } else if (this.iaeFluidStack != null) {
            this.iaeFluidStack = null;
            this.writeUpdateInfo(4, buffer -> {});
        }
        final int amount = (int) (iaeFluidStack != null ? iaeFluidStack.getStackSize() : 0);
        if (amount != this.amount) {
            this.amount = amount;
            this.writeUpdateInfo(5, buffer -> buffer.writeInt(this.amount));
        }
        final int capacity = this.fluidTank.getTankProperties()[0].getCapacity();
        if (capacity != this.capacity) {
            this.capacity = capacity;
            this.writeUpdateInfo(3, buffer -> buffer.writeInt(this.capacity));
        }
    }

    private FluidStack getFluidStack(int slotIndex) {
        final IAEFluidStack iaeFluidStack = this.fluidTank.getFluidInSlot(slotIndex);
        return iaeFluidStack != null ? iaeFluidStack.getFluidStack() : null;
    }

    private long getFluidAmount(int slotIndex) {
        final IAEFluidStack iaeFluidStack = this.fluidTank.getFluidInSlot(slotIndex);
        return iaeFluidStack != null ? iaeFluidStack.getStackSize() : 0;
    }

    @Override
    public Object getIngredientOverMouse(int mouseX, int mouseY) {
        return !this.isMouseOverElement(mouseX, mouseY) ? null : this.iaeFluidStack != null ? this.iaeFluidStack.getFluidStack() : null;
    }
}
