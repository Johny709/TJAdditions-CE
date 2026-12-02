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

    public static List<ITextComponent> splitText(ITextComponent textComponent, int maxTextLength, FontRenderer fontRendererIn) {
        boolean flag = false;
        StringBuilder colorCode = new StringBuilder();
        final List<ITextComponent> textComponentList = new ArrayList<>();
        final List<ITextComponent> siblings = new ArrayList<>(Collections.singleton(textComponent));
        siblings.addAll(textComponent.getSiblings());
        for (int i = 0; i < siblings.size(); i++) {
            final ITextComponent sibling = siblings.get(i);
            String text = sibling.getUnformattedComponentText();
            int textLeft = fontRendererIn.getStringWidth(text);
            if (textLeft >= maxTextLength) {
                for (; textLeft > 0; textLeft -= maxTextLength) {
                    final String text1 = fontRendererIn.trimStringToWidth(text, Math.min(maxTextLength, textLeft), true);
                    final String text2 = fontRendererIn.trimStringToWidth(text, Math.min(maxTextLength, textLeft));
                    textComponent.appendSibling(new TextComponentString(colorCode + text1)
                            .setStyle(sibling.getStyle().createShallowCopy()));
                    textComponentList.add(textComponent);
                    colorCode = new StringBuilder();
                    for (int j = 0; j < text2.length(); j++) {
                        final char letter = text2.charAt(j);
                        if (i < text2.length() - 1 && letter == '§')
                            colorCode.append(text2, j, j + 2);
                    }
                    textComponent = new TextComponentString("");
                    text = text1;
                }
                if (i == 0) {
                    flag = true;
                    break;
                }
            }
        }
        if (!flag)
            textComponentList.add(textComponent);
        return textComponentList;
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
