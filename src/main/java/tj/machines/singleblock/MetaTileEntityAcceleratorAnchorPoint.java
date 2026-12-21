package tj.machines.singleblock;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.math.BlockPos;
import tj.TJValues;
import tj.capability.LinkEvent;
import tj.event.RenderEventHandler;
import tj.mui.TJGuiTextures;
import tj.mui.TJTextureArea;
import tj.mui.widgets.impl.TJLabelWidget;
import tj.machines.multiblock.electric.MetaTileEntityLargeWorldAccelerator;
import tj.mui.widgets.impl.TJToggleButtonWidget;
import tj.rendering.TJRenderUtil;
import tj.textures.TJTextures;
import gregicadditions.GAUtility;
import gregicadditions.client.ClientHandler;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.gui.widgets.AdvancedTextWidget;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntityHolder;
import gregtech.api.render.SimpleSidedCubeRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.*;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.lang3.tuple.Pair;

import javax.annotation.Nullable;
import java.util.*;

public class MetaTileEntityAcceleratorAnchorPoint extends MetaTileEntity implements LinkEvent {

    private final Set<UUID> playersSeeBoundingBox = new HashSet<>();
    private MetaTileEntity metaTileEntity;
    private boolean isActive;
    private boolean redStonePowered;
    private boolean inverted;
    private int tier;

