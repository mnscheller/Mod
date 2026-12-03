# Block Shuffle – Fabric-Mod für Minecraft 26.3

Projekt-Anleitung und Spezifikation. Die Datei ist so aufgebaut, dass du sie selbst Schritt für Schritt abarbeiten **oder** einem KI-Coding-Agenten (z. B. Claude Code) als Projektbeschreibung geben kannst.

---

## 1. Ziel der Mod

Beim Bauen soll automatisch zufällig zwischen mehreren Blöcken gewechselt werden, gewichtet nach Prozentwerten – z. B. 50 % Stein, 30 % Andesit, 20 % Bruchstein für natürlich wirkende Wände.

**Kernfunktionen**

1. **Palette-Menü** (Hotkey, Standard `G`): 9 Palette-Slots. Blöcke werden per Drag & Drop aus dem eigenen Inventar hineingezogen. Unter jedem Slot ein Zahlenfeld für die Gewichtung in Prozent.
2. **Ghost-Slots:** Das Menü legt nur *Kopien* als Platzhalter an. Echte Items werden im Menü niemals bewegt.
3. **Shuffle an/aus** (Hotkey, Standard `R`), mit Meldung in der Actionbar.
4. **Beim Platzieren:** Hält der Spieler einen Palette-Block und zielt auf einen Block, wird vor dem Platzieren gewichtet zufällig ein Palette-Block gewählt und in die Hand gewechselt.
5. **Speichern** der Palette in `config/blockshuffle.json`.

**Wichtigste Randbedingung:** Die Mod ist **rein clientseitig** und muss auf **Servern ohne die Mod** funktionieren. Sie darf daher nur Dinge tun, die ein normaler Spieler auch tun kann (Hotbar-Slot wechseln, Items im eigenen Inventar tauschen). Keine eigenen Netzwerkpakete, keine Server-Komponenten, kein eigener `ScreenHandler`/`AbstractContainerMenu`.

---

## 2. Technische Eckdaten (Stand Dezember 2026 – vor Projektstart prüfen)

| Was | Version / Wert |
|---|---|
| Minecraft | 26.3 |
| Java (JDK) | 25 |
| Fabric Loader | 0.19.5 oder neuer |
| Fabric Loom | 1.17 (Plugin-ID `net.fabricmc.fabric-loom`) |
| Gradle | 9.6.0 |
| Fabric API | aktuelle `+26.3`-Version (z. B. 0.161.x+26.3) |
| Mappings | **keine** – Minecraft 26.x ist nicht mehr obfuskiert, es gelten Mojangs echte Namen |

### Was seit 26.x anders ist (wichtig, falls du ältere Tutorials liest)

- **Mojang-Namen statt Yarn.** Ältere Tutorials benutzen Yarn-Namen (`MinecraftClient`, `DrawContext`, `Text` …). Für 26.3 gelten die Mojang-Namen (`Minecraft`, `GuiGraphics`, `Component` …). Übersetzungstabelle siehe Abschnitt 6.
- **Kein `mappings`-Eintrag** in `build.gradle`, und statt `modImplementation` heißt es `implementation`. Der Template-Generator erledigt das automatisch.
- **SDL statt GLFW** für Fenster und Eingabe. Tastencodes immer über `InputConstants` holen, **niemals** `GLFW.GLFW_KEY_…` oder hartcodierte Zahlen. Auch die Maustasten-Konstanten haben sich geändert.
- **Textfelder:** Für die Prozentfelder das Vanilla-`EditBox` benutzen. Eigene Text-Widgets müssten den neuen `TextInputManager` über Fokuswechsel informieren, sonst funktioniert die Tastatureingabe nicht. `EditBox` macht das bereits richtig.

---

## 3. Projekt anlegen (Schritt für Schritt)

### 3.1 Werkzeuge installieren

1. **JDK 25** installieren (z. B. Eclipse Temurin 25 von adoptium.net). Prüfen im Terminal: `java -version` sollte 25 anzeigen.
2. **IntelliJ IDEA Community** installieren.
3. In IntelliJ unter *Settings → Plugins* das Plugin **„Minecraft Development“** installieren. Es hilft bei Mixins und zeigt Fehler direkt an.

### 3.2 Projekt generieren

