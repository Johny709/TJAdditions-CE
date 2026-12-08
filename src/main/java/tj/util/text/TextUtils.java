package tj.util.text;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.translation.I18n;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TextUtils {

    private TextUtils() {}

    @Deprecated
    public static String translate(String locale, Object... format) {
        return I18n.translateToLocalFormatted(locale, format);
    }

    public static List<ITextComponent> splitTextComponent(ITextComponent textComponent, int maxTextLength, FontRenderer fontRendererIn) {
        final List<ITextComponent> textComponentList = new ArrayList<>();
        final List<ITextComponent> components = new ArrayList<>(Collections.singleton(textComponent));
        addNestedSiblings(components, textComponent);
        StringBuilder colorCode = new StringBuilder();
        int textLengthApplied = 0;
        boolean firstText = true;
        for (ITextComponent component : components) {
            for (String text : (component.getStyle().getFormattingCode() + component.getUnformattedComponentText()).split("\\\\n")) {
                int textLeft = fontRendererIn.getStringWidth(text) + textLengthApplied;
                for (int i = 0; textLeft > 0; i++, textLeft -= maxTextLength) {
                    final int trim = i == 0 ? maxTextLength - textLengthApplied : maxTextLength;
                    final String trimmedText = fontRendererIn.trimStringToWidth(text, trim, false);
                    if (trimmedText.isEmpty()) continue;
                    final int trimmedLength = trimmedText.length();
                    final int fontTrimmedLength = fontRendererIn.getStringWidth(trimmedText);
                    text = text.substring(trimmedLength);
                    if (firstText) {
                        firstText = false;
                        textComponentList.add(new TextComponentString(colorCode + trimmedText)
                                .setStyle(component.getStyle()));
                    } else if (textLengthApplied + fontTrimmedLength > maxTextLength) {
                        textLengthApplied = 0;
                        textComponentList.add(new TextComponentString(colorCode + trimmedText)
                                .setStyle(component.getStyle()));
                    } else textComponentList.get(textComponentList.size() - 1)
                            .appendSibling(new TextComponentString(colorCode + trimmedText)
                                    .setStyle(component.getStyle()));
                    textLengthApplied += fontTrimmedLength;
                    colorCode = new StringBuilder();
                    for (int j = 0; j < trimmedLength; j++) {
                        final char letter = trimmedText.charAt(j);
                        if (j < trimmedLength - 1 && letter == '§')
                            colorCode.append(trimmedText, j, j + 2);
                    }
                }
            }
        }
        return textComponentList;
    }

    public static void addNestedSiblings(List<ITextComponent> textComponentList, ITextComponent textComponent) {
        for (ITextComponent component : textComponent.getSiblings()) {
            if (!textComponentList.contains(component))
                textComponentList.add(component);
            if (!component.getSiblings().isEmpty()) {
                addNestedSiblings(textComponentList, component);
            }
        }
    }

    public static String getFormattedText(ITextComponent textComponent) {
        final StringBuilder stringbuilder = new StringBuilder();
        for (ITextComponent itextcomponent : textComponent) {
            final String s = itextcomponent.getUnformattedComponentText();
            if (!s.isEmpty()) {
                stringbuilder.append(itextcomponent.getStyle().getFormattingCode());
                stringbuilder.append(s);
            }
        }
        return stringbuilder.toString();
    }

    public static String stringFromArgs(int start, int end, String... args) {
        return stringFromArgs(start, end, " ", args);
    }

    public static String stringFromArgs(int start, int end, String append, String... args) {
        if (args.length < 1)
            return "";
        final StringBuilder tipStr = new StringBuilder();
        int i = start;
        while (true) {
            tipStr.append(args[i]);
            if (!(++i < end))
                break;
            tipStr.append(append);
        }
        return tipStr.toString();
    }

    public static TextBuilder.TooltipComponent text(String text) {
        return new TextBuilder.TooltipComponent(false, text);
    }

    public static TextBuilder.TooltipComponent lang(String lang, Object... args) {
        return new TextBuilder.TooltipComponent(true, lang, args);
    }
}
