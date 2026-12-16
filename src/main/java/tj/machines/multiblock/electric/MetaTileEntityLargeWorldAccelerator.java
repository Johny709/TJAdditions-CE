package tj.machines.multiblock.electric;

import codechicken.lib.raytracer.CuboidRayTraceResult;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import gregtech.api.gui.GuiTextures;
import gregtech.api.metatileentity.MTETrait;
import gregtech.api.util.function.BooleanConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import tj.TJConfig;
import tj.TJValues;
import tj.event.RenderEventHandler;
import tj.integration.ae2.ITickSetter;
import tj.mui.TJGuiUtils;
import tj.mui.TJTextureArea;
import tj.mui.widgets.WidgetTabBuilder;
import tj.capability.impl.workable.AcceleratorWorkableHandler;
import tj.machines.controllers.TJMultiblockControllerBase;
import tj.machines.controllers.GUIDisplayBuilder;
import tj.capability.*;
import tj.mui.TJGuiTextures;
import tj.mui.widgets.impl.*;
import tj.items.TJMetaItems;
import tj.machines.AcceleratorBlacklist;
import tj.machines.singleblock.MetaTileEntityAcceleratorAnchorPoint;
import gregicadditions.GAValues;
import gregicadditions.client.ClientHandler;
import gregicadditions.item.GAMetaBlocks;
import gregicadditions.item.components.EmitterCasing;
import gregicadditions.item.components.FieldGenCasing;
import gregicadditions.item.metal.MetalCasing2;
import gregicadditions.machines.multi.simple.LargeSimpleRecipeMapMultiblockController;
import gregtech.api.block.machines.BlockMachine;
import gregtech.api.gui.Widget;
import gregtech.api.gui.widgets.*;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntityHolder;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.multiblock.BlockPattern;
import gregtech.api.multiblock.FactoryBlockPattern;
import gregtech.api.multiblock.PatternMatchContext;
import gregtech.api.render.ICubeRenderer;
import gregtech.api.render.Textures;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import tj.rendering.TJRenderUtil;
import tj.util.TJFluidUtils;
import tj.util.TJItemUtils;
import tj.util.text.TextUtils;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import static gregicadditions.capabilities.GregicAdditionsCapabilities.MAINTENANCE_HATCH;
import static gregtech.api.metatileentity.multiblock.MultiblockAbility.IMPORT_FLUIDS;
import static gregtech.api.metatileentity.multiblock.MultiblockAbility.INPUT_ENERGY;
import static gregtech.api.gui.GuiTextures.*;
import static gregtech.api.gui.widgets.AdvancedTextWidget.withButton;
import static gregtech.api.unification.material.Materials.UUMatter;

