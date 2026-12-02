package tj.mui.widgets.impl;

import gregtech.api.gui.GuiTextures;
import gregtech.api.gui.Widget;
import gregtech.api.recipes.ingredients.IntCircuitIngredient;
import gregtech.common.gui.widget.GhostCircuitWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.lwjgl.input.Keyboard;
import tj.mui.TJGuiTextures;
import tj.mui.TJTextureArea;
import tj.mui.widgets.ButtonWidget;

import java.util.function.Consumer;

public class AdvancedGhostCircuitWidget extends GhostCircuitWidget {

    private PanelWidgetGroup panelWidgetGroup;

    public AdvancedGhostCircuitWidget(IItemHandler itemHandler, int x, int y) {
        super(itemHandler, x, y);
    }

    public AdvancedGhostCircuitWidget addSelectorPanel(Consumer<Widget> widgetConsumer) {
        this.panelWidgetGroup = new PanelWidgetGroup(0, 0, 176, 106, GuiTextures.BORDERED_BACKGROUND);
        this.panelWidgetGroup.addWidget(new TJLabelWidget(25, 6, 162, 18, null)
                .setLocale("tj.machine.universal.set_circuit_configuration")
                .setCentered(false)
                .setCanSlide(false));
        this.panelWidgetGroup.addWidget(new TJSlotWidget<>(((SlotItemHandler) this.slotReference).getItemHandler(), 0, 7, 7)
                .setPutItemsPredicate(itemStack -> false)
                .setTakeItemsPredicate(itemStack -> false)
                .addBackgroundTextures(GuiTextures.SLOT, GuiTextures.INT_CIRCUIT_OVERLAY));
        this.panelWidgetGroup.addWidget(new ButtonWidget<>(160, 4, 12, 12, "", clickData -> this.panelWidgetGroup.closePanel())
                .addHoverTooltip("tj.machine.universal.close_panel")
                .addBackgroundTextures(GuiTextures.BUTTON_CLEAR_GRID));
        for (int i = 0; i < 33; i++) {
            final int x = 18 * (i % 9) + 7;
            final int y = 18 * (i / 9) + 30;
            final ItemStack circuit = IntCircuitIngredient.getIntegratedCircuit(i);
            this.panelWidgetGroup.addWidget(new ButtonWidget<>(x, y, 18, 18, "", data -> this.slotReference.putStack(circuit))
                    .addBackgroundTextures(TJGuiTextures.EMPTY_BUTTON, TJTextureArea.item(circuit))
                    .addHoverTooltip(circuit.getDisplayName())
                    .addHoverTooltip(TextFormatting.GRAY, "metaitem.int_circuit.configuration", IntCircuitIngredient.getCircuitConfiguration(circuit)));
        }
        widgetConsumer.accept(this.panelWidgetGroup);
        return this;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        final boolean shiftClick = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
        if (this.isMouseOverElement(mouseX, mouseY) && shiftClick && button == 0 && this.panelWidgetGroup != null) {
            if (this.panelWidgetGroup.isPanelOpen()) {
                this.panelWidgetGroup.closePanel();
            } else this.panelWidgetGroup.openPanel();
            return true;
        } else return super.mouseClicked(mouseX, mouseY, button);
    }
}