1. Öffne **https://fabricmc.net/develop/template/**
2. Eintragen:
   - **Mod Name:** `Block Shuffle`
   - **Mod ID:** `blockshuffle`
   - **Package Name:** z. B. `de.deinname.blockshuffle` (in dieser Anleitung steht `com.example.blockshuffle` – überall durch deinen ersetzen)
   - **Minecraft Version:** `26.3`
   - Kotlin: **aus**, Data Generation: **aus**
   - Falls angeboten, „Split client and common sources“: **an** (der Code kommt dann nach `src/client/java`)
3. ZIP herunterladen, entpacken, in IntelliJ über *File → Open* den Ordner öffnen.
4. Warten, bis Gradle fertig ist (beim ersten Mal mehrere Minuten, Minecraft wird heruntergeladen).
5. Prüfen, dass in `gradle.properties` die Versionen zu Abschnitt 2 passen. Wenn der Generator neuere vorschlägt, die neueren nehmen.

### 3.3 Testlauf ohne eigenen Code

Im Gradle-Fenster rechts *Tasks → fabric → runClient* ausführen (oder im Terminal `./gradlew runClient`). Minecraft startet mit der leeren Mod. Wenn das klappt, ist die Umgebung korrekt.

### 3.4 Generierten Beispielcode aufräumen

Der Template-Generator legt eventuell eine Beispiel-Mixin und eine `ModInitializer`-Klasse für die Serverseite an. Da die Mod rein clientseitig ist:
- Beispiel-Mixins löschen und aus der Mixin-JSON entfernen.
- Den `main`-Entrypoint (Server/Common) entfernen, nur den `client`-Entrypoint behalten.

---

## 4. Projektstruktur

```
src/client/java/com/example/blockshuffle/        (bzw. src/main/java/..., je nach Template)
├── BlockShuffleClient.java      Einstiegspunkt: Hotkeys, Tick-Event, Config laden
├── ShuffleConfig.java           Laden/Speichern von config/blockshuffle.json
├── BlockShuffler.java           Zufallsauswahl + Slot wechseln/tauschen
├── ShuffleScreen.java           Palette-Menü mit Ghost-Slots und Drag & Drop
└── mixin/
    └── MinecraftMixin.java      Hängt sich in den Rechtsklick ein

src/client/resources/   (bzw. src/main/resources/)
├── fabric.mod.json
├── blockshuffle.client.mixins.json   (Name wie vom Template vorgegeben)
└── assets/blockshuffle/lang/
    ├── de_de.json
    └── en_us.json
```

### fabric.mod.json – relevante Einträge

```json
{
  "id": "blockshuffle",
  "environment": "client",
  "entrypoints": {
    "client": ["com.example.blockshuffle.BlockShuffleClient"]
  },
  "mixins": [
    { "config": "blockshuffle.client.mixins.json", "environment": "client" }
  ],
  "depends": {
    "fabricloader": ">=0.19.5",
    "minecraft": "~26.3",
    "java": ">=25",
    "fabric-api": "*"
  }
}
```

### Mixin-JSON

```json
{
  "required": true,
  "package": "com.example.blockshuffle.mixin",
  "compatibilityLevel": "JAVA_25",
  "client": ["MinecraftMixin"],
  "injectors": { "defaultRequire": 1 }
}
```
`compatibilityLevel` so lassen, wie das Template es erzeugt, falls es abweicht.

---

## 5. Funktions-Spezifikation im Detail

### 5.1 Hotkeys

| Aktion | Standardtaste | Übersetzungsschlüssel |
|---|---|---|
| Shuffle an/aus | `R` | `key.blockshuffle.toggle` |
| Menü öffnen | `G` | `key.blockshuffle.menu` |

- Beide in einer eigenen Kategorie „Block Shuffle“ in den Steuerungseinstellungen, frei belegbar.
- Toggle zeigt `Block Shuffle: AN/AUS` in der Actionbar (nicht im Chat).
- Menü öffnet nur, wenn gerade kein anderer Screen offen ist.
- Der Shuffle-Zustand (an/aus) wird **nicht** gespeichert; nach Neustart ist er aus.

### 5.2 Palette-Menü (`ShuffleScreen`)

**Layout** (zentriertes Panel, Vanilla-Look: hellgrauer Hintergrund `#C6C6C6`, Slots dunkel umrandet):

