package tj.mui.widgets.impl;

import gregtech.api.util.Position;
import gregtech.api.util.Size;
import gregtech.api.util.TextFormattingUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandler;
import tj.mui.TJGuiUtils;
import tj.util.TJItemUtils;

import javax.annotation.Nonnull;

public class AEPatternSlotWidget extends TJSlotWidget<AEPatternSlotWidget> {

    @Nonnull
    private NBTTagCompound outputCompound = new NBTTagCompound();

    @Nonnull
    private ItemStack output = ItemStack.EMPTY;

    private FluidStack fluidOutput;
    private long count;

    public AEPatternSlotWidget(IItemHandler itemHandler, int slotIndex, int x, int y) {
        super(itemHandler, slotIndex, x, y);
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void drawItemSlot(int mouseX, int mouseY) {
        if (this.isActive) {
            final Size size = this.getSize();
            final Position pos = this.getPosition();
            if (!this.itemStack.isEmpty() || this.simulating) {
                final NBTTagCompound compound = TJItemUtils.getCompoundFromStack(this.itemStack);
                final NBTTagList outputList = compound.getTagList("out", 10);
                final NBTTagCompound outputCompound = outputList.getCompoundTagAt(0);
                if (!this.outputCompound.equals(outputCompound)) {
                    this.outputCompound = outputCompound;
                    final String id = this.outputCompound.getString("id");
                    if (id.equals("ae2fc:fluid_drop")) {
                        this.output = ItemStack.EMPTY;
                        this.fluidOutput = new FluidStack(FluidRegistry.getFluid(this.outputCompound.getCompoundTag("tag").getString("Fluid")), 1);
                    } else {
                        this.output = TJItemUtils.getItemStackFromName(id, 1, this.outputCompound.getShort("Damage"));
                        this.fluidOutput = null;
                    }
                    this.count = this.outputCompound.getLong("Cnt");
                    if (this.count < 1)
                        this.count = this.outputCompound.getInteger("Count");
                }
                GlStateManager.disableBlend();
                if (!this.output.isEmpty()) {
                    TJGuiUtils.drawItemStack(pos.x, pos.y, this.output, this.count, size.width, size.height);
                } else if (this.fluidOutput != null) {
                    TJGuiUtils.drawFluidStack(pos.x, pos.y, this.fluidOutput, this.count, size.width, size.height);
                } else TJGuiUtils.drawItemStack(pos.x, pos.y,
                        this.simulating ? this.getItemHandler().getStackInSlot(this.slotIndex) : this.itemStack,
                        this.simulating ? this.getItemHandler().getStackInSlot(this.slotIndex).getCount() : this.count,
                        size.width, size.height);
                GlStateManager.pushMatrix();
                GlStateManager.disableDepth();
                GlStateManager.scale(0.5, 0.5, 1);
                if (!this.simulating && this.itemCount > 1) {
                    final FontRenderer fontRenderer = Minecraft.getMinecraft().fontRenderer;
                    final String s = TextFormattingUtil.formatLongToCompactString(this.itemCount, 4);
                    fontRenderer.drawStringWithShadow(s, (pos.x + 6) / 0.5f - fontRenderer.getStringWidth(s) + 21, (pos.y + 2) / 0.5f, 0xFFFFFF);
                }
                GlStateManager.enableDepth();
                GlStateManager.popMatrix();
            }
            if (this.simulating || this.isMouseOverElement(mouseX, mouseY))
                drawSelectionOverlay(pos.x + 1, pos.y + 1, size.width - 2, size.height - 2);
        }
    }
}
