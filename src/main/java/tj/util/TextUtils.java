package tj.util;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.translation.I18n;
import net.minecraftforge.fml.common.FMLCommonHandler;
import tj.network.NetworkUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public final class TextUtils {

    private TextUtils() {}

    public static String translate(String locale, Object... format) {
        return I18n.translateToLocalFormatted(locale, format);
    }

    public static TextComponentString addTranslationText(String locale, Object... format) {
        return addTranslationText(null, locale, format);
    }

    public static TextComponentString addTranslationText(Consumer<TextComponentString> textBuilder, String locale, Object... format) {
        final TextComponentString textComponent = new TextComponentString(I18n.translateToLocalFormatted(locale, format));
        if (textBuilder != null)
            textBuilder.accept(textComponent);
        return textComponent;
    }

    public static List<ITextComponent> splitTextComponent(ITextComponent textComponent, int maxTextLength, FontRenderer fontRendererIn) {
        final List<ITextComponent> textComponentList = new ArrayList<>();
        if (fontRendererIn.getStringWidth(getFormattedText(textComponent)) <= maxTextLength) {
            textComponentList.add(textComponent);
            return textComponentList;
        }
        final List<ITextComponent> components = new ArrayList<>(Collections.singleton(textComponent));
        addNestedSiblings(components, textComponent);
        StringBuilder colorCode = new StringBuilder();
        for (ITextComponent component : components) {
            String text = component.getStyle().getFormattingCode() + component.getUnformattedComponentText();
            int textLeft = fontRendererIn.getStringWidth(text);
            for (; textLeft > 0; textLeft -= maxTextLength) {
                final String trimmedText = fontRendererIn.trimStringToWidth(text, maxTextLength, false);
                text = text.substring(trimmedText.length());
                textComponentList.add(new TextComponentString(colorCode + trimmedText)
                        .setStyle(component.getStyle()));
                colorCode = new StringBuilder();
                for (int j = 0; j < trimmedText.length(); j++) {
                    final char letter = trimmedText.charAt(j);
                    if (j < trimmedText.length() - 1 && letter == '§')
                        colorCode.append(trimmedText, j, j + 2);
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

    public static class TextBuilder {

        private final Int2ObjectMap<List<TooltipComponent>> lines = new Int2ObjectOpenHashMap<>();
        private int index;

        public TextBuilder() {
            this.lines.put(this.index, new ArrayList<>());
        }

        public TextBuilder add(TooltipComponent tooltipComponent) {
            this.lines.get(this.index).add(tooltipComponent);
            return this;
        }

        public TextBuilder addLine(TooltipComponent tooltipComponent) {
            this.lines.computeIfAbsent(this.index++, k -> new ArrayList<>())
                    .add(tooltipComponent);
            return this;
        }

        public void writeToBuffer(PacketBuffer buffer) {
            buffer.writeInt(this.lines.size());
            for (Int2ObjectMap.Entry<List<TooltipComponent>> entry : this.lines.int2ObjectEntrySet()) {
                buffer.writeInt(entry.getIntKey());
                buffer.writeInt(entry.getValue().size());
                for (TooltipComponent tooltipComponent : entry.getValue())
                    tooltipComponent.writeToBuffer(buffer);
            }
        }

        public static TextBuilder readFromBuffer(PacketBuffer buffer) {
            final TextBuilder builder = new TextBuilder();
            final int size = buffer.readInt();
            for (int i = 0; i < size; i++) {
                final int key = buffer.readInt();
                final int size1 = buffer.readInt();
                final List<TooltipComponent> tooltipComponents = new ArrayList<>(size1);
                for (int j = 0; j < size1; j++) {
                    tooltipComponents.add(TooltipComponent.readFromBuffer(buffer));
                }
                builder.lines.put(key, tooltipComponents);
            }
            return builder;
        }

        public List<String> build() {
            final boolean isClient = FMLCommonHandler.instance().getSide().isClient();
            final List<String> textList = new ArrayList<>();
            for (Int2ObjectMap.Entry<List<TooltipComponent>> entry : this.lines.int2ObjectEntrySet()) {
                final StringBuilder line = new StringBuilder();
                for (TooltipComponent tooltipComponent : entry.getValue()) {
                    line.append(tooltipComponent.color)
                            .append(isClient && tooltipComponent.lang ? net.minecraft.client.resources.I18n.format(tooltipComponent.text, tooltipComponent.args) :
                                    tooltipComponent.text)
                            .append(tooltipComponent.sep);
                }
                textList.add(line.toString());
            }
            return textList;
        }

        public static class TooltipComponent {

            private final String text;
            private final Object[] args;
            private final boolean lang;
            private String color = "";
            private String sep = " ";

            private TooltipComponent(boolean lang, String text, Object... args) {
                this.lang = lang;
                this.text = text;
                this.args = args;
            }

            public TooltipComponent setTextColor(String color) {
                this.color = color;
                return this;
            }

            public TooltipComponent setSep(String sep) {
                this.sep = sep;
                return this;
            }

            public void writeToBuffer(PacketBuffer buffer) {
                buffer.writeBoolean(this.lang);
                buffer.writeString(this.text);
                buffer.writeString(this.color);
                buffer.writeString(this.sep);
                buffer.writeInt(this.args.length);
                for (Object arg : this.args)
                    NetworkUtils.writeObjectToBuffer(arg, buffer);
            }

            public static TooltipComponent readFromBuffer(PacketBuffer buffer) {
                final boolean lang = buffer.readBoolean();
                final String text = buffer.readString(Short.MAX_VALUE);
                final String color = buffer.readString(Short.MAX_VALUE);
                final String sep = buffer.readString(Short.MAX_VALUE);
                final Object[] args = new Object[buffer.readInt()];
                for (int i = 0; i < args.length; i++) {
                    args[i] = NetworkUtils.readObjectFromBuffer(buffer);
                }
                return new TooltipComponent(lang, text, args)
                        .setTextColor(color)
                        .setSep(sep);
            }
        }
    }
}
