package local.killeffect;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Thin drawing layer for the settings screen. The handful of GUI calls is resolved by name at
 * first use, so the screen keeps working (or quietly degrades) if a signature differs slightly
 * between game builds instead of crashing.
 */
final class Ui {
    private static Method fill;
    private static Method text;
    private static Method width;
    private static boolean fillMissing;
    private static boolean textMissing;
    private static boolean widthMissing;

    private Ui() {
    }

    static void fill(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int argb) {
        if (fillMissing || x2 <= x1 || y2 <= y1) {
            return;
        }
        try {
            if (fill == null) {
                fill = g.getClass().getMethod("fill", Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE);
            }
            fill.invoke(g, x1, y1, x2, y2, argb);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            fillMissing = true;
        }
    }

    /** Rectangle outline, one pixel wide. */
    static void frame(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int argb) {
        Ui.fill(g, x1, y1, x2, y1 + 1, argb);
        Ui.fill(g, x1, y2 - 1, x2, y2, argb);
        Ui.fill(g, x1, y1 + 1, x1 + 1, y2 - 1, argb);
        Ui.fill(g, x2 - 1, y1 + 1, x2, y2 - 1, argb);
    }

    /** Vertical gradient built from horizontal strips. */
    static void gradient(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int top, int bottom) {
        int height = y2 - y1;
        int strips = Math.min(height, 24);
        for (int i = 0; i < strips; ++i) {
            int a = y1 + height * i / strips;
            int b = y1 + height * (i + 1) / strips;
            Ui.fill(g, x1, a, x2, b, Ui.mix(top, bottom, strips <= 1 ? 0.0f : (float)i / (float)(strips - 1)));
        }
    }

    static int mix(int from, int to, float t) {
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 0xFF;
            int b = to >>> shift & 0xFF;
            result |= (Math.round((float)a + (float)(b - a) * t) & 0xFF) << shift;
        }
        return result;
    }

    static void text(GuiGraphicsExtractor g, Font font, Component value, int x, int y, int argb) {
        if (textMissing || font == null) {
            return;
        }
        try {
            if (text == null) {
                text = g.getClass().getMethod("text", Font.class, Component.class, Integer.TYPE, Integer.TYPE, Integer.TYPE);
            }
            text.invoke(g, font, value, x, y, argb);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            textMissing = true;
        }
    }

    static int width(Font font, Component value) {
        if (!widthMissing && font != null) {
            try {
                if (width == null) {
                    for (Method method : font.getClass().getMethods()) {
                        if (!method.getName().equals("width") || method.getParameterCount() != 1 || method.getReturnType() != Integer.TYPE || !method.getParameterTypes()[0].isInstance(value)) continue;
                        width = method;
                        break;
                    }
                    if (width == null) {
                        widthMissing = true;
                    }
                }
                if (width != null) {
                    return (Integer)width.invoke(font, value);
                }
            } catch (ReflectiveOperationException | RuntimeException exception) {
                widthMissing = true;
            }
        }
        return 6 * 8;
    }

    static void centered(GuiGraphicsExtractor g, Font font, Component value, int centerX, int y, int argb) {
        Ui.text(g, font, value, centerX - Ui.width(font, value) / 2, y, argb);
    }

    static void right(GuiGraphicsExtractor g, Font font, Component value, int rightX, int y, int argb) {
        Ui.text(g, font, value, rightX - Ui.width(font, value), y, argb);
    }

    /** Opens (or, with null, closes) a screen through the game's GUI object. */
    static boolean setScreen(Screen screen) {
        try {
            Minecraft client = Minecraft.getInstance();
            Field field = client.getClass().getField("gui");
            Object gui = field.get(client);
            for (Method method : gui.getClass().getMethods()) {
                if (!method.getName().equals("setScreen") || method.getParameterCount() != 1 || !method.getParameterTypes()[0].isAssignableFrom(Screen.class)) continue;
                method.invoke(gui, screen);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            // fall through
        }
        return false;
    }
}