```
┌──────────────────────────────────────────────┐
│ Block Shuffle                                │
│ [▢] [▢] [▢] [▢] [▢] [▢] [▢] [▢] [▢]          │  ← 9 Palette-Slots
│ [50][30][20][  ][  ][  ][  ][  ][  ]         │  ← Prozentfelder (EditBox)
│ Summe: 100%          Reinziehen · Rechtsklick entfernt │
│ Inventar                                     │
│ [▢][▢][▢][▢][▢][▢][▢][▢][▢]                  │  ← Inventar Zeile 1 (Index 9–17)
│ [▢][▢][▢][▢][▢][▢][▢][▢][▢]                  │  ← Zeile 2 (18–26)
│ [▢][▢][▢][▢][▢][▢][▢][▢][▢]                  │  ← Zeile 3 (27–35)
│ [▢][▢][▢][▢][▢][▢][▢][▢][▢]                  │  ← Hotbar (0–8)
└──────────────────────────────────────────────┘
```

Vorschlag für Maße: Palette-Zellen 28 px breit (damit „100“ ins Feld passt), Inventar-Slots 18 px Raster, Panel ca. 266 × 168 px.

**Bedienung**

| Eingabe | Wirkung |
|---|---|
| Linke Maustaste auf Inventar-Block gedrückt halten und auf Palette-Slot ziehen | Ghost-Kopie wird in den Slot gelegt |
| Linksklick auf Inventar-Block (ohne Ziehen), dann Klick auf Palette-Slot | dasselbe („am Cursor“-Modus) |
| Palette-Block in anderen Palette-Slot ziehen | verschieben; ist das Ziel belegt, werden beide getauscht (inkl. Prozente) |
| Palette-Block ins Leere ziehen | entfernen |
| Rechtsklick auf Palette-Slot | entfernen |
| `Esc` | schließen und speichern |

**Regeln**

- Nur Items, die `BlockItem` sind, dürfen in die Palette. Andere Items lassen sich nicht aufnehmen.
- Die Ghost-Kopie hat immer Anzahl 1. Das echte Inventar wird im Menü **nie** verändert.
- Wird ein Block neu in einen leeren Slot gelegt und das Feld ist leer, wird es mit `10` vorbelegt.
- Prozentfelder: nur Ziffern, max. 3 Zeichen (0–999). Leer = 0.
- „Summe: X %“ wird grün angezeigt, wenn X = 100, sonst dunkelgrau. Eine Summe ≠ 100 ist erlaubt, die Werte werden als relative Gewichte behandelt.
- Hover über einem Slot: weißes, halbtransparentes Highlight und Item-Tooltip.
- Das gezogene Item wird am Mauszeiger **über** allem anderen gezeichnet.
- Inventar-Anzeige zeigt die echten Stapelgrößen.
- Beim Schließen (`removed()`) wird gespeichert.

### 5.3 Shuffle-Logik (`BlockShuffler`)

Wird **bei jedem Rechtsklick vor** dem Platzieren aufgerufen (Mixin, Abschnitt 6.3). Ablauf:

1. Abbrechen, wenn Shuffle aus ist, kein Spieler/GameMode existiert oder der Spieler nicht auf einen Block zielt (`HitResult.Type.BLOCK`).
2. Abbrechen, wenn das Item in der Haupthand **nicht** in der Palette ist. (So öffnet man z. B. Türen mit einem Schwert ganz normal.)
3. Kandidaten sammeln: alle Palette-Einträge mit Gewicht > 0, die **irgendwo im Inventar (Index 0–35)** vorhanden sind. Gesamtgewicht bilden. Bei 0 abbrechen.
4. Gewichtet zufällig wählen:
   ```java
   int r = random.nextInt(total);
   for (int i = 0; i < candidates.size(); i++) {
       r -= weights.get(i);
       if (r < 0) { chosen = candidates.get(i); break; }
   }
   ```
5. Slot des gewählten Items suchen (Hotbar 0–8 bevorzugt, dann 9–35):
   - **In der Hotbar:** ausgewählten Hotbar-Slot auf diesen Index setzen.
   - **Im Hauptinventar:** per Inventar-Klick vom Typ `SWAP` in den **aktuell ausgewählten** Hotbar-Slot tauschen. Das ist dieselbe Aktion wie „Item im Inventar anvisieren und Zahlentaste drücken“ und funktioniert auf Vanilla-Servern.
