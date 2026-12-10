package justfatlard.web_map.mixin;

import justfatlard.web_map.Main;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.raid.Raid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The raid horn sounds as each wave arrives, just after the wave is spawned: the first, with one group
 * out, is the raid starting.
 */
@Mixin(Raid.class)
public abstract class RaidMixin {
	@Inject(method = "playSound", at = @At("HEAD"))
	private void webMap$horn(ServerLevel level, BlockPos at, CallbackInfo ci) {
		Raid raid = (Raid) (Object) this;
		if (raid.getGroupsSpawned() <= 1) Main.raidStarted(level, raid.getCenter());
	}
}
