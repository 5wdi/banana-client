package com.bananaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A pointing finger and a thumb on the right fist while an emote needs them, in the colors of the player's own hand. */
public final class EmoteHand extends RenderLayer<AvatarRenderState, PlayerModel> {
	/** Darker than the hand, for the edge around the fingers. */
	private static final int SHADE = 0xFF7A6058;
	private static final float EDGE = 0.4F;

	/** These never change, as the game draws them later than it is asked to. */
	private final ModelPart fingers;
	/** The same a bit bigger and behind them, or an L in front of a face of the same color would be hard to see. */
	private final ModelPart edge;
	private final boolean slim;

	public EmoteHand(RenderLayerParent<AvatarRenderState, PlayerModel> renderer, boolean slim) {
		super(renderer);
		this.slim = slim;
		this.fingers = bake(slim, 0F);
		this.edge = bake(slim, EDGE);
	}

	/** The end of the arm is 4 by 4 pixels of the skin at 48, 16, or 3 by 4 at 46, 16. The fingers get smaller pixels, so all their sides fit in there. */
	private static ModelPart bake(boolean slim, float bigger) {
		MeshDefinition mesh = new MeshDefinition();
		CubeListBuilder cubes = CubeListBuilder.create();
		int left = slim ? 46 : 48;
		for (float[] each : Emote.FINGERS) {
			int smaller = each[3] > each[4] ? 6 : 4;
			cubes.texOffs(left * smaller + 1, 17 * smaller).addBox(each[0], each[1], each[2] + bigger * 1.3F, each[3], each[4], each[5], new CubeDeformation(bigger, bigger, 0F), smaller, smaller);
		}
		mesh.getRoot().addOrReplaceChild("fingers", cubes, PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		if (state.isInvisible) {
			return;
		}
		float size = Emotes.fingers(state);
		if (size <= 0.02F) {
			return;
		}
		ModelPart arm = this.getParentModel().rightArm;
		ModelPart head = this.getParentModel().head;
		Matrix4f place = Emote.hand(new Vector3f(arm.x, arm.y, arm.z), new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot), new Quaternionf().rotationZYX(head.zRot, head.yRot, head.xRot), this.slim, size);
		// Parts scale themselves down to blocks, but where they start is up to us.
		place.setTranslation(place.m30() / 16F, place.m31() / 16F, place.m32() / 16F);
		RenderType type = RenderTypes.entityCutout(state.skin.body().texturePath());
		int overlay = LivingEntityRenderer.getOverlayCoords(state, 0F);
		pose.pushPose();
		pose.mulPose(place);
		collector.submitModelPart(this.edge, pose, type, light, overlay, null, SHADE, null);
		collector.submitModelPart(this.fingers, pose, type, light, overlay, null);
		pose.popPose();
	}
}
