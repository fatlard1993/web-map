package justfatlard.web_map.mixin;

import justfatlard.web_map.Main;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The dragon does not die the way other mobs do, through the death event: its fight is told instead. */
@Mixin(EnderDragonFight.class)
public abstract class EnderDragonFightMixin {
	@Inject(method = "setDragonKilled", at = @At("HEAD"))
	private void webMap$dragonKilled(EnderDragon dragon, CallbackInfo ci) {
		Main.bossDied(dragon);
	}
}
