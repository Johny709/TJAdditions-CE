package tj.mui.widgets;

import com.google.common.base.Preconditions;
import gregtech.api.gui.GuiTextures;
import gregtech.api.util.Position;
import gregtech.api.util.Size;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import tj.mui.TJTextureArea;
import tj.util.consumers.QuadConsumer;

import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public class ButtonWidget<R extends ButtonWidget<R>> extends TJWidget<R> {

    protected QuadConsumer<String, Integer, Integer, Integer> textResponderWithMouse;
    protected Supplier<String[]> formatSupplier;
    protected Supplier<String> buttonIdSupplier;
    protected Supplier<String> dynamicTooltipText;
    protected Consumer<String> buttonResponder;
    protected Consumer<ClickData> buttonResponder2;
    protected String[] format;
    protected String buttonId;
    protected String titleHoverTooltipText;
    protected String hoverTooltipText;
    protected ItemStack displayItem;
    protected int textColor = 0xFFFFFF;
    protected long buttonIdAsLong;

    public ButtonWidget(int x, int y, int width, int height) {
        this(x, y, width, height, null, null);
    }

    public ButtonWidget(int x, int y, int width, int height, String displayText, Consumer<ClickData> buttonResponder2) {
        super(new Position(x, y), new Size(width, height));
        this.addBackgroundTextures(GuiTextures.VANILLA_BUTTON, TJTextureArea.text(displayText));
        this.buttonResponder2 = buttonResponder2;
    }

    /**
     * Set responder for when this button gets pressed. This respond with the buttonId along with mouse click values.
     * @param textResponderWithMouse (buttonId, mouseX, mouseY, button) ->
     */
    public R setButtonResponderWithMouse(QuadConsumer<String, Integer, Integer, Integer> textResponderWithMouse) {
        this.textResponderWithMouse = textResponderWithMouse;
        return this.thisWidget();
    }

    /**
     * Button title hover tooltip
     * Translates the passed in String for display when cursor is hovering over this widget.
     * @param titleHoverTooltipText The String text to translate
     */
    public R setTitleHoverTooltipText(String titleHoverTooltipText) {
        this.titleHoverTooltipText = titleHoverTooltipText;
        return this.thisWidget();
    }

    /**
     * Button description hover tooltip
     * Translates the passed in String for display when cursor is hovering over this widget.
     * @param hoverTooltipText The String text to translate
     */
    public R setHoverTooltipText(String hoverTooltipText) {
        Preconditions.checkNotNull(hoverTooltipText, "tooltipText");
        this.hoverTooltipText = hoverTooltipText;
        return this.thisWidget();
    }

    /**
     * Translates the passed in String for display when cursor is hovering over this widget. Updated every tick by supplier.
     */
    public R setDynamicTooltipText(Supplier<String> dynamicTooltipText) {
        Preconditions.checkNotNull(dynamicTooltipText, "dynamicTooltipText");
        this.dynamicTooltipText = dynamicTooltipText;
        return this.thisWidget();
    }

    /**
     * The format args used for translating series of text for TooltipText. Text is constantly updated by the supplier.
     * @apiNote
     * <p>Very similar to I18n.format() where Object... param is the series of text being translated. See setTooltipText for String translateKey param.
     * <pre>{@code
     *     I18n.format(String translateKey, Object... parameters)
     * }</pre>
     *
     * @param formatSupplier translate series of text
     */
    public R setTooltipFormat(Supplier<String[]> formatSupplier) {
        this.formatSupplier = formatSupplier;
        this.format = new String[formatSupplier.get().length];
        return this.thisWidget();
    }

    /**
     * Set responder for when this button gets pressed. This respond with the buttonId.
     * @param buttonResponder buttonId ->
     */
    public R setButtonResponder(Consumer<String> buttonResponder) {
        this.buttonResponder = buttonResponder;
        return this.thisWidget();
    }

    /**
     * Set buttonId that will be used to determine response type. Null will be treated as empty string.
     * This is redundant if {@link #setDynamicButtonId(Supplier)} is set.
     * @param buttonId button
     */
    public R setButtonId(String buttonId) {
        this.buttonId = buttonId;
        return this.thisWidget();
    }

    /**
     * Appends extra string to the end of current buttonId.
     * @param buttonId button
     */
    public R appendButtonId(UnaryOperator<String> buttonId) {
        this.buttonId = buttonId.apply(this.buttonId);
        return this.thisWidget();
    }

    /**
     * Set item to display on button.
     * @param displayItem ItemStack
     */
    public R setItemDisplay(ItemStack displayItem) {
        this.displayItem = displayItem;
        return this.thisWidget();
    }

    /**
     * Set text to display on button.
     * @param displayText text
     */
    public R setDisplayText(String displayText) {
        this.addBackgroundTextures(TJTextureArea.text(displayText));
        return this.thisWidget();
    }

    /**
     * Color of display text.
     * @param textColor hex color
     */
    public R setDisplayTextColor(int textColor) {
        this.textColor = textColor;
        return this.thisWidget();
    }

    public R setButtonIdAsLong(long buttonIdAsLong) {
        this.buttonIdAsLong = buttonIdAsLong;
        return this.thisWidget();
    }

    /**
     * setting this will update the buttonId automatically which will replace buttonId defined in {@link #setButtonId(String)}
     */
    public R setDynamicButtonId(Supplier<String> buttonIdSupplier) {
        this.buttonIdSupplier = buttonIdSupplier;
        return this.thisWidget();
    }

    public long getButtonIdAsLong() {
        return this.buttonIdAsLong;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean mouseClicked(int mouseX, int mouseY, int button) {
        if (this.isActive && this.isMouseOverElement(mouseX, mouseY)) {
            this.playButtonClickSound();
            this.writeClientAction(1, buffer -> {
                buffer.writeString(this.buttonId != null ? this.buttonId : "");
                buffer.writeInt(mouseX);
                buffer.writeInt(mouseY);
                final ClickData clickData = new ClickData(button, Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT), Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL));
                clickData.writeToBuf(buffer);
            });
            return true;
        } else return false;
    }

    @Override
    public void handleClientAction(int id, PacketBuffer buffer) {
        super.handleClientAction(id, buffer);
        if (id == 1) {
            final String buttonId = buffer.readString(Short.MAX_VALUE);
            final int mouseX = buffer.readInt();
            final int mouseY = buffer.readInt();
            final ClickData clickData = ClickData.readFromBuf(buffer);
            if (this.buttonResponder != null)
                this.buttonResponder.accept(buttonId);
            if (this.buttonResponder2 != null)
                this.buttonResponder2.accept(clickData);
            if (this.textResponderWithMouse != null)
                this.textResponderWithMouse.accept(buttonId, mouseX, mouseY, clickData.button);
        }
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (!this.isActive) return;
        if (this.formatSupplier != null) {
            final String[] formatArgs = this.formatSupplier.get();
            this.writeUpdateInfo(1, buffer -> {
                buffer.writeInt(formatArgs.length);
                for (String format : formatArgs) {
                    buffer.writeString(format);
                }
            });
        }
        if (this.buttonIdSupplier != null) {
            final String buttonId = this.buttonIdSupplier.get();
            if (this.buttonId == null || !this.buttonId.equals(buttonId)) {
                this.buttonId = buttonId;
                this.writeUpdateInfo(2, buffer -> buffer.writeString(this.buttonId));
            }
        }
        if (this.dynamicTooltipText != null) {
            final String tooltipText = this.dynamicTooltipText.get();
            if (this.hoverTooltipText == null || !this.hoverTooltipText.equals(tooltipText)) {
                this.hoverTooltipText = tooltipText;
                this.writeUpdateInfo(3, buffer -> buffer.writeString(this.hoverTooltipText));
            }
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void readUpdateInfo(int id, PacketBuffer buffer) {
        super.readUpdateInfo(id, buffer);
        if (id == 1) {
            final int size = buffer.readInt();
            for (int i = 0; i < size; i++) {
               this.format[i] =  buffer.readString(Short.MAX_VALUE);
            }
        } else if (id == 2) {
            this.buttonId = buffer.readString(Short.MAX_VALUE);
        } else if (id == 3) {
            this.hoverTooltipText = buffer.readString(Short.MAX_VALUE);
        }
    }
}