    public MetaTileEntityAcceleratorAnchorPoint(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Override
    public MetaTileEntity createMetaTileEntity(MetaTileEntityHolder holder) {
        return new MetaTileEntityAcceleratorAnchorPoint(metaTileEntityId);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        tooltip.add(I18n.format("tj.machine.accelerator_anchor_point.description"));
        tooltip.add(I18n.format("metaitem.item.linking.device.link.to"));
    }

    @Override
    public void update() {
        super.update();
        if (this.getWorld().isRemote || this.metaTileEntity == null) return;
        if (this.getOffsetTimer() % 5 == 0 && this.metaTileEntity instanceof MetaTileEntityLargeWorldAccelerator) {
            final MetaTileEntityLargeWorldAccelerator accelerator = (MetaTileEntityLargeWorldAccelerator) metaTileEntity;
            this.setActive(accelerator.isActive());
            if (this.isActive)
                this.redStonePowered = Arrays.stream(EnumFacing.values()).anyMatch(enumFacing -> getInputRedstoneSignal(enumFacing, true) > 0);
        }
    }

    @Override
    protected boolean canMachineConnectRedstone(EnumFacing side) {
        return true;
    }

    @Override
    public void renderMetaTileEntity(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        super.renderMetaTileEntity(renderState, translation, pipeline);
        this.getBaseRenderer().render(renderState, translation, pipeline);

        final int oldBaseColor = renderState.baseColour;
        final int oldAlphaOverride = renderState.alphaOverride;
        renderState.baseColour = TJValues.VC[this.tier] << 8;
        renderState.alphaOverride = 0xFF;
        TJTextures.FIELD_GENERATOR_CORE.render(renderState, translation, pipeline);

        renderState.baseColour = oldBaseColor;
        renderState.alphaOverride = oldAlphaOverride;

        for (EnumFacing facing : EnumFacing.VALUES) {
            TJTextures.FIELD_GENERATOR_SPIN.renderSided(facing, renderState, translation, pipeline);
        }
    }

    @SideOnly(Side.CLIENT)
    protected SimpleSidedCubeRenderer getBaseRenderer() {
        return ClientHandler.VOLTAGE_CASINGS[this.tier];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public Pair<TextureAtlasSprite, Integer> getParticleTexture() {
        return Pair.of(this.getBaseRenderer().getParticleSprite(), this.getPaintingColor());
    }

    @Override
    protected ModularUI createUI(EntityPlayer player) {
        return ModularUI.builder(GuiTextures.BORDERED_BACKGROUND, 176, 187)
                .widget(new TJLabelWidget(7, -18, 166, 18, TJGuiTextures.MACHINE_LABEL_2)
                        .setItemLabel(this.getStackForm()).setLocale(this.getMetaFullName()))
                .image(7, 20, 162, 38, TJGuiTextures.MULTIBLOCK_DISPLAY_BASE)
                .widget(new AdvancedTextWidget(12, 25, this::addDisplayText, 0xFFFFFF))
                .widget(new TJToggleButtonWidget(7, 60, 162, 20, this::isInverted, this::setInverted)
                        .addHoverTooltip(false, "cover.machine_controller.normal")
                        .addHoverTooltip(true, "cover.machine_controller.inverted")
                        .addBackgroundTextures(GuiTextures.VANILLA_BUTTON)
                        .addBackgroundTextures(false, TJTextureArea.lang("cover.machine_controller.normal"))
                        .addBackgroundTextures(true, TJTextureArea.lang("cover.machine_controller.inverted")))
                .widget(new TJToggleButtonWidget(7, 80, 18, 18, TJGuiTextures.TOGGLE_BOX,
                        () -> this.playersSeeBoundingBox.contains(player.getUniqueID()), bool -> this.setPlayerToSeeBoundingBox(bool, player.getUniqueID()))
                        .addHoverTooltip("tj.multiblock.large_world_accelerator.linking_area_box"))
                .bindPlayerInventory(player.inventory, GuiTextures.SLOT, 7, 105)
                .build(this.getHolder(), player);
    }

    private void addDisplayText(List<ITextComponent> textList) {
        textList.add(this.metaTileEntity != null ? new TextComponentTranslation(this.metaTileEntity.getMetaFullName())
                .appendText("\n")
                .appendSibling(new TextComponentTranslation("machine.universal.linked.entity.radius", TJValues.thousandFormat.format(this.tier),
                        TJValues.thousandFormat.format(this.tier)))
                .appendText("\n")
                .appendSibling(new TextComponentString("X: ").appendSibling(new TextComponentString("" + this.metaTileEntity.getPos().getX())
                        .setStyle(new Style().setColor(TextFormatting.YELLOW))).setStyle(new Style().setBold(true)))
                .appendSibling(new TextComponentString(" Y: ").appendSibling(new TextComponentString("" + this.metaTileEntity.getPos().getY())
                        .setStyle(new Style().setColor(TextFormatting.YELLOW))).setStyle(new Style().setBold(true)))
                .appendSibling(new TextComponentString(" Z: ").appendSibling(new TextComponentString("" + this.metaTileEntity.getPos().getZ())
                        .setStyle(new Style().setColor(TextFormatting.YELLOW))).setStyle(new Style().setBold(true)))
                : new TextComponentTranslation("machine.universal.linked.entity.null"));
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
            this.removeAccelerateAreaBox();
        } else this.initializeAccelerateAreaBox();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (this.getWorld() != null && this.getWorld().isRemote)
            this.removeAccelerateAreaBox();
    }

    @SideOnly(Side.CLIENT)
    private void initializeAccelerateAreaBox() {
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
            final float partialTicks = Minecraft.getMinecraft().getRenderPartialTicks();
            final double playerX = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks;
            final double playerY = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks;
            final double playerZ = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks;
            // offset rendering position relative to player camera position
            GlStateManager.translate(-playerX + pos.getX(), -playerY + pos.getY(), -playerZ + pos.getZ());
            final int color = TJValues.VC[this.tier];
            GlStateManager.color((color >> 16) / 255f, (color >> 8) / 255f, color / 255f, 0.3f);

            TJRenderUtil.drawCube(this.tier, 0, 1);
            GlStateManager.popAttrib();
            GlStateManager.popMatrix();
        });
    }

    @SideOnly(Side.CLIENT)
    private void removeAccelerateAreaBox() {
        final String key = this.getMetaFullName() + "." + this.getPos() + "." + this.getWorld().provider.getDimension();
        RenderEventHandler.removeFromRenderWorldLastEvent(key);
    }

    @Override
    public void receiveCustomData(int dataId, PacketBuffer buf) {
        super.receiveCustomData(dataId, buf);
        if (dataId == 1) {
            this.isActive = buf.readBoolean();
        } else if (dataId == 2) {
            this.tier = buf.readInt();
        } else if (dataId == 20) {
            final boolean value = buf.readBoolean();
            final UUID uuid = buf.readUniqueId();
            this.setPlayerToSeeBoundingBox(value, uuid);
        }
        this.scheduleRenderUpdate();
    }

    @Override
    public void writeInitialSyncData(PacketBuffer buf) {
        super.writeInitialSyncData(buf);
        buf.writeInt(this.tier);
        buf.writeBoolean(this.isActive);
        buf.writeBoolean(this.inverted);
    }

    @Override
    public void receiveInitialSyncData(PacketBuffer buf) {
        super.receiveInitialSyncData(buf);
        this.tier = buf.readInt();
        this.isActive = buf.readBoolean();
        this.inverted = buf.readBoolean();
    }

    protected void setActive(boolean active) {
        this.isActive = active;
        if (!this.getWorld().isRemote) {
            this.writeCustomData(1, buf -> buf.writeBoolean(active));
            this.markDirty();
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setInteger("Tier", this.tier);
        data.setBoolean("IsActive", this.isActive);
        data.setBoolean("Inverted", this.inverted);
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        this.tier = data.getInteger("Tier");
        this.isActive = data.getBoolean("IsActive");
        this.inverted = data.getBoolean("Inverted");
    }

    @Override
    public void onLink(MetaTileEntity tileEntity) {
        if (tileEntity instanceof MetaTileEntityLargeWorldAccelerator) {
            final MetaTileEntityLargeWorldAccelerator accelerator = (MetaTileEntityLargeWorldAccelerator) tileEntity;
            this.tier = GAUtility.getTierByVoltage(accelerator.getVoltageTier());
            this.metaTileEntity = tileEntity;
        } else this.tier = 0;
        if (!this.getWorld().isRemote) {
            this.writeCustomData(2, buf -> buf.writeInt(this.tier));
            this.markDirty();
        }
    }

    public boolean isRedStonePowered() {
        return !this.isInverted() == this.redStonePowered;
    }

    public boolean isInverted() {
        return inverted;
    }

    public void setInverted(boolean inverted) {
        this.inverted = inverted;
    }
}
