package tj.machines.multiblock.electric;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import gregtech.api.gui.GuiTextures;
import gregtech.api.metatileentity.MTETrait;
import gregtech.api.util.function.BooleanConsumer;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.Style;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.IItemHandlerModifiable;
import tj.TJValues;
import tj.event.RenderEventHandler;
import tj.integration.ae2.ITickSetter;
import tj.items.handlers.LargeItemStackHandler;
import tj.mui.TJGuiUtils;
import tj.mui.TJTextureArea;
import tj.mui.widgets.ButtonWidget;
import tj.mui.widgets.WidgetTabBuilder;
import tj.capability.impl.workable.TeleporterWorkableHandler;
import tj.machines.controllers.TJMultiblockControllerBase;
import tj.machines.controllers.GUIDisplayBuilder;
import tj.capability.*;
import tj.mui.TJGuiTextures;
import tj.mui.widgets.impl.*;
import gregicadditions.GAUtility;
import gregicadditions.GAValues;
import gregicadditions.item.components.FieldGenCasing;
import gregicadditions.machines.multi.simple.LargeSimpleRecipeMapMultiblockController;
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
import gregtech.common.blocks.BlockMultiblockCasing;
import gregtech.common.blocks.MetaBlocks;
import gregtech.common.items.MetaItems;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.lang3.tuple.ImmutableTriple;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.commons.lang3.tuple.Triple;
import tj.rendering.TJRenderUtil;
import tj.util.TJFluidUtils;
import tj.util.TJItemUtils;
import tj.util.text.TextUtils;
import tj.util.consumers.QuadConsumer;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import static gregtech.api.unification.material.Materials.EnderPearl;
import static net.minecraft.util.text.TextFormatting.GRAY;
import static net.minecraft.util.text.TextFormatting.YELLOW;
import static tj.textures.TJTextures.FUSION_MK2;
import static tj.textures.TJTextures.TELEPORTER_OVERLAY;
import static gregicadditions.capabilities.GregicAdditionsCapabilities.MAINTENANCE_HATCH;
import static gregtech.api.gui.GuiTextures.*;
import static gregtech.api.gui.widgets.AdvancedTextWidget.withButton;
import static gregtech.api.metatileentity.multiblock.MultiblockAbility.IMPORT_FLUIDS;
import static gregtech.api.metatileentity.multiblock.MultiblockAbility.INPUT_ENERGY;


public class MetaTileEntityTeleporter extends TJMultiblockControllerBase implements IParallelController, LinkPos, IProgressBar, ITickSetter {

    private static final MultiblockAbility<?>[] ALLOWED_ABILITIES = {IMPORT_FLUIDS, INPUT_ENERGY, MAINTENANCE_HATCH};
    private static final FluidStack ENDER_PEARL = EnderPearl.getFluid(1);
    private final TeleporterWorkableHandler workableHandler = new TeleporterWorkableHandler(this);
    private final Set<UUID> playersSeeBoundingBox = new HashSet<>();
    private int tier;

