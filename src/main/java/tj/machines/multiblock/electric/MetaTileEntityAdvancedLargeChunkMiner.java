package tj.machines.multiblock.electric;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import gregicadditions.GAMaterials;
import gregicadditions.GAValues;
import gregicadditions.Gregicality;
import gregicadditions.client.ClientHandler;
import gregicadditions.item.GAMetaBlocks;
import gregicadditions.item.components.MotorCasing;
import gregicadditions.item.metal.MetalCasing2;
import gregicadditions.machines.multi.simple.LargeSimpleRecipeMapMultiblockController;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.Widget;
import gregtech.api.gui.widgets.AdvancedTextWidget;
import gregtech.api.metatileentity.MTETrait;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntityHolder;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.multiblock.BlockPattern;
import gregtech.api.multiblock.FactoryBlockPattern;
import gregtech.api.multiblock.PatternMatchContext;
import gregtech.api.recipes.RecipeMaps;
import gregtech.api.render.ICubeRenderer;
import gregtech.api.unification.material.Materials;
import gregtech.api.util.function.BooleanConsumer;
import gregtech.common.blocks.MetaBlocks;
import gregtech.common.items.MetaItems;
import gregtech.common.sound.GTSoundEvents;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.lwjgl.opengl.GL11;
import tj.TJValues;
import tj.blocks.BlockSolidCasings;
import tj.blocks.TJMetaBlocks;
import tj.event.RenderEventHandler;
import tj.mui.TJTextureArea;
import tj.mui.widgets.ButtonWidget;
import tj.mui.widgets.WidgetTabBuilder;
import tj.machines.controllers.TJMultiblockControllerBase;
import tj.machines.controllers.GUIDisplayBuilder;
import tj.capability.IProgressBar;
import tj.capability.ProgressBar;
import tj.capability.impl.handler.IMinerHandler;
import tj.capability.impl.workable.MinerWorkableHandler;
import tj.mui.TJGuiTextures;
import tj.items.handlers.LargeItemStackHandler;
import tj.mui.widgets.impl.TJPhantomItemSlotWidget;
import tj.mui.widgets.impl.TJToggleButtonWidget;
import tj.mui.widgets.impl.PanelWidgetGroup;
import tj.rendering.TJRenderUtil;
import tj.textures.TJTextures;
import tj.util.EnumFacingHelper;
import tj.util.TJFluidUtils;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.UnaryOperator;

import static gregicadditions.capabilities.GregicAdditionsCapabilities.MAINTENANCE_HATCH;
import static gregtech.api.metatileentity.multiblock.MultiblockAbility.*;


public class MetaTileEntityAdvancedLargeChunkMiner extends TJMultiblockControllerBase implements IMinerHandler, IProgressBar {

    private static final MultiblockAbility<?>[] ALLOWED_ABILITIES = {IMPORT_ITEMS, EXPORT_ITEMS, IMPORT_FLUIDS, EXPORT_FLUIDS, INPUT_ENERGY, MAINTENANCE_HATCH};
    private final MinerWorkableHandler workableHandler = new MinerWorkableHandler(this);
    private final int fortune;
    private final int tier;
    private final Set<UUID> playersSeeBoundingBox = new HashSet<>();
    private FluidStack drillingFluid = Materials.DrillingFluid.getFluid(1);
    private int currentTier;

    public MetaTileEntityAdvancedLargeChunkMiner(ResourceLocation metaTileEntityId, int tier) {
        super(metaTileEntityId);
        this.fortune = tier + tier;
        this.tier = tier;
        this.reinitializeStructurePattern();
    }

