package tj.machines.multiblock.electric;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import gregicadditions.GAMaterials;
import gregicadditions.Gregicality;
import gregicadditions.client.ClientHandler;
import gregicadditions.item.components.MotorCasing;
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
import gregtech.api.recipes.Recipe;
import gregtech.api.recipes.RecipeMaps;
import gregtech.api.render.ICubeRenderer;
import gregtech.api.unification.OreDictUnifier;
import gregtech.api.unification.ore.OrePrefix;
import gregtech.api.util.function.BooleanConsumer;
import gregtech.common.blocks.MetaBlocks;
import gregtech.common.items.MetaItems;
import gregtech.common.sound.GTSoundEvents;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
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
import net.minecraftforge.registries.IForgeRegistryEntry;
import org.lwjgl.opengl.GL11;
import tj.TJValues;
import tj.blocks.BlockSolidCasings;
import tj.blocks.TJMetaBlocks;
import tj.event.RenderEventHandler;
import tj.mui.TJTextureArea;
import tj.mui.widgets.ButtonWidget;
import tj.mui.widgets.WidgetTabBuilder;
import tj.machines.controllers.GUIDisplayBuilder;
import tj.machines.controllers.TJMultiblockControllerBase;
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
import tj.util.pair.IntPair;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.UnaryOperator;

import static gregicadditions.capabilities.GregicAdditionsCapabilities.MAINTENANCE_HATCH;
import static gregtech.api.metatileentity.multiblock.MultiblockAbility.*;
import static gregtech.api.unification.material.type.Material.MATERIAL_REGISTRY;

public class MetaTileEntityVoidLargeAdvancedChunkMiner extends TJMultiblockControllerBase implements IMinerHandler, IProgressBar {

    private static final MultiblockAbility<?>[] ALLOWED_ABILITIES = {IMPORT_ITEMS, EXPORT_ITEMS, IMPORT_FLUIDS, EXPORT_FLUIDS, INPUT_ENERGY, MAINTENANCE_HATCH};
    private final InfiniteMinerWorkableHandler workableHandler = new InfiniteMinerWorkableHandler(this);
    private final Set<UUID> playersSeeBoundingBox = new HashSet<>();
    private FluidStack drillingFluid = GAMaterials.Taranium.getFluid(1);
    private int fortune;
    private int tier;