    public MetaTileEntityTeleporter(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Override
    public MetaTileEntity createMetaTileEntity(MetaTileEntityHolder holder) {
        return new MetaTileEntityTeleporter(this.metaTileEntityId);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        tooltip.add(I18n.format("tj.multiblock.teleporter.description"));
    }

    @Override
    protected IItemHandlerModifiable createImportItemHandler() {
        return new LargeItemStackHandler(36, 1);
    }

    @Override
    protected boolean checkStructureComponents(List<IMultiblockPart> parts, Map<MultiblockAbility<Object>, List<Object>> abilities) {
        return abilities.containsKey(INPUT_ENERGY) && super.checkStructureComponents(parts, abilities);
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
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        final int fieldGen = context.getOrDefault("FieldGen", FieldGenCasing.CasingType.FIELD_GENERATOR_LV).getTier();
        this.tier = Math.min(fieldGen, context.getOrDefault("frameworkTier", 0));
        final boolean energyHatchTierMatches = this.getAbilities(INPUT_ENERGY).stream()
                .allMatch(energyContainer -> GAUtility.getTierByVoltage(energyContainer.getInputVoltage()) <= this.tier);
        if (!energyHatchTierMatches) {
            this.invalidateStructure();
            return;
        }
        this.workableHandler.initialize(0);
    }

    @Override
    protected BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start()
                .aisle("~CFC~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .aisle("CHHHC", "~HHH~", "~C#C~", "~C#C~", "~C#C~", "~HHH~", "~~H~~")
                .aisle("FHfHF", "~HSH~", "~###~", "~###~", "~###~", "~HFH~", "~HfH~")
                .aisle("CHHHC", "~HHH~", "~C#C~", "~C#C~", "~C#C~", "~HHH~", "~~H~~")
                .aisle("~CFC~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .where('S', this.selfPredicate())
                .where('C', statePredicate(this.getCasingState()))
                .where('H', statePredicate(this.getCasingState()).or(abilityPartPredicate(ALLOWED_ABILITIES)))
                .where('F', frameworkPredicate())
                .where('f', LargeSimpleRecipeMapMultiblockController.fieldGenPredicate())
                .where('#', isAirPredicate())
                .where('~', tile -> true)
                .build();
    }

    private IBlockState getCasingState() {
        return MetaBlocks.MUTLIBLOCK_CASING.getState(BlockMultiblockCasing.MultiblockCasingType.FUSION_CASING_MK2);
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart sourcePart) {
        return FUSION_MK2;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntity(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        super.renderMetaTileEntity(renderState, translation, pipeline);
        TELEPORTER_OVERLAY.render(renderState, translation, pipeline, getFrontFacing(), this.workableHandler.isActive());
    }

    @Override
    protected void addDisplayText(GUIDisplayBuilder builder) {
        super.addDisplayText(builder);
        if (!this.isStructureFormed()) return;
        final Pair<Integer, BlockPos> selectedPos = this.workableHandler.getPosMap().get(this.workableHandler.getSelectedPosName());
        final World world;
        final int worldID;
        final BlockPos pos;
        final long distance;
        final long distanceEU;
        if (selectedPos != null) {
            worldID = selectedPos.getLeft();
            pos = selectedPos.getRight();
            world = DimensionManager.getWorld(worldID);
            final boolean interdimensional = worldID != this.getWorld().provider.getDimension();
            final int x = Math.abs(interdimensional ? pos.getX() : pos.getX() - this.getPos().getX());
            final int y = Math.abs(interdimensional ? pos.getY() : pos.getY() - this.getPos().getY());
            final int z = Math.abs(interdimensional ? pos.getZ() : pos.getZ() - this.getPos().getZ());
            distance = x + y + z;
            distanceEU = 1000000 + distance * 1000L;
        } else {
            world = null;
            worldID = Integer.MIN_VALUE;
            pos = null;
            distance = 0;
            distanceEU = 0;
        }
        builder.addVoltageInLine(this.inputEnergyContainer)
                .addVoltageTierLine(this.tier)
                .customLine(text -> {
                    if (selectedPos != null) {
                        text.addTextComponent(new TextComponentTranslation("tj.multiblock.teleporter.selected.world", world != null ?
                                world.provider.getDimensionType().getName() : "Null", TJValues.thousandFormat.format(worldID)));
                        text.addTextComponent(new TextComponentTranslation("tj.multiblock.teleporter.selected.pos",
                                TJValues.thousandFormat.format(pos.getX()), TJValues.thousandFormat.format(pos.getY()), TJValues.thousandFormat.format(pos.getZ())));
                        text.addTextComponent(new TextComponentTranslation("metaitem.linking.device.range", TJValues.thousandFormat.format(distance)));
                    }
                }).addEnergyInputLine(this.inputEnergyContainer, distanceEU, this.workableHandler.getMaxProgress())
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
        final int[][] searchResults = new int[2][1];
        final int[][] patternFlags = new int[2][9];
        final String[][] search = {{""}, {""}};
        tabBuilder.addTab("tj.multiblock.tab.pos", new ItemStack(Items.COMPASS), blockPosTab ->
                this.addScrollWidgets(blockPosTab, this.addPosDisplayText(searchResults[0], patternFlags[0], search[0]), patternFlags[0], search[0], player));
        tabBuilder.addTab("tj.multiblock.tab.queue", MetaItems.CONVEYOR_MODULE_ZPM.getStackForm(), queueTab ->
                this.addScrollWidgets(queueTab, this.addQueueDisplayText(searchResults[1], patternFlags[1], search[1]), patternFlags[1], search[1], player));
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

    private void addScrollWidgets(List<Widget> tab, Consumer<GUIDisplayBuilder> displayText2, int[] patternFlags, String[] search, EntityPlayer player) {
        final NewTextFieldWidget<?> textFieldWidgetRename = new NewTextFieldWidget<>(12, 20, 159, 13)
                .setValidator(TJValues::validatorAny)
                .setBackgroundText("machine.universal.toggle.rename.entry")
                .addHoverTooltip("machine.universal.toggle.rename.entry")
                .setTextResponder(this.workableHandler::renameLink)
                .setMaxStringLength(256);

        final PanelWidgetGroup entitySearchPanel = TJGuiUtils.createSearchFlagPanel(patternFlags);
        final PanelWidgetGroup entityRenamePanel = this.createEntityRenamePanel(textFieldWidgetRename);
        final PanelWidgetGroup artifactPanel = this.createArtifactInventoryPanel();
        tab.add(new ScrollingWidgetGroup<>(10, -11, 185, 142)
                .setResetScrollOnSizeChange(true)
                .addSubWidget(new AdvancedDisplayWidget(0, 0, displayText2, 0xFFFFFF)
                        .addClickHandler(this.handlePosDisplayClick(entityRenamePanel, textFieldWidgetRename))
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
        tab.add(new TJToggleButtonWidget(175, 151, 18, 18, artifactPanel::isPanelOpen, (BooleanConsumer) value -> {
            if (!value && artifactPanel.isPanelOpen()) {
                artifactPanel.closePanel();
            } else if (value) {
                artifactPanel.openPanel();
            }
        }).addHoverTooltip("msg.warpmon.artifact")
                .addToggleTextures(TOGGLE_BUTTON_BACK)
                .addBackgroundTextures(TJTextureArea.item(TJItemUtils.getItemStackFromName("advancedrocketry:warpmonitor"))));
        tab.add(new NewTextFieldWidget<>(7, this.getOffsetY(86), 162, 18, true, () -> search[0],
                (s, id) -> search[0] = s)
                .setValidator(TJValues::validatorAny)
                .setBackgroundText("machine.universal.search")
                .addHoverTooltip("machine.universal.search")
                .setMaxStringLength(256)
                .setUpdateOnTyping(true));
        tab.add(new TJToggleButtonWidget(175, 133, 18, 18, TJGuiTextures.TOGGLE_BOX,
                () -> this.playersSeeBoundingBox.contains(player.getUniqueID()), bool -> this.setPlayerToSeeBoundingBox(bool, player.getUniqueID()))
                .addHoverTooltip("tj.multiblock.large_world_accelerator.linking_area_box"));
        tab.add(entitySearchPanel);
        tab.add(entityRenamePanel);
        tab.add(artifactPanel);
    }

    private PanelWidgetGroup createEntityRenamePanel(NewTextFieldWidget<?> textFieldRename) {
        final PanelWidgetGroup entityRenamePanel = new PanelWidgetGroup(0, 61, 182, 60, BORDERED_BACKGROUND);
        entityRenamePanel.addWidget(new TJToggleButtonWidget(10, 35, 81, 18, () -> false, (BooleanConsumer) b ->
                entityRenamePanel.closePanel())
                .addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("machine.universal.cancel")));
        entityRenamePanel.addWidget(new TJToggleButtonWidget(91, 35, 81, 18, () -> false, (BooleanConsumer) b -> {
            textFieldRename.triggerResponse();
            entityRenamePanel.closePanel();
        }).addToggleTextures(TOGGLE_BUTTON_BACK, TJTextureArea.lang("machine.universal.ok")));
        entityRenamePanel.addWidget(new TJImageWidget(10, 15, 162, 18, DISPLAY));
        entityRenamePanel.addWidget(new AdvancedTextWidget(45, 4, (textList) -> {
            final String entry = textFieldRename.getTextId();
            textList.add(new TextComponentTranslation("machine.universal.renaming", entry));
        }, 0x404040));
        entityRenamePanel.addWidget(textFieldRename);
        return entityRenamePanel;
    }

    private PanelWidgetGroup createArtifactInventoryPanel() {
        final PanelWidgetGroup panelWidgetGroup = new PanelWidgetGroup(0, 0, 176, 99, BORDERED_BACKGROUND);
        for (int i = 0; i < this.importItems.getSlots(); i++) {
            panelWidgetGroup.addWidget(new TJSlotWidget<>(this.importItems, i, 7 + 18 * (i % 9), 20 + 18 * (i / 9))
                    .addBackgroundTextures(SLOT));
        }
        panelWidgetGroup.addWidget(new LabelWidget(7, 7, "msg.warpmon.artifact"));
        panelWidgetGroup.addWidget(new ButtonWidget<>(160, 4, 12, 12, "", clickData -> panelWidgetGroup.closePanel())
                .addHoverTooltip("tj.machine.universal.close_panel")
                .addBackgroundTextures(GuiTextures.BUTTON_CLEAR_GRID));
        return panelWidgetGroup;
    }

    private Consumer<GUIDisplayBuilder> addPosDisplayText(int[] searchResults, int[] flags, String[] search) {
        return (builder) -> {
            builder.addTranslationLine("tj.multiblock.teleporter.pos", searchResults[0], this.workableHandler.getPosMap().size());
            int results = 0;
            final boolean emptySearch = search[0].isEmpty();
            final Pattern pattern = emptySearch ? null : Pattern.compile(search[0], TJValues.getFlags(flags));
            for (Map.Entry<String, Pair<Integer, BlockPos>> posEntry : this.workableHandler.getPosMap().entrySet()) {
                final String key = posEntry.getKey();

                if (!emptySearch && !pattern.matcher(key).find()) continue;

                final int worldID = posEntry.getValue().getLeft();
                final World world = DimensionManager.getWorld(worldID);
                final String worldName = world != null ? world.provider.getDimensionType().getName() : "Null";
                final BlockPos pos = posEntry.getValue().getValue();

                final ITextComponent blockPos = new TextComponentString(key + "\n")
                        .appendSibling(new TextComponentTranslation("tj.machine.universal.linked.dimension", worldName,
                                TJValues.thousandFormat.format(worldID)))
                        .appendText("\n")
                        .appendSibling(new TextComponentTranslation("tj.machine.universal.linked.pos", TJValues.thousandFormat.format(pos.getX()),
                                TJValues.thousandFormat.format(pos.getY()), TJValues.thousandFormat.format(pos.getZ())));
                final ItemStack artifact = TeleporterWorkableHandler.getArtifact(worldID);
                if (!artifact.isEmpty()) {
                    blockPos.appendText("\n").appendSibling(new TextComponentTranslation("tj.multiblock.teleporter.artifact",
                            artifact.getDisplayName()));
                }

                builder.addTextComponent(new TextComponentString(": [§a" + (++results) + "§r] " + key + "§r" +
                                (key.equals(this.workableHandler.getSelectedPosName()) ? " §a<<<" : ""))
                                .setStyle(new Style().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, blockPos))))
                        .addTextComponent(new TextComponentString(" ")
                                .appendSibling(withButton(new TextComponentString("[TP]"), "tp:" + pos.getX() + ":" +
                                        pos.getY() + ":" + pos.getZ() + ":" + worldID))
                                .appendText(" ")
                                .appendSibling(withButton(new TextComponentTranslation("machine.universal.linked.select")
                                        .setStyle(new Style().setColor(key.equals(this.workableHandler.getSelectedPosName()) ? GRAY : YELLOW)),
                                        "select:" + key))
                                .appendText(" ")
                                .appendSibling(withButton(new TextComponentTranslation("machine.universal.linked.remove"),
                                        "remove:" + key))
                                .appendText(" ")
                                .appendSibling(withButton(new TextComponentTranslation("machine.universal.linked.rename"),
                                        "rename:" + key)));
            }
            searchResults[0] = results;
        };
    }

    private Consumer<GUIDisplayBuilder> addQueueDisplayText(int[] searchResults, int[] flags, String[] search) {
        return (builder) -> {
            builder.addTranslationLine("tj.multiblock.teleporter.queue", searchResults[0], this.workableHandler.getQueueTeleport().size());
            int results = 0;
            final boolean emptySearch = search[0].isEmpty();
            final Pattern pattern = emptySearch ? null : Pattern.compile(search[0], TJValues.getFlags(flags));
            for (Triple<Entity, Integer, BlockPos> queueEntry : this.workableHandler.getQueueTeleport()) {
                final String key = queueEntry.getLeft().getName();

                if (!emptySearch && !pattern.matcher(key).find()) continue;

                final BlockPos pos = queueEntry.getRight();
                final World world = DimensionManager.getWorld(queueEntry.getMiddle());
                final String worldName = world != null ? world.provider.getDimensionType().getName() : "Null";
                final int worldID = queueEntry.getMiddle();

                final ITextComponent blockPos = new TextComponentString(results + ": " + key + "\n")
                        .appendSibling(new TextComponentTranslation("tj.machine.universal.linked.dimension",
                                worldName, TJValues.thousandFormat.format(worldID)))
                        .appendText("\n")
                        .appendSibling(new TextComponentTranslation("tj.machine.universal.linked.pos", TJValues.thousandFormat.format(pos.getX()),
                                TJValues.thousandFormat.format(pos.getY()), TJValues.thousandFormat.format(pos.getZ())));

                builder.addTextComponent( new TextComponentString(": [§a" + (++results) + "§r] " + key)
                        .setStyle(new Style().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, blockPos))));
            }
            searchResults[0] = results;
        };
    }

    private QuadConsumer<String, String, Widget.ClickData, EntityPlayer> handlePosDisplayClick(PanelWidgetGroup entityRenamePanel, NewTextFieldWidget<?> textFieldWidget) {
        return (componentData, textId, clickData, player) -> {
            final String[] component = componentData.split(":");
            switch (component[0]) {
                case "tp":
                    final int posX = Integer.parseInt(component[1]);
                    final int posY = Integer.parseInt(component[2]);
                    final int posZ = Integer.parseInt(component[3]);
                    final int worldID = Integer.parseInt(component[4]);

                    if (DimensionManager.getWorld(worldID) == null) {
                        DimensionManager.initDimension(worldID);
                        DimensionManager.keepDimensionLoaded(worldID, true);
                    }

                    BlockPos blockPos = new BlockPos(posX, posY, posZ);
                    player.sendMessage(new TextComponentTranslation("tj.multiblock.teleporter.queueing", player.getName()));
                    this.workableHandler.getQueueTeleport().add(new ImmutableTriple<>(player, worldID, blockPos));
                    break;
                case "select": this.workableHandler.setSelectedPosName(component[1]);
                    break;
                case "remove": this.workableHandler.removePosition(component[1]);
                    break;
                case "rename":
                    textFieldWidget.setTextId(component[1]);
                    entityRenamePanel.openPanel();
                    break;
            }
        };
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
            this.removeLinkingBoundingBox();
        } else this.initializeLinkingBoundingBox();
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
            this.removeLinkingBoundingBox();
    }

