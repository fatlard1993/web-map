package justfatlard.web_map.mixin;

import justfatlard.web_map.Main;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every explosion the server sets off comes through here, whoever asked for it: a mark on the map. */
@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {
	@Shadow
	public abstract ServerLevel level();

	@Shadow
	public abstract Vec3 center();

	@Shadow
	public abstract float radius();

	@Shadow
	public abstract Entity getDirectSourceEntity();

	@Inject(method = "explode", at = @At("HEAD"))
	private void webMap$exploded(CallbackInfoReturnable<Integer> cir) {
		// Asked first, so the many small ones cost one comparison
		if (radius() < Main.SMALLEST_EXPLOSION) return;
		Vec3 center = center();
		Main.exploded(level(), getDirectSourceEntity(), center.x, center.y, center.z, radius());
	}
}