    @Override
    public MetaTileEntity createMetaTileEntity(MetaTileEntityHolder holder) {
        return new MetaTileEntityAdvancedLargeChunkMiner(this.metaTileEntityId, this.tier);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        tooltip.add(I18n.format("tj.multiblock.advanced_large_miner.description"));
        tooltip.add(I18n.format("tj.multiblock.advanced_large_miner.crushed"));
        tooltip.add(I18n.format("tj.multiblock.drilling_rig.voltage", GAValues.VN[this.tier], GAValues.VN[14]));
        tooltip.add(I18n.format("gtadditions.machine.miner.multi.description", this.getDiameter(), this.getDiameter(), this.getFortuneLvl()));
        tooltip.add(I18n.format("gtadditions.machine.miner.fluid_usage", 1 << this.getDiameter() - 1, this.drillingFluid.getLocalizedName()));
        tooltip.add(I18n.format("gregtech.multiblock.large_miner.block_per_tick", 1 << this.getDiameter() - 1));
    }

    @Override
    protected IItemHandlerModifiable createImportItemHandler() {
        return new LargeItemStackHandler(60, 1);
    }

    @Override
    protected boolean checkStructureComponents(List<IMultiblockPart> parts, Map<MultiblockAbility<Object>, List<Object>> abilities) {
        return abilities.containsKey(EXPORT_ITEMS) && abilities.containsKey(MultiblockAbility.INPUT_ENERGY) && abilities.containsKey(IMPORT_FLUIDS) &&
                super.checkStructureComponents(parts, abilities);
    }

    @Override
    protected boolean shouldUpdate(MTETrait trait) {
        return false;
    }

    @Override
    protected void updateFormedValid() {
        if (this.currentTier < this.tier) return;
        if (((this.getProblems() >> 5) & 1) != 0)
            this.workableHandler.update();
    }

    @Override
    protected void mainDisplayTab(List<Widget> widgetGroup) {
        super.mainDisplayTab(widgetGroup);
        widgetGroup.add(new TJToggleButtonWidget(175, 151, 18, 18, TJGuiTextures.TOGGLE_RESET_BUTTON, () -> false, this.workableHandler::setDone)
                .addHoverTooltip("machine.universal.toggle.reset.disabled"));
    }

