package justfatlard.web_map.mixin;

import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which table an open cartography screen is at. */
@Mixin(CartographyTableMenu.class)
public interface CartographyTableAccess {
	@Accessor("access")
	ContainerLevelAccess webMap$access();
}
