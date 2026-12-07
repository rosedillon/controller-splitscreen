package dev.splitscreen.mixin;

import java.util.Optional;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets a freshly built LevelRenderer load its cloud texture without a full resource reload. */
@Mixin(CloudRenderer.class)
public interface CloudRendererInvoker {
	@Invoker("prepare") Optional<CloudRenderer.TextureData> ss$prepare(ResourceManager manager, ProfilerFiller profiler);
	@Invoker("apply") void ss$apply(Optional<CloudRenderer.TextureData> data, ResourceManager manager, ProfilerFiller profiler);
}