    @SideOnly(Side.CLIENT)
    private void initializeLinkingBoundingBox() {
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

            final float partialTicks = Minecraft.getMinecraft().getRenderPartialTicks();
            final double playerX = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks;
            final double playerY = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks;
            final double playerZ = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks;
            // offset rendering position relative to player camera position
            GlStateManager.translate(-playerX, -playerY, -playerZ);
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.glLineWidth(8);

            for (Object2ObjectMap.Entry<String, Pair<Integer, BlockPos>> entry : this.workableHandler.getPosMap().object2ObjectEntrySet()) {
                final BlockPos linkPos = entry.getValue().getValue();
                if (this.getWorld().provider.getDimension() != entry.getValue().getKey()) continue;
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

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing side) {
        if (capability == TJCapabilities.CAPABILITY_PARALLEL_CONTROLLER)
            return TJCapabilities.CAPABILITY_PARALLEL_CONTROLLER.cast(this);
        if (capability == TJCapabilities.CAPABILITY_LINK_POS)
            return TJCapabilities.CAPABILITY_LINK_POS.cast(this);
        return super.getCapability(capability, side);
    }

    @Override
    public int[][] getBarMatrix() {
        return new int[1][1];
    }

    @Override
    public void getProgressBars(Queue<UnaryOperator<ProgressBar.ProgressBarBuilder>> bars) {
        bars.add(bar -> bar.setProgress(this::getEnderPearlAmount).setMaxProgress(this::getEnderPearlCapacity)
                .setLocale("tj.multiblock.bars.fluid").setParams(() -> new Object[]{ENDER_PEARL.getLocalizedName()})
                .setFluidStackSupplier(() -> ENDER_PEARL));
    }

    private long getEnderPearlAmount() {
        return TJFluidUtils.getFluidAmountFromTanks(ENDER_PEARL, this.getImportFluidTank());
    }

    private long getEnderPearlCapacity() {
        return TJFluidUtils.getFluidCapacityFromTanks(ENDER_PEARL, this.getImportFluidTank());
    }

    @Override
    public long getEnergyStored() {
        return this.inputEnergyContainer.getEnergyStored();
    }

    @Override
    public long getEnergyCapacity() {
        return this.inputEnergyContainer.getEnergyCapacity();
    }

    @Override
    public long getMaxEUt() {
        return this.workableHandler.getEnergyPerTick();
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
    public boolean isInterDimensional() {
        return true;
    }

    @Override
    public int dimensionID() {
        return this.getWorld().provider.getDimension();
    }

    @Override
    public int getRange() {
        return Integer.MAX_VALUE;
    }

    @Override
    public int getPosSize() {
        return this.workableHandler.getPosMap().size();
    }

    @Override
    public void setPos(String name, BlockPos pos, EntityPlayer player, World world, int index) {
        name = this.checkDuplicateNames(name, 1);
        final int worldID = world.provider.getDimension();
        this.workableHandler.setPosition(name, worldID, pos);
    }

    private String checkDuplicateNames(String name, int count) {
        if (!this.workableHandler.getPosMap().containsKey(name))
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
    public NBTTagCompound getLinkData() {
        final NBTTagCompound compound = this.workableHandler.getLinkData();
        if (compound != null)
            compound.setInteger("I", Integer.MAX_VALUE);
        return compound;
    }

    @Override
    public void setLinkData(NBTTagCompound linkData) {
        this.workableHandler.setLinkData(linkData);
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
