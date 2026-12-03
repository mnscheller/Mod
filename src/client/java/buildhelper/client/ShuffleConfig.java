package buildhelper.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class ShuffleConfig {
    public static final int SLOTS = 9;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir()
            .resolve(BuildHelperClient.MOD_ID + ".json");

    public static ShuffleConfig INSTANCE = new ShuffleConfig();

    public String[] items = new String[SLOTS];
    public int[] weights = new int[SLOTS];

    public static void load() {
        if (!Files.exists(PATH)) {
            save(); // Datei mit leeren Standardwerten anlegen
            return;
        }
        try (Reader reader = Files.newBufferedReader(PATH)) {
            ShuffleConfig c = GSON.fromJson(reader, ShuffleConfig.class);
            if (c != null && c.items != null && c.weights != null
                    && c.items.length == SLOTS && c.weights.length == SLOTS) {
                for (int i = 0; i < SLOTS; i++) {
                    if (c.weights[i] < 0) c.weights[i] = 0;
                }
                INSTANCE = c;
            } else {
                BuildHelperClient.LOGGER.warn("Config hat falsches Format, benutze Standardwerte");
            }
        } catch (Exception e) {
            BuildHelperClient.LOGGER.warn("Config konnte nicht geladen werden, benutze Standardwerte", e);
        }
    }

    public static void save() {
        try (Writer writer = Files.newBufferedWriter(PATH)) {
            GSON.toJson(INSTANCE, writer);
        } catch (Exception e) {
            BuildHelperClient.LOGGER.warn("Config konnte nicht gespeichert werden", e);
        }
    }

    /** Gibt das Item in Slot i zurück, oder AIR wenn leer/unbekannt. */
    public Item getItem(int i) {
        if (items[i] == null) return Items.AIR;
        Identifier id = Identifier.tryParse(items[i]);
        if (id == null) return Items.AIR;
        return BuiltInRegistries.ITEM.getValue(id); // PRÜFEN: Methodenname
    }
}