6. Danach läuft der normale Vanilla-Rechtsklick weiter und platziert den neuen Block. Vanilla synchronisiert den gewählten Slot vor dem Platzieren selbst mit dem Server.

**Slot-Indizes im Spielerinventar-Menü (`InventoryMenu`):** 0 = Crafting-Ergebnis, 1–4 Crafting-Feld, 5–8 Rüstung, **9–35 Hauptinventar (gleiche Nummern wie im `Inventory`)**, 36–44 Hotbar, 45 Offhand. Für den SWAP-Klick ist die Slot-Nummer daher direkt der Inventar-Index 9–35, und der „Button“ ist die Hotbar-Nummer 0–8.

### 5.4 Config (`ShuffleConfig`)

Datei: `config/blockshuffle.json` (Pfad über `FabricLoader.getInstance().getConfigDir()`), mit Gson (in Minecraft enthalten) und Pretty-Printing.

```json
{
  "items": ["minecraft:stone", "minecraft:andesite", "minecraft:cobblestone", null, null, null, null, null, null],
  "weights": [50, 30, 20, 0, 0, 0, 0, 0, 0]
}
```

- Genau 9 Einträge in beiden Arrays. Ist die Datei kaputt oder hat die falsche Länge → Standardwerte (alles leer) benutzen und eine Warnung loggen, **nicht abstürzen**.
- Unbekannte Item-IDs (z. B. Block aus einer entfernten Mod) → als leer behandeln.

### 5.5 Übersetzungen

`de_de.json`:
```json
{
  "key.category.blockshuffle.main": "Block Shuffle",
  "key.blockshuffle.toggle": "Block Shuffle an/aus",
  "key.blockshuffle.menu": "Block-Shuffle-Menü öffnen",
  "msg.blockshuffle.on": "Block Shuffle: AN",
  "msg.blockshuffle.off": "Block Shuffle: AUS",
  "screen.blockshuffle.title": "Block Shuffle",
  "screen.blockshuffle.inventory": "Inventar",
  "screen.blockshuffle.total": "Summe: %s%%",
  "screen.blockshuffle.hint": "Reinziehen · Rechtsklick entfernt"
}
```
`en_us.json` analog auf Englisch. Der Schlüssel für die Tastenkategorie lautet in 26.3 `key.category.<mod-id>.<pfad>` (geprüft, siehe 6.1).

---

## 6. Umsetzung mit Mojang-Namen

> **Wichtig:** Die folgenden Code-Skizzen sind **nicht gegen 26.3 kompiliert**. Stellen mit `// PRÜFEN` haben sich in den letzten Versionen mehrfach geändert. Vor dem Benutzen in IntelliJ per Strg+Klick in die Minecraft-Klasse springen und die echte Signatur nachsehen. Da 26.x nicht obfuskiert ist, ist der Minecraft-Quellcode dort direkt lesbar.

### 6.0 Übersetzungstabelle Yarn → Mojang (für ältere Tutorials)

| Yarn (alt) | Mojang (26.3) |
|---|---|
| `MinecraftClient` | `Minecraft` |
| `client.player` (`ClientPlayerEntity`) | `minecraft.player` (`LocalPlayer`) |
| `client.interactionManager` | `minecraft.gameMode` (`MultiPlayerGameMode`) |
| `client.crosshairTarget` | `minecraft.hitResult` |
| `client.currentScreen` | `minecraft.screen` |
| `doItemUse()` | `startUseItem()` |
| `PlayerInventory` | `Inventory` |
| `inventory.selectedSlot` | `inventory.getSelectedSlot()` / `setSelectedSlot(int)` |
| `getStack(i)` | `getItem(i)` |
| `stack.isOf(item)` | `stack.is(item)` |
| `player.playerScreenHandler.syncId` | `player.inventoryMenu.containerId` |
| `interactionManager.clickSlot(...)` | `gameMode.handleInventoryMouseClick(...)` |
| `SlotActionType.SWAP` | `ClickType.SWAP` |
| `DrawContext` | `GuiGraphics` |
| `TextFieldWidget` | `EditBox` |
| `Text` | `Component` |
| `Registries.ITEM` | `BuiltInRegistries.ITEM` |
| `Identifier` | `Identifier` (früher bei Mojang `ResourceLocation`) |
| `KeyBinding` | `KeyMapping` |
| `KeyBindingHelper.registerKeyBinding(...)` (Fabric) | `KeyMappingHelper.registerKeyMapping(...)` (Paket `net.fabricmc.fabric.api.client.keymapping.v1`) |
| `InputUtil.Type.KEYSYM` | `InputConstants.Type.KEYBOARD` |
| `InputUtil` | `InputConstants` |
| `player.sendMessage(text, true)` (Actionbar) | `player.sendOverlayMessage(component)` |
| `player.sendMessage(text, false)` (Chat) | `player.sendSystemMessage(component)` |

