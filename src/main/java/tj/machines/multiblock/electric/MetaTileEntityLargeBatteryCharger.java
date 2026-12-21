package tj.machines.multiblock.electric;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import gregicadditions.GAValues;
import gregicadditions.client.ClientHandler;
import gregicadditions.item.CellCasing;
import gregicadditions.item.GAMetaBlocks;
import gregicadditions.item.metal.MetalCasing1;
import gregtech.api.GTValues;
import gregtech.api.capability.*;
import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.Widget;
import gregtech.api.gui.widgets.*;
import gregtech.api.metatileentity.MTETrait;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntityHolder;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.multiblock.BlockPattern;
import gregtech.api.multiblock.FactoryBlockPattern;
import gregtech.api.multiblock.PatternMatchContext;
import gregtech.api.render.ICubeRenderer;
import gregtech.api.render.Textures;
import gregtech.api.util.function.BooleanConsumer;
import gregtech.common.blocks.MetaBlocks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import tj.TJValues;
import tj.event.RenderEventHandler;
import tj.integration.ae2.ITickSetter;
import tj.mui.TJGuiUtils;
import tj.mui.TJTextureArea;
import tj.mui.widgets.WidgetTabBuilder;
import tj.capability.impl.workable.BatteryChargerWorkableHandler;
import tj.machines.controllers.TJMultiblockControllerBase;
import tj.machines.controllers.GUIDisplayBuilder;
import tj.capability.*;
import tj.mui.TJGuiTextures;
import tj.mui.widgets.impl.*;
import tj.items.TJMetaItems;
import tj.rendering.TJRenderUtil;
import tj.util.Color;
import tj.util.TJFluidUtils;
import tj.util.TJItemUtils;
import tj.util.TooltipHelper;
import tj.util.text.TextUtils;
import tj.util.consumers.QuadConsumer;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import static gregicadditions.GAMaterials.Talonite;
import static gregicadditions.capabilities.GregicAdditionsCapabilities.MAINTENANCE_HATCH;
import static gregicadditions.machines.multi.MetaTileEntityBatteryTower.cellPredicate;
import static gregtech.api.capability.GregtechCapabilities.CAPABILITY_ELECTRIC_ITEM;
import static gregtech.api.gui.GuiTextures.*;
import static gregtech.api.gui.widgets.AdvancedTextWidget.withButton;
import static gregtech.api.metatileentity.multiblock.MultiblockAbility.*;
import static gregtech.api.unification.material.Materials.Nitrogen;
import static net.minecraftforge.energy.CapabilityEnergy.ENERGY;
import static tj.capability.impl.workable.BatteryChargerWorkableHandler.TransferMode.INPUT;
import static tj.capability.impl.workable.BatteryChargerWorkableHandler.TransferMode.OUTPUT;

