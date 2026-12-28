package com.bananaos.client;

import com.bananaos.BananaOs;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/** The cat ears and the cats, drawn on the player's own head. Sizes are in the pixels of a skin, with y pointing down. */
public final class Cosmetics extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final Identifier TEXTURE = BananaOs.id("textures/cosmetics/cat.png");
	private static final Identifier JAKES_CAT = BananaOs.id("textures/cosmetics/jakes_cat.png");
	private static final float PI = (float) Math.PI;
	/** Seconds until the cat starts over. */
	private static final float ROUTINE = 18F;

	private final Ears ears = new Ears();
	private final Cat bananas = new Cat(false);
	private final Cat jakesCat = new Cat(true);

	public Cosmetics(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
		super(renderer);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		boolean ears = Modules.CAT_EARS.isOn();
		boolean jakes = Modules.JAKES_CAT.isOn();
		boolean cat = jakes || Modules.BANANAS.isOn();
		Minecraft minecraft = Minecraft.getInstance();
		if (!ears && !cat || state.isInvisible || minecraft.player == null || state.id != minecraft.player.getId()) {
			return;
		}
		float time = Util.getMillis() % 3_600_000 / 1000F;
		int overlay = LivingEntityRenderer.getOverlayCoords(state, 0F);
		pose.pushPose();
		this.getParentModel().head.translateAndRotate(pose);
		// On top of the skin's hat layer, or on top of a helmet.
		pose.translate(0F, (state.headEquipment.isEmpty() ? -8.45F : -9F) / 16F, 0F);
		if (ears) {
			this.ears.move(time, cat);
			collector.submitModelPart(this.ears.root, pose, RenderTypes.entityCutout(TEXTURE), light, overlay, null);
		}
		if (cat) {
			Cat worn = jakes ? this.jakesCat : this.bananas;
			worn.move(time);
			collector.submitModelPart(worn.root, pose, RenderTypes.entityCutout(jakes ? JAKES_CAT : TEXTURE), light, overlay, null);
		}
		pose.popPose();
	}

	private static ModelPart bake(MeshDefinition mesh) {
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static float mix(float a, float b, float amount) {
		return a + (b - a) * amount;
	}

	/** From 0 to 1 between two moments, starting and ending gently. */
	private static float ease(float time, float from, float to) {
		float t = Mth.clamp((time - from) / (to - from), 0F, 1F);
		return t * t * t * (t * (t * 6 - 15) + 10);
	}

	/** Quick shake once every few seconds. */
	private static float twitch(float time, float every, float start) {
		float t = (time + start) % every;
		return t < 0.45F ? Mth.sin(t / 0.45F * PI * 4) * (1F - t / 0.45F) : 0F;
	}

	private static final class Ears {
		final ModelPart root;
		private final ModelPart left;
		private final ModelPart right;

		Ears() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			root.addOrReplaceChild("left", ear(), PartPose.ZERO);
			root.addOrReplaceChild("right", ear(), PartPose.ZERO);
			this.root = bake(mesh);
			this.left = this.root.getChild("left");
			this.right = this.root.getChild("right");
		}

		/** Steps that get narrower, with a pink inside. */
		private static CubeListBuilder ear() {
			CubeListBuilder ear = CubeListBuilder.create();
			float[] widths = {3.4F, 2.8F, 2F, 1F};
			for (int i = 0; i < widths.length; i++) {
				ear.texOffs(0, 40).addBox(-widths[i] / 2, -0.85F * (i + 1), 0F, widths[i], 0.85F, 1F);
			}
			for (int i = 0; i < 3; i++) {
				float w = widths[i] - 1.2F;
				ear.texOffs(0, 48).addBox(-w / 2, -0.85F * (i + 1), -0.12F, w, 0.85F, 0.2F);
			}
			return ear;
		}

		void move(float time, boolean withCat) {
			float side = withCat ? 3.5F : 2.7F;
			float breathe = Mth.sin(time * 1.6F) * 0.03F;
			this.left.setPos(side, 0.1F, -1F);
			this.left.zRot = 0.2F + breathe + 0.28F * twitch(time, 4.3F, 0F);
			this.left.yRot = -0.15F;
			this.right.setPos(-side, 0.1F, -1F);
			this.right.zRot = -0.2F - breathe - 0.28F * twitch(time, 5.9F, 2.1F);
			this.right.yRot = 0.15F;
		}
	}

	/** Sits and looks around, lies down, rolls onto its back, paws at the air, rolls on and sits up again. */
	private static final class Cat {
		final ModelPart root;
		/** Jakes Cat has a bigger head, bigger eyes and whiskers. */
		private final boolean jakes;
		private final ModelPart body;
		private final ModelPart head;
		private final ModelPart eyes;
		private final ModelPart leftEar;
		private final ModelPart rightEar;
		private final ModelPart[] legs = new ModelPart[4];
		private final ModelPart tail;
		private final ModelPart tailTip;

		Cat(boolean jakes) {
			this.jakes = jakes;
			this.root = bake(jakes ? jakesCat() : bananas());
			this.body = this.root.getChild("body");
			this.head = this.body.getChild("head");
			this.eyes = this.head.getChild("eyes");
			this.leftEar = this.head.getChild("left_ear");
			this.rightEar = this.head.getChild("right_ear");
			for (int i = 0; i < 4; i++) {
				this.legs[i] = this.body.getChild("leg" + i);
			}
			this.tail = this.body.getChild("tail");
			this.tailTip = this.tail.getChild("tip");
		}

		private static MeshDefinition jakesCat() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-2F, -2F, -3F, 4F, 4F, 6F), PartPose.ZERO);
			CubeListBuilder face = CubeListBuilder.create()
				.texOffs(0, 12).addBox(-3F, -3F, -4F, 6F, 4.5F, 4.5F)
				.texOffs(24, 0).addBox(-1F, 0F, -4.5F, 2F, 1.5F, 0.5F)
				.texOffs(42, 0).addBox(-3.5F, -0.2F, -2.8F, 0.5F, 1.5F, 1F).addBox(3F, -0.2F, -2.8F, 0.5F, 1.5F, 1F)
				.texOffs(50, 0);
			for (float x : new float[] {-4.3F, 2.8F}) {
				face.addBox(x, 0.35F, -3.7F, 1.5F, 0.12F, 0.12F).addBox(x, 0.95F, -3.7F, 1.5F, 0.12F, 0.12F);
			}
			PartDefinition head = body.addOrReplaceChild("head", face, PartPose.ZERO);
			head.addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(32, 3).addBox(-2.5F, -1F, -4.15F, 1.5F, 2F, 0.5F).addBox(1F, -1F, -4.15F, 1.5F, 2F, 0.5F), PartPose.offset(0F, -0.5F, 0F));
			for (String side : new String[] {"left_ear", "right_ear"}) {
				head.addOrReplaceChild(side, CubeListBuilder.create().texOffs(24, 3).addBox(-1F, -1F, 0F, 2F, 1F, 1F).texOffs(24, 6).addBox(-0.5F, -2F, 0F, 1F, 1F, 1F), PartPose.offset(side.equals("left_ear") ? 1.9F : -1.9F, -2.9F, -2.4F));
			}
			for (int i = 0; i < 4; i++) {
				body.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(34, 8).addBox(-0.75F, 0F, -0.75F, 1.5F, 3.5F, 1.5F), PartPose.ZERO);
			}
			body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(24, 14).addBox(-0.5F, -0.5F, 0F, 1F, 1F, 3F), PartPose.offset(0F, -1F, 2.8F))
				.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(34, 14).addBox(-0.5F, -0.5F, 0F, 1F, 1F, 3F), PartPose.offset(0F, 0F, 2.8F));
			return mesh;
		}

		private static MeshDefinition bananas() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-2F, -2F, -3.5F, 4F, 4F, 7F), PartPose.ZERO);
			PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 12).addBox(-2.5F, -2.5F, -3.5F, 5F, 4F, 4F)
				.texOffs(24, 0).addBox(-1.5F, -0.4F, -4.1F, 3F, 1.9F, 1F), PartPose.ZERO);
			head.addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(24, 8).addBox(-1.9F, -0.5F, -3.6F, 1F, 1F, 0.3F).addBox(0.9F, -0.5F, -3.6F, 1F, 1F, 0.3F), PartPose.offset(0F, -0.7F, 0F));
			for (String side : new String[] {"left_ear", "right_ear"}) {
				head.addOrReplaceChild(side, CubeListBuilder.create().texOffs(24, 4).addBox(-0.9F, -1F, 0F, 1.8F, 1F, 1F).texOffs(24, 4).addBox(-0.5F, -1.8F, 0F, 1F, 0.8F, 1F), PartPose.offset(side.equals("left_ear") ? 1.5F : -1.5F, -2.4F, -2F));
			}
			for (int i = 0; i < 4; i++) {
				body.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(34, 0).addBox(-0.6F, 0F, -0.6F, 1.2F, 3.4F, 1.2F), PartPose.ZERO);
			}
			body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(24, 14).addBox(-0.5F, -0.5F, 0F, 1F, 1F, 3F), PartPose.offset(0F, -1F, 3.3F))
				.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(36, 14).addBox(-0.45F, -0.45F, 0F, 0.9F, 0.9F, 2.6F), PartPose.offset(0F, 0F, 2.8F));
			return mesh;
		}

		void move(float clock) {
			float t = clock % ROUTINE;
			float lying = ease(t, 6F, 7F) - ease(t, 16F, 17F);
			float roll = PI * (ease(t, 7.8F, 9F) + ease(t, 13.8F, 15F));
			float back = 1F - Math.abs(roll - PI) / PI;
			float playing = back * back;
			float breathe = Mth.sin(clock * 2.4F);

			// The body is a box, so its middle has to rise while it rolls over an edge.
			float height = mix(3.4F, 2F * (Math.abs(Mth.cos(roll)) + Math.abs(Mth.sin(roll))), lying);
			this.body.setPos(Mth.sin(roll) * 0.8F, -height, 0.9F);
			this.body.xRot = mix(-0.5F, 0F, lying);
			this.body.zRot = roll + playing * 0.12F * Mth.sin(clock * 3.1F);
			this.body.yRot = 0F;
			this.body.xScale = 1F + 0.015F * breathe;
			this.body.yScale = 1F + 0.02F * breathe;

			float look = (Mth.sin(clock * 0.7F) + Mth.sin(clock * 1.13F)) * 0.3F * (1F - lying);
			this.head.setPos(0F, mix(-1.1F, this.jakes ? 1.5F : 0.7F, back), this.jakes ? -2.5F : -3F);
			this.head.xRot = mix(mix(0.5F, 0.12F, lying), -0.25F, back) + 0.05F * breathe;
			this.head.yRot = look + playing * 0.3F * Mth.sin(clock * 1.9F);
			this.head.zRot = 0.12F * Mth.sin(clock * 0.9F) + playing * 0.2F * Mth.sin(clock * 1.4F);

			// Blinks, dozes while lying down and squeezes its eyes shut when it is happy.
			boolean blink = clock % 3.7F < 0.13F || clock % 5.3F < 0.1F;
			this.eyes.yScale = blink ? 0.12F : this.jakes ? mix(mix(1F, 0.9F, lying), 0.1F, back) : mix(mix(1F, 0.5F, lying), 0.25F, back);
			this.leftEar.zRot = 0.12F + 0.4F * twitch(clock, 3.1F, 1F);
			this.rightEar.zRot = -0.12F - 0.4F * twitch(clock, 4.7F, 0F);

			for (int i = 0; i < 4; i++) {
				boolean front = i < 2;
				ModelPart leg = this.legs[i];
				leg.setPos(i % 2 == 0 ? 1.35F : -1.35F, 1.4F, front ? (this.jakes ? -2.2F : -2.6F) : this.jakes ? 1.8F : 2.2F);
				float sitting = front ? 0.5F : -1.05F;
				float paws = (front ? -0.35F : 0.3F) + 0.45F * Mth.sin(clock * 5.2F + i * 1.7F);
				leg.xRot = mix(mix(sitting, -1.5F, lying), paws, back);
				leg.zRot = back * (i % 2 == 0 ? -0.25F : 0.25F);
			}

			float sway = Mth.sin(clock * 2.2F);
			this.tail.xRot = mix(mix(0.35F, 0.1F, lying), -0.1F, back);
			this.tail.yRot = 0.45F * sway;
			this.tailTip.xRot = mix(0.55F, 0.1F, lying);
			this.tailTip.yRot = 0.6F * Mth.sin(clock * 2.2F - 0.9F);
		}
	}
}