### 6.1 `BlockShuffleClient`

```java
public class BlockShuffleClient implements ClientModInitializer {
    public static final String MOD_ID = "blockshuffle";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static KeyMapping toggleKey;
    private static KeyMapping menuKey;

    @Override
    public void onInitializeClient() {
        ShuffleConfig.load();

        // Geprüft für 26.3: Tastenkategorien haben einen eigenen Typ.
        // Übersetzungsschlüssel der Kategorie: key.category.<namespace>.<pfad>, hier key.category.blockshuffle.main
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main"));

        // Geprüft für 26.3: net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper (früher KeyBindingHelper)
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.blockshuffle.toggle", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, category));
        menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.blockshuffle.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_G, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggleKey.consumeClick()) {
                BlockShuffler.enabled = !BlockShuffler.enabled;
                if (mc.player != null) {
                    mc.player.sendOverlayMessage(Component.translatable(
                            BlockShuffler.enabled ? "msg.blockshuffle.on" : "msg.blockshuffle.off"));
                }
            }
            while (menuKey.consumeClick()) {
                if (mc.screen == null && mc.player != null) mc.setScreen(new ShuffleScreen());
            }
        });
    }
}
```

### 6.2 `BlockShuffler`

```java
public final class BlockShuffler {
    public static boolean enabled = false;
    private static final Random RANDOM = new Random();

    public static void beforeUseItem(Minecraft mc) {
        if (!enabled) return;
        LocalPlayer player = mc.player;
        MultiPlayerGameMode gameMode = mc.gameMode;
        if (player == null || gameMode == null) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;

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
            int w = cfg.weights[i];
            if (w <= 0 || findSlot(inv, item) < 0) continue;
            candidates.add(item);
            weights.add(w);
            total += w;
        }
        if (!holdingPaletteBlock || total == 0) return;

        int r = RANDOM.nextInt(total);
        Item chosen = candidates.get(0);
        for (int i = 0; i < candidates.size(); i++) {
            r -= weights.get(i);
            if (r < 0) { chosen = candidates.get(i); break; }
        }

        int slot = findSlot(inv, chosen);
        if (slot < 9) {
            inv.setSelectedSlot(slot); // PRÜFEN
        } else {
            // PRÜFEN: Signatur von handleInventoryMouseClick
            gameMode.handleInventoryMouseClick(player.inventoryMenu.containerId,
                    slot, inv.getSelectedSlot(), ClickType.SWAP, player);
        }
    }

    private static int findSlot(Inventory inv, Item item) {
        for (int i = 0; i < 36; i++) if (inv.getItem(i).is(item)) return i;
        return -1;
    }
}
```

### 6.3 `MinecraftMixin`

```java
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "startUseItem", at = @At("HEAD")) // PRÜFEN: Methodenname
    private void blockshuffle$beforeUseItem(CallbackInfo ci) {
        BlockShuffler.beforeUseItem((Minecraft) (Object) this);
    }
}
```

### 6.4 `ShuffleConfig`