public class MetaTileEntityLargeBatteryCharger extends TJMultiblockControllerBase implements LinkEntity,
        LinkEvent,
        IParallelController,
        IProgressBar,
        ITickSetter {

    public static final FluidStack NITROGEN_PLASMA = Nitrogen.getPlasma(1);
    private static final MultiblockAbility<?>[] ALLOWED_ABILITIES = {IMPORT_ITEMS, EXPORT_ITEMS, INPUT_ENERGY, OUTPUT_ENERGY, IMPORT_FLUIDS, MAINTENANCE_HATCH};
    private final BatteryChargerWorkableHandler workableHandler = new BatteryChargerWorkableHandler(this);
    private final Set<UUID> playersSeeBoundingBox = new HashSet<>();
    private int tier;
    private final int pageSize = 4;
    private int pageIndex;

    public MetaTileEntityLargeBatteryCharger(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId,1,1, GTValues.HV);
    }

    @Override
    public MetaTileEntity createMetaTileEntity(MetaTileEntityHolder holder) {
        return new MetaTileEntityLargeBatteryCharger(this.metaTileEntityId);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World player, List<String> tooltip, boolean advanced) {
        tooltip.add(I18n.format("tj.multiblock.large_battery_charger.description"));
        tooltip.add(TooltipHelper.blinkingText(Color.YELLOW, 10, "tj.multiblock.large_battery_charger.warning"));
    }

    @Override
    protected boolean checkStructureComponents(List<IMultiblockPart> parts, Map<MultiblockAbility<Object>, List<Object>> abilities) {
        return abilities.containsKey(INPUT_ENERGY) && abilities.containsKey(OUTPUT_ENERGY) && super.checkStructureComponents(parts, abilities);
    }

    @Override
    protected void addDisplayText(GUIDisplayBuilder builder) {
        super.addDisplayText(builder);
        if (!this.isStructureFormed()) return;
        builder.addVoltageInLine(this.inputEnergyContainer)
                .addVoltageTierLine(this.tier)
                .addEnergyStoredLine(this.getEnergyStored(), this.getEnergyCapacity())
                .addEnergyInputLine(this.inputEnergyContainer, this.workableHandler.getEnergyPerTick(), this.workableHandler.getMaxProgress())
                .addFluidInputLine(this.importFluidTank, NITROGEN_PLASMA, this.workableHandler.getFluidConsumption(), this.workableHandler.getMaxProgress())
                .customLine(text -> {
                    text.addTextComponent(new TextComponentTranslation("machine.universal.item.output.transfer")
                            .appendText(" ")
                            .appendSibling(this.workableHandler.isTransferToOutput() ?
                                    withButton(new TextComponentTranslation("machine.universal.toggle.run.mode.enabled"), "transferEnabled")
                                    : withButton(new TextComponentTranslation("machine.universal.toggle.run.mode.disabled"), "transferDisabled")));
                    text.addTextComponent(new TextComponentTranslation("machine.universal.mode.transfer")
                            .appendText(" ")
                            .appendSibling(this.workableHandler.getTransferMode() == INPUT ?
                                    withButton(new TextComponentTranslation("machine.universal.mode.transfer.input"), "input")
                                    : withButton(new TextComponentTranslation("machine.universal.mode.transfer.output"), "output")));
                }).addIsWorkingLine(this.workableHandler.isWorkingEnabled(), this.workableHandler.isActive(), this.workableHandler.getProgress(),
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

            final PanelWidgetGroup playerSearchPanel = TJGuiUtils.createSearchFlagPanel(patternFlags);
            final PanelWidgetGroup entityRenamePanel = this.createEntityRenamePanel(textFieldWidgetRename);
            tab.add(new ScrollingWidgetGroup<>(10, -11, 185, 142)
                    .setResetScrollOnSizeChange(true)
                    .addSubWidget(new AdvancedDisplayWidget(0, 0, this.addDisplayLinkedPlayersText(searchResults, patternFlags, search), 0xFFFFFF)
                            .addClickHandler(this.handleLinkedPlayersClick(entityRenamePanel, textFieldWidgetRename))
                            .setMaxWidthLimit(180)));
            tab.add(new TJToggleButtonWidget(175, this.getOffsetY(76), 18, 18, playerSearchPanel::isPanelOpen,
                    (BooleanConsumer) value -> {
                        if (!value && playerSearchPanel.isPanelOpen()) {
                            playerSearchPanel.closePanel();
                        } else if (value) {
                            playerSearchPanel.openPanel();
                        }
                    }).addHoverTooltip("machine.universal.search.settings")
                    .addToggleTextures(TOGGLE_BUTTON_BACK, // infinity bimetal gear
                            TJTextureArea.item(TJItemUtils.getItemStackFromName("enderio:item_material", 1, 11))));
            tab.add(new NewTextFieldWidget<>(7, this.getOffsetY(76), 162, 18, true, () -> search[0],
                    (s, id) -> search[0] = s)
                    .setValidator(TJValues::validatorAny)
                    .setBackgroundText("machine.universal.search")
                    .addHoverTooltip("machine.universal.search")
                    .setMaxStringLength(256)
                    .setUpdateOnTyping(true));
            tab.add(new TJToggleButtonWidget(175, 133, 18, 18, TJGuiTextures.TOGGLE_BOX,
                    () -> this.playersSeeBoundingBox.contains(player.getUniqueID()), bool -> this.setPlayerToSeeBoundingBox(bool, player.getUniqueID()))
                    .addHoverTooltip("tj.multiblock.large_world_accelerator.linking_area_box"));
            tab.add(playerSearchPanel);
            tab.add(entityRenamePanel);
        });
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
            final int index = textFieldRename.getTextId().lastIndexOf(":");
            final String entry = textFieldRename.getTextId().substring(0, index);
            textList.add(new TextComponentTranslation("machine.universal.renaming", entry));
        }, 0x404040));
        entityRenamePanel.addWidget(textFieldRename);
        return entityRenamePanel;
    }

    @Override
    protected void mainDisplayTab(List<Widget> widgetGroup) {
        super.mainDisplayTab(widgetGroup);
        final PanelWidgetGroup tickPanelGroup = TJGuiUtils.createTickPanel(this);
        widgetGroup.add(new NewTextFieldWidget<>(7, this.getOffsetY(76), 162, 18, true,
                () -> String.valueOf(this.workableHandler.getMaxProgress()),
                (maxProgress, id) -> this.setTickTime(Long.parseLong(maxProgress)))
                .setValidator(TJValues::validatorPositiveNumber)
                .addHoverTooltip("machine.universal.ticks.operation")
                .setUpdateOnTyping(true)
                .setMaxStringLength(11)
                .setDynamicHoverTooltip(Side.SERVER, textBuilder -> textBuilder.addLine(TextUtils.lang("machine.universal.tick.speed",
                        this.workableHandler.getMaxProgress()))));
        widgetGroup.add(new TJToggleButtonWidget(175, this.getOffsetY(76), 18, 18, tickPanelGroup::isPanelOpen,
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

    private Consumer<GUIDisplayBuilder> addDisplayLinkedPlayersText(int[] searchResults, int[] flags, String[] search) {
        return (builder) -> {
            builder.addTranslationLine("tj.machine.universal.linked.players", searchResults[0], this.workableHandler.getEntityLinkName().length);
            int results = 0;
            final boolean emptySearch = search[0].isEmpty();
            final Pattern pattern = emptySearch ? null : Pattern.compile(search[0], TJValues.getFlags(flags));
            for (int i = 0; i < this.workableHandler.getEntityLinkName().length; i++) {
                if (this.workableHandler.getEntityLinkName()[i] == null || this.workableHandler.getLinkedPlayers()[i] == null) {
                    if (!emptySearch) continue;
                    builder.addTextComponent(new TextComponentString(": [§a" + ++results + "§r] ")
                            .appendSibling(new TextComponentTranslation("metaitem.fluid_cell.empty")
                                    .setStyle(new Style().setColor(TextFormatting.GRAY))));
                    continue;
                }
                final String name = this.workableHandler.getEntityLinkName()[i];
                if (!emptySearch && !pattern.matcher(name).find()) continue;

                final EntityPlayer player = this.workableHandler.getLinkedPlayers()[i];
                final String dimensionName = player.world.provider.getDimensionType().getName();
                final int dimensionID = this.getDimension(i);
                final int x = (int) player.posX;
                final int y = (int) player.posY;
                final int z = (int) player.posZ;
                long totalEnergyStored = 0;
                long totalEnergyCapacity = 0;

                for (int j = 0; j < player.inventory.armorInventory.size(); j++) {
                    final ItemStack stack = player.inventory.armorInventory.get(j);
                    if (stack.isEmpty()) continue;

                    final IEnergyStorage RFContainer = stack.getCapability(ENERGY, null);
                    final IElectricItem EUContainer = stack.getCapability(CAPABILITY_ELECTRIC_ITEM, null);
                    if (RFContainer != null) {
                        totalEnergyStored += RFContainer.getEnergyStored() / 4;
                        totalEnergyCapacity += RFContainer.getMaxEnergyStored() / 4;
                    }
                    if (EUContainer != null) {
                        totalEnergyStored += EUContainer.getCharge();
                        totalEnergyCapacity += EUContainer.getMaxCharge();
                    }
                }

                for (int j = 0; j < player.inventory.mainInventory.size(); j++) {
                    final ItemStack stack = player.inventory.mainInventory.get(j);
                    if (stack.isEmpty()) continue;

                    final IEnergyStorage RFContainer = stack.getCapability(ENERGY, null);
                    final IElectricItem EUContainer = stack.getCapability(CAPABILITY_ELECTRIC_ITEM, null);
                    if (RFContainer != null) {
                        totalEnergyStored += RFContainer.getEnergyStored() / 4;
                        totalEnergyCapacity += RFContainer.getMaxEnergyStored() / 4;
                    }
                    if (EUContainer != null) {
                        totalEnergyStored += EUContainer.getCharge();
                        totalEnergyCapacity += EUContainer.getMaxCharge();
                    }
                }

                for (int j = 0; j < player.inventory.offHandInventory.size(); j++) {
                    final ItemStack stack = player.inventory.offHandInventory.get(j);
                    if (stack.isEmpty()) continue;

                    final IEnergyStorage RFContainer = stack.getCapability(ENERGY, null);
                    final IElectricItem EUContainer = stack.getCapability(CAPABILITY_ELECTRIC_ITEM, null);
                    if (RFContainer != null) {
                        totalEnergyStored += RFContainer.getEnergyStored() / 4;
                        totalEnergyCapacity += RFContainer.getMaxEnergyStored() / 4;
                    }
                    if (EUContainer != null) {
                        totalEnergyStored += EUContainer.getCharge();
                        totalEnergyCapacity += EUContainer.getMaxCharge();
                    }
                }
                builder.addTextComponent(new TextComponentString(": [§a" + (++results) + "§r] ")
                        .appendSibling(new TextComponentString(name))
                        .setStyle(new Style()
                                .setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentString(name)
                                        .appendText("\n")
                                        .appendSibling(new TextComponentTranslation("machine.universal.energy.stored",
                                                TJValues.thousandFormat.format(totalEnergyStored), TJValues.thousandFormat.format(totalEnergyCapacity)))
                                        .appendText("\n")
                                        .appendSibling(new TextComponentTranslation("tj.machine.universal.linked.dimension", dimensionName,
                                                TJValues.thousandFormat.format(dimensionID)))
                                        .appendText("\n")
                                        .appendSibling(new TextComponentTranslation("tj.machine.universal.linked.pos",
                                                TJValues.thousandFormat.format(x), TJValues.thousandFormat.format(y), TJValues.thousandFormat.format(z)))))))
                        .addTextComponent(new TextComponentString(" ")
                                .appendSibling(withButton(new TextComponentTranslation("machine.universal.linked.remove"), "remove:" + i))
                                .appendText(" ")
                                .appendSibling(withButton(new TextComponentTranslation("machine.universal.linked.rename"), "rename:" + name + ":" + i)));
            }
            searchResults[0] = results;
        };
    }

    private QuadConsumer<String, String, Widget.ClickData, EntityPlayer> handleLinkedPlayersClick(PanelWidgetGroup playerRenamePanel, NewTextFieldWidget<?> textFieldWidget) {
        return (componentData, textId, clickData, player) -> {
            final String[] components = componentData.split(":");
            switch (components[0]) {
                case "leftPage":
                    if (this.pageIndex > 0)
                        this.pageIndex -= this.pageSize;
                    break;
                case "rightPage":
                    if (this.pageIndex < this.workableHandler.getLinkedPlayersID().length - this.pageSize)
                        this.pageIndex += this.pageSize;
                case "remove":
                    final int i = Integer.parseInt(components[1]);
                    final int index = this.workableHandler.getLinkData().getInteger("I");
                    this.workableHandler.getLinkData().setInteger("I", index + 1);
                    this.workableHandler.removePosition(i);
                    break;
                case "rename":
                    textFieldWidget.setTextId(components[1] + ":" + components[2]);
                    playerRenamePanel.openPanel();
                    break;
            }
        };
    }

    @Override
    protected void handleDisplayClick(String componentData, Widget.ClickData clickData) {
        switch (componentData) {
            case "transferEnabled":
                this.workableHandler.setTransferToOutput(false);
                break;
            case "transferDisabled":
                this.workableHandler.setTransferToOutput(true);
                break;
            case "input":
                this.workableHandler.setTransferMode(OUTPUT);
                break;
            default:
                this.workableHandler.setTransferMode(INPUT);
        }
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
        this.tier = context.getOrDefault("CellType", CellCasing.CellType.CELL_EV).getTier();
        this.workableHandler.initialize(0);
    }

    @Override
    protected BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start()
                .aisle("HHHHH", "~HHH~", "~C~C~", "~C~C~", "~C~C~", "~C~C~", "~C~C~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .aisle("HHHHH" ,"HHHHH", "CFBFC", "CFBFC", "CFBFC", "CFBFC", "CFBFC", "~CCC~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .aisle("HHHHH", "HHHHH", "~BFB~", "~BFB~", "~BFB~", "~BFB~", "~BFB~", "~CFC~", "~~F~~", "~~F~~", "~~F~~", "~~F~~", "~~F~~")
                .aisle("HHHHH", "HHHHH", "CFBFC", "CFBFC", "CFBFC", "CFBFC", "CFBFC", "~CCC~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .aisle("HHHHH", "~HSH~", "~C~C~", "~C~C~", "~C~C~", "~C~C~", "~C~C~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~", "~~~~~")
                .where('S', this.selfPredicate())
                .where('C', statePredicate(this.getCasingState()))
                .where('H', statePredicate(this.getCasingState()).or(abilityPartPredicate(ALLOWED_ABILITIES)).or(multiiPartPredicate()))
                .where('B', cellPredicate())
                .where('F', statePredicate(MetaBlocks.FRAMES.get(Talonite).getDefaultState()))
                .where('~', tile -> true)
                .build();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntity(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        super.renderMetaTileEntity(renderState, translation, pipeline);
        Textures.MULTIBLOCK_WORKABLE_OVERLAY.render(renderState, translation, pipeline, this.getFrontFacing(), this.workableHandler.isActive());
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

            for (int i = 0; i < this.workableHandler.getLinkedPlayers().length; i++) {
                final EntityPlayer player1 = this.workableHandler.getLinkedPlayers()[i];
                if (player1 == null || this.workableHandler.getEntityLinkWorld()[i] != this.getWorld().provider.getDimension()) continue;
                TJRenderUtil.drawLineBetweenEntityAndBlock(player1, this.getPos());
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
        return GAMetaBlocks.METAL_CASING_1.getState(MetalCasing1.CasingType.TALONITE);
    }

    @Override
    public ICubeRenderer getBaseTexture(IMultiblockPart sourcePart) {
        return ClientHandler.TALONITE_CASING;
    }

    @Override
    public long getEnergyStored() {
        return this.inputEnergyContainer != null && this.workableHandler.getTransferMode() == INPUT ? this.inputEnergyContainer.getEnergyStored()
                : this.outputEnergyContainer != null && this.workableHandler.getTransferMode() == OUTPUT ? this.outputEnergyContainer.getEnergyStored()
                : 0;
    }

    @Override
    public long getEnergyCapacity() {
        return this.inputEnergyContainer != null && this.workableHandler.getTransferMode() == INPUT ? this.inputEnergyContainer.getEnergyCapacity()
                : this.outputEnergyContainer != null && this.workableHandler.getTransferMode() == OUTPUT ? this.outputEnergyContainer.getEnergyCapacity()
                : 0;
    }

    @Override
    public long getMaxEUt() {
        return this.inputEnergyContainer != null && this.workableHandler.getTransferMode() == INPUT ? this.inputEnergyContainer.getInputVoltage()
                : this.outputEnergyContainer != null && this.workableHandler.getTransferMode() == OUTPUT ? this.outputEnergyContainer.getInputVoltage()
                : 0;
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
    public int dimensionID() {
        return this.getWorld().provider.getDimension();
    }

    @Override
    public boolean isInterDimensional() {
        return true;
    }

    @Override
    public int getDimension(int index) {
        final Entity entity = this.getEntity(index);
        return entity != null ? entity.world.provider.getDimension() : 0;
    }

    @Override
    public int getRange() {
        return Integer.MAX_VALUE;
    }

    @Override
    public int getPosSize() {
        return this.workableHandler.getLinkedPlayersID().length;
    }

    @Override
    public Entity getEntity(int index) {
        return this.workableHandler.getLinkedPlayers()[index];
    }

    @Override
    public void setPos(String name, BlockPos pos, EntityPlayer player, World world, int index) {
        name = this.checkDuplicateNames(name, 1);
        this.workableHandler.setPosition(index, player.getUniqueID(), name, world.provider.getDimension());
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
    public NBTTagCompound getLinkData() {
        return this.workableHandler.getLinkData();
    }

    @Override
    public void setLinkData(NBTTagCompound linkData) {
        this.workableHandler.setLinkData(linkData);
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
    public void onLink(MetaTileEntity tileEntity) {}

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing side) {
        if (capability == TJCapabilities.CAPABILITY_LINK_ENTITY)
            return TJCapabilities.CAPABILITY_LINK_ENTITY.cast(this);
        if (capability == TJCapabilities.CAPABILITY_PARALLEL_CONTROLLER)
            return TJCapabilities.CAPABILITY_PARALLEL_CONTROLLER.cast(this);
        return super.getCapability(capability, side);
    }

    @Override
    public int[][] getBarMatrix() {
        return new int[2][1];
    }

    @Override
    public void getProgressBars(Queue<UnaryOperator<ProgressBar.ProgressBarBuilder>> bars) {
        bars.add(bar -> bar.setProgress(this::getEnergyStored).setMaxProgress(this::getEnergyCapacity)
                .setLocale("tj.multiblock.bars.energy")
                .setColor(0xFFF6FF00));
        bars.add(bar -> bar.setProgress(this::getNitrogenAmount).setMaxProgress(this::getNitrogenCapacity)
                .setLocale("tj.multiblock.bars.fluid").setParams(() -> new Object[]{MetaTileEntityLargeWirelessEnergyEmitter.NITROGEN_PLASMA.getLocalizedName()})
                .setFluidStackSupplier(() -> MetaTileEntityLargeWirelessEnergyEmitter.NITROGEN_PLASMA));
    }

    private long getNitrogenAmount() {
        return TJFluidUtils.getFluidAmountFromTanks(MetaTileEntityLargeWirelessEnergyEmitter.NITROGEN_PLASMA, this.getImportFluidTank());
    }

    private long getNitrogenCapacity() {
        return TJFluidUtils.getFluidCapacityFromTanks(MetaTileEntityLargeWirelessEnergyEmitter.NITROGEN_PLASMA, this.getImportFluidTank());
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