public class MetaTileEntityLargeWorldAccelerator extends TJMultiblockControllerBase implements AcceleratorBlacklist,
        LinkPos,
        LinkEvent,
        IParallelController,
        IProgressBar,
        ITickSetter {

    private static final FluidStack UUMATTER = UUMatter.getFluid(1);
    private static final MultiblockAbility<?>[] ALLOWED_ABILITIES = {INPUT_ENERGY, IMPORT_FLUIDS, MAINTENANCE_HATCH};
    private final AcceleratorWorkableHandler workableHandler = new AcceleratorWorkableHandler(this);
    private final Set<UUID> playersSeeBoundingBox = new HashSet<>();
    private int tier;
    private final int pageSize = 4;
    private int pageIndex;

    public MetaTileEntityLargeWorldAccelerator(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Override
    public MetaTileEntity createMetaTileEntity(MetaTileEntityHolder holder) {
        return new MetaTileEntityLargeWorldAccelerator(this.metaTileEntityId);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        tooltip.add(I18n.format("tj.multiblock.large_world_accelerator.description"));
        tooltip.add(I18n.format("metaitem.item.linking.device.link.from"));
        tooltip.add("§f§n" + I18n.format("gregtech.machine.world_accelerator.mode.entity") + "§r§e§l -> §r§7" +
                I18n.format("tj.multiblock.world_accelerator.mode.entity.description"));
        tooltip.add("§f§n" + I18n.format("gregtech.machine.world_accelerator.mode.tile") + "§r§e§l -> §r§7" +
                I18n.format("tj.multiblock.world_accelerator.mode.tile.description"));
        tooltip.add("§f§n" + I18n.format("tj.multiblock.large_world_accelerator.mode.GT") + "§r§e§l -> §r§7" +
                I18n.format("tj.multiblock.large_world_accelerator.mode.GT.description"));
    }

    @Override
    protected boolean shouldUpdate(MTETrait trait) {
        return false;
    }

    @Override
    protected void updateFormedValid() {
        if (this.getOffsetTimer() > 100 && ((this.getProblems() >> 5) & 1) != 0)
            this.workableHandler.update();
    }

    @Override
    protected boolean checkStructureComponents(List<IMultiblockPart> parts, Map<MultiblockAbility<Object>, List<Object>> abilities) {
        return abilities.containsKey(INPUT_ENERGY) && super.checkStructureComponents(parts, abilities);
    }

    @Override
    protected void addDisplayText(GUIDisplayBuilder builder) {
        super.addDisplayText(builder);
        if (!this.isStructureFormed()) return;
        final boolean randomTick = this.workableHandler.getAcceleratorMode() == AcceleratorWorkableHandler.AcceleratorMode.RANDOM_TICK;
        final boolean tileEntity = this.workableHandler.getAcceleratorMode() == AcceleratorWorkableHandler.AcceleratorMode.TILE_ENTITY;
        builder.addVoltageInLine(this.inputEnergyContainer)
                .addVoltageTierLine(this.tier)
                .addEnergyInputLine(this.inputEnergyContainer, this.workableHandler.getEnergyPerTick(), this.workableHandler.getMaxProgress())
                .addFluidInputLine(this.importFluidTank, UUMATTER, this.workableHandler.getFluidConsumption(), this.workableHandler.getMaxProgress())
                .customLine(text -> text.addTextComponent(randomTick ?
                        new TextComponentTranslation("gregtech.machine.world_accelerator.mode.entity") :
                        tileEntity ? new TextComponentTranslation("gregtech.machine.world_accelerator.mode.tile") :
                                new TextComponentTranslation("tj.multiblock.large_world_accelerator.mode.GT")))
                .addIsWorkingLine(this.workableHandler.isWorkingEnabled(), this.workableHandler.isActive(), this.workableHandler.getProgress(),
                        this.workableHandler.getMaxProgress());
    }

    @Override
    protected int getExtended() {
        return 18;
    }

    @Override
    protected void addTabs(WidgetTabBuilder tabBuilder, EntityPlayer player) {
        super.addTabs(tabBuilder, player);
        final int[] searchResults = new int[1];
        final int[] patternFlags = new int[9];
        final String[] search = {""};
        tabBuilder.addTab("tj.multiblock.tab.linked_entities_display", TJMetaItems.LINKING_DEVICE.getStackForm(), tab -> {
            final NewTextFieldWidget<?> textFieldWidgetRename = new NewTextFieldWidget<>(12, 20, 159, 13)
                    .setValidator(TJValues::validatorAny)
                    .setBackgroundText("machine.universal.toggle.rename.entry")
                    .addHoverTooltip("machine.universal.toggle.rename.entry")
                    .setTextResponder(this.workableHandler::renameLink)
                    .setMaxStringLength(256);

            final PanelWidgetGroup entitySearchPanel = new PanelWidgetGroup(112, 47, 60, 92, BORDERED_BACKGROUND);
            final PanelWidgetGroup entityRenamePanel = new PanelWidgetGroup(0, 61, 182, 60, BORDERED_BACKGROUND);
            tab.add(new ScrollingWidgetGroup<>(10, -11, 185, 142)
                    .setResetScrollOnSizeChange(true)
                    .addSubWidget(new AdvancedDisplayWidget(0, 0, this.addDisplayLinkedEntities(searchResults, patternFlags, search), 0xFFFFFF)
                            .addClickHandler(this.handleLinkedDisplayClick(entityRenamePanel, textFieldWidgetRename))
                            .setMaxWidthLimit(180)));
            tab.add(new TJToggleButtonWidget(175, this.getOffsetY(86), 18, 18, entitySearchPanel::isPanelOpen,
                    (BooleanConsumer) value -> {
                if (!value && entitySearchPanel.isPanelOpen()) {
                    entitySearchPanel.closePanel();
                } else if (value) {
                    entitySearchPanel.openPanel();
                }
            }).addHoverTooltip("machine.universal.search.settings")
                    .addToggleTextures(TOGGLE_BUTTON_BACK, // infinity bimetal gear
                            TJTextureArea.item(TJItemUtils.getItemStackFromName("enderio:item_material", 1, 11))));
            tab.add(new NewTextFieldWidget<>(7, this.getOffsetY(86), 162, 18, true, () -> search[0],
                    (s, id) -> search[0] = s)
                    .setValidator(TJValues::validatorAny)
                    .setBackgroundText("machine.universal.search")
                    .addHoverTooltip("machine.universal.search")
                    .setMaxStringLength(256)
                    .setUpdateOnTyping(true));
            tab.add(new TJToggleButtonWidget(175, 133, 18, 18, TJGuiTextures.TOGGLE_BOX,
                    () -> this.playersSeeBoundingBox.contains(player.getUniqueID()), bool -> this.setPlayerToSeeBoundingBox(player.getUniqueID()))
                    .addHoverTooltip("tj.multiblock.large_world_accelerator.linking_area_box"));
            TJGuiUtils.addSearchTextWidgets(entitySearchPanel, patternFlags);
            this.createEntityRenamePanel(entityRenamePanel, textFieldWidgetRename);
            tab.add(entitySearchPanel);
            tab.add(entityRenamePanel);
        });
    }

    @Override
    protected void mainDisplayTab(List<Widget> widgetGroup) {
        super.mainDisplayTab(widgetGroup);
        final PanelWidgetGroup tickPanelGroup = TJGuiUtils.createTickPanel(this);
        widgetGroup.add(new NewTextFieldWidget<>(7, this.getOffsetY(86), 162, 18, true,
                () -> String.valueOf(this.workableHandler.getMaxProgress()),
                (maxProgress, id) -> this.setTickTime(Long.parseLong(maxProgress)))
                .setValidator(TJValues::validatorPositiveNumber)
                .addHoverTooltip("machine.universal.ticks.operation")
                .setUpdateOnTyping(true)
                .setMaxStringLength(11)
                .setDynamicHoverTooltip(Side.SERVER, textBuilder -> textBuilder.addLine(TextUtils.lang("machine.universal.tick.speed",
                        this.workableHandler.getMaxProgress()))));
        widgetGroup.add(new TJToggleButtonWidget(175, this.getOffsetY(86), 18, 18, tickPanelGroup::isPanelOpen,
                (BooleanConsumer) value -> {
            if (!value && tickPanelGroup.isPanelOpen()) {
                tickPanelGroup.closePanel();
            } else if (value) {
                tickPanelGroup.openPanel();
            }
        }).addToggleTextures(GuiTextures.TOGGLE_BUTTON_BACK, // infinity bimetal gear
                        TJTextureArea.item(TJItemUtils.getItemStackFromName("enderio:item_material", 1, 11)))
                .addHoverTooltip("tj.machine.universal.ticks.operation_configure"));
        widgetGroup.add(new TJToggleButtonWidget(175, 151, 18, 18, TJGuiTextures.TOGGLE_RESET_BUTTON, () -> false, this.workableHandler::setReset)
                .addHoverTooltip("machine.universal.toggle.reset.disabled"));
        widgetGroup.add(tickPanelGroup);
    }

    private void createEntityRenamePanel(PanelWidgetGroup entityRenamePanel, NewTextFieldWidget<?> textFieldRename) {
        entityRenamePanel.addWidget(new TJToggleButtonWidget(10, 35, 81, 18, () -> false, (BooleanConsumer) b ->
                entityRenamePanel.closePanel())
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("machine.universal.cancel")));
        entityRenamePanel.addWidget(new TJToggleButtonWidget(91, 35, 81, 18, () -> false, (BooleanConsumer) b -> {
            textFieldRename.triggerResponse();
            entityRenamePanel.closePanel();
        }).addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("machine.universal.ok")));
        entityRenamePanel.addWidget(new TJImageWidget(10, 15, 162, 18, DISPLAY));
        entityRenamePanel.addWidget(new AdvancedTextWidget(45, 4, (textList) -> {
            final int index = textFieldRename.getTextId().lastIndexOf(":");
            final String entry = textFieldRename.getTextId().substring(0, index);
            textList.add(new TextComponentTranslation("machine.universal.renaming", entry));
        }, 0x404040));
        entityRenamePanel.addWidget(textFieldRename);
    }

    private Consumer<GUIDisplayBuilder> addDisplayLinkedEntities(int[] searchResults, int[] flags, String[] search) {
        return (builder) -> {
            builder.addTranslationLine("tj.multiblock.large_world_accelerator.linked", searchResults[0], this.workableHandler.getEntityLinkName().length);
            int results = 0;
            final boolean emptySearch = search[0].isEmpty();
            final Pattern pattern = emptySearch ? null : Pattern.compile(search[0], TJValues.getFlags(flags));
            for (int i = 0; i < this.workableHandler.getEntityLinkName().length; i++) {
                if (this.workableHandler.getEntityLinkName()[i] == null || this.workableHandler.getEntityLinkBlockPos()[i] == null) {
                    if (!emptySearch) continue;
                    builder.addTextComponent(new TextComponentString(": [§a" + ++results + "§r] ")
                            .appendSibling(new TextComponentTranslation("metaitem.fluid_cell.empty")
                                    .setStyle(new Style().setColor(TextFormatting.GRAY))));
                    continue;
                }
                final String name = this.workableHandler.getEntityLinkName()[i];
                if (!emptySearch && !pattern.matcher(name).find()) continue;

                final BlockPos pos = this.workableHandler.getEntityLinkBlockPos()[i];
                final MetaTileEntity metaTileEntity = BlockMachine.getMetaTileEntity(this.getWorld(), pos);
                final boolean isMetaTileEntity = metaTileEntity != null;

                builder.addTextComponent(new TextComponentString(": [§a" + ++results + "§r] ")
                        .appendSibling(new TextComponentString(name)
                                .setStyle(new Style().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentTranslation(name)
                                        .appendText("\n")
                                        .appendSibling(new TextComponentTranslation("machine.universal.linked.entity.radius",
                                                TJValues.thousandFormat.format(isMetaTileEntity && metaTileEntity instanceof MetaTileEntityAcceleratorAnchorPoint ? this.tier : 0),
                                                TJValues.thousandFormat.format(isMetaTileEntity && metaTileEntity instanceof MetaTileEntityAcceleratorAnchorPoint ? this.tier : 0)))
                                        .appendText("\n")
                                        .appendSibling(new TextComponentTranslation("tj.machine.universal.linked.pos", TJValues.thousandFormat.format(pos.getX()),
                                                TJValues.thousandFormat.format(pos.getY()), TJValues.thousandFormat.format(pos.getZ()))))))))
                        .addTextComponent(new TextComponentString(" ")
                                .appendSibling(withButton(new TextComponentTranslation("machine.universal.linked.remove"), "remove:" + i))
                                .appendText(" ")
                                .appendSibling(withButton(new TextComponentTranslation("machine.universal.linked.rename"), "rename:" + name + ":" + i)));
            }
            searchResults[0] = results;
        };
    }

    private BiConsumer<String, Widget.ClickData> handleLinkedDisplayClick(PanelWidgetGroup entityRenamePanel, NewTextFieldWidget<?> textFieldWidget) {
        return (componentData, clickData) -> {
            final String[] component = componentData.split(":");
            switch (component[0]) {
                case "leftPage":
                    if (this.pageIndex > 0)
                        this.pageIndex -= this.pageSize;
                    break;
                case "rightPage":
                    if (this.pageIndex < this.workableHandler.getEntityLinkBlockPos().length - this.pageSize)
                        this.pageIndex += this.pageSize;
                    break;
                case "remove":
                    int i = Integer.parseInt(component[1]);
                    int index = workableHandler.getLinkData().getInteger("I");
                    this.workableHandler.getLinkData().setInteger("I", index + 1);
                    this.workableHandler.removePositon(i);
                    break;
                case "rename":
                    textFieldWidget.setTextId(component[1] + ":" + component[2]);
                    entityRenamePanel.openPanel();
                    break;
            }
        };
    }

    @Override
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        final FieldGenCasing.CasingType fieldGen = context.getOrDefault("FieldGen", FieldGenCasing.CasingType.FIELD_GENERATOR_LV);
        final EmitterCasing.CasingType emitter = context.getOrDefault("Emitter", EmitterCasing.CasingType.EMITTER_LV);
        this.tier = Math.min(fieldGen.getTier(), emitter.getTier());
        this.workableHandler.initialize(1);
    }

    @Override
    protected BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start()
                .aisle("#C#", "CEC", "#C#")
                .aisle("CEC", "EFE", "CEC")
                .aisle("#C#", "CSC", "#C#")
                .setAmountAtLeast('L', 2)
                .where('S', selfPredicate())
                .where('L', statePredicate(this.getCasingState()))
                .where('C', statePredicate(this.getCasingState()).or(abilityPartPredicate(ALLOWED_ABILITIES)))
                .where('F', LargeSimpleRecipeMapMultiblockController.fieldGenPredicate())
                .where('E', LargeSimpleRecipeMapMultiblockController.emitterPredicate())
                .where('#', (tile) -> true)
                .build();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntity(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        super.renderMetaTileEntity(renderState, translation, pipeline);
        Textures.AMPLIFAB_OVERLAY.render(renderState, translation, pipeline, getFrontFacing(), this.workableHandler.isActive());
    }

    @Override
    public boolean onScrewdriverClick(EntityPlayer playerIn, EnumHand hand, EnumFacing facing, CuboidRayTraceResult hitResult) {
        return this.workableHandler.onScrewDriverClick(playerIn, hand, facing, hitResult);
    }

    private void setPlayerToSeeBoundingBox(UUID uuid) {
        if (this.playersSeeBoundingBox.contains(uuid)) {
            this.playersSeeBoundingBox.remove(uuid);
        } else this.playersSeeBoundingBox.add(uuid);
        if (!this.getWorld().isRemote) {
            this.writeCustomData(20, buffer -> buffer.writeUniqueId(uuid));
            this.markDirty();
        }
    }

    @Override
    public void receiveCustomData(int dataId, PacketBuffer buf) {
        super.receiveCustomData(dataId, buf);
        if (dataId == 20) {
            final UUID uuid = buf.readUniqueId();
            this.setPlayerToSeeBoundingBox(uuid);
        }
    }

    @Override
    public void onAttached() {
        super.onAttached();
        if (this.getWorld() != null && this.getWorld().isRemote)
            this.initializeLinkingBoundingBox();
    }

    @Override
    public void onRemoval() {
        super.onRemoval();
        if (this.getWorld() == null) return;
        if (this.getWorld().isRemote) {
            this.removeLinkingBoundingBox();
        } else this.workableHandler.setLinkedEntitiesPos(null);
    }

    @SideOnly(Side.CLIENT)
    private void initializeLinkingBoundingBox() {
        final String key = this.getMetaFullName() + "." + this.getPos() + "." + this.getWorld().provider.getDimension();
        RenderEventHandler.addToRenderWorldLastEvent(key, event -> {
            final EntityPlayer player = Minecraft.getMinecraft().player;
            if (player == null) return;
            if (!this.playersSeeBoundingBox.contains(player.getUniqueID())) return;
            if (player.getEntityWorld().provider.getDimension() != this.getWorld().provider.getDimension()) return;

            GlStateManager.pushMatrix();
            GlStateManager.pushAttrib();
            GlStateManager.disableCull();
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();

            final float partialTicks = Minecraft.getMinecraft().getRenderPartialTicks();
            final double playerX = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks;
            final double playerY = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks;
            final double playerZ = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks;
            // offset rendering position relative to player camera position
            GlStateManager.translate(-playerX, -playerY, -playerZ);
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.glLineWidth(8);

            for (int i = 0; i < this.workableHandler.getEntityLinkBlockPos().length; i++) {
                final BlockPos linkPos = this.workableHandler.getEntityLinkBlockPos()[i];
                if (linkPos == null) continue;
                TJRenderUtil.drawLineBetweenBlocks(this.getPos(), linkPos);
                GlStateManager.glLineWidth(2);
                GlStateManager.disableDepth();
                TJRenderUtil.drawBlockLineOverlay(linkPos);
                GlStateManager.enableDepth();
                GlStateManager.glLineWidth(8);
            }
            GlStateManager.popAttrib();
            GlStateManager.popMatrix();
        });
    }

    @SideOnly(Side.CLIENT)
    private void removeLinkingBoundingBox() {
        final String key = this.getMetaFullName() + "." + this.getPos() + "." + this.getWorld().provider.getDimension();
        RenderEventHandler.removeFromRenderWorldLastEvent(key);
    }

    private IBlockState getCasingState() {
        return GAMetaBlocks.METAL_CASING_2.getState(MetalCasing2.CasingType.TRITANIUM);
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart iMultiblockPart) {
        return ClientHandler.TRITANIUM_CASING;
    }

    @Override
    public int getRange() {
        return TJConfig.largeWorldAccelerator.baseRange + TJConfig.largeWorldAccelerator.additionalRange * tier;
    }

    @Override
    public int getPosSize() {
        return this.workableHandler.getEntityLinkBlockPos().length;
    }

    @Override
    public BlockPos getPos(int i) {
        return this.workableHandler.getEntityLinkBlockPos()[i];
    }

    @Override
    public void setPos(String name, BlockPos pos, EntityPlayer player, World world, int index) {
        name = this.checkDuplicateNames(name, 1);
        this.workableHandler.setPosition(index, name, pos);
    }

    private String checkDuplicateNames(String name, int count) {
        if (!Arrays.asList(this.workableHandler.getEntityLinkName()).contains(name))
            return name;
        if (count > 1) {
            String[] split = name.split(" ");
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < split.length - 1; i++) {
                builder.append(split[i]);
                if (i < split.length - 2)
                    builder.append(" ");
            }
            name = builder.toString();
        }
        name = name + " (" + count + ")";
        return this.checkDuplicateNames(name, ++count);
    }

    @Override
    public World world() {
        return this.getWorld();
    }

    @Override
    public int getPageIndex() {
        return this.pageIndex;
    }

    @Override
    public int getPageSize() {
        return this.pageSize;
    }

    @Override
    public void setLinkData(NBTTagCompound linkData) {
        this.workableHandler.setLinkData(linkData);
    }

    @Override
    public NBTTagCompound getLinkData() {
        return this.workableHandler.getLinkData();
    }

    @Override
    public void onLink(MetaTileEntity tileEntity) {}

    @Override
    public long getMaxEUt() {
        return this.inputEnergyContainer.getInputVoltage();
    }

    @Override
    public int getEUBonus() {
        return -1;
    }

    @Override
    public long getTotalEnergyConsumption() {
        return this.workableHandler.getEnergyPerTick();
    }

    @Override
    public long getVoltageTier() {
        return GAValues.V[this.tier];
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing side) {
        if (capability == TJCapabilities.CAPABILITY_LINK_POS)
            return TJCapabilities.CAPABILITY_LINK_POS.cast(this);
        if (capability == TJCapabilities.CAPABILITY_PARALLEL_CONTROLLER)
            return TJCapabilities.CAPABILITY_PARALLEL_CONTROLLER.cast(this);
        return super.getCapability(capability, side);
    }

    @Override
    public int[][] getBarMatrix() {
        return new int[1][1];
    }

    @Override
    public void getProgressBars(Queue<UnaryOperator<ProgressBar.ProgressBarBuilder>> bars) {
        bars.add(bar -> bar.setProgress(this::getUUMatterAmount).setMaxProgress(this::getUUMatterCapacity)
                .setLocale("tj.multiblock.bars.fluid").setParams(() -> new Object[]{UUMATTER.getLocalizedName()})
                .setFluidStackSupplier(() -> UUMATTER));
    }

    private double getUUMatterAmount() {
        return TJFluidUtils.getFluidAmountFromTanks(UUMATTER, this.getImportFluidTank());
    }

    private double getUUMatterCapacity() {
        return TJFluidUtils.getFluidCapacityFromTanks(UUMATTER, this.getImportFluidTank());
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
        return this.tier;
    }

    @Override
    public int getTickTime() {
        return this.workableHandler.getMaxProgress();
    }

    @Override
    public void setTickTime(long tickTime) {
        this.workableHandler.setMaxProgress((int) tickTime);
    }
}
