package tj.machines.singleblock;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import gregicadditions.client.ClientHandler;
import gregtech.api.capability.impl.FilteredFluidHandler;
import gregtech.api.capability.impl.FluidTankList;
import gregtech.api.capability.impl.NotifiableFluidTankList;
import gregtech.api.capability.impl.NotifiableItemStackHandler;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.widgets.*;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntityHolder;
import gregtech.api.render.Textures;
import gregtech.api.unification.material.Materials;
import gregtech.api.util.function.BooleanConsumer;
import gregtech.common.items.MetaItems;
import gregtech.common.sound.GTSoundEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.lwjgl.opengl.GL11;
import tj.capability.impl.handler.IMinerHandler;
import tj.capability.impl.workable.MinerWorkableHandler;
import tj.event.RenderEventHandler;
import tj.items.handlers.NotifiableLargeItemStackHandler;
import tj.mui.TJGuiTextures;
import tj.mui.TJTextureArea;
import tj.mui.widgets.ButtonWidget;
import tj.mui.widgets.TJModularUI;
import tj.mui.widgets.impl.*;
import tj.rendering.TJRenderUtil;

import javax.annotation.Nullable;
import java.util.*;

public class MetaTileEntityAdvancedChunkMiner extends TJTieredWorkableMetaTileEntity implements IMinerHandler {

    private final MinerWorkableHandler workableHandler = new MinerWorkableHandler(this);
    private final NotifiableItemStackHandler filterInventory = new NotifiableLargeItemStackHandler(this, 27, 1);
    private final FluidStack drillingFluid;
    private final Set<UUID> playersSeeBoundingBox = new HashSet<>();

    public MetaTileEntityAdvancedChunkMiner(ResourceLocation metaTileEntityId, int tier) {
        super(metaTileEntityId, tier);
        this.drillingFluid = Materials.DrillingFluid.getFluid(1 << tier - 1);
        this.workableHandler.initialize(1);
        // reinitialize inventory because the value "tier", which is being used in creation of item handlers is not initialized yet
        // to the correct value until sub constructor is called.
        this.initializeInventory();
    }

    @Override
    public MetaTileEntity createMetaTileEntity(MetaTileEntityHolder holder) {
        return new MetaTileEntityAdvancedChunkMiner(this.metaTileEntityId, this.getTier());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        super.addInformation(stack, player, tooltip, advanced);
        tooltip.add(I18n.format("tj.multiblock.advanced_large_miner.description"));
        tooltip.add(I18n.format("tj.multiblock.advanced_large_miner.output"));
        tooltip.add(I18n.format("gtadditions.machine.miner.multi.description", this.getDiameter(), this.getDiameter(), this.getFortuneLvl()));
        tooltip.add(I18n.format("gtadditions.machine.miner.fluid_usage", 1 << this.getTier() - 1, this.drillingFluid.getLocalizedName()));
        tooltip.add(I18n.format("gregtech.multiblock.large_miner.block_per_tick", 1 << this.getTier() - 1));
    }

    @Override
    protected IItemHandlerModifiable createImportItemHandler() {
        return new NotifiableItemStackHandler(this, 2);
    }

    @Override
    protected IItemHandlerModifiable createExportItemHandler() {
        return new NotifiableItemStackHandler(this, 9 + (this.getTier() * 3));
    }

    @Override
    protected FluidTankList createImportFluidHandler() {
        return new NotifiableFluidTankList(this, false,  new FilteredFluidHandler(64000)
                .setFillPredicate(fluidStack -> Objects.requireNonNull(Materials.DrillingFluid.getFluid(0)).isFluidEqual(fluidStack)));
    }

    @Override
    public void update() {
        super.update();
        if (!this.getWorld().isRemote) {
            this.workableHandler.update();
            this.fillInternalTankFromFluidContainer(this.getImportItemInventory(), this.getImportItemInventory(), 0, 1);
        }
    }