```java
public class ShuffleConfig {
    public static final int SLOTS = 9;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("blockshuffle.json");
    public static ShuffleConfig INSTANCE = new ShuffleConfig();

    public String[] items = new String[SLOTS];
    public int[] weights = new int[SLOTS];

    public static void load() {
        if (!Files.exists(PATH)) return;
        try (Reader reader = Files.newBufferedReader(PATH)) {
            ShuffleConfig c = GSON.fromJson(reader, ShuffleConfig.class);
            if (c != null && c.items != null && c.weights != null
                    && c.items.length == SLOTS && c.weights.length == SLOTS) INSTANCE = c;
        } catch (Exception e) {
            BlockShuffleClient.LOGGER.warn("Config konnte nicht geladen werden", e);
        }
    }

    public static void save() {
        try (Writer writer = Files.newBufferedWriter(PATH)) {
            GSON.toJson(INSTANCE, writer);
        } catch (Exception e) {
            BlockShuffleClient.LOGGER.warn("Config konnte nicht gespeichert werden", e);
        }
    }

    public Item getItem(int i) {
        if (items[i] == null) return Items.AIR;
        Identifier id = Identifier.tryParse(items[i]);
        if (id == null) return Items.AIR;
        return BuiltInRegistries.ITEM.getValue(id); // PRÜFEN: gibt bei unbekannter ID AIR zurück?
    }
}
```

### 6.5 `ShuffleScreen` – Aufbau

Zustand:
```java
private final ItemStack[] slots = new ItemStack[9];
private final int[] weights = new int[9];
private final EditBox[] fields = new EditBox[9];
private ItemStack dragged = null;   // Item am Mauszeiger
private int dragSource = -1;        // Palette-Slot, aus dem gezogen wird (-1 = aus Inventar)
private int dragWeight = -1;
private double pressX, pressY;      // um Klick vs. Ziehen zu unterscheiden (> 3 px = Ziehen)
```

Methoden und was sie tun:

| Methode | Aufgabe |
|---|---|
| Konstruktor | Palette aus `ShuffleConfig.INSTANCE` in `slots`/`weights` laden |
| `init()` | Panel-Position berechnen, 9 `EditBox`en anlegen: `setMaxLength(3)`, `setFilter(s -> s.matches("\\d{0,3}"))`, `setValue(...)`, `setResponder(s -> weights[i] = ...)`, `addRenderableWidget(...)`. Wird auch bei Fenstergrößenänderung aufgerufen, darum Werte aus `weights` übernehmen. |
| `renderBackground(GuiGraphics, mx, my, delta)` | `super` aufrufen, dann Panel und alle Slot-Hintergründe inkl. Hover-Highlight mit `fill(...)` zeichnen. So liegen die Textfelder darüber. |
| `render(GuiGraphics, mx, my, delta)` | `super.render` (zeichnet Hintergrund + Felder), dann Titel/Labels mit `drawString(font, ..., farbe, false)`, Items mit `renderItem(stack, x, y)`, Stapelzahlen mit `renderItemDecorations(font, stack, x, y)`, gezogenes Item zuletzt in eigener Ebene (`// PRÜFEN: nextStratum()`), sonst Tooltip (`// PRÜFEN: setTooltipForNextFrame(font, stack, mx, my)`) |
| `mouseClicked(...)` | Wenn schon ein Item am Cursor: auf Palette-Slot ablegen oder verwerfen. Sonst erst `super` (für Textfelder), dann Rechtsklick auf Palette = entfernen, Linksklick auf Palette/Inventar = Ziehen starten. |
| `mouseReleased(...)` | Über Palette-Slot → ablegen. Sonst: wurde gezogen (> 3 px) → verwerfen; nur geklickt → Item bleibt am Cursor. |
| `place(target)` | Bei Herkunft aus der Palette und belegtem Ziel tauschen; Kopie mit Anzahl 1 ablegen; Gewicht übernehmen oder 10 vorbelegen. |
| `removed()` | Item-IDs (`BuiltInRegistries.ITEM.getKey(item).toString()`) und Gewichte in die Config schreiben, `save()`. |

```java
// PRÜFEN: Seit 1.21.9 bekommen Maus-Methoden ein Event-Objekt statt (x, y, button).
@Override
public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
    double mx = event.x(), my = event.y();
    // Maustasten immer über InputConstants vergleichen, nie mit 0/1 – die Werte haben sich mit SDL geändert!
    boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
    boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
    // ...
}
```

Weitere Hinweise:
- `shouldCloseOnEsc()` bleibt Standard (true).
- Für das Prozentfeld **kein eigenes Text-Widget** bauen (SDL-Text-Eingabe, siehe Abschnitt 2).
- Farben in `drawString`/`fill` immer mit Alpha angeben (`0xFF404040` statt `0x404040`), sonst ist der Text unsichtbar.

