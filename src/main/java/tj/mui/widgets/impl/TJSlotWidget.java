package tj.mui.widgets.impl;

import gregtech.api.gui.INativeWidget;
import gregtech.api.gui.IRenderContext;
import gregtech.api.gui.igredient.IIngredientSlot;
import gregtech.api.gui.resources.TextureArea;
import gregtech.api.util.Position;
import gregtech.api.util.Size;
import it.unimi.dsi.fastutil.ints.Int2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.lwjgl.input.Keyboard;
import tj.TJ;
import tj.mui.TJGuiUtils;
import tj.mui.TextureAreaWrapper;
import tj.mui.widgets.ISlotGroup;
import tj.mui.widgets.ISlotHandler;
import tj.mui.widgets.TJWidget;
import tj.util.TJItemUtils;
import tj.util.TooltipHelper;
import tj.util.references.IntegerReference;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class TJSlotWidget<R extends TJSlotWidget<R>> extends TJWidget<R> implements ISlotHandler, IIngredientSlot, INativeWidget {

    private final IItemHandler itemHandler;
    private final TJSlotItemHandler slotItemHandler;
    private final Int2ObjectMap<Int2ObjectMap<String>> activeTooltips = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectMap<Int2ObjectMap<TextureArea>> activeTextures = new Int2ObjectOpenHashMap<>();
    protected SlotLocationInfo slotLocationInfo = new SlotLocationInfo(false, false);
    private Supplier<IItemHandler> itemHandlerSupplier;
    protected Predicate<ItemStack> takeItemsPredicate;
    protected Predicate<ItemStack> putItemsPredicate;
    protected ISlotGroup slotGroup;
    protected NBTTagCompound compound;
    protected boolean simulating;
    protected int slotIndex;
    protected int itemCount;

    @Nonnull
    protected ItemStack itemStack = ItemStack.EMPTY;

    @SideOnly(Side.CLIENT)
    private int simulatedAmount;

    @SideOnly(Side.CLIENT)
    private boolean slotModified;

    public TJSlotWidget(IItemHandler itemHandler, int slotIndex, int x, int y) {
        this(itemHandler, slotIndex, x, y, 18, 18);
    }

    public TJSlotWidget(IItemHandler itemHandler, int slotIndex, int x, int y, int width, int height) {
        super(new Position(x, y), new Size(width, height));
        this.itemHandler = itemHandler;
        this.slotIndex = slotIndex;
        this.slotItemHandler = new TJSlotItemHandler(this.itemHandler, slotIndex, x, y);
        this.activeTooltips.put(0, new Int2ObjectAVLTreeMap<>());
        this.activeTooltips.put(1, new Int2ObjectAVLTreeMap<>());
        this.activeTextures.put(0, new Int2ObjectAVLTreeMap<>());
        this.activeTextures.put(1, new Int2ObjectAVLTreeMap<>());
    }

    public TJSlotWidget(Supplier<IItemHandler> itemHandlerSupplier, int slotIndex, int x, int y) {
        this(itemHandlerSupplier, slotIndex, x, y, 18, 18);
    }

    public TJSlotWidget(Supplier<IItemHandler> itemHandlerSupplier, int slotIndex, int x, int y, int width, int height) {
        super(new Position(x, y), new Size(width, height));
        this.itemHandler = itemHandlerSupplier.get();
        this.slotIndex = slotIndex;
        this.slotItemHandler = new TJSlotItemHandler(itemHandlerSupplier, slotIndex, x, y);
        this.itemHandlerSupplier = itemHandlerSupplier;
        this.activeTooltips.put(0, new Int2ObjectAVLTreeMap<>());
        this.activeTooltips.put(1, new Int2ObjectAVLTreeMap<>());
        this.activeTextures.put(0, new Int2ObjectAVLTreeMap<>());
        this.activeTextures.put(1, new Int2ObjectAVLTreeMap<>());
    }

    public R setSlotGroup(ISlotGroup slotGroup) {
        this.slotGroup = slotGroup;
        return this.thisWidget();
    }

    public R setTakeItemsPredicate(Predicate<ItemStack> takeItemsPredicate) {
        this.takeItemsPredicate = takeItemsPredicate;
        return this.thisWidget();
    }

    public R setPutItemsPredicate(Predicate<ItemStack> putItemsPredicate) {
        this.putItemsPredicate = putItemsPredicate;
        return this.thisWidget();
    }

    /**
     * Add textures to render in background. Last texture passed in will be rendered on top of all the others.
     * The order of calling these methods matters and determines the order the textures are rendered.
     * @param active if set to true, then these textures will only be displayed if the slot is active.
     *               if set to false, then these textures will only be displayed if the slot is not active.
     * @param textureAreas textures to display in background.
     */
    public R addBackgroundTextures(boolean active, TextureArea... textureAreas) {
        final Int2ObjectMap<TextureArea> backgroundTextures = this.activeTextures.get(active ? 1 : 0);
        for (TextureArea textureArea : textureAreas) {
            backgroundTextures.put(this.backgroundIndex++,
                    new TextureAreaWrapper(textureArea.imageLocation, textureArea.offsetX, textureArea.offsetY, textureArea.imageWidth, textureArea.imageHeight) {
                @Override
                public void draw(int x, int y, int width, int height, int mouseX, int mouseY) {
                   textureArea.draw(x, y, width, height);
                }
            });
        }
        return this.thisWidget();
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     * @param active if set to true, then this text will only be displayed if slot is active.
     *               if set to false, then this text will only be displayed if slot is inactive.
     */
    public R addHoverTooltip(boolean active, String lang) {
        return this.addHoverTooltip(active, lang, new Object[0]);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     * @param active if set to true, then this text will only be displayed if slot is active.
     *               if set to false, then this text will only be displayed if slot is inactive.
     */
    public R addHoverTooltip(boolean active, String lang, Object... args) {
        return this.addHoverTooltip(active, TextFormatting.WHITE, lang, args);
    }

    /**
     * Show components when mouse is hovered over this widget.
     * The order of calling these methods matters and determines the order the tooltips are displayed.
     * @param active if set to true, then this text will only be displayed if slot is active.
     *               if set to false, then this text will only be displayed if slot is inactive.
     */
    public R addHoverTooltip(boolean active, TextFormatting textFormatting, String lang, Object... args) {
        if (isClientSide())
            lang = textFormatting.toString() + I18n.format(lang, args);
        for (String text : lang.split("\\\\n"))
            this.activeTooltips.get(active ? 1 : 0).put(this.tooltipIndex++, text);
        return this.thisWidget();
    }

    public R setSlotLocationInfo(boolean isPlayerInventory, boolean isHotbarSlot) {
        this.slotLocationInfo = new SlotLocationInfo(isPlayerInventory, isHotbarSlot);
        return this.thisWidget();
    }

    @Override
    public void initWidget() {
        super.initWidget();
        this.slotItemHandler.xPos = this.getPosition().getX() + 1;
        this.slotItemHandler.yPos = this.getPosition().getY() + 1;
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void getTooltips(int mouseX, int mouseY, IntegerReference index, Int2ObjectMap<String> tooltips) {
        super.getTooltips(mouseX, mouseY, index, tooltips);
        tooltips.putAll(this.activeTooltips.get(this.isActive ? 1 : 0));
        if (!this.itemStack.isEmpty() && this.getItemHandler() != null) {
            final List<String> tooltipsList = new ArrayList<>(getItemToolTip(this.itemStack));
            tooltipsList.add(TextFormatting.GRAY + I18n.format("gregtech.item_list.item_stored", this.itemCount));
            if (this.showShiftTooltips()) {
                TooltipHelper.shiftText(tooltipsList, tip -> {
                    tip.add(I18n.format("tj.machine.universal.slot.description"));
                    tip.add(""); // add empty line
                    tip.add(I18n.format("tj.machine.universal.slot.left_click"));
                    tip.add(""); // add empty line
                    tip.add(I18n.format("tj.machine.universal.slot.left_click_empty"));
                    tip.add(""); // add empty line
                    tip.add(I18n.format("tj.machine.universal.slot.shift_left_click"));
                    tip.add(""); // add empty line
                    tip.add(I18n.format("tj.machine.universal.slot.right_click"));
                    tip.add(""); // add empty line
                    tip.add(I18n.format("tj.machine.universal.slot.middle_click"));
                });
            }
            for (String tooltip : tooltipsList)
                tooltips.put(index.getAndIncrement(1), tooltip);
        }
    }

    @SideOnly(Side.CLIENT)
    protected boolean showShiftTooltips() {
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInBackground(int mouseX, int mouseY, IRenderContext context) {
        super.drawInBackground(mouseX, mouseY, context);
        this.drawItemSlot(mouseX, mouseY);
    }

    @SideOnly(Side.CLIENT)
    protected void drawItemSlot(int mouseX, int mouseY) {
        final Size size = this.getSize();
        final Position pos = this.getPosition();
        if (this.isActive) {
            if (!this.itemStack.isEmpty() || this.simulating) {
                TJGuiUtils.drawItemStack(pos.x, pos.y,
                        this.simulating ? this.getItemHandler().getStackInSlot(this.slotIndex) : this.itemStack,
                        this.simulating ? this.getItemHandler().getStackInSlot(this.slotIndex).getCount() : this.itemCount,
                        size.width, size.height);
            }
            if (this.simulating || this.isMouseOverElement(mouseX, mouseY))
                drawSelectionOverlay(pos.x + 1, pos.y + 1, size.width - 2, size.height - 2);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void getBackgroundTextures(int mouseX, int mouseY, IntegerReference index, Int2ObjectMap<TextureArea> textures) {
        super.getBackgroundTextures(mouseX, mouseY, index, textures);
        textures.putAll(this.activeTextures.get(this.isActive ? 1 : 0));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (!this.isActive)
            return false;
        if (this.isMouseOverElement(mouseX, mouseY)) {
            this.slotModified = true;
            if (this.slotGroup == null || this.slotGroup.getTimer() < 1) {
                final boolean isCtrlKeyPressed = Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
                final boolean isShiftKeyPressed = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
                this.writeClientAction(1, buffer -> {
                    buffer.writeBoolean(isCtrlKeyPressed);
                    buffer.writeBoolean(isShiftKeyPressed);
                    buffer.writeInt(button);
                });
            } else {
                this.writeClientAction(3, buffer -> buffer.writeInt(64 - this.gui.entityPlayer.inventory.getItemStack().getCount()));
                return false;
            }
            if (button == 0 && this.slotGroup != null && !this.gui.entityPlayer.inventory.getItemStack().isEmpty())
                this.slotGroup.addSlotToDrag(this, () -> {
                    this.simulating = true;
                    this.writeClientAction(4, buffer -> buffer.writeBoolean(this.simulating));
                });
            return true;
        }
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseDragged(int mouseX, int mouseY, int button, long timeDragged) {
        if (this.isActive && this.isMouseOverElement(mouseX, mouseY)) {
            if (!this.slotModified) {
                this.slotModified = true;
                if (!this.gui.entityPlayer.inventory.getItemStack().isEmpty() || (this.slotGroup != null && this.slotGroup.isDragging())) {
                    if (button == 0 && this.slotGroup != null) {
                        this.slotGroup.addSlotToDrag(this, () -> {
                            this.simulating = true;
                            this.writeClientAction(4, buffer -> buffer.writeBoolean(this.simulating));
                        });
                    }
                    if (button == 1)
                        this.writeClientAction(2, buffer -> buffer.writeInt(button));
                } else if (button == 0) {
                    this.writeClientAction(1, buffer -> {
                        buffer.writeBoolean(false);
                        buffer.writeBoolean(true);
                        buffer.writeInt(button);
                    });
                }
            }
        } else this.slotModified = false;
        return false;
    }

    @Override
    public ItemStack insert(ItemStack stack, boolean simulate) {
        if (this.getItemHandler() == null || this.getItemHandler().getSlots() <= this.slotIndex)
            return stack;
        return this.getItemHandler().insertItem(this.slotIndex, stack, simulate);
    }

    @Override
    public ItemStack extract(int amount, ItemStack stack, boolean simulate) {
        if (this.getItemHandler() == null || this.getItemHandler().getSlots() <= this.slotIndex)
            return ItemStack.EMPTY;
        return this.getItemHandler().extractItem(this.slotIndex, amount, simulate);
    }

    private void insertAmount(ItemStack stack, int amount) {
        final ItemStack oneStack = stack.copy();
        oneStack.setCount(amount);
        stack.shrink(amount - this.insert(oneStack, false).getCount());
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (this.getItemHandler() == null || this.simulating) return;
        final ItemStack itemStack = this.getItemHandler().getStackInSlot(this.slotIndex);
        if (!itemStack.isItemEqual(this.itemStack)) {
            this.itemStack = itemStack;
            this.writeUpdateInfo(1, buffer -> buffer.writeItemStack(this.itemStack));
        }
        final int itemCount = itemStack.getCount();
        if (this.itemCount != itemCount) {
            this.itemCount = itemCount;
            this.writeUpdateInfo(4, buffer -> buffer.writeInt(this.itemCount));
        }
        if (itemStack.getTagCompound() != null && !itemStack.getTagCompound().equals(this.compound)) {
            this.compound = itemStack.getTagCompound();
            this.itemStack.setTagCompound(this.compound);
            this.writeUpdateInfo(5, buffer -> buffer.writeCompoundTag(this.compound));
        }
        if (itemStack.getTagCompound() == null && this.compound != null) {
            this.compound = null;
            this.itemStack.setTagCompound(null);
            this.writeUpdateInfo(6, buffer -> {});
        }
    }

    @Override
    public void handleClientAction(int id, PacketBuffer buffer) {
        super.handleClientAction(id, buffer);
        final EntityPlayer player = this.gui.entityPlayer;
        final ItemStack handStack = player.inventory.getItemStack();
        ItemStack newStack = handStack;
        switch (id) {
            case 1:
                final boolean isCtrlKeyPressed = buffer.readBoolean();
                final boolean isShiftKeyPressed = buffer.readBoolean();
                final int button = buffer.readInt();
                if (!this.isActive) break;
                if (button == 0) {
                    if (handStack.isEmpty()) {
                        if (this.getItemHandler() != null) {
                            final int amount = isCtrlKeyPressed ? Integer.MAX_VALUE : 64;
                            if (this.takeItemsPredicate != null &&
                                    !this.takeItemsPredicate.test(this.getItemHandler().extractItem(this.slotIndex, amount, true))) return;
                            newStack = this.getItemHandler().extractItem(this.slotIndex, amount, false);
                            if (this.slotGroup != null) {
                                if (isShiftKeyPressed) {
                                    if (this.slotGroup.getItemStackTransfer() != null)
                                        newStack = this.slotGroup.getItemStackTransfer().apply(newStack);
                                } else this.writeUpdateInfo(3, buffer1 -> buffer1.writeInt(5));
                            }
                            if (isShiftKeyPressed)
                                newStack = TJItemUtils.insertInMainInventory(player.inventory, newStack);
                        } else break;
                    } else if (this.slotGroup == null && (this.putItemsPredicate == null || this.putItemsPredicate.test(handStack))) {
                        // if this slot was not added to a slot group then let this slot handle the stack insertion
                        newStack = TJItemUtils.insertOrSwap(this.getItemHandler(), this.slotIndex, handStack);
                    } else break;
                } else if (button == 1) {
                    if (handStack.isEmpty()) {
                        if (this.getItemHandler() != null) {
                            final ItemStack stack = this.getItemHandler().getStackInSlot(this.slotIndex);
                            if (this.takeItemsPredicate == null || this.takeItemsPredicate.test(stack))
                                newStack = this.getItemHandler().extractItem(this.slotIndex, Math.max(1, stack.getCount() / 2), false);
                        } else break;
                    } else {
                        if (this.putItemsPredicate == null || this.putItemsPredicate.test(handStack)) {
                            this.insertAmount(handStack, 1);
                        } else break;
                    }
                } else if (button == 2) {
                    if (this.getItemHandler() != null && handStack.isEmpty() && player.isCreative()) {
                        newStack = this.getItemHandler().getStackInSlot(this.slotIndex).copy();
                        newStack.setCount(64);
                    }
                }
                break;
            case 2:
                final int button1 = buffer.readInt();
                if (this.isActive && button1 == 1)
                    this.insertAmount(newStack, 1);
                break;
            case 3:
                final int amount = buffer.readInt();
                if (this.isActive && this.getItemHandler() != null)
                    newStack = TJItemUtils.extractFromItemHandler(this.getItemHandler(), newStack, amount, false);
                break;
            case 4:
                if (this.isActive)
                    this.simulating = buffer.readBoolean();
                return;
        }
        final ItemStack finalStack = newStack;
        player.inventory.setItemStack(finalStack);
        this.writeUpdateInfo(2, buffer1 -> buffer1.writeItemStack(finalStack));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void readUpdateInfo(int id, PacketBuffer buffer) {
        super.readUpdateInfo(id, buffer);
        try {
            switch (id) {
                case 1:
                    this.itemStack = buffer.readItemStack();
                    this.itemStack.setCount(1);
                    break;
                case 2:
                    this.gui.entityPlayer.inventory.setItemStack(buffer.readItemStack());
                    break;
                case 3:
                    if (this.slotGroup != null)
                        this.slotGroup.setTimer(buffer.readInt());
                    break;
                case 4:
                    this.itemCount = buffer.readInt();
                    break;
                case 5:
                    this.compound = buffer.readCompoundTag();
                    this.itemStack.setTagCompound(this.compound);
                    break;
                case 6:
                    this.compound = null;
                    this.itemStack.setTagCompound(null);
            }
        } catch (IOException e) {
            TJ.logger.info(e);
        }
    }

    @Override
    public int index() {
        return this.slotIndex;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void onRemove() {
        this.simulatedAmount = 0;
        this.simulating = false;
        this.writeClientAction(4, buffer -> buffer.writeBoolean(this.simulating));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void setSimulatedAmount(int amount) {
        this.simulatedAmount = amount;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getSimulatedAmount() {
        return this.simulatedAmount;
    }

    @Override
    public Object getIngredientOverMouse(int mouseX, int mouseY) {
        if (!this.isMouseOverElement(mouseX, mouseY))
            return null;
        return this.itemStack.isEmpty() ? null : this.itemStack;
    }

    @Override
    public void setEnabled(boolean b) {}

    public void forceUpdate() {
        this.itemStack = ItemStack.EMPTY;
        this.itemCount = 0;
        this.compound = null;
    }

    @Override
    public SlotLocationInfo getSlotLocationInfo() {
        return this.slotLocationInfo;
    }

    @Override
    public boolean canMergeSlot(ItemStack itemStack) {
        return this.isActive;
    }

    @Override
    public ItemStack slotClick(int i, ClickType clickType, EntityPlayer entityPlayer) {
        return ItemStack.EMPTY;
    }

    @Override
    public Slot getHandle() {
        return this.slotItemHandler;
    }

    protected IItemHandler getItemHandler() {
        return this.itemHandlerSupplier != null ? this.itemHandlerSupplier.get() : this.itemHandler;
    }

    private static class TJSlotItemHandler extends SlotItemHandler {

        private Supplier<IItemHandler> itemHandlerSupplier;

        public TJSlotItemHandler(IItemHandler itemHandler, int index, int xPosition, int yPosition) {
            super(itemHandler, index, xPosition, yPosition);
        }

        public TJSlotItemHandler(Supplier<IItemHandler> itemHandlerSupplier, int index, int xPosition, int yPosition) {
            super(itemHandlerSupplier.get(), index, xPosition, yPosition);
            this.itemHandlerSupplier = itemHandlerSupplier;
        }

        @Override
        public boolean isItemValid(@Nonnull ItemStack stack) {
            final int count = stack.getCount();
            return this.getItemHandler().insertItem(this.getSlotIndex(), stack, true).getCount() != count;
        }

        @Override
        public boolean canTakeStack(EntityPlayer playerIn) {
            return false;
        }

        @Override
        @SideOnly(Side.CLIENT)
        public boolean isEnabled() {
            return false;
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void setBackgroundLocation(@Nonnull ResourceLocation texture) {}

        @Nullable
        @Override
        @SideOnly(Side.CLIENT)
        public TextureAtlasSprite getBackgroundSprite() {
            return null;
        }

        @Override
        public IItemHandler getItemHandler() {
            return this.itemHandlerSupplier != null ? this.itemHandlerSupplier.get() : super.getItemHandler();
        }
    }
}
