package tj.items.behaviours;

import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.ModularUI;
import gregtech.api.items.gui.ItemUIFactory;
import gregtech.api.items.gui.PlayerInventoryHolder;
import gregtech.api.items.metaitem.MetaItem;
import gregtech.api.items.metaitem.stats.IItemBehaviour;
import gregtech.api.items.metaitem.stats.IItemCapabilityProvider;
import gregtech.api.util.function.BooleanConsumer;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;
import net.minecraftforge.fml.relauncher.Side;
import tj.TJ;
import tj.TJValues;
import tj.integration.ae2.IThroughputSetter;
import tj.mui.TJGuiTextures;
import tj.mui.TJGuiUtils;
import tj.mui.TJTextureArea;
import tj.mui.widgets.TJModularUI;
import tj.mui.widgets.impl.NewTextFieldWidget;
import tj.mui.widgets.impl.PanelWidgetGroup;
import tj.mui.widgets.impl.TJLabelWidget;
import tj.mui.widgets.impl.TJToggleButtonWidget;
import tj.items.TJMetaItems;
import tj.util.TJItemUtils;
import tj.util.text.TextUtils;

import java.util.List;

import static tj.mui.TJGuiTextures.*;

public class GaugeDropperBehavior implements IItemBehaviour, ItemUIFactory, IItemCapabilityProvider {

