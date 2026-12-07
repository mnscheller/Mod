package buildhelper.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class ShuffleScreen extends Screen {
    // Panel-Maße
    private static final int PANEL_W = 266;
    private static final int PANEL_H = 168;
    private static final int CELL_W = 28;
    private static final int SLOT = 18;

    // GUI-Sprites (liegen im GUI-Atlas, Panel per Nine-Slice skaliert)
    private static final Identifier PANEL = Identifier.fromNamespaceAndPath(BuildHelperClient.MOD_ID, "container/shuffle_panel");
    private static final Identifier SLOT_SPRITE = Identifier.withDefaultNamespace("container/slot");
    private static final Identifier HIGHLIGHT_BACK = Identifier.withDefaultNamespace("container/slot_highlight_back");
    private static final Identifier HIGHLIGHT_FRONT = Identifier.withDefaultNamespace("container/slot_highlight_front");
    private static final int HIGHLIGHT_SIZE = 24; // Vanilla: 24 x 24, bei Item-Position - 4

    // Textfarben (immer mit Alpha FF!)
    private static final int COL_TEXT = 0xFF404040;
    private static final int COL_GREEN = 0xFF2E8B2E;

    private final ItemStack[] slots = new ItemStack[ShuffleConfig.SLOTS];
    private final int[] weights = new int[ShuffleConfig.SLOTS];
    private final EditBox[] fields = new EditBox[ShuffleConfig.SLOTS];

    // Drag & Drop
    private ItemStack dragged = null; // Item am Mauszeiger (null = nichts)
    private int dragSource = -1;      // Palette-Slot, aus dem gezogen wird (-1 = aus Inventar)
    private double pressX, pressY;    // wo die Maus gedrückt wurde

    private int left, top;

    public ShuffleScreen() {
        super(Component.translatable("screen.build-helper.title"));
        ShuffleConfig cfg = ShuffleConfig.INSTANCE;
        for (int i = 0; i < ShuffleConfig.SLOTS; i++) {
            Item item = cfg.getItem(i);
            slots[i] = item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
            weights[i] = cfg.weights[i];

        }
    }

    @Override
    protected void init() {
        left = (width - PANEL_W) / 2;
        top = (height - PANEL_H) / 2;

        for (int i = 0; i < ShuffleConfig.SLOTS; i++) {
            int index = i; // Kopie für die Lambdas

            // Feld 24 x 14 px, mittig in der 28 px breiten Zelle, direkt unter dem Slot
            EditBox field = new DigitBox(font,
                    paletteX(i) - 3, paletteY() + 20,
                    24, 14,
                    Component.empty());

            field.setMaxLength(3); // 0–999, leer = 0
            field.setValue(weights[i] == 0 ? "" : String.valueOf(weights[i]));
            // Erst nach setValue setzen, damit das Vorbelegen kein Gewicht überschreibt
            field.setResponder(s -> weights[index] = parseWeight(s));

            fields[i] = field;
            addRenderableWidget(field);
            updateField(i);
        }

    }

    // ---------- Positionen ----------

    private int paletteX(int i) { return left + 7 + i * CELL_W + (CELL_W - SLOT) / 2; }
    private int paletteY()      { return top + 18; }

    private int invX(int index) { return left + (PANEL_W - 9 * SLOT) / 2 + (index % 9) * SLOT; }
    private int invY(int index) {
        if (index < 9) return top + 142;
        return top + 80 + (index / 9 - 1) * SLOT;
    }

    private static boolean isOver(int x, int y, double mx, double my) {
        return mx >= x && mx < x + SLOT && my >= y && my < y + SLOT;
    }

    /** Welcher Palette-Slot liegt unter der Maus? -1 = keiner */
    private int paletteAt(double mx, double my) {
        for (int i = 0; i < ShuffleConfig.SLOTS; i++) {
            if (isOver(paletteX(i), paletteY(), mx, my)) return i;
        }
        return -1;
    }

    /** Welcher Inventar-Slot (0–35) liegt unter der Maus? -1 = keiner */
    private int inventoryAt(double mx, double my) {
        for (int i = 0; i < 36; i++) {
            if (isOver(invX(i), invY(i), mx, my)) return i;
        }
        return -1;
    }

    // ---------- Maus ----------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        boolean leftBtn = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        boolean rightBtn = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;

        // Es hängt schon ein Item am Cursor ("Klick-dann-Klick"-Modus)
        if (dragged != null) {
            if (leftBtn) {
                int target = paletteAt(mx, my);
                if (target >= 0) {
                    place(target);
                } else if (dragSource >= 0) {
                    removeSlot(dragSource); // Palette-Block ins Leere → entfernen
                }
            }
            clearDrag();
            return true;
        }

        if (super.mouseClicked(event, doubleClick)) return true;

        int p = paletteAt(mx, my);

        if (rightBtn && p >= 0) {
            removeSlot(p);
            return true;
        }

        if (leftBtn) {
            if (p >= 0 && !slots[p].isEmpty()) {
                startDrag(slots[p].copy(), p, mx, my);
                return true;
            }
            int inv = inventoryAt(mx, my);
            if (inv >= 0) {
                ItemStack stack = minecraft.player.getInventory().getItem(inv);
                if (!stack.isEmpty() && stack.getItem() instanceof BlockItem) {
                    startDrag(stack.copyWithCount(1), -1, mx, my);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragged == null || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseReleased(event);
        }
        double mx = event.x(), my = event.y();
        boolean moved = Math.abs(mx - pressX) > 3 || Math.abs(my - pressY) > 3;

        if (!moved) {
            return true; // nur geklickt → Item bleibt am Cursor
        }

        int target = paletteAt(mx, my);
        if (target >= 0) {
            place(target);
        } else if (dragSource >= 0) {
            removeSlot(dragSource); // ins Leere gezogen → entfernen
        }
        clearDrag();
        return true;
    }

    private void startDrag(ItemStack stack, int source, double mx, double my) {
        dragged = stack;
        dragSource = source;
        pressX = mx;
        pressY = my;
    }

    private void clearDrag() {
        dragged = null;
        dragSource = -1;
    }

    private void removeSlot(int i) {
        slots[i] = ItemStack.EMPTY;
        weights[i] = 0;
        updateField(i);
    }

    /** Legt das gezogene Item in Palette-Slot target ab. */
    /** Legt das gezogene Item in Palette-Slot target ab. */
    private void place(int target) {
        if (dragSource == target) return;

        if (dragSource >= 0) {
            // Innerhalb der Palette verschieben bzw. tauschen (Prozente wandern mit)
            ItemStack tmpStack = slots[target];
            int tmpWeight = tmpStack.isEmpty() ? 0 : weights[target];
            slots[target] = slots[dragSource];
            weights[target] = weights[dragSource];
            slots[dragSource] = tmpStack;
            weights[dragSource] = tmpWeight;
            updateField(dragSource);
        } else {
            // Neu aus dem Inventar
            boolean wasEmpty = slots[target].isEmpty();
            slots[target] = dragged.copyWithCount(1);
            if (wasEmpty || weights[target] == 0) weights[target] = 10;
        }
        updateField(target);
    }
    // ---------- Speichern ----------

    @Override
    public void removed() {
        ShuffleConfig cfg = ShuffleConfig.INSTANCE;
        for (int i = 0; i < ShuffleConfig.SLOTS; i++) {
            cfg.items[i] = slots[i].isEmpty() ? null
                    : BuiltInRegistries.ITEM.getKey(slots[i].getItem()).toString();
            cfg.weights[i] = weights[i];
        }
        ShuffleConfig.save();
        super.removed();
    }

    // ---------- Zeichnen ----------

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractBackground(g, mx, my, delta);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, PANEL, left, top, PANEL_W, PANEL_H);
        for (int i = 0; i < ShuffleConfig.SLOTS; i++) drawSlotBg(g, paletteX(i), paletteY(), mx, my);
        for (int i = 0; i < 36; i++) drawSlotBg(g, invX(i), invY(i), mx, my);
    }

    /** x/y = linke obere Ecke des 18x18-Slots (das Item sitzt bei +1/+1). */
    private void drawSlotBg(GuiGraphicsExtractor g, int x, int y, int mx, int my) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_SPRITE, x, y, SLOT, SLOT);
        // Hinterer Teil des Vanilla-Highlights liegt unter dem Item
        if (isOver(x, y, mx, my)) drawHighlight(g, HIGHLIGHT_BACK, x, y);
    }

    /** Highlight-Sprite (24x24) um den Slot bei x/y, wie Vanilla: Item-Position - 4. */
    private static void drawHighlight(GuiGraphicsExtractor g, Identifier sprite, int x, int y) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x + 1 - 4, y + 1 - 4, HIGHLIGHT_SIZE, HIGHLIGHT_SIZE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);

        g.text(font, title, left + 7, top + 6, COL_TEXT, false);
        g.text(font, Component.translatable("screen.build-helper.inventory"),
                left + 7, top + 68, COL_TEXT, false);

        int sum = 0;
        for (int i = 0; i < ShuffleConfig.SLOTS; i++) if (!slots[i].isEmpty()) sum += weights[i];
        g.text(font, Component.translatable("screen.build-helper.total", sum),
                left + 7, top + 56, sum == 100 ? COL_GREEN : COL_TEXT, false);
        Component hint = Component.translatable("screen.build-helper.hint");
        g.text(font, hint, left + PANEL_W - 7 - font.width(hint), top + 56, COL_TEXT, false);


        ItemStack hovered = ItemStack.EMPTY;
        int hoverX = Integer.MIN_VALUE, hoverY = 0; // Slot unter der Maus (für das vordere Highlight)
        for (int i = 0; i < ShuffleConfig.SLOTS; i++) {
            g.item(slots[i], paletteX(i) + 1, paletteY() + 1);
            if (isOver(paletteX(i), paletteY(), mx, my)) {
                hovered = slots[i];
                hoverX = paletteX(i);
                hoverY = paletteY();
            }
        }

        Inventory inv = minecraft.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inv.getItem(i);
            g.item(stack, invX(i) + 1, invY(i) + 1);
            g.itemDecorations(font, stack, invX(i) + 1, invY(i) + 1);
            if (isOver(invX(i), invY(i), mx, my)) {
                hovered = stack;
                hoverX = invX(i);
                hoverY = invY(i);
            }
        }

        // Vorderer Teil des Vanilla-Highlights liegt über dem Item
        if (hoverX != Integer.MIN_VALUE) drawHighlight(g, HIGHLIGHT_FRONT, hoverX, hoverY);

        if (dragged != null) {
            // Gezogenes Item zuletzt und über allem zeichnen
            g.nextStratum();
            g.item(dragged, mx - 8, my - 8);
        } else if (!hovered.isEmpty()) {
            g.setTooltipForNextFrame(font, hovered, mx, my);
        }



    }
    /** Liest ein Prozentfeld. Stürzt nie ab: Nicht-Ziffern werden ignoriert, leer = 0. */
    private static int parseWeight(String s) {
        String digits = s.replaceAll("\\D", "");
        if (digits.isEmpty()) return 0;
        return Integer.parseInt(digits.length() > 3 ? digits.substring(0, 3) : digits);
    }

    /**
     * Textfeld, das nur Ziffern annimmt. 26.3 hat kein EditBox.setFilter mehr;
     * Tippen, Einfügen und IME-Eingaben laufen alle über insertText.
     */
    private static class DigitBox extends EditBox {
        DigitBox(net.minecraft.client.gui.Font font, int x, int y, int w, int h, Component msg) {
            super(font, x, y, w, h, msg);
        }

        @Override
        public void insertText(String text) {
            String digits = text.replaceAll("\\D", "");
            if (!digits.isEmpty()) super.insertText(digits);
        }
    }

    private void updateField(int i) {
        if (fields[i] == null) return;
        fields[i].setValue(weights[i] == 0 ? "" : String.valueOf(weights[i]));
        fields[i].visible = !slots[i].isEmpty();
    }
}