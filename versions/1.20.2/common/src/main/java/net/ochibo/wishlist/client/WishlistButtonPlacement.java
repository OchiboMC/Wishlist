package net.ochibo.wishlist.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

/** Places the Wishlist screen button while avoiding visible widgets and JEI addon buttons. */
public final class WishlistButtonPlacement {
    public record Rect(int x, int y, int width, int height) {
        boolean overlaps(Rect other) {
            return x < other.x + other.width && x + width > other.x
                    && y < other.y + other.height && y + height > other.y;
        }
    }

    private static volatile boolean addonsScanned;
    private static Class<?> jeiPlusPlusConfigClass;
    private static Field jeiPlusPlusTreeEnabledField;
    private static Class<?> neiConfigButtonClass;
    private static Method neiVisibleMethod;
    private static Method neiCountMethod;
    private static Method neiButtonXMethod;
    private static Method neiConfigYMethod;
    private static Method neiSizeMethod;

    private WishlistButtonPlacement() {}

    public static Rect forScreen(Screen screen, boolean jei, boolean emi) {
        List<Rect> occupied = new ArrayList<>();
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget widget && widget.visible)
                occupied.add(new Rect(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
        }
        if (jei && !emi) {
            collectJeiAddonButtons(screen, occupied);
        }
        return place(screen.width, screen.height, jei, emi, occupied);
    }

    public static Rect place(int screenWidth, int screenHeight, boolean jei, boolean emi, List<Rect> occupied) {
        int startX = jei && !emi ? 50 : (emi ? 46 : 2);
        int y = jei && !emi ? screenHeight - 26 : screenHeight - 22;
        for (int x = startX; x + 20 <= screenWidth; x += 22) {
            Rect choice = new Rect(x, y, 20, 20);
            if (occupied.stream().noneMatch(choice::overlaps)) return choice;
        }
        return new Rect(startX, y, 20, 20);
    }

    private static void collectJeiAddonButtons(Screen screen, List<Rect> occupied) {
        ensureAddonsScanned();
        if (jeiPlusPlusConfigClass != null && isJeiPlusPlusTreeEnabled()) {
            occupied.add(new Rect(50, screen.height - 26, 20, 20));
        }
        if (neiConfigButtonClass != null) {
            collectNeiAddonButtons(screen, occupied);
        }
    }

    private static void ensureAddonsScanned() {
        if (addonsScanned) return;
        synchronized (WishlistButtonPlacement.class) {
            if (addonsScanned) return;
            ClassLoader loader = WishlistButtonPlacement.class.getClassLoader();
            jeiPlusPlusConfigClass = findClass("com.lingmu0.JeiPlusPlusMod.JeiPlusPlusConfig", loader);
            if (jeiPlusPlusConfigClass != null) {
                jeiPlusPlusTreeEnabledField = findField(jeiPlusPlusConfigClass, "RECIPE_TREE_ENABLED");
            }
            neiConfigButtonClass = findClass("neiaddon.ConfigButton", loader);
            if (neiConfigButtonClass != null) {
                neiVisibleMethod = findMethod(neiConfigButtonClass, "visible", Screen.class);
                neiCountMethod = findMethod(neiConfigButtonClass, "count", Screen.class);
                neiButtonXMethod = findMethod(neiConfigButtonClass, "buttonX", int.class);
                Class<?> neiJeiButtonsClass = findClass("neiaddon.JeiButtons", loader);
                if (neiJeiButtonsClass != null) {
                    neiConfigYMethod = findMethod(neiJeiButtonsClass, "configY", int.class);
                    neiSizeMethod = findMethod(neiJeiButtonsClass, "size");
                }
            }
            addonsScanned = true;
        }
    }

    private static boolean isJeiPlusPlusTreeEnabled() {
        Field field = jeiPlusPlusTreeEnabledField;
        if (field == null) return true;
        try {
            Object value = field.get(null);
            if (value instanceof Boolean flag) return flag;
            if (value != null) {
                Method get = value.getClass().getMethod("get");
                Object result = get.invoke(value);
                if (result instanceof Boolean flag) return flag;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Fall back to reserving the default JEI++ button slot.
        }
        return true;
    }

    private static void collectNeiAddonButtons(Screen screen, List<Rect> occupied) {
        if (neiVisibleMethod != null && neiCountMethod != null && neiButtonXMethod != null
                && neiConfigYMethod != null && neiSizeMethod != null) {
            try {
                if (!Boolean.TRUE.equals(neiVisibleMethod.invoke(null, screen))) return;
                int count = ((Number) neiCountMethod.invoke(null, screen)).intValue();
                int y = ((Number) neiConfigYMethod.invoke(null, screen.height)).intValue();
                int size = ((Number) neiSizeMethod.invoke(null)).intValue();
                if (count > 0 && size > 0) {
                    for (int i = 0; i < count; i++) {
                        int x = ((Number) neiButtonXMethod.invoke(null, i)).intValue();
                        occupied.add(new Rect(x, y, size, size));
                    }
                    return;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Fall back to reserving NEI's default N and S button slots.
            }
        }
        occupied.add(new Rect(50, screen.height - 26, 20, 20));
        occupied.add(new Rect(72, screen.height - 26, 20, 20));
    }

    private static Class<?> findClass(String name, ClassLoader loader) {
        try {
            return Class.forName(name, false, loader);
        } catch (ClassNotFoundException | LinkageError ignored) {
            return null;
        }
    }

    private static Field findField(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private static Method findMethod(Class<?> owner, String name, Class<?>... params) {
        try {
            Method method = owner.getDeclaredMethod(name, params);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }
}
