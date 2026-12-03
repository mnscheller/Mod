package buildhelper.client.mixin;

import buildhelper.client.BlockShuffler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void buildhelper$beforeUseItem(CallbackInfo ci) {
        if (BlockShuffler.beforeUseItem((Minecraft) (Object) this)) ci.cancel();
    }
}