    @Override
    protected ModularUI createUI(EntityPlayer player) {
        final SlotWidgetGroup scrollableWidgetGroup = new SlotWidgetGroup(113, 8, 54, 72, 3)
                .setScrollVerticalbar(0, 0, 6, 72, GuiTextures.SLOT)
                .setScrollVerticalSlider(0, 0, 6, 10, GuiTextures.BORDERED_BACKGROUND);
        final RecipeOutputDisplayWidget displayWidget = new RecipeOutputDisplayWidget(90, 30, 21, 20)
                .setFluidOutputSupplier(this.workableHandler::getFluidOutputs)
                .setItemOutputSupplier(this.workableHandler::getItemOutputs)
                .setItemOutputInventorySupplier(this::getExportItems)
                .setFluidOutputTankSupplier(this::getExportFluids);
        for (int i = 0; i < this.exportItems.getSlots(); i++) {
            scrollableWidgetGroup.addWidget(new TJSlotWidget<>(this.exportItems, i, 18 * (i % 3), 18 * (i / 3))
                    .setPutItemsPredicate(itemStack -> false)
                    .addBackgroundTextures(GuiTextures.SLOT));
            scrollableWidgetGroup.addWidget(new RecipeOutputSlotWidget(i, 18 * (i % 3), 18 * (i / 3), 18, 18,
                    displayWidget::getItemOutputAt, null));
        }
        final TankWidget tankWidget = new TankWidget(this.importFluids.getTankAt(0), 69, 58, 18, 18)
                .setHideTooltip(true).setAlwaysShowFull(true);
        final PanelWidgetGroup oreDictFilterPanel = this.createOreDictFilterPanel();
        final PanelWidgetGroup itemFilterPanel = this.createItemFilterPanel();
        return TJModularUI.builder(this.getHolder(), player)
                .image(-28, 0, 26, 104, GuiTextures.BORDERED_BACKGROUND)
                .image(-28, 120, 26, 44, GuiTextures.BORDERED_BACKGROUND)
                .image(78, 168, 98, 26, GuiTextures.BORDERED_BACKGROUND)
                .image(7, 6, 81, 71, GuiTextures.DISPLAY)
                .widget(new TJLabelWidget(7, -18, 162, 18, TJGuiTextures.MACHINE_LABEL_2)
                        .setItemLabel(this.getStackForm()).setLocale(this.getMetaFullName()))
                .widget(new TJProgressBarWidget(-24, 4, 18, 78, this.energyContainer::getEnergyStored,
                        this.energyContainer::getEnergyCapacity, ProgressWidget.MoveType.VERTICAL)
                        .setBarLocale("tj.multiblock.bars.energy", null)
                        .addBackgroundTextures(TJGuiTextures.FLUID_BAR)
                        .setColor(0xFFF6FF00)
                        .setInverted(true))
                .widget(new DischargerSlotWidget(this.chargerInventory, 0, -24, 82)
                        .setBackgroundTexture(GuiTextures.SLOT, GuiTextures.CHARGER_OVERLAY))
                .widget(new TJToggleButtonWidget(-24, 124, 18, 18, GuiTextures.BUTTON_ITEM_OUTPUT,
                        this::isAutoOutputItems, this::setItemAutoOutput)
                        .addHoverTooltip(false, "gregtech.gui.item_auto_output.tooltip.disabled")
                        .addHoverTooltip(true, "gregtech.gui.item_auto_output.tooltip.enabled"))
                .widget(new TJToggleButtonWidget(-24, 142, 18, 18, TJGuiTextures.TOGGLE_POWER_BUTTON,
                        this.workableHandler::isWorkingEnabled, this.workableHandler::setWorkingEnabled)
                        .addHoverTooltip(false, "machine.universal.toggle.run.mode.disabled")
                        .addHoverTooltip(true, "machine.universal.toggle.run.mode.enabled"))
                .widget(new TJToggleButtonWidget(82, 172, 18, 18, TJGuiTextures.TOGGLE_BOX,
                        () -> this.playersSeeBoundingBox.contains(player.getUniqueID()), bool -> this.setPlayerToSeeBoundingBox(bool, player.getUniqueID()))
                        .addHoverTooltip("tj.multiblock.advanced_large_miner.mining_area_bounding_box"))
                .widget(new TJToggleButtonWidget(100, 172, 18, 18, TJGuiTextures.TOGGLE_RESET_BUTTON, () -> false, this.workableHandler::setDone)
                        .addHoverTooltip("machine.universal.toggle.reset.disabled"))
                .widget(new TJToggleButtonWidget(154, 172, 18, 18, this.workableHandler::isSilkTouch,
                        (bool, str) -> this.workableHandler.setSilkTouch(bool))
                        .addHoverTooltip(false, "tj.multiblock.advanced_large_miner.silktouch_false")
                        .addHoverTooltip(true, "tj.multiblock.advanced_large_miner.silktouch_true")
                        .addToggleTextures(GuiTextures.TOGGLE_BUTTON_BACK, TJTextureArea.item(Blocks.WEB)))
                .widget(new TJToggleButtonWidget(118, 172, 18, 18, oreDictFilterPanel::isPanelOpen, (BooleanConsumer) value -> {
                    if (!value && oreDictFilterPanel.isPanelOpen()) {
                        oreDictFilterPanel.closePanel();
                    } else if (value) {
                        oreDictFilterPanel.openPanel();
                    }
                }).addHoverTooltip(MetaItems.ORE_DICTIONARY_FILTER.getStackForm().getDisplayName())
                        .addToggleTextures(GuiTextures.TOGGLE_BUTTON_BACK)
                        .addBackgroundTextures(TJTextureArea.item(MetaItems.ORE_DICTIONARY_FILTER.getStackForm())))
                .widget(new TJToggleButtonWidget(136, 172, 18, 18, itemFilterPanel::isPanelOpen, (BooleanConsumer) value -> {
                    if (!value && itemFilterPanel.isPanelOpen()) {
                        itemFilterPanel.closePanel();
                    } else if (value) {
                        itemFilterPanel.openPanel();
                    }
                }).addHoverTooltip(MetaItems.ITEM_FILTER.getStackForm().getDisplayName())
                        .addToggleTextures(GuiTextures.TOGGLE_BUTTON_BACK)
                        .addBackgroundTextures(TJTextureArea.item(MetaItems.ITEM_FILTER.getStackForm())))
                .widget(new ProgressWidget(this.workableHandler::getProgressPercent, 90, 33, 21, 20, GuiTextures.PROGRESS_BAR_ARROW,
                        ProgressWidget.MoveType.HORIZONTAL))
                .widget(tankWidget)
                .widget(new LabelWidget(11, 10, "gregtech.gui.fluid_amount", 0xFFFFFF))
                .widget(new DynamicLabelWidget(11, 20, tankWidget::getFormattedFluidAmount, 0xFFFFFF))
                .widget(new DynamicLabelWidget(11, 30, tankWidget::getFluidLocalizedName, 0xFFFFFF))
                .widget(new DynamicLabelWidget(11, 65, this::getDoneText, 0x55FF55))
                .widget(new FluidContainerSlotWidget(this.getImportItemInventory(), 0, 90, 8, true)
                        .setBackgroundTexture(GuiTextures.SLOT, GuiTextures.IN_SLOT_OVERLAY))
                .widget(new SlotWidget(this.getImportItemInventory(), 1, 90, 60, true, false)
                        .setBackgroundTexture(GuiTextures.SLOT, GuiTextures.OUT_SLOT_OVERLAY))
                .widget(scrollableWidgetGroup)
                .widget(displayWidget)
                .widget(oreDictFilterPanel)
                .widget(itemFilterPanel)
                .build();
    }

