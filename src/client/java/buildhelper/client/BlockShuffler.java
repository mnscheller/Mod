package buildhelper.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.ChatFormatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class BlockShuffler {
    public static boolean is_enabled = false;
    private static final Random _Random = new Random();
    public static boolean ignore_is_enabled = false;

    /** Wird vor jedem Rechtsklick aufgerufen (aus dem Mixin). @return true = Rechtsklick abbrechen (nichts platzieren) */
    public static boolean beforeUseItem(Minecraft mc) {
        List<Item> emptyStackList = new ArrayList<>();
        if (!is_enabled) return false;

        LocalPlayer player = mc.player;
        MultiPlayerGameMode gameMode = mc.gameMode;
        if (player == null || gameMode == null) return false;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;

        ShuffleConfig cfg = ShuffleConfig.INSTANCE;
        Inventory inv = player.getInventory();
        Item held = player.getMainHandItem().getItem();

        boolean holdingPaletteBlock = false;
        List<Item> candidates = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        int total = 0;

        for (int i = 0; i < ShuffleConfig.SLOTS; i++) {
            Item item = cfg.getItem(i);
            if (item == Items.AIR) continue;
            if (item == held) holdingPaletteBlock = true;
            int weight = cfg.weights[i];
            if (weight <= 0) continue;
            if (findSlot(inv, item) < 0) {
                // Leerer Stack: nie auswählen (sonst setSelectedSlot(-1) → Absturz)
                emptyStackList.add(item);
                continue;
            }
            candidates.add(item);
            weights.add(weight);
            total += weight;
        }
        // Kein Palette-Block in der Hand (z. B. Schwert) → normaler Rechtsklick, keine Warnung
        if (!holdingPaletteBlock) return false;

        // Warnung nur, wenn "Fehlende ignorieren" aus ist
        if (!emptyStackList.isEmpty() && !ignore_is_enabled) {
            Component msg;
            if (emptyStackList.size() == 1) {
                msg = Component.translatable("msg.blockshuffle.empty", nameOf(emptyStackList.getFirst()));
            } else {
                // Mehrere leer → Anzahl + Hinweis auf die Taste für die Liste
                msg = Component.translatable("msg.blockshuffle.empty_multi", emptyStackList.size(),
                        Component.keybind("key.build-helper.show-missing"));
            }
            mc.gui.hud.setOverlayMessage(msg.copy().withStyle(ChatFormatting.RED), false);
            return true; // Fehlende nicht ignorieren → nichts platzieren
        }

        if (total == 0) return false;

        // Gewichtete Zufallsauswahl
        int r = _Random.nextInt(total);
        Item chosen = candidates.getFirst();
        for (int i = 0; i < candidates.size(); i++) {
            r -= weights.get(i);
            if (r < 0) { chosen = candidates.get(i); break; }
        }

        int slot = findSlot(inv, chosen);
        if (slot < 9) {
            // Liegt in der Hotbar → dorthin wechseln
            inv.setSelectedSlot(slot);
        } else {
            // Liegt im Hauptinventar → in den aktuellen Hotbar-Slot tauschen
            gameMode.handleContainerInput(
                    player.inventoryMenu.containerId,
                    slot,
                    inv.getSelectedSlot(),
                    ContainerInput.SWAP,
                    player);
        }
        return false;
    }

    /**
     * Zeigt alle Palette-Blöcke (mit Gewicht > 0), die nicht im Inventar sind, in der Actionbar.
     * Funktioniert unabhängig davon, ob Shuffle oder "Fehlende ignorieren" an ist.
     */
    public static void showMissing(Minecraft mc) {
        if (mc.player == null) return;
        Inventory inv = mc.player.getInventory();
        ShuffleConfig cfg = ShuffleConfig.INSTANCE;

        List<Item> missing = new ArrayList<>();
        for (int i = 0; i < ShuffleConfig.SLOTS; i++) {
            Item item = cfg.getItem(i);
            if (item == Items.AIR || cfg.weights[i] <= 0) continue;
            if (findSlot(inv, item) < 0 && !missing.contains(item)) missing.add(item);
        }

        Component msg;
        if (missing.isEmpty()) {
            msg = Component.translatable("msg.blockshuffle.none_missing").withStyle(ChatFormatting.GREEN);
        } else {
            Component list = ComponentUtils.formatList(missing, BlockShuffler::nameOf);
            msg = Component.translatable("msg.blockshuffle.missing_list", list).withStyle(ChatFormatting.RED);
        }
        mc.gui.hud.setOverlayMessage(msg, false);
    }

    private static Component nameOf(Item item) {
        return item.getName(new ItemStack(item));
    }

    /** Sucht das Item zuerst in der Hotbar (0–8), dann im Hauptinventar (9–35). */
    private static int findSlot(Inventory inv, Item item) {
        for (int i = 0; i < 36; i++) {
            if (inv.getItem(i).is(item)) return i;
        }
        return -1;
    }
}