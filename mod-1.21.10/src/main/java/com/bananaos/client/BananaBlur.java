package com.bananaos.client;

import com.bananaos.BananaOs;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.resource.ResourceHandle;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Motion blur: every picture keeps a bit of the one before it. The HUD stays sharp, as it is drawn afterwards. */
public final class BananaBlur {
	private static final ResourceLocation PREVIOUS = BananaOs.id("previous");
	/** How much is kept in each of the effects in assets/bananaos/post_effect. The first one only takes a new picture. */
	private static final float[] WEIGHTS = {0F, 0.1F, 0.2F, 0.3F, 0.4F, 0.5F, 0.6F, 0.65F, 0.7F, 0.75F, 0.8F, 0.84F, 0.87F, 0.9F, 0.92F, 0.94F, 0.96F, 0.975F};

	@Nullable
	private static RenderTarget previous;
	private static long drawnAt;
	private static boolean failed;
	private static int frames;

	private BananaBlur() {
	}

	/** How many pictures were blurred; for tests. */
	public static int frames() {
		return frames;
	}

	/**
	 * Which effect to use. The more pictures there are in a second, the more each one has to keep for it to look the same.
	 *
	 * @param strength how much is still there after a 60th of a second
	 */
	static int effect(float strength, float seconds) {
		double wanted = Math.pow(strength, seconds * 60);
		int best = 1;
		for (int i = 1; i < WEIGHTS.length; i++) {
			if (Math.abs(WEIGHTS[i] - wanted) < Math.abs(WEIGHTS[best] - wanted)) {
				best = i;
			}
		}
		return best;
	}

	/** Blurs the world that was just drawn. */
	public static void draw(RenderTarget main, GraphicsResourceAllocator allocator) {
		if (failed || !Modules.BANANA_BLUR.isOn()) {
			if (previous != null) {
				previous.destroyBuffers();
				previous = null;
			}
			return;
		}
		try {
			long now = System.nanoTime();
			float seconds = (now - drawnAt) / 1e9F;
			drawnAt = now;
			boolean fresh = previous == null || previous.width != main.width || previous.height != main.height;
			if (fresh) {
				if (previous != null) {
					previous.destroyBuffers();
				}
				previous = Compat.picture(main.width, main.height);
			}
			// After a break the last picture has nothing to do with this one.
			int effect = fresh || seconds > 0.25F ? 0 : effect(Modules.BLUR_STRENGTH.get() / 100F, seconds);
			PostChain chain = Minecraft.getInstance().getShaderManager().getPostChain(BananaOs.id("banana_blur_" + effect), Set.of(PostChain.MAIN_TARGET_ID, PREVIOUS));
			if (chain == null) {
				failed = true;
				ClientSettings.LOGGER.error("Banana Client: the motion blur could not be loaded");
				return;
			}
			FrameGraphBuilder frame = new FrameGraphBuilder();
			Map<ResourceLocation, ResourceHandle<RenderTarget>> targets = new HashMap<>();
			targets.put(PostChain.MAIN_TARGET_ID, frame.importExternal("main", main));
			targets.put(PREVIOUS, frame.importExternal("previous", previous));
			chain.addToFrame(frame, main.width, main.height, new PostChain.TargetBundle() {
				@Override
				public void replace(ResourceLocation id, ResourceHandle<RenderTarget> handle) {
					targets.put(id, handle);
				}

				@Override
				@Nullable
				public ResourceHandle<RenderTarget> get(ResourceLocation id) {
					return targets.get(id);
				}
			});
			frame.execute(allocator);
			frames++;
		} catch (RuntimeException e) {
			// The game is fine without it.
			failed = true;
			ClientSettings.LOGGER.error("Banana Client: the motion blur stopped working", e);
		}
	}
}
