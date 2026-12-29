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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The cat ears and the cats, drawn on the player's own head, on a shoulder or in the arms. Sizes are in the pixels of a skin, with y pointing down. */
public final class Cosmetics extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final Identifier TEXTURE = BananaOs.id("textures/cosmetics/cat.png");
	private static final float PI = (float) Math.PI;

	/** Holding the cat: how the arms bend, and where it lies in front of the chest. */
	private static final float ARM_X = -0.75F;
	private static final float ARM_Y = 0.55F;
	private static final float VIEW_ARM_X = -1.95F;
	private static final float VIEW_ARM_Y = 0.55F;
	private static final Vector3f IN_ARMS = new Vector3f(1.2F, 6.5F, -5.4F);
	/** Sizes of the cat, compared to Minecraft's own model. There is less room on you than in the world. */
	private static final float HEAD_SIZE = 0.6F;
	private static final float SHOULDER_SIZE = 0.48F;
	private static final float ARMS_SIZE = 0.62F;
	private static final float WORLD_SIZE = 0.8F;

	private static CatBody firstPersonCat;
	private static CatBody worldCat;

	private final Ears ears = new Ears();
	/** Bananas, Jakes Cat and 5wdis Cat are the same cat in other colors. */
	private final CatBody cat = new CatBody();

	public Cosmetics(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
		super(renderer);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		boolean ears = Modules.CAT_EARS.isOn();
		boolean cat = CatLife.hasCat() && !CatLife.inWorld();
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
			this.cat.move(time, mood(false));
			pose.pushPose();
			pose.mulPose(place(this.getParentModel(), top, !state.chestEquipment.isEmpty()));
			this.cat.submit(pose, collector, time, light, overlay);
			pose.popPose();
		}
	}

	/** What the cat does on you. {@code facingYou}: whether it looks at the one who holds it, instead of away. */
	private static CatBody.Mood mood(boolean facingYou) {
		float arms = CatLife.at(CatLife.Place.ARMS);
		float clock = Util.getMillis() % 3_600_000 / 1000F;
		CatBody.Mood mood = new CatBody.Mood();
		CatBody.routine(mood, CatLife.since(), CatLife.at(CatLife.Place.HEAD));
		mood.lying += arms;
		mood.petted = CatLife.petted();
		mood.curious = 1F - arms;
		// In your arms its body lies sideways, so it turns its head.
		mood.lookX = (facingYou ? -0.3F : 0.05F) * arms;
		mood.lookY = ((facingYou ? -1.1F : 1.25F) + 0.18F * Mth.sin(clock * 0.8F)) * arms;
		// On a shoulder it leans against your head.
		mood.leaning = CatLife.side() * 0.16F * CatLife.at(CatLife.Place.SHOULDER) * (0.5F + 0.5F * Mth.sin(clock * 0.5F));
		return mood;
	}

	/** The cat where you sat it down, or on its way there or back. */
	public static void inWorld(PoseStack pose, SubmitNodeCollector collector, Vec3 camera) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!CatLife.hasCat() || !CatLife.inWorld() || minecraft.player == null || minecraft.level == null) {
			return;
		}
		Vec3 feet = minecraft.player.getPosition(minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true));
		Vec3 at = CatLife.position(feet);
		if (minecraft.options.getCameraType().isFirstPerson() && at.distanceTo(camera) < 1) {
			// Too close to your eyes to be a cat.
			return;
		}
		if (worldCat == null) {
			worldCat = new CatBody();
		}
		float seated = CatLife.at(CatLife.Place.GROUND);
		float clock = Util.getMillis() % 3_600_000 / 1000F;
		CatBody.Mood mood = new CatBody.Mood();
		mood.petted = CatLife.petted();
		Vec3 eyes = minecraft.player.getEyePosition(minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true)).subtract(at.add(0, 0.55, 0));
		float near = seated * (1F - ease((float) eyes.length(), 7F, 9F));
		if (near <= 0F && !CatLife.hoppingBy(CatLife.Place.HEAD)) {
			// Nobody around to look at.
			CatBody.routine(mood, CatLife.since(), 1F);
		}
		float yaw = Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(eyes.z, eyes.x)) - 90F - CatLife.facing());
		mood.lookY = near * Mth.clamp(yaw, -75F, 75F) * PI / 180F;
		mood.lookX = near * Mth.clamp((float) -Mth.atan2(eyes.y, eyes.horizontalDistance()), -0.7F, 0.5F);
		mood.curious = 1F - 0.8F * near;
		worldCat.move(clock, mood);
		pose.pushPose();
		pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
		pose.mulPose(new Matrix4f().rotateY(PI - CatLife.facing() * PI / 180F).scale(-1F, -1F, 1F).scale(mix(HEAD_SIZE, WORLD_SIZE, seated)));
		worldCat.submit(pose, collector, clock, Compat.light(minecraft.level, BlockPos.containing(at.x, at.y + 0.3, at.z)), OverlayTexture.NO_OVERLAY);
		pose.popPose();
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
		return new Matrix4f().translation(at).rotate(turn == null ? new Quaternionf() : turn).scale(HEAD_SIZE * head + SHOULDER_SIZE * shoulder + ARMS_SIZE * arms);
	}

	private static Matrix4f inArms() {
		return new Matrix4f().translation(IN_ARMS.x / 16F, IN_ARMS.y / 16F, IN_ARMS.z / 16F).rotateY(-PI / 2);
	}

	/** Bends the player's arms around the cat. An arm with something in the hand keeps doing its own thing. */
	public static void bendArms(PlayerModel model, AvatarRenderState state) {
		float amount = CatLife.at(CatLife.Place.ARMS);
		Minecraft minecraft = Minecraft.getInstance();
		float petting = CatLife.petted();
		if (amount <= 0F && petting <= 0F || !CatLife.hasCat() || state.isInvisible || minecraft.player == null || state.id != minecraft.player.getId()) {
			return;
		}
		boolean right = state.mainArm == HumanoidArm.RIGHT;
		boolean busy = !(right ? state.rightHandItemStack : state.leftHandItemStack).isEmpty();
		float main = busy ? 0F : amount * (1F - Mth.sin(Compat.swing(state) * PI));
		bend(model.rightArm, model, -1, right ? main : amount);
		bend(model.leftArm, model, 1, right ? amount : main);
		if (petting > 0F) {
			petWithArm(model, petting, right);
		}
	}

	/** One hand goes over the cat's fur, wherever it is. */
	private static void petWithArm(PlayerModel model, float amount, boolean right) {
		float stroke = Mth.sin(Util.getMillis() % 3_600_000 / 1000F * 7F);
		float head = CatLife.at(CatLife.Place.HEAD);
		float shoulder = CatLife.at(CatLife.Place.SHOULDER);
		float arms = CatLife.at(CatLife.Place.ARMS);
		float ground = CatLife.at(CatLife.Place.GROUND);
		// It takes the hand on the other side to reach a shoulder.
		boolean useRight = shoulder > 0.5F ? CatLife.side() == 1 : right;
		ModelPart arm = useRight ? model.rightArm : model.leftArm;
		int side = useRight ? -1 : 1;
		float up = -2.75F * head - 2.2F * shoulder - 1.25F * arms - 0.95F * ground;
		float across = 0.15F * head + 0.75F * shoulder + 0.45F * arms + 0.1F * ground;
		arm.xRot = mix(arm.xRot, up + 0.12F * stroke + (ground > 0F ? model.body.xRot : 0F), amount);
		arm.yRot = mix(arm.yRot, (across + 0.2F * stroke) * side, amount);
		arm.zRot = mix(arm.zRot, 0.15F * side * head, amount);
	}

	/** Moves your own hand in front of your eyes while it pets a cat that isn't in your arms. */
	public static void petWithHand(PoseStack pose, int side) {
		float amount = CatLife.hasCat() ? CatLife.petted() * (1F - CatLife.at(CatLife.Place.ARMS)) : 0F;
		if (amount > 0F) {
			float stroke = Mth.sin(Util.getMillis() % 3_600_000 / 1000F * 7F);
			float up = 1F - CatLife.at(CatLife.Place.GROUND);
			pose.translate(side * (-0.22F + 0.12F * stroke) * amount, (0.12F + 0.25F * up + 0.03F * stroke) * amount, -0.12F * amount);
		}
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

	/** How much of the way the cat is into your arms, from 0 to 1. What you hold goes out of sight meanwhile. */
	public static float inYourArms() {
		return CatLife.hasCat() ? CatLife.at(CatLife.Place.ARMS) : 0F;
	}

	/** Whether the cat is in the way of the player's own empty hand. */
	public static boolean handsFull() {
		return CatLife.hasCat() && CatLife.at(CatLife.Place.ARMS) > 0F;
	}

	/** The cat in your arms as you see it yourself. It comes up from below the screen and looks at you. */
	public static void firstPerson(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm main, float swing, Arm arm) {
		if (!handsFull()) {
			return;
		}
		if (firstPersonCat == null) {
			firstPersonCat = new CatBody();
		}
		CatBody cat = firstPersonCat;
		float clock = Util.getMillis() % 3_600_000 / 1000F;
		cat.move(clock, mood(true));
		pose.pushPose();
		view(pose, CatLife.at(CatLife.Place.ARMS));
		for (HumanoidArm each : HumanoidArm.values()) {
			pose.pushPose();
			viewArm(pose, each == HumanoidArm.RIGHT ? -1 : 1, each == main ? swing : 0F, each == main ? CatLife.petted() : 0F);
			arm.draw(pose, each);
			pose.popPose();
		}
		pose.mulPose(inArms().scale(ARMS_SIZE));
		cat.submit(pose, collector, clock, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	/** From your eyes to a player's body that is further away and lower than your own, so the cat is on the screen. */
	static void view(PoseStack pose, float shown) {
		pose.translate(0F, -0.26F - 0.9F * (1F - shown), -0.72F);
		pose.scale(-1F, -1F, 1F);
	}

	/** The hands come up from below the screen and end under the cat, so its face stays free. */
	static void viewArm(PoseStack pose, int side, float swing, float petting) {
		float x = 5F * side / 16F;
		float y = 2F / 16F;
		float stroke = Mth.sin(Util.getMillis() % 3_600_000 / 1000F * 7F);
		float up = VIEW_ARM_X + rock() + 0.35F * Mth.sin(swing * PI) - (0.3F + 0.08F * stroke) * petting;
		// The game puts the shoulder at x and y by itself, so that is taken off again.
		pose.mulPose(new Matrix4f().translation((9F - 5F * petting) * side / 16F, 10.5F / 16F, (1F - 2.5F * petting) / 16F).rotateY((VIEW_ARM_Y + (0.12F + 0.16F * stroke) * petting) * side).rotateX(up).translate(-x, -y, 0F));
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
}
