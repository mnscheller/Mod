package buildhelper.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


public class BuildHelperClient implements ClientModInitializer {
	public static final String MOD_ID = "build-helper";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static KeyMapping toggleKey;
	private static KeyMapping menuKey;
	private static KeyMapping ignoreMissingKey;
	private static KeyMapping showMissingKey;

	@Override
	public void onInitializeClient() {
		ShuffleConfig.load();

		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath(MOD_ID, "main"));

		toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.build-helper.toggle-build-helper", InputConstants.Type.KEYBOARD, InputConstants.KEY_I, category));
		menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.build-helper.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, category));
		ignoreMissingKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.build-helper.toggle-ignore-missing-blocks", InputConstants.Type.KEYBOARD, InputConstants.KEY_M, category));
		showMissingKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.build-helper.show-missing", InputConstants.Type.KEYBOARD, InputConstants.KEY_O, category));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (toggleKey.consumeClick()) {
				BlockShuffler.is_enabled = !BlockShuffler.is_enabled;
				if (mc.player != null) {
					mc.player.sendOverlayMessage(Component.translatable(
							BlockShuffler.is_enabled ? "msg.build-helper.on" : "msg.build-helper.off"));
				}
			}
			while (menuKey.consumeClick()) {
				if (mc.gui.screen() == null && mc.player != null) {
					mc.gui.setScreen(new ShuffleScreen());
				}
			}
			while (ignoreMissingKey.consumeClick())
			{
				BlockShuffler.ignore_is_enabled = !BlockShuffler.ignore_is_enabled;
				if (mc.player != null) {
					mc.player.sendOverlayMessage(Component.translatable(
							BlockShuffler.ignore_is_enabled ? "msg.build-helper.ignore_missing_on" : "msg.build-helper.ignore_missing_off"));
				}
			}
			while (showMissingKey.consumeClick()) {
				BlockShuffler.showMissing(mc);
			}
		});

		LOGGER.info("Minecraft Utils geladen");
	}
}