---

## 7. Server-Kompatibilität

- Die Mod sendet nur Pakete, die Vanilla auch sendet: Hotbar-Slot wechseln und einen Inventar-Klick vom Typ SWAP. Deshalb funktioniert sie auf Servern ohne die Mod.
- Manche Server haben Anti-Cheat-Plugins oder Regeln gegen bestimmte Client-Mods. Sehr schnelles Slot-Wechseln oder Inventar-Klicks beim Bauen könnten dort auffallen. **Vor dem Einsatz die Serverregeln prüfen.**
- Optional (Phase 2): Einstellung „Nur Hotbar“, bei der kein Inventar-Tausch stattfindet, sondern nur Blöcke aus der Hotbar gewählt werden. Das ist unauffälliger.

---

## 8. Testen

`./gradlew runClient` startet das Spiel mit der Mod.

**Checkliste**

- [ ] Beide Tasten erscheinen unter *Optionen → Steuerung* in der Kategorie „Block Shuffle“ und lassen sich umbelegen.
- [ ] `G` öffnet das Menü, `Esc` schließt es.
- [ ] Block aus Inventar per Ziehen in Palette → erscheint dort, Feld zeigt 10, Inventar unverändert.
- [ ] Klick-dann-Klick funktioniert ebenso.
- [ ] Nicht-Blöcke (Schwert, Essen) lassen sich nicht aufnehmen.
- [ ] Palette-Block in anderen belegten Slot ziehen → beide tauschen, Prozente wandern mit.
- [ ] Rausziehen ins Leere und Rechtsklick entfernen den Block.
- [ ] Prozentfelder akzeptieren nur Ziffern; „Summe“ aktualisiert sich live und wird bei 100 grün.
- [ ] Nach Spielneustart ist die Palette noch da.
- [ ] `R` zeigt AN/AUS in der Actionbar.
- [ ] Shuffle AN, Palette-Block in der Hand, viele Blöcke setzen → Verteilung entspricht grob den Prozenten.
- [ ] Palette-Block liegt nur im Hauptinventar → wird automatisch in die Hand getauscht.
- [ ] Mit Schwert in der Hand Tür öffnen → kein Wechsel.
- [ ] Ein Palette-Block ist aufgebraucht → wird übersprungen, kein Absturz.
- [ ] Kaputte `blockshuffle.json` → Spiel startet trotzdem, Warnung im Log.
- [ ] **Server-Test:** Vanilla- oder Paper-Server lokal starten (ohne Mod), mit dem Mod-Client verbinden, alles oben nochmal testen.

---

## 9. Bauen und benutzen

1. `./gradlew build`
2. Die fertige Datei liegt in `build/libs/` (die Datei **ohne** `-sources` im Namen).
3. In den `mods`-Ordner deiner Minecraft-26.3-Installation mit Fabric Loader kopieren, zusammen mit der **Fabric API**.

---

## 10. Hinweise für einen KI-Coding-Agenten

- Ziel-Version ist **Minecraft 26.3, Fabric, Mojang-Namen, Java 25**. Keine Yarn-Namen, kein `mappings`-Eintrag, `implementation` statt `modImplementation`.
- Jede mit `// PRÜFEN` markierte Signatur vor der Nutzung im Minecraft- bzw. Fabric-API-Quellcode verifizieren und anpassen. Keine APIs erfinden.
- Rein clientseitig: kein `ModInitializer` für die Serverseite, keine Netzwerkpakete, keine eigenen Menüs vom Typ `AbstractContainerMenu`.
- Tasten und Maustasten nur über `InputConstants`, Textfelder nur über `EditBox`.
- Reihenfolge der Umsetzung: (1) Projekt bauen und starten, (2) Hotkeys + Actionbar, (3) Config, (4) Shuffle-Logik mit fest eingetragener Test-Palette, (5) Menü ohne Drag & Drop (nur Anzeige), (6) Drag & Drop, (7) Prozentfelder, (8) Speichern beim Schließen.
- Nach jedem Schritt `./gradlew build` ausführen und Fehler beheben, bevor der nächste Schritt beginnt.
- Fertig ist das Projekt, wenn alle Punkte der Checkliste in Abschnitt 8 erfüllt sind.