    private static final ResourceLocation OVERRIDE_KEY_LOCATION = new ResourceLocation(TJ.MODID, "gauge_dropper_void");

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (!world.isRemote)
            PlayerInventoryHolder.openHandItemUI(player, hand);
        return ActionResult.newResult(EnumActionResult.SUCCESS, player.getHeldItemMainhand());
    }

    @Override
    public void onAddedToItem(MetaItem.MetaValueItem metaValueItem) {
        metaValueItem.getMetaItem().addPropertyOverride(OVERRIDE_KEY_LOCATION, (stack, world, entity) ->
                entity != null && this.isVoiding(stack) ? 1.0F : 0.0F);
    }

    @Override
    public ModularUI createUI(PlayerInventoryHolder holder, EntityPlayer player) {
        final ItemStack playerStack = player.getHeldItemMainhand();
        final NBTTagCompound compound = playerStack.getOrCreateSubCompound("settings");
        final IThroughputSetter throughput = new IThroughputSetter() {
            @Override
            public void setThroughput(double throughput) {
                compound.setInteger("capacity", (int) throughput);
            }

            @Override
            public long getThroughput() {
                return compound.getInteger("capacity");
            }
        };
        final PanelWidgetGroup throughputPanel = TJGuiUtils.createThroughputPanel(throughput);
        return TJModularUI.builder(holder, player)
                .widget(new TJLabelWidget(7, -18, 162, 18, TJGuiTextures.MACHINE_LABEL_2)
                        .setItemLabel(TJMetaItems.GAUGE_DROPPER.getStackForm()).setLocale("metaitem.gauge_dropper.name"))
                .widget(new NewTextFieldWidget<>(7, 30, 139, 18, true,
                        () -> String.valueOf(throughput.getThroughput()),
                        (text, id) -> throughput.setThroughput((int) Math.min(Integer.MAX_VALUE, Long.parseLong(text))))
                        .setValidator(TJValues::validatorPositiveNumber)
                        .setUpdateOnTyping(true)
                        .setMaxStringLength(10)
                        .setDynamicHoverTooltip(Side.SERVER, textBuilder ->
                                textBuilder.addLine(TextUtils.lang("tj.machine.universal.throughput.fluid", throughput.getThroughput()))))
                .widget(new TJToggleButtonWidget(151, 10, 18, 18, TOGGLE_RESET_BUTTON, () -> false,
                        reset -> compound.setInteger("capacity", 1000))
                        .addHoverTooltip("machine.universal.toggle.reset.disabled"))
                .widget(new TJToggleButtonWidget(151, 30, 18, 18, throughputPanel::isPanelOpen, (BooleanConsumer) value -> {
                    if (!value && throughputPanel.isPanelOpen()) {
                        throughputPanel.closePanel();
                    } else if (value) {
                        throughputPanel.openPanel();
                    }
                }).addToggleTextures(GuiTextures.TOGGLE_BUTTON_BACK, // infinity bimetal gear
                                TJTextureArea.item(TJItemUtils.getItemStackFromName("enderio:item_material", 1, 11)))
                        .addHoverTooltip("tj.machine.universal.configure.throughput_operation"))
                .widget(new TJToggleButtonWidget(7, 50, 162, 18,
                        () -> compound.getBoolean("voiding"), (bool, str) -> compound.setBoolean("voiding", bool))
                        .addToggleTextures(GuiTextures.TOGGLE_BUTTON_BACK)
                        .addBackgroundTextures(false, TJTextureArea.lang("machine.universal.toggle.fluid_voiding.disabled"))
                        .addBackgroundTextures(true, TJTextureArea.lang("machine.universal.toggle.fluid_voiding.enabled"))
                        .addHoverTooltip("metaitem.void_plunger.mode.toggle"))
                .widget(throughputPanel)
                .bindCloseListener(() -> playerStack.getOrCreateSubCompound("settings").merge(compound))
                .bindPlayerInventory(playerStack)
                .build();
    }

    @Override
    public ICapabilityProvider createProvider(ItemStack itemStack) {
        return new FluidHandlerItemStack(itemStack, 1000) {
            @Override
            public int fill(FluidStack resource, boolean doFill) {
                if (this.container.getCount() != 1 || resource == null || resource.amount <= 0 || !this.canFillFluidType(resource)) {
                    return 0;
                }
                final FluidStack contained = this.getFluid();
                final int capacity = this.container.getOrCreateSubCompound("settings").getInteger("capacity");
                final boolean voiding = this.container.getOrCreateSubCompound("settings").getBoolean("voiding");
                if (contained == null || voiding) {
                    final int fillAmount = Math.min(resource.amount, Math.min(voiding ? Integer.MAX_VALUE : this.capacity, capacity));
                    if (doFill && !voiding) {
                        final FluidStack filled = resource.copy();
                        filled.amount = fillAmount;
                        this.setFluid(filled);
                    }
                    return fillAmount;
                } else {
                    if (contained.isFluidEqual(resource)) {
                        final int fillAmount = Math.min(resource.amount, Math.min(this.capacity, capacity) - contained.amount);
                        if (doFill && fillAmount > 0) {
                            contained.amount += fillAmount;
                            this.setFluid(contained);
                        }
                        return fillAmount;
                    }
                    return 0;
                }
            }

            @Override
            public FluidStack drain(int maxDrain, boolean doDrain) {
                if (this.container.getCount() != 1 || maxDrain <= 0)
                    return null;

                final FluidStack contained = getFluid();
                if (contained == null || contained.amount <= 0 || !canDrainFluidType(contained))
                    return null;

                final int capacity = this.container.getOrCreateSubCompound("settings").getInteger("capacity");
                final int drainAmount = Math.min(maxDrain, Math.min(contained.amount, capacity));

                final FluidStack drained = contained.copy();
                drained.amount = drainAmount;

                if (doDrain) {
                    contained.amount -= drainAmount;
                    if (contained.amount == 0) {
                        this.setContainerToEmpty();
                    } else this.setFluid(contained);
                }

                return drained;
            }
        };
    }

    private boolean isVoiding(ItemStack stack) {
        return stack.getOrCreateSubCompound("settings").getBoolean("voiding");
    }

    @Override
    public void addInformation(ItemStack itemStack, List<String> lines) {
        lines.add(I18n.format("tj.machine.universal.throughput.fluid", itemStack.getOrCreateSubCompound("settings")
                .getInteger("capacity")));
        lines.add(I18n.format("metaitem.gauge_dropper.description"));
        lines.add(I18n.format("metaitem.void_plunger.mode", this.isVoiding(itemStack)));
        lines.add(I18n.format("metaitem.gauge_dropper.mode.description"));
    }
}
