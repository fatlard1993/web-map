package justfatlard.web_map.mixin;

import justfatlard.web_map.Main;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every entity newly put in the world, as opposed to loaded with its chunk, comes through here: a
 * wither built, a warden summoned by a shrieker, the dragon at its fight, a spawn egg, /summon.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Inject(method = "addFreshEntity", at = @At("RETURN"))
	private void webMap$added(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ()) Main.spawned(entity);
	}
}
