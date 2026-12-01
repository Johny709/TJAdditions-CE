package tj.mixin.gregtech.client;

import gregtech.api.gui.Widget;
import gregtech.api.gui.impl.ModularUIGui;
import gregtech.api.gui.impl.ModularUIGuiHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tj.mui.widgets.TJWidgetGroup;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

@Mixin(value = ModularUIGuiHandler.class, remap = false)
public abstract class MixinModularUIGuiHandler {

    @Inject(method = "getGuiExtraAreas(Lgregtech/api/gui/impl/ModularUIGui;)Ljava/util/List;", at = @At("RETURN"), cancellable = true)
    private void injectGetGuiExtraAreas(ModularUIGui guiContainer, CallbackInfoReturnable<List<Rectangle>> cir) {
        final List<Rectangle> rectangles = new ArrayList<>();
        for (Widget widget : guiContainer.getModularUI().guiWidgets.values()) {
            rectangles.add(widget.toRectangleBox());
            if (widget instanceof TJWidgetGroup<?>)
                ((TJWidgetGroup<?>) widget).getRectangles(rectangles);
        }
        cir.setReturnValue(rectangles);
    }
}
