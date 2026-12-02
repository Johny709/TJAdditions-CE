package tj.mui.widgets;

import gregtech.api.gui.IRenderContext;
import gregtech.api.gui.Widget;
import gregtech.api.gui.widgets.AbstractWidgetGroup;
import gregtech.api.gui.widgets.tab.ITabInfo;
import gregtech.api.gui.widgets.tab.TabListRenderer;
import gregtech.api.util.Position;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import mezz.jei.api.gui.IGhostIngredientHandler;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.Tuple;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class TJTabGroup extends TJWidgetGroup<TJTabGroup> {

    private final List<ITabInfo> tabInfos = new ArrayList<>();
    private final Int2ObjectMap<TJWidgetGroup<?>> tabWidgets = new Int2ObjectOpenHashMap<>();
    private final TabListRenderer tabListRenderer;
    private int selectedTabIndex = 0;

    public TJTabGroup(Supplier<TabListRenderer> tabLocation, Position position) {
        super(position);
        this.tabListRenderer = tabLocation.get();
    }

    public void addTab(ITabInfo tabInfo, TJWidgetGroup<?> tabWidget) {
        this.tabInfos.add(tabInfo);
        final int tabIndex = this.tabInfos.size() - 1;
        this.tabWidgets.put(tabIndex, tabWidget);
        tabWidget.setVisible(tabIndex == this.selectedTabIndex);
        this.addWidget(tabWidget);
    }

    @Override
    public List<Widget> getContainedWidgets(boolean includeHidden) {
        final ArrayList<Widget> containedWidgets = new ArrayList<>(this.widgets.size());

        if (includeHidden) {
            for (AbstractWidgetGroup widget : this.tabWidgets.values()) {
                containedWidgets.add(widget);
                if (widget instanceof IWidgetGroup) continue;
                if (widget instanceof AbstractWidgetGroup)
                    containedWidgets.addAll(widget.getContainedWidgets(true));
            }
        } else {
            final AbstractWidgetGroup widgetGroup = this.tabWidgets.get(this.selectedTabIndex);
            containedWidgets.add(widgetGroup);
            containedWidgets.addAll(widgetGroup.getContainedWidgets(false));
        }

        return containedWidgets;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInBackground(int mouseX, int mouseY, IRenderContext context) {
        this.tabListRenderer.renderTabs(this.getPosition(), this.tabInfos, this.sizes.getWidth(), this.sizes.getHeight(), this.selectedTabIndex);
        this.tabWidgets.get(this.selectedTabIndex).drawInBackground(mouseX, mouseY, context);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawInForeground(int mouseX, int mouseY) {
        final Tuple<ITabInfo, int[]> tabOnMouse = getTabOnMouse(mouseX, mouseY);
        if (tabOnMouse != null) {
            final int[] tabSizes = tabOnMouse.getSecond();
            final ITabInfo tabInfo = tabOnMouse.getFirst();
            final boolean isSelected = this.tabInfos.get(this.selectedTabIndex) == tabInfo;
            tabInfo.renderHoverText(tabSizes[0], tabSizes[1], tabSizes[2], tabSizes[3], this.sizes.getWidth(), this.sizes.getHeight(), isSelected, mouseX, mouseY);
        }
        this.tabWidgets.get(this.selectedTabIndex).drawInForeground(mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        final Tuple<ITabInfo, int[]> tabOnMouse = getTabOnMouse(mouseX, mouseY);
        if (tabOnMouse != null) {
            final ITabInfo tabInfo = tabOnMouse.getFirst();
            final int tabIndex = this.tabInfos.indexOf(tabInfo);
            if (this.selectedTabIndex != tabIndex) {
                this.setSelectedTab(tabIndex);
                this.playButtonClickSound();
                this.writeClientAction(2, buf -> buf.writeVarInt(tabIndex));
                return true;
            }
        }
        return this.tabWidgets.get(this.selectedTabIndex).mouseClicked(mouseX, mouseY, button);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseDragged(int mouseX, int mouseY, int button, long timeDragged) {
        return this.tabWidgets.get(this.selectedTabIndex).mouseDragged(mouseX, mouseY, button, timeDragged);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseWheelMove(int mouseX, int mouseY, int wheelDelta) {
        return this.tabWidgets.get(this.selectedTabIndex).mouseWheelMove(mouseX, mouseY, wheelDelta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseReleased(int mouseX, int mouseY, int button) {
        return this.tabWidgets.get(this.selectedTabIndex).mouseReleased(mouseX, mouseY, button);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void updateScreen() {
        this.tabWidgets.get(this.selectedTabIndex).updateScreen();
    }

    private void setSelectedTab(int tabIndex) {
        this.tabWidgets.get(this.selectedTabIndex).setVisible(false);
        this.tabWidgets.get(tabIndex).setVisible(true);
        this.selectedTabIndex = tabIndex;
    }

    @Override
    public void detectAndSendChanges() {
        this.tabWidgets.get(this.selectedTabIndex).detectAndSendChanges();
    }

    @Override
    public void handleClientAction(int id, PacketBuffer buffer) {
        super.handleClientAction(id, buffer);
        if (id == 2) {
            final int tabIndex = buffer.readVarInt();
            if (this.selectedTabIndex != tabIndex) {
                this.setSelectedTab(tabIndex);
            }
        }
    }

    @Override
    public Object getIngredientOverMouse(int mouseX, int mouseY) {
        return this.tabWidgets.get(this.selectedTabIndex).getIngredientOverMouse(mouseX, mouseY);
    }

    @Override
    public List<IGhostIngredientHandler.Target<?>> getPhantomTargets(Object ingredient) {
        return this.tabWidgets.get(this.selectedTabIndex).getPhantomTargets(ingredient);
    }

    @Override
    public void getRectangles(List<Rectangle> rectangles) {
        super.getRectangles(rectangles);
        for (int tabIndex = 0; tabIndex < this.tabInfos.size(); tabIndex++) {
            final int[] tabSizes = this.tabListRenderer.getTabPos(tabIndex, this.sizes.getWidth(), this.sizes.getHeight());
            tabSizes[0] += getPosition().x;
            tabSizes[1] += getPosition().y;
            rectangles.add(new Rectangle(tabSizes[0], tabSizes[1], tabSizes[2], tabSizes[3]));
        }
    }

    private Tuple<ITabInfo, int[]> getTabOnMouse(int mouseX, int mouseY) {
        for (int tabIndex = 0; tabIndex < this.tabInfos.size(); tabIndex++) {
            final ITabInfo tabInfo = this.tabInfos.get(tabIndex);
            final int[] tabSizes = this.tabListRenderer.getTabPos(tabIndex, this.sizes.getWidth(), this.sizes.getHeight());
            tabSizes[0] += getPosition().x;
            tabSizes[1] += getPosition().y;
            if (isMouseOverTab(mouseX, mouseY, tabSizes)) {
                return new Tuple<>(tabInfo, tabSizes);
            }
        }
        return null;
    }

    private static boolean isMouseOverTab(int mouseX, int mouseY, int[] tabSizes) {
        final int minX = tabSizes[0];
        final int minY = tabSizes[1];
        final int maxX = tabSizes[0] + tabSizes[2];
        final int maxY = tabSizes[1] + tabSizes[3];
        return mouseX >= minX && mouseY >= minY && mouseX < maxX && mouseY < maxY;
    }

    @Override
    public boolean isWidgetVisible(Widget widget) {
        return this.tabWidgets.containsKey(this.selectedTabIndex) && this.tabWidgets.get(this.selectedTabIndex) == widget;
    }
}
