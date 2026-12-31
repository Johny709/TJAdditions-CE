package tj.items.covers;

import codechicken.lib.raytracer.CuboidRayTraceResult;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Matrix4;
import gregtech.api.capability.GregtechCapabilities;
import gregtech.api.capability.GregtechTileCapabilities;
import gregtech.api.capability.IEnergyContainer;
import gregtech.api.capability.IWorkable;
import gregtech.api.cover.CoverBehavior;
import gregtech.api.cover.CoverWithUI;
import gregtech.api.cover.ICoverable;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.widgets.ProgressWidget;
import gregtech.api.util.function.BooleanConsumer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraftforge.common.capabilities.Capability;
import tj.TJValues;
import tj.integration.ae2.ITickSetter;
import tj.mui.TJGuiTextures;
import tj.mui.TJGuiUtils;
import tj.mui.TJTextureArea;
import tj.mui.widgets.TJModularUI;
import tj.mui.widgets.impl.*;
import tj.textures.TJTextures;
import tj.util.TJItemUtils;

public class VoidEnergyCover extends CoverBehavior implements CoverWithUI, ITickable, IWorkable, ITickSetter {

    protected final IEnergyContainer energyContainer = this.coverHolder.getCapability(GregtechCapabilities.CAPABILITY_ENERGY_CONTAINER, this.attachedSide);
    protected boolean isWorking;
    protected int tickTime = 1;

    public VoidEnergyCover(ICoverable coverHolder, EnumFacing attachedSide) {
        super(coverHolder, attachedSide);
    }

    @Override
    public boolean canAttach() {
        return this.coverHolder.getCapability(GregtechCapabilities.CAPABILITY_ENERGY_CONTAINER, this.attachedSide) != null;
    }

    @Override
    public void renderCover(CCRenderState ccRenderState, Matrix4 matrix4, IVertexOperation[] iVertexOperations, Cuboid6 cuboid6, BlockRenderLayer blockRenderLayer) {
        TJTextures.VOID_ENERGY_COVER_OVERLAY.renderSided(this.attachedSide, cuboid6, ccRenderState, iVertexOperations, matrix4);
        TJTextures.OUTSIDE_OVERLAY_BASE.renderSided(this.attachedSide, cuboid6, ccRenderState, iVertexOperations, matrix4);
    }

    @Override
    public void onAttached(ItemStack itemStack) {
        super.onAttached(itemStack);
        final NBTTagCompound compound = itemStack.getOrCreateSubCompound("voidFilter");
        if (compound.hasKey("ticks"))
            this.tickTime = compound.getInteger("ticks");
        if (compound.hasKey("isWorking"))
            this.isWorking = compound.getBoolean("isWorking");
    }

    @Override
    public EnumActionResult onScrewdriverClick(EntityPlayer playerIn, EnumHand hand, CuboidRayTraceResult hitResult) {
        if (!playerIn.world.isRemote)
            this.openUI((EntityPlayerMP) playerIn);
        return EnumActionResult.SUCCESS;
    }

    @Override
    public ModularUI createUI(EntityPlayer player) {
        return this.buildUI(player).build();
    }

    protected TJModularUI buildUI(EntityPlayer player) {
        final PanelWidgetGroup tickPanel = TJGuiUtils.createTickPanel(this);
        return TJModularUI.builder(this, player)
                .setWidthHeight(200, 169)
                .widget(new TJLabelWidget(7, -18, 162, 18, TJGuiTextures.MACHINE_LABEL_2)
                        .setItemLabel(this.getPickItem()).setLocale("metaitem.void_energy_cover.name"))
                .widget(new TJProgressBarWidget(7, 7, 162, 54, this.energyContainer::getEnergyStored, this.energyContainer::getEnergyCapacity,
                        ProgressWidget.MoveType.HORIZONTAL)
                        .setBarLocale("tj.multiblock.bars.energy", null)
                        .setColor(0xFFF6FF00)
                        .addBackgroundTextures(TJGuiTextures.BASIC_BAR))
                .widget(new TJToggleButtonWidget(174, 87 + this.offsetY(), 18, 18, TJGuiTextures.TOGGLE_RESET_BUTTON, () -> false, this::onReset)
                        .addHoverTooltip("machine.universal.toggle.reset.disabled"))
                .widget(new TJToggleButtonWidget(174, 145 + this.offsetY(), 18, 18, TJGuiTextures.TOGGLE_POWER_BUTTON, () -> this.isWorking,
                        this::setWorkingEnabled)
                        .addHoverTooltip(false, "machine.universal.toggle.run.mode.disabled")
                        .addHoverTooltip(true, "machine.universal.toggle.run.mode.enabled"))
                .widget(new NewTextFieldWidget<>(7, 64 + this.offsetY(), 162, 18, true, () -> String.valueOf(this.tickTime),
                        (text, id) -> this.setTickTime(Long.parseLong(text)))
                        .setValidator(TJValues::validatorPositiveNumber)
                        .addHoverTooltip("machine.universal.ticks.operation")
                        .setUpdateOnTyping(true)
                        .setMaxStringLength(11))
                .widget(new TJToggleButtonWidget(174, 64 + this.offsetY(), 18, 18, tickPanel::isPanelOpen, (BooleanConsumer) value -> {
                    if (!value && tickPanel.isPanelOpen()) {
                        tickPanel.closePanel();
                    } else if (value) {
                        tickPanel.openPanel();
                    }
                }).addToggleTextures(GuiTextures.TOGGLE_BUTTON_BACK, // infinity bimetal gear
                                TJTextureArea.item(TJItemUtils.getItemStackFromName("enderio:item_material", 1, 11)))
                        .addHoverTooltip("tj.machine.universal.ticks.operation_configure"))
                .widget(tickPanel);
    }

    protected int offsetY() {
        return 0;
    }

    @Override
    public void update() {
        if (this.isWorking && this.coverHolder.getOffsetTimer() % this.tickTime == 0)
            this.energyContainer.removeEnergy(Long.MAX_VALUE);
    }

    @Override
    public void writeToNBT(NBTTagCompound tagCompound) {
        super.writeToNBT(tagCompound);
        tagCompound.setInteger("ticks", this.tickTime);
        tagCompound.setBoolean("isWorking", this.isWorking);
    }

    @Override
    public void readFromNBT(NBTTagCompound tagCompound) {
        super.readFromNBT(tagCompound);
        this.tickTime = Math.max(1, tagCompound.getInteger("ticks"));
        this.isWorking = tagCompound.getBoolean("isWorking");
    }

    @Override
    public <T> T getCapability(Capability<T> capability, T defaultValue) {
        if (capability == GregtechTileCapabilities.CAPABILITY_WORKABLE)
            return GregtechTileCapabilities.CAPABILITY_WORKABLE.cast(this);
        return null;
    }

    private void onReset(boolean reset) {
        this.tickTime = 1;
        this.markAsDirty();
    }

    @Override
    public void setTickTime(long tickTime) {
        this.tickTime = (int) Math.max(1, Math.min(Integer.MAX_VALUE, tickTime));
        this.markAsDirty();
    }

    @Override
    public int getTickTime() {
        return this.tickTime;
    }

    @Override
    public int getProgress() {
        return (int) this.coverHolder.getOffsetTimer() % this.tickTime;
    }

    @Override
    public int getMaxProgress() {
        return this.tickTime;
    }

    @Override
    public boolean isActive() {
        return this.isWorking;
    }

    @Override
    public boolean isWorkingEnabled() {
        return this.isWorking;
    }

    @Override
    public void setWorkingEnabled(boolean b) {
        this.isWorking = b;
        this.markAsDirty();
    }
}
