package tj.mui.widgets.impl;

import gregtech.api.gui.IRenderContext;
import gregtech.api.gui.igredient.IGhostIngredientTarget;
import gregtech.api.gui.igredient.IIngredientSlot;
import gregtech.api.util.Position;
import gregtech.api.util.Size;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import mezz.jei.api.gui.IGhostIngredientHandler;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandler;
import tj.TJ;
import tj.mui.TJGuiUtils;
import tj.mui.widgets.TJWidget;
import tj.util.references.IntegerReference;

import javax.annotation.Nonnull;
import java.awt.*;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class TJPhantomItemSlotWidget extends TJWidget<TJPhantomItemSlotWidget> implements IGhostIngredientTarget, IIngredientSlot {

    private final Consumer<ItemStack> onExtracted;
    private final Consumer<ItemStack> onItemUpdate;
    private final IItemHandler itemHandler;
    private final int slotIndex;
    private Predicate<ItemStack> putItemsPredicate;
    private Predicate<ItemStack> takeItemsPredicate;
    private boolean specialExtractingMode;

    @Nonnull
    private ItemStack itemStack = ItemStack.EMPTY;

    public TJPhantomItemSlotWidget(int x, int y, int width, int height, int slotIndex, IItemHandler itemHandler) {
        this(x, y, width, height, slotIndex, itemHandler, null, null);
    }

    public TJPhantomItemSlotWidget(int x, int y, int width, int height, int slotIndex, IItemHandler itemHandler, Consumer<ItemStack> onItemUpdate) {
        this(x, y, width, height, slotIndex, itemHandler, onItemUpdate, null);
    }

    public TJPhantomItemSlotWidget(int x, int y, int width, int height, int slotIndex, IItemHandler itemHandler, Consumer<ItemStack> onItemUpdate, Consumer<ItemStack> onExtracted) {
        super(new Position(x, y), new Size(width, height));
        this.slotIndex = slotIndex;
        this.itemHandler = itemHandler;
        this.onItemUpdate = onItemUpdate;
        this.onExtracted = onExtracted;
    }

    /**
     * Extracts {@link Integer#MIN_VALUE} of item from item tank handler. Use this for special item tank handler behaviours.
     */
    public TJPhantomItemSlotWidget setSpecialExtractingMode(boolean specialExtractingMode) {
        this.specialExtractingMode = specialExtractingMode;
        return this;
    }

    /**
     * Set condition for item to be placed into slot either by dragging from JEI or placing item held by mouse into slot.
     * Will always be true if supplier not set or null.
     */
    public TJPhantomItemSlotWidget setPutItemsPredicate(Predicate<ItemStack> putItemsPredicate) {
        this.putItemsPredicate = putItemsPredicate;
        return this;
    }

    /**
     * Set condition for item to be removed from slot. Will always be true if supplier not set or null.
     */
    public TJPhantomItemSlotWidget setTakeItemsPredicate(Predicate<ItemStack> takeItemsPredicate) {
        this.takeItemsPredicate = takeItemsPredicate;
        return this;
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void getTooltips(int mouseX, int mouseY, IntegerReference index, Int2ObjectMap<String> tooltips) {
        super.getTooltips(mouseX, mouseY, index, tooltips);
        if (!this.itemStack.isEmpty()) {
            final List<String> tooltipList = getItemToolTip(this.itemStack);
            for (String tooltip : tooltipList)
                tooltips.put(index.getAndIncrement(1), tooltip);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInBackground(int mouseX, int mouseY, IRenderContext context) {
        super.drawInBackground(mouseX, mouseY, context);
        final Size size = this.getSize();
        final Position pos = this.getPosition();
        if (!this.itemStack.isEmpty())
            TJGuiUtils.drawItemStack(pos.x, pos.y, this.itemStack, this.itemStack.getCount(), size.width, size.height);
        if (this.isMouseOverElement(mouseX, mouseY))
            drawSelectionOverlay(pos.x + 1, pos.y + 1, size.width - 2, size.height - 2);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (this.isMouseOverElement(mouseX, mouseY)) {
            if (button == 1) { // Right-Click
                this.writeClientAction(2, buffer -> {});
                this.itemStack = ItemStack.EMPTY;
                return true;
            } else if (button == 0) { // Left-Click
                final ItemStack stack = this.gui.entityPlayer.inventory.getItemStack();
                if (!stack.isEmpty())
                    this.writeClientAction(1, buffer -> buffer.writeItemStack(stack));
                return true;
            }
        }
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void readUpdateInfo(int id, PacketBuffer buffer) {
        super.readUpdateInfo(id, buffer);
        if (id == 1) {
            try {
                this.itemStack = buffer.readItemStack();
            } catch (IOException e) {
                TJ.logger.info(e.getMessage());
            }
        }
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        final ItemStack stack = this.itemHandler.getStackInSlot(this.slotIndex);
        if (!stack.isEmpty()) {
            this.itemStack = stack;
            this.writeUpdateInfo(1, buffer -> buffer.writeItemStack(this.itemStack));
        }
    }

    @Override
    public void handleClientAction(int id, PacketBuffer buffer) {
        super.handleClientAction(id, buffer);
        if (id == 1) {
            try {
                final ItemStack itemStack = buffer.readItemStack();
                if (this.putItemsPredicate == null || this.putItemsPredicate.test(itemStack)) {
                    this.itemStack = itemStack;
                    this.itemHandler.extractItem(this.slotIndex, this.specialExtractingMode ? Integer.MIN_VALUE : Integer.MAX_VALUE, false);
                    this.itemHandler.insertItem(this.slotIndex, this.itemStack, false);
                    if (this.onItemUpdate != null)
                        this.onItemUpdate.accept(this.itemStack);
                } else this.writeUpdateInfo(1, buffer1 -> buffer1.writeItemStack(this.itemStack));
            } catch (IOException e) {
                TJ.logger.info(e.getMessage());
            }
        } else if (id == 2) {
            final ItemStack extracted = this.itemHandler.extractItem(this.slotIndex, this.specialExtractingMode ? Integer.MIN_VALUE : Integer.MAX_VALUE, true);
            if (this.takeItemsPredicate == null || this.takeItemsPredicate.test(extracted)) {
                this.itemStack = ItemStack.EMPTY;
                final ItemStack itemStack = this.itemHandler.extractItem(this.slotIndex, this.specialExtractingMode ? Integer.MIN_VALUE : Integer.MAX_VALUE, false);
                if (this.onItemUpdate != null)
                    this.onItemUpdate.accept(this.itemStack);
                if (this.onExtracted != null)
                    this.onExtracted.accept(itemStack);
            } else this.writeUpdateInfo(1, buffer1 -> buffer1.writeItemStack(extracted));
        }
    }

    @Override
    public List<IGhostIngredientHandler.Target<?>> getPhantomTargets(Object o) {
        return !(o instanceof ItemStack) ? Collections.emptyList() : Collections.singletonList(new IGhostIngredientHandler.Target<Object>() {

            @Nonnull
            @Override
            public Rectangle getArea() {
                return toRectangleBox();
            }

            @Override
            public void accept(@Nonnull Object o) {
                if (o instanceof ItemStack) {
                    itemStack = ((ItemStack) o).copy();
                    writeClientAction(1, buffer -> buffer.writeItemStack(itemStack));
                }
            }
        });
    }

    @Override
    public Object getIngredientOverMouse(int mouseX, int mouseY) {
        return this.isMouseOverElement(mouseX, mouseY) ? this.itemStack : null;
    }
}