    private PanelWidgetGroup createOreDictFilterPanel() {
        final PanelWidgetGroup panelWidgetGroup = new PanelWidgetGroup(0, 0, 144, 65, GuiTextures.BORDERED_BACKGROUND);
        panelWidgetGroup.addWidget(new TJToggleButtonWidget(121, 42, 18, 18, GuiTextures.BUTTON_BLACKLIST,
                this.workableHandler::isBlacklist, this.workableHandler::setBlacklist)
                .addHoverTooltip(false, "tj.multiblock.advanced_large_miner.blacklist.disabled")
                .addHoverTooltip(true, "tj.multiblock.advanced_large_miner.blacklist.enabled"));
        panelWidgetGroup.addWidget(new ButtonWidget<>(128, 4, 12, 12, "", clickData -> panelWidgetGroup.closePanel())
                .addHoverTooltip("tj.machine.universal.close_panel")
                .addBackgroundTextures(GuiTextures.BUTTON_CLEAR_GRID));
        this.workableHandler.getOreDictFilter().initUI(panelWidgetGroup::addWidget);
        return panelWidgetGroup;
    }

    private PanelWidgetGroup createItemFilterPanel() {
        final PanelWidgetGroup panelWidgetGroup = new PanelWidgetGroup(0, 0, 176, 90, GuiTextures.BORDERED_BACKGROUND);
        for (int i = 0; i < this.filterInventory.getSlots(); i++) {
            panelWidgetGroup.addWidget(new TJPhantomItemSlotWidget(7 + 18 * (i % 9), 7 + 18 * (i / 9), 18, 18, i, this.filterInventory,
                    this.workableHandler::addItemToFilter, this.workableHandler::removeItemFromFilter)
                    .addBackgroundTextures(GuiTextures.SLOT, GuiTextures.FILTER_SLOT_OVERLAY));
        }
        panelWidgetGroup.addWidget(new TJToggleButtonWidget(7, 65, 18, 18, GuiTextures.BUTTON_BLACKLIST,
                this.workableHandler::isBlacklistBlock, this.workableHandler::setBlacklistBlock)
                .addHoverTooltip(false, "tj.multiblock.advanced_large_miner.blacklist_block.disabled")
                .addHoverTooltip(true, "tj.multiblock.advanced_large_miner.blacklist_block.enabled"));
        panelWidgetGroup.addWidget(new ButtonWidget<>(151, 65, 18, 18, "", clickData -> panelWidgetGroup.closePanel())
                .addHoverTooltip("tj.machine.universal.close_panel")
                .addBackgroundTextures(GuiTextures.BUTTON_CLEAR_GRID));
        return panelWidgetGroup;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntity(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        super.renderMetaTileEntity(renderState, translation, pipeline);
        Textures.SCREEN.renderSided(EnumFacing.UP, renderState, translation, pipeline);
        for (EnumFacing facing : EnumFacing.HORIZONTALS)
            if (facing != this.getOutputFacing())
                ClientHandler.CHUNK_MINER_OVERLAY.renderSided(facing, renderState, translation, pipeline);
        Textures.PIPE_OUT_OVERLAY.renderSided(this.getOutputFacing(), renderState, translation, pipeline);
        if (this.isAutoOutputItems())
            Textures.ITEM_OUTPUT_OVERLAY.renderSided(this.getOutputFacing(), renderState, translation, pipeline);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setTag("filterInventory", this.filterInventory.serializeNBT());
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        this.filterInventory.deserializeNBT(data.getCompoundTag("filterInventory"));
    }

    private void setPlayerToSeeBoundingBox(boolean value, UUID uuid) {
        boolean removeBox = true;
        if (!value && this.playersSeeBoundingBox.contains(uuid)) {
            this.playersSeeBoundingBox.remove(uuid);
        } else if (value) {
            this.playersSeeBoundingBox.add(uuid);
            removeBox = false;
        }
        if (!this.getWorld().isRemote) {
            this.writeCustomData(20, buffer -> {
                buffer.writeBoolean(value);
                buffer.writeUniqueId(uuid);
            });
            this.markDirty();
        } else if (removeBox) {
            this.removeMiningAreaBoundingBox();
        } else this.initializeMiningAreaBoundingBox();
    }

    @Override
    public void receiveCustomData(int dataId, PacketBuffer buf) {
        super.receiveCustomData(dataId, buf);
        if (dataId == 20) {
            final boolean value = buf.readBoolean();
            final UUID uuid = buf.readUniqueId();
            this.setPlayerToSeeBoundingBox(value, uuid);
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (this.getWorld() != null && this.getWorld().isRemote)
            this.removeMiningAreaBoundingBox();
    }

    @SideOnly(Side.CLIENT)
    private void initializeMiningAreaBoundingBox() {
        final String key = this.getMetaFullName() + "." + this.getPos() + "." + this.getWorld().provider.getDimension();
        RenderEventHandler.addToRenderWorldLastEvent(key, event -> {
            final EntityPlayer player = Minecraft.getMinecraft().player;
            if (player == null || !this.playersSeeBoundingBox.contains(player.getUniqueID())) return;
            if (player.getEntityWorld().provider.getDimension() != this.getWorld().provider.getDimension()) return;

            GlStateManager.pushMatrix();
            GlStateManager.pushAttrib();
            GlStateManager.disableCull();
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();

            final BlockPos pos = this.getPos();
            final Chunk chunk = this.getWorld().getChunk(pos);
            final float partialTicks = Minecraft.getMinecraft().getRenderPartialTicks();
            final double playerX = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks;
            final double playerY = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks;
            final double playerZ = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks;
            // offset rendering position relative to player camera position
            GlStateManager.translate(-playerX, -playerY, -playerZ);
            GlStateManager.color(1.0f, 1.0f, 1.0f, 0.3f);

            GlStateManager.translate(pos.getX(), 0, pos.getZ());
            TJRenderUtil.drawCube(2, 0, 256);
            GlStateManager.translate(-pos.getX(), 0, -pos.getZ());

            GlStateManager.translate(chunk.x * 16, 0, chunk.z * 16);
            GlStateManager.disableBlend();
            GlStateManager.glLineWidth(4);
            GlStateManager.scale(16f, 16f, 16f);
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            final Tessellator tessellator = Tessellator.getInstance();
            final BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION);

            final int diameter = this.getDiameter();
            final int reminder = diameter % 2;
            final int start = diameter / 2;
            final int end = start + reminder;
            for (int i = -start; i < end; i++) {
                for (int j = -start; j < end; j++) {
                    final int x = j % diameter;
                    final int z = j / diameter + i;
                    buffer.pos(x, 0, z).endVertex();
                    buffer.pos(x + 1, 0, z).endVertex();

                    buffer.pos(x + 1, 0, z).endVertex();
                    buffer.pos(x + 1, 0, z + 1).endVertex();

                    buffer.pos(x + 1, 0, z + 1).endVertex();
                    buffer.pos(x, 0, z + 1).endVertex();

                    buffer.pos(x, 0, z + 1).endVertex();
                    buffer.pos(x, 0, z).endVertex();

                    buffer.pos(x, 0, z).endVertex();
                    buffer.pos(x, 16, z).endVertex();

                    buffer.pos(x + 1, 0, z).endVertex();
                    buffer.pos(x + 1, 16, z).endVertex();

                    buffer.pos(x + 1, 0, z + 1).endVertex();
                    buffer.pos(x + 1, 16, z + 1).endVertex();

                    buffer.pos(x, 0, z + 1).endVertex();
                    buffer.pos(x, 16, z + 1).endVertex();

                    buffer.pos(x, 16, z).endVertex();
                    buffer.pos(x + 1, 16, z).endVertex();

                    buffer.pos(x + 1, 16, z).endVertex();
                    buffer.pos(x + 1, 16, z + 1).endVertex();

                    buffer.pos(x + 1, 16, z + 1).endVertex();
                    buffer.pos(x, 16, z + 1).endVertex();

                    buffer.pos(x, 16, z + 1).endVertex();
                    buffer.pos(x, 16, z).endVertex();
                }
            }
            tessellator.draw();
            GlStateManager.popAttrib();
            GlStateManager.popMatrix();
        });
    }

    @SideOnly(Side.CLIENT)
    private void removeMiningAreaBoundingBox() {
        final String key = this.getMetaFullName() + "." + this.getPos() + "." + this.getWorld().provider.getDimension();
        RenderEventHandler.removeFromRenderWorldLastEvent(key);
    }

    @Override
    public IItemHandlerModifiable getExportItemInventory() {
        final TileEntity tileEntity = this.getWorld().getTileEntity(this.getPos().offset(this.getOutputFacing()));
        final IItemHandler itemHandler = tileEntity != null ?
                tileEntity.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, this.getOutputFacing()) : null;
        return itemHandler instanceof IItemHandlerModifiable ? (IItemHandlerModifiable) itemHandler : super.getExportItemInventory();
    }

    private String getDoneText() {
        return this.workableHandler.isDone() ? I18n.format("gregtech.multiblock.large_miner.done") : "";
    }

    @Override
    public EnumFacing getInitialFacing() {
        return this.frontFacing;
    }

    @Override
    public int getFortuneLvl() {
        return 0;
    }

    @Override
    public int getDiameter() {
        return this.getTier();
    }

    @Override
    public FluidStack getDrillingFluid() {
        return this.drillingFluid;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public boolean shouldPlaySound() {
        return this.workableHandler.isActive() && this.isValid() && workableHandler.isWorkingEnabled();
    }

    @SideOnly(Side.CLIENT)
    @Override
    public SoundEvent getSound() {
        return GTSoundEvents.MINER;
    }
}
