package dev.freebuff.runtime.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
@Pseudo
@Mixin(targets="de.dafuqs.paginatedadvancements.client.PaginatedAdvancementScreen",remap=false)
public abstract class PaginatedThemeTarget { }
