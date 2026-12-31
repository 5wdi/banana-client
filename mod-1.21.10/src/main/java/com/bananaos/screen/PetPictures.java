package com.bananaos.screen;

import com.bananaos.Ui;
import com.bananaos.client.PetLife;
import com.bananaos.client.Pets;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.jetbrains.annotations.Nullable;

/**
 * Many mobs in the interface at once. The game itself can only show one there, as it draws every one of them into the
 * same picture; so all of them are drawn into one big picture here.
 */
public final class PetPictures extends PictureInPictureRenderer<PetPictures.Picture> {
	/** Where a mob stands in the picture, how many pixels of the interface a block is, and the ways it is turned. */
	private record Placed(Pets.Kind kind, EntityRenderState state, float x, float y, float scale, float tilt) {
	}

	/** The picture; its corners are in the pixels of Minecraft's interface. */
	public record Picture(List<Placed> mobs, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState {
		@Override
		public float scale() {
			return 1F;
		}

		@Override
		public @Nullable ScreenRectangle scissorArea() {
			return null;
		}
	}

	/** Collects the mobs of one frame. */
	static final class Sheet {
		private final List<Placed> mobs = new ArrayList<>();
		private final float pixels = Ui.scale() / Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		private final int left;
		private final int top;
		private final int right;
		private final int bottom;

		Sheet(float x, float y, float w, float h) {
			this.left = Math.round(x * this.pixels);
			this.top = Math.round(y * this.pixels);
			this.right = Math.round((x + w) * this.pixels);
			this.bottom = Math.round((y + h) * this.pixels);
		}

		/**
		 * Adds a mob that stands on {@code feet} and fits into the size given.
		 *
		 * @param turn degrees it is turned to the side; it looks at you with 0
		 */
		void add(Pets.Kind kind, LivingEntity mob, float partial, float middle, float feet, float w, float h, float turn, float headTurn, float headTilt) {
			try {
				EntityRenderState state = PetLife.state(mob, partial);
				state.shadowPieces.clear();
				state.lightCoords = 0xF000F0;
				if (state instanceof LivingEntityRenderState living) {
					living.bodyRot = 180F + turn;
					living.yRot = headTurn;
					living.xRot = headTilt;
				}
				float scale = Math.min(h / kind.tall, w / kind.wide) * this.pixels;
				this.mobs.add(new Placed(kind, state, middle * this.pixels - this.left, feet * this.pixels - this.top, scale, 0.12F));
			} catch (RuntimeException e) {
				kind.broke(e);
			}
		}

		void draw() {
			// Partly outside of the window there is nothing to draw on.
			if (!this.mobs.isEmpty() && this.right > this.left && this.bottom > this.top) {
				ScreenRectangle bounds = new ScreenRectangle(this.left, this.top, this.right - this.left, this.bottom - this.top);
				Ui.state().submitPicturesInPictureState(new Picture(this.mobs, this.left, this.top, this.right, this.bottom, bounds));
			}
		}
	}

	public PetPictures(MultiBufferSource.BufferSource buffers) {
		super(buffers);
	}

	@Override
	public Class<Picture> getRenderStateClass() {
		return Picture.class;
	}

	@Override
	protected void renderToTexture(Picture picture, PoseStack pose) {
		Minecraft minecraft = Minecraft.getInstance();
		FeatureRenderDispatcher features = minecraft.gameRenderer.getFeatureRenderDispatcher();
		SubmitNodeCollector collector = features.getSubmitNodeStorage();
		minecraft.gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
		float middle = (picture.x1 - picture.x0) / 2F;
		CameraRenderState view = new CameraRenderState();
		for (Placed mob : picture.mobs) {
			PoseStack own = new PoseStack();
			own.mulPose(new Matrix4f(pose.last().pose()));
			own.translate(mob.x - middle, mob.y, 0F);
			own.scale(mob.scale, mob.scale, mob.scale);
			// Models stand upside down in the interface.
			own.mulPose(new Matrix4f().rotate(new Quaternionf().rotateZ((float) Math.PI).rotateX(-mob.tilt)));
			own.translate(0F, mob.kind.hangs(), 0F);
			try {
				minecraft.getEntityRenderDispatcher().submit(mob.state, view, 0, 0, 0, own, collector);
			} catch (RuntimeException e) {
				mob.kind.broke(e);
			}
		}
		features.renderAllFeatures();
	}

	@Override
	protected float getTranslateY(int height, int guiScale) {
		return 0F;
	}

	@Override
	protected String getTextureLabel() {
		return "banana client pets";
	}
}
