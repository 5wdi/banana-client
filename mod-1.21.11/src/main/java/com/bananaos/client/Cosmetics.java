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
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The cat ears and the cats, drawn on the player's own head, on a shoulder or in the arms. Sizes are in the pixels of a skin, with y pointing down. */
public final class Cosmetics extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final Identifier TEXTURE = BananaOs.id("textures/cosmetics/cat.png");
	private static final Identifier JAKES_CAT = BananaOs.id("textures/cosmetics/jakes_cat.png");
	private static final float PI = (float) Math.PI;
	/** Seconds until the cat starts over. */
	private static final float ROUTINE = 18F;

	/** Holding the cat: how the arms bend, and where it lies in front of the chest. */
	private static final float ARM_X = -0.75F;
	private static final float ARM_Y = 0.55F;
	private static final float VIEW_ARM_X = -1.95F;
	private static final float VIEW_ARM_Y = 0.55F;
	private static final Vector3f IN_ARMS = new Vector3f(1.2F, 6.5F, -5.4F);
	/** Size of the cat on a shoulder, where there is less room. */
	private static final float SHOULDER_SIZE = 0.8F;

	private static Cat firstPersonBananas;
	private static Cat firstPersonJakes;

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
		// On top of the skin's hat layer, or on top of a helmet.
		float top = (state.headEquipment.isEmpty() ? -8.45F : -9F) / 16F;
		if (ears) {
			pose.pushPose();
			this.getParentModel().head.translateAndRotate(pose);
			pose.translate(0F, top, 0F);
			this.ears.move(time, cat ? CatLife.at(CatLife.Place.HEAD) : 0F);
			collector.submitModelPart(this.ears.root, pose, RenderTypes.entityCutout(TEXTURE), light, overlay, null);
			pose.popPose();
		}
		if (cat) {
			Cat worn = jakes ? this.jakesCat : this.bananas;
			worn.move(time, false);
			pose.pushPose();
			pose.mulPose(place(this.getParentModel(), top, !state.chestEquipment.isEmpty()));
			collector.submitModelPart(worn.root, pose, RenderTypes.entityCutout(jakes ? JAKES_CAT : TEXTURE), light, overlay, null);
			pose.popPose();
		}
	}

	/** Where the cat is right now, compared to the player. In between while it hops. */
	private static Matrix4f place(PlayerModel model, float top, boolean armor) {
		float head = CatLife.at(CatLife.Place.HEAD);
		float shoulder = CatLife.at(CatLife.Place.SHOULDER);
		float arms = CatLife.at(CatLife.Place.ARMS);
		PoseStack onHead = new PoseStack();
		model.head.translateAndRotate(onHead);
		onHead.translate(0F, top, 0F);
		PoseStack onShoulder = new PoseStack();
		model.body.translateAndRotate(onShoulder);
		onShoulder.translate(7.1F * CatLife.side() / 16F, (armor ? -0.9F : 0.1F) / 16F, -0.3F / 16F);
		PoseStack inArms = new PoseStack();
		model.body.translateAndRotate(inArms);
		inArms.mulPose(inArms());

		float hop = CatLife.air() / 16F;
		Vector3f at = new Vector3f();
		Quaternionf turn = null;
		float sum = 0F;
		PoseStack[] places = {onHead, onShoulder, inArms};
		float[] amounts = {head, shoulder, arms};
		for (int i = 0; i < places.length; i++) {
			if (amounts[i] <= 0F) {
				continue;
			}
			Matrix4f place = new Matrix4f(places[i].last().pose());
			at.fma(amounts[i], place.getTranslation(new Vector3f()));
			Quaternionf turned = place.getNormalizedRotation(new Quaternionf());
			sum += amounts[i];
			turn = turn == null ? turned : turn.slerp(turned, amounts[i] / sum);
		}
		if (CatLife.hoppingBy(CatLife.Place.SHOULDER)) {
			at.x += 2F * hop * CatLife.side();
		}
		if (CatLife.hoppingBy(CatLife.Place.ARMS)) {
			// Around the face, not through it.
			at.z -= 7F * hop;
		}
		at.y -= 4F * hop;
		return new Matrix4f().translation(at).rotate(turn == null ? new Quaternionf() : turn).scale(head + SHOULDER_SIZE * shoulder + arms);
	}

	private static Matrix4f inArms() {
		return new Matrix4f().translation(IN_ARMS.x / 16F, IN_ARMS.y / 16F, IN_ARMS.z / 16F).rotateY(-PI / 2);
	}

	/** Bends the player's arms around the cat. An arm with something in the hand keeps doing its own thing. */
	public static void bendArms(PlayerModel model, AvatarRenderState state) {
		float amount = CatLife.at(CatLife.Place.ARMS);
		Minecraft minecraft = Minecraft.getInstance();
		if (amount <= 0F || !CatLife.hasCat() || state.isInvisible || minecraft.player == null || state.id != minecraft.player.getId()) {
			return;
		}
		boolean right = state.mainArm == HumanoidArm.RIGHT;
		boolean busy = !(right ? state.rightHandItemStack : state.leftHandItemStack).isEmpty();
		float main = busy ? 0F : amount * (1F - Mth.sin(Compat.swing(state) * PI));
		bend(model.rightArm, model, -1, right ? main : amount);
		bend(model.leftArm, model, 1, right ? amount : main);
	}

	private static void bend(ModelPart arm, PlayerModel model, int side, float amount) {
		arm.xRot = mix(arm.xRot, ARM_X + model.body.xRot + rock(), amount);
		arm.yRot = mix(arm.yRot, ARM_Y * side, amount);
		arm.zRot = mix(arm.zRot, 0F, amount);
	}

	private static float rock() {
		return Mth.sin(Util.getMillis() % 3_600_000 / 1000F * 1.3F) * 0.03F;
	}

	/** Draws an arm of the player the way the game does, but turned like {@code pose}. */
	public interface Arm {
		void draw(PoseStack pose, HumanoidArm arm);
	}

	/** Whether the cat is in the way of the player's own empty hand. */
	public static boolean handsFull() {
		return CatLife.hasCat() && CatLife.at(CatLife.Place.ARMS) > 0F;
	}

	/** The cat in your arms as you see it yourself. It comes up from below the screen and looks at you. */
	public static void firstPerson(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm main, boolean mainFree, float swing, Arm arm) {
		if (!handsFull()) {
			return;
		}
		if (firstPersonBananas == null) {
			firstPersonBananas = new Cat(false);
			firstPersonJakes = new Cat(true);
		}
		boolean jakes = Modules.JAKES_CAT.isOn();
		Cat cat = jakes ? firstPersonJakes : firstPersonBananas;
		cat.move(Util.getMillis() % 3_600_000 / 1000F, true);
		pose.pushPose();
		view(pose, CatLife.at(CatLife.Place.ARMS));
		for (HumanoidArm each : HumanoidArm.values()) {
			if (each == main && !mainFree) {
				continue;
			}
			pose.pushPose();
			viewArm(pose, each == HumanoidArm.RIGHT ? -1 : 1, each == main ? swing : 0F);
			arm.draw(pose, each);
			pose.popPose();
		}
		pose.mulPose(inArms());
		collector.submitModelPart(cat.root, pose, RenderTypes.entityCutout(jakes ? JAKES_CAT : TEXTURE), light, OverlayTexture.NO_OVERLAY, null);
		pose.popPose();
	}

	/** From your eyes to a player's body that is further away and lower than your own, so the cat is on the screen. */
	static void view(PoseStack pose, float shown) {
		pose.translate(0F, -0.26F - 0.9F * (1F - shown), -0.72F);
		pose.scale(-1F, -1F, 1F);
	}

	/** The hands come up from below the screen and end under the cat, so its face stays free. */
	static void viewArm(PoseStack pose, int side, float swing) {
		float x = 5F * side / 16F;
		float y = 2F / 16F;
		float up = VIEW_ARM_X + rock() + 0.35F * Mth.sin(swing * PI);
		// The game puts the shoulder at x and y by itself, so that is taken off again.
		pose.mulPose(new Matrix4f().translation(9F * side / 16F, 10.5F / 16F, 1F / 16F).rotateY(VIEW_ARM_Y * side).rotateX(up).translate(-x, -y, 0F));
	}

	private static ModelPart bake(MeshDefinition mesh) {
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static float mix(float a, float b, float amount) {
		return a + (b - a) * amount;
	}

	/** From 0 to 1 between two moments, starting and ending gently. */
	static float ease(float time, float from, float to) {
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

		/** @param cat how much of the cat sits between them */
		void move(float time, float cat) {
			float side = mix(2.7F, 3.5F, cat);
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

		/** @param facingYou whether it looks at the one who holds it, instead of away */
		void move(float clock, boolean facingYou) {
			float onHead = CatLife.at(CatLife.Place.HEAD);
			float shoulder = CatLife.at(CatLife.Place.SHOULDER);
			float arms = CatLife.at(CatLife.Place.ARMS);
			float t = CatLife.since() % ROUTINE;
			float lying = (ease(t, 6F, 7F) - ease(t, 16F, 17F)) * onHead + arms;
			float roll = PI * (ease(t, 7.8F, 9F) + ease(t, 13.8F, 15F)) * onHead;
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

			// In your arms its body lies sideways, so it turns its head.
			float turned = facingYou ? -1.1F : 1.25F;
			this.head.xRot += (facingYou ? -0.3F : 0.05F) * arms;
			this.head.yRot = mix(this.head.yRot, turned + 0.18F * Mth.sin(clock * 0.8F), arms);
			// On a shoulder it leans against your head.
			this.head.zRot += CatLife.side() * 0.16F * shoulder * (0.5F + 0.5F * Mth.sin(clock * 0.5F));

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
