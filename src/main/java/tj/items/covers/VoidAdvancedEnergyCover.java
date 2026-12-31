package tj.items.covers;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Matrix4;
import gregtech.api.cover.ICoverable;
import gregtech.api.gui.GuiTextures;
import gregtech.api.util.function.BooleanConsumer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import tj.TJValues;
import tj.integration.ae2.IThroughputSetter;
import tj.mui.TJGuiUtils;
import tj.mui.TJTextureArea;
import tj.mui.widgets.TJModularUI;
import tj.mui.widgets.impl.*;
import tj.textures.TJTextures;
import tj.util.TJItemUtils;


public class VoidAdvancedEnergyCover extends VoidEnergyCover implements IThroughputSetter {

    private VoidMode voidMode = VoidMode.NORMAL;
    private long throughput;

    public VoidAdvancedEnergyCover(ICoverable coverHolder, EnumFacing attachedSide) {
        super(coverHolder, attachedSide);
    }

    @Override
    public void renderCover(CCRenderState ccRenderState, Matrix4 matrix4, IVertexOperation[] iVertexOperations, Cuboid6 cuboid6, BlockRenderLayer blockRenderLayer) {
        super.renderCover(ccRenderState, matrix4, iVertexOperations, cuboid6, blockRenderLayer);
        final int oldBaseColor = ccRenderState.baseColour;
        final int oldAlphaOverride = ccRenderState.alphaOverride;

        ccRenderState.baseColour = 0x27FF00 << 8;
        ccRenderState.alphaOverride = 0xFF;

        TJTextures.INSIDE_OVERLAY_BASE.renderSided(this.attachedSide, cuboid6, ccRenderState, iVertexOperations, matrix4);

        ccRenderState.baseColour = oldBaseColor;
        ccRenderState.alphaOverride = oldAlphaOverride;
    }

    @Override
    public void onAttached(ItemStack itemStack) {
        super.onAttached(itemStack);
        final NBTTagCompound compound = itemStack.getOrCreateSubCompound("voidFilter");
        if (compound.hasKey("voidMode"))
            this.voidMode = VoidMode.values()[compound.getInteger("voidMode")];
        if (compound.hasKey("ticks"))
            this.tickTime = compound.getInteger("ticks");
        if (compound.hasKey("throughput"))
            this.throughput = compound.getLong("throughput");
        if (compound.hasKey("isWorking"))
            this.isWorking = compound.getBoolean("isWorking");
    }

    @Override
    protected TJModularUI buildUI(EntityPlayer player) {
        final PanelWidgetGroup throughputPanel = TJGuiUtils.createThroughputPanel(this);
        return super.buildUI(player)
                .setWidthHeight(200, 208)
                .widget(new TJCycleButtonWidget<>(7, 62, 162, 18, VoidMode.class, () -> this.voidMode, this::setVoidMode))
                .widget(new NewTextFieldWidget<>(7, 82, 162, 18, true, () -> String.valueOf(this.throughput),
                        (text, Id) -> this.setThroughput(Double.parseDouble(text)))
                        .setValidator(TJValues::validatorPositiveNumber)
                        .setUpdateOnTyping(true))
                .widget(new TJToggleButtonWidget(174, 82, 18, 18, throughputPanel::isPanelOpen, (BooleanConsumer) value -> {
                    if (!value && throughputPanel.isPanelOpen()) {
                        throughputPanel.closePanel();
                    } else if (value) {
                        throughputPanel.openPanel();
                    }
                }).addToggleTextures(GuiTextures.TOGGLE_BUTTON_BACK, // infinity bimetal gear
                                TJTextureArea.item(TJItemUtils.getItemStackFromName("enderio:item_material", 1, 11)))
                        .addHoverTooltip("tj.machine.universal.configure.throughput_operation"))
                .widget(throughputPanel);
    }

    @Override
    protected int offsetY() {
        return 39;
    }

    @Override
    public void update() {
        if (this.isWorking && this.coverHolder.getOffsetTimer() % this.tickTime == 0) {
            if (this.voidMode == VoidMode.EXACT) {
                if (this.energyContainer.getEnergyStored() > this.throughput)
                    this.energyContainer.removeEnergy(this.energyContainer.getEnergyStored() - this.throughput);
            } else this.energyContainer.removeEnergy(Long.MAX_VALUE);
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tagCompound) {
        super.writeToNBT(tagCompound);
        tagCompound.setInteger("voidMode", this.voidMode.ordinal());
        tagCompound.setLong("throughput", this.throughput);
    }

    @Override
    public void readFromNBT(NBTTagCompound tagCompound) {
        super.readFromNBT(tagCompound);
        this.voidMode = VoidMode.values()[tagCompound.getInteger("voidMode")];
        this.throughput = tagCompound.getLong("throughput");
    }

    private void onReset(boolean reset) {
        this.tickTime = 1;
        this.markAsDirty();
    }

    public void setVoidMode(VoidMode voidMode) {
        this.voidMode = voidMode;
        this.markAsDirty();
    }

    @Override
    public void setThroughput(double throughput) {
        this.throughput = (long) Math.max(0, Math.min(Long.MAX_VALUE, throughput));
        this.markAsDirty();
    }

    @Override
    public long getThroughput() {
        return this.throughput;
    }
}