    public MetaTileEntityVoidLargeAdvancedChunkMiner(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Override
    public MetaTileEntity createMetaTileEntity(MetaTileEntityHolder holder) {
        return new MetaTileEntityVoidLargeAdvancedChunkMiner(this.metaTileEntityId);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        tooltip.add(I18n.format("tj.multiblock.advanced_large_miner.description"));
        tooltip.add(I18n.format("tj.multiblock.advanced_large_miner.crushed"));
    }

    @Override
    protected IItemHandlerModifiable createImportItemHandler() {
        return new LargeItemStackHandler(60, 1);
    }

    @Override
    protected boolean shouldUpdate(MTETrait trait) {
        return false;
    }

    @Override
    protected void updateFormedValid() {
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
                .addTranslationLine("tj.multiblock.advanced_large_miner.chunk_index",
                        TJValues.thousandFormat.format(this.workableHandler.getChunkIndex() + 1),
                        TJValues.thousandFormat.format(this.workableHandler.getChunkSize()))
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
        return FactoryBlockPattern.start()
                .aisle("F~~~F", "F~~~F", "CCCCC", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .aisle("~~~~~", "~~~~~", "CCCCC", "~XXX~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .aisle("~~~~~", "~~~~~", "CCMCC", "~XXX~", "~FFF~", "~FFF~", "~FFF~", "~~F~~", "~~F~~", "~~F~~")
                .aisle("~~~~~", "~~~~~", "CCCCC", "~XSX~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .aisle("F~~~F", "F~~~F", "CCCCC", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .where('S', this.selfPredicate())
                .where('C', statePredicate(this.getCasingState()))
                .where('X', statePredicate(this.getCasingState()).or(abilityPartPredicate(ALLOWED_ABILITIES)))
                .where('M', LargeSimpleRecipeMapMultiblockController.motorPredicate())
                .where('F', statePredicate(MetaBlocks.FRAMES.get(MATERIAL_REGISTRY.getObject("chaos")).getDefaultState()))
                .where('~', tile -> true)
                .build();
    }

    private IBlockState getCasingState() {
        return TJMetaBlocks.SOLID_CASING.getState(BlockSolidCasings.SolidCasingType.CHAOS_ALLOY);
    }

    @Override
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        this.tier = context.getOrDefault("Motor", MotorCasing.CasingType.MOTOR_LV).getTier();
        this.workableHandler.initialize(this.getAbilities(IMPORT_ITEMS).size());
        this.fortune = this.tier + this.tier;
        this.drillingFluid = GAMaterials.Taranium.getFluid(1 << this.getTier() - 1);
        this.writeCustomData(21, buffer -> buffer.writeInt(this.tier));
    }

    @Override
    public void invalidateStructure() {
        super.invalidateStructure();
        this.tier = 0;
        this.fortune = 0;
        this.writeCustomData(21, buffer -> buffer.writeInt(this.tier));
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart sourcePart) {
        return TJTextures.CHAOS_ALLOY;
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
        } else if (dataId == 21) {
            this.tier = buf.readInt();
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
    public void setWorkingEnabled(boolean isActivationAllowed) {
        this.workableHandler.setWorkingEnabled(isActivationAllowed);
    }

    @Override
    public boolean isWorkingEnabled() {
        return this.workableHandler.isWorkingEnabled();
    }

    @Override
    public int getFortuneLvl() {
        return this.fortune;
    }

    @Override
    public int getDiameter() {
        return this.getTier();
    }

    @Override
    public int getTier() {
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

    private static class InfiniteMinerWorkableHandler extends MinerWorkableHandler {

        public InfiniteMinerWorkableHandler(MetaTileEntity metaTileEntity) {
            super(metaTileEntity);
        }

        @Override
        protected <T extends IForgeRegistryEntry<T>> boolean addItemDrop(T type, int count, int meta) {
            if (type == null)
                return false;
            final Item item = type instanceof Item ? (Item) type : Item.getItemFromBlock((Block) type);
            final IntPair<ItemStack> stackPair = this.itemType.get(item);
            if (stackPair != null) {
                if (this.blacklist == (this.oreDictFilter.matchItemStack(stackPair.getValue()) != null))
                    return false;
                if (!this.silkTouch && OreDictUnifier.getPrefix(stackPair.getValue()) == OrePrefix.crushed) {
                    count = this.getFortune(stackPair.getKey());
                    stackPair.getValue().grow(count);
                    return false;
                } else stackPair.getValue().grow(count);
            } else {
                ItemStack itemStack = type instanceof Block ? new ItemStack((Block) type, count, meta) : new ItemStack((Item) type, count, meta);
                if (!this.silkTouch && this.handler.getFortuneLvl() > 1) {
                    final Recipe recipe = RecipeMaps.MACERATOR_RECIPES.findRecipe(Long.MAX_VALUE, Collections.singletonList(itemStack),
                            Collections.emptyList(), 0);
                    if (recipe != null) {
                        itemStack = recipe.getResultItemOutputs(Integer.MAX_VALUE, this.metaTileEntity.getWorld().rand, this.handler.getTier()).get(0).copy();
                        final int originalCount = itemStack.getCount();
                        if (OreDictUnifier.getPrefix(itemStack) == OrePrefix.crushed && this.blacklist == (this.oreDictFilter.matchItemStack(itemStack) == null)) {
                            itemStack.setCount(this.getFortune(originalCount));
                            this.itemType.put(item, IntPair.of(originalCount, itemStack));
                            this.itemOutputs.add(itemStack);
                            return false;
                        }
                    }
                }
                if (this.blacklist == (this.oreDictFilter.matchItemStack(itemStack) != null))
                    return false;
                this.itemType.put(item, IntPair.of(itemStack.getCount(), itemStack));
                this.itemOutputs.add(itemStack);
            }
            return true;
        }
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