    @Override
    protected void addDisplayText(GUIDisplayBuilder builder) {
        super.addDisplayText(builder);
        if (!this.isStructureFormed()) return;
        builder.addVoltageInLine(this.getInputEnergyContainer())
                .addEnergyInputLine(this.getInputEnergyContainer(), this.workableHandler.getEnergyPerTick())
                .addTranslationLine("tj.multiblock.advanced_large_miner.chunk_index", this.workableHandler.getChunkIndex() + 1,
                        this.workableHandler.getChunkSize())
                .addTextComponent(AdvancedTextWidget.withButton(new TextComponentTranslation(this.workableHandler.isSilkTouch() ?
                        "tj.multiblock.advanced_large_miner.silktouch_true" : "tj.multiblock.advanced_large_miner.silktouch_false")
                        .setStyle(new Style().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                new TextComponentTranslation("tj.multiblock.advanced_large_miner.silktouch")))),
                        this.workableHandler.isSilkTouch() ? "silkTouch:true" : "silkTouch:false"))
                .addTextComponent(AdvancedTextWidget.withButton(new TextComponentTranslation(this.workableHandler.isReset() ?
                        "tj.multiblock.advanced_large_miner.reset_true" : "tj.multiblock.advanced_large_miner.reset_false")
                        .setStyle(new Style().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                new TextComponentTranslation("tj.multiblock.advanced_large_miner.reset")))),
                        this.workableHandler.isReset() ? "reset:true" : "reset:false"))
                .addIsWorkingLine(this.workableHandler.isWorkingEnabled(), this.workableHandler.isActive(), this.workableHandler.getProgress(),
                        this.workableHandler.getMaxProgress(), 998)
                .addRecipeOutputLine(this.workableHandler, 999);
        if (this.workableHandler.isDone())
            builder.addTextComponent(new TextComponentTranslation("gregtech.multiblock.large_miner.done")
                    .setStyle(new Style().setColor(TextFormatting.GREEN)), 1000);
        if (this.workableHandler.isActive())
            builder.addTranslationLine("metaitem.linking.device.x", TJValues.thousandFormat.format(this.workableHandler.getX()))
                    .addTranslationLine("metaitem.linking.device.y", TJValues.thousandFormat.format(this.workableHandler.getY()))
                    .addTranslationLine("metaitem.linking.device.z", TJValues.thousandFormat.format(this.workableHandler.getZ()))
                    .addFluidInputLine(this.getImportFluidTank(), this.drillingFluid)
                    .addTranslationLine("gtadditions.machine.miner.fluid_usage", this.drillingFluid.amount, this.drillingFluid.getLocalizedName())
                    .addTranslationLine("gregtech.multiblock.large_miner.block_per_tick", this.workableHandler.getMiningSpeed());
    }

    @Override
    protected void handleDisplayClick(String componentData, Widget.ClickData clickData) {
        final String[] data = componentData.split(":");
        if (data[0].equals("silkTouch")) {
            this.workableHandler.setSilkTouch(!data[1].equals("true"));
        } else if (data[0].equals("reset")) {
            this.workableHandler.setReset(!data[1].equals("true"));
        }
    }

    @Override
    protected void addTabs(WidgetTabBuilder tabBuilder, EntityPlayer player) {
        super.addTabs(tabBuilder, player);
        tabBuilder.addTab("tj.multiblock.tab.filter", MetaItems.ITEM_FILTER.getStackForm(), tab -> {
            final PanelWidgetGroup oreDictFilterPanel = this.createOreDictFilterPanel();
            for (int i = 0; i < this.getImportItems().getSlots(); i++) {
                tab.add(new TJPhantomItemSlotWidget(10 + (18 * (i % 10)), 10 + (18 * (i / 10)), 18, 18, i, this.getImportItems(),
                        this.workableHandler::addItemToFilter, this.workableHandler::removeItemFromFilter)
                        .addBackgroundTextures(GuiTextures.SLOT, GuiTextures.FILTER_SLOT_OVERLAY)
                        .setPutItemsPredicate(this.workableHandler::containsItemFromFilter));
            }
            tab.add(new TJToggleButtonWidget(175, 151, 18, 18, TJGuiTextures.TOGGLE_ITEM_VOID_BUTTON,
                    this.workableHandler::isVoidItems, this.workableHandler::setVoidItems)
                    .addHoverTooltip(false, "machine.universal.toggle.item_voiding.disabled")
                    .addHoverTooltip(true, "machine.universal.toggle.item_voiding.enabled"));
            tab.add(new TJToggleButtonWidget(175, 169, 18, 18, GuiTextures.BUTTON_BLACKLIST,
                    this.workableHandler::isBlacklistBlock, this.workableHandler::setBlacklistBlock)
                    .addHoverTooltip(false, "tj.multiblock.advanced_large_miner.blacklist_block.disabled")
                    .addHoverTooltip(true, "tj.multiblock.advanced_large_miner.blacklist_block.enabled"));
            tab.add(new TJToggleButtonWidget(175, 191, 18, 18, TJGuiTextures.TOGGLE_BOX,
                    () -> this.playersSeeBoundingBox.contains(player.getUniqueID()), bool -> this.setPlayerToSeeBoundingBox(bool, player.getUniqueID()))
                    .addHoverTooltip("tj.multiblock.advanced_large_miner.mining_area_bounding_box"));
            tab.add(new TJToggleButtonWidget(175, 133, 18, 18,
                    oreDictFilterPanel::isPanelOpen, (BooleanConsumer) value -> {
                if (!value && oreDictFilterPanel.isPanelOpen()) {
                    oreDictFilterPanel.closePanel();
                } else if (value) {
                    oreDictFilterPanel.openPanel();
                }
            }).addHoverTooltip(MetaItems.ORE_DICTIONARY_FILTER.getStackForm().getDisplayName())
                    .addToggleTextures(GuiTextures.TOGGLE_BUTTON_BACK)
                    .addBackgroundTextures(TJTextureArea.item(MetaItems.ORE_DICTIONARY_FILTER.getStackForm())));
            tab.add(oreDictFilterPanel);
        });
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

    @Override
    protected BlockPattern createStructurePattern() {
        return this.tier == 0 ? null : FactoryBlockPattern.start()
                .aisle("F~~~F", "F~~~F", "CCCCC", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .aisle("~~~~~", "~~~~~", "CCCCC", "~XXX~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .aisle("~~~~~", "~~~~~", "CCMCC", "~XXX~", "~FFF~", "~FFF~", "~FFF~", "~~F~~", "~~F~~", "~~F~~")
                .aisle("~~~~~", "~~~~~", "CCCCC", "~XSX~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .aisle("F~~~F", "F~~~F", "CCCCC", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .where('S', this.selfPredicate())
                .where('C', statePredicate(this.getCasingState()))
                .where('X', statePredicate(this.getCasingState()).or(abilityPartPredicate(ALLOWED_ABILITIES)).or(multiiPartPredicate()))
                .where('M', LargeSimpleRecipeMapMultiblockController.motorPredicate())
                .where('F', statePredicate(this.getFrameState()))
                .where('~', tile -> true)
                .build();
    }

    public IBlockState getCasingState() {
        switch (this.tier) {
            case 5: return GAMetaBlocks.METAL_CASING_2.getState(MetalCasing2.CasingType.HSS_G);
            case 6: return GAMetaBlocks.METAL_CASING_2.getState(MetalCasing2.CasingType.HSS_S);
            case 7: return TJMetaBlocks.SOLID_CASING.getState(BlockSolidCasings.SolidCasingType.RUTHERFORDIUM_CASING);
            case 8: return TJMetaBlocks.SOLID_CASING.getState(BlockSolidCasings.SolidCasingType.DURANIUM_CASING);
            case 9: return TJMetaBlocks.SOLID_CASING.getState(BlockSolidCasings.SolidCasingType.SEABORGIUM_CASING);
            case 10: return TJMetaBlocks.SOLID_CASING.getState(BlockSolidCasings.SolidCasingType.BOHRIUM);
            case 11: return TJMetaBlocks.SOLID_CASING.getState(BlockSolidCasings.SolidCasingType.VIBRANIUM);
            case 12: return TJMetaBlocks.SOLID_CASING.getState(BlockSolidCasings.SolidCasingType.ADAMANTIUM);
            case 13: return TJMetaBlocks.SOLID_CASING.getState(BlockSolidCasings.SolidCasingType.HEAVY_QUARK_DEGENERATE_MATTER);
            case 14: return TJMetaBlocks.SOLID_CASING.getState(BlockSolidCasings.SolidCasingType.NEUTRONIUM);
            default: return GAMetaBlocks.METAL_CASING_2.getState(MetalCasing2.CasingType.BLACK_STEEL);
        }
    }

    public IBlockState getFrameState() {
        switch (this.tier) {
            case 5: return MetaBlocks.FRAMES.get(Materials.HSSG).getDefaultState();
            case 6: return MetaBlocks.FRAMES.get(Materials.HSSS).getDefaultState();
            case 7: return MetaBlocks.FRAMES.get(GAMaterials.Rutherfordium).getDefaultState();
            case 8: return MetaBlocks.FRAMES.get(Materials.Duranium).getDefaultState();
            case 9: return MetaBlocks.FRAMES.get(GAMaterials.Seaborgium).getDefaultState();
            case 10: return MetaBlocks.FRAMES.get(GAMaterials.Bohrium).getDefaultState();
            case 11: return MetaBlocks.FRAMES.get(GAMaterials.Vibranium).getDefaultState();
            case 12: return MetaBlocks.FRAMES.get(GAMaterials.Adamantium).getDefaultState();
            case 13: return MetaBlocks.FRAMES.get(GAMaterials.HeavyQuarkDegenerateMatter).getDefaultState();
            case 14: return MetaBlocks.FRAMES.get(GAMaterials.Neutronium).getDefaultState();
            default: return MetaBlocks.FRAMES.get(Materials.BlackSteel).getDefaultState();
        }
    }

    @Override
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        this.currentTier = context.getOrDefault("Motor", MotorCasing.CasingType.MOTOR_LV).getTier();
        this.workableHandler.initialize(this.getAbilities(IMPORT_ITEMS).size());
        this.drillingFluid = Materials.DrillingFluid.getFluid(1 << this.getTier() - 1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntity(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        super.renderMetaTileEntity(renderState, translation, pipeline);
        TJTextures.TJ_MULTIBLOCK_WORKABLE_OVERLAY.render(renderState, translation, pipeline, this.getFrontFacing(), this.workableHandler.isActive(),
                this.workableHandler.isHasProblems(), this.workableHandler.isWorkingEnabled());
        ClientHandler.CHUNK_MINER_OVERLAY.renderSided(EnumFacingHelper.getLeftFacingFrom(this.getFrontFacing()), renderState, translation, pipeline);
        ClientHandler.CHUNK_MINER_OVERLAY.renderSided(EnumFacingHelper.getRightFacingFrom(this.getFrontFacing()), renderState, translation, pipeline);
    }

    @Override
    public void clearMachineInventory(NonNullList<ItemStack> itemBuffer) {
        // Inventory used for filters. Don't drop anything.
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
    public ICubeRenderer getBaseTexture(IMultiblockPart sourcePart) {
        switch (this.tier) {
            case 5: return ClientHandler.HSS_G_CASING;
            case 6: return ClientHandler.HSS_S_CASING;
            case 7: return TJTextures.RUTHERFORDIUM;
            case 8: return TJTextures.DURANIUM;
            case 9: return TJTextures.SEABORGIUM;
            case 10: return TJTextures.BOHRIUM;
            case 11: return TJTextures.VIBRANIUM;
            case 12: return TJTextures.ADAMANTIUM;
            case 13: return TJTextures.HEAVY_QUARK_DEGENERATE_MATTER;
            case 14: return TJTextures.NEUTRONIUM;
            default: return ClientHandler.BLACK_STEEL_CASING;
        }
    }

    @Override
    public void setWorkingEnabled(boolean isActivationAllowed) {
        this.workableHandler.setWorkingEnabled(isActivationAllowed);
    }

    @Override
    public boolean isWorkingEnabled() {
        return this.workableHandler.isWorkingEnabled();
    }

    @Override
    public int getTier() {
        return this.currentTier;
    }

    @Override
    public int getFortuneLvl() {
        return this.fortune;
    }

    @Override
    public int getDiameter() {
        return this.tier;
    }

    @Override
    public FluidStack getDrillingFluid() {
        return this.drillingFluid;
    }

    @Override
    public int[][] getBarMatrix() {
        return new int[1][1];
    }

    @Override
    public void getProgressBars(Queue<UnaryOperator<ProgressBar.ProgressBarBuilder>> bars) {
        bars.add(bar -> bar.setProgress(this::getDrillingFluidAmount).setMaxProgress(this::getDrillingFluidCapacity)
                .setLocale("tj.multiblock.bars.fluid").setParams(() -> new Object[]{this.drillingFluid.getLocalizedName()})
                .setFluidStackSupplier(() -> this.drillingFluid));
    }

    private long getDrillingFluidAmount() {
        return TJFluidUtils.getFluidAmountFromTanks(this.drillingFluid, this.getImportFluidTank());
    }

    private long getDrillingFluidCapacity() {
        return TJFluidUtils.getFluidCapacityFromTanks(this.drillingFluid, this.getImportFluidTank());
    }

    @Override
    public String getRecipeUid() {
        return Gregicality.MODID + ":" + RecipeMaps.MACERATOR_RECIPES.getUnlocalizedName();
    }

    public int getMinerTier() {
        return this.tier;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public SoundEvent getSound() {
        return GTSoundEvents.MINER;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldPlaySound() {
        return isValid() && workableHandler.isActive() && isStructureFormed();
    }
}
