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
import org.jspecify.annotations.Nullable;

/** The cat ears and the cats, drawn on a player's own head, on a shoulder or in the arms: yours, and those {@link OtherCats} knows about. Sizes are in the pixels of a skin, with y pointing down. */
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
		Minecraft minecraft = Minecraft.getInstance();
		if (state.isInvisible || minecraft.player == null) {
			return;
		}
		Emotes.submit(pose, collector, light, state);
		Pets.onPlayer(this.getParentModel(), pose, collector, light, state);
		if (state.id != minecraft.player.getId()) {
			OtherCats.onPlayer(this.getParentModel(), pose, collector, light, state);
			return;
		}
		boolean ears = Modules.CAT_EARS.isOn();
		boolean cat = CatLife.hasCat() && !CatLife.YOURS.inWorld();
		if (ears || cat) {
			wear(this.getParentModel(), pose, collector, light, state, clock(), CatLife.YOURS, ears ? this.ears : null, cat ? this.cat : null, CatBody.Coat.yours());
		}
	}

	/** Seconds that go on and on, for everything that moves by itself. */
	static float clock() {
		return Util.getMillis() % 3_600_000 / 1000F;
	}

	/** Draws the ears and the cat a player wears. Either of them can be null for none. */
	static void wear(PlayerModel model, PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float clock, CatLife.Cat cat, @Nullable Ears ears, @Nullable CatBody body, CatBody.@Nullable Coat coat) {
		int overlay = LivingEntityRenderer.getOverlayCoords(state, 0F);
		// On top of the skin's hat layer, or on top of a helmet.
		float top = (state.headEquipment.isEmpty() ? -8.45F : -9F) / 16F;
		if (ears != null) {
			pose.pushPose();
			model.head.translateAndRotate(pose);
			pose.translate(0F, top, 0F);
			ears.move(clock, body == null ? 0F : cat.at(CatLife.Place.HEAD));
			collector.submitModelPart(ears.root, pose, RenderTypes.entityCutout(TEXTURE), light, overlay, null);
			pose.popPose();
		}
		if (body != null && coat != null) {
			body.move(clock, mood(cat, clock, false));
			pose.pushPose();
			pose.mulPose(place(cat, model, top, !state.chestEquipment.isEmpty()));
			body.submit(pose, collector, coat, clock, light, overlay);
			pose.popPose();
		}
	}

	/** What a cat does right now. {@code facingYou}: whether it looks at the one who holds it, instead of away. */
	private static CatBody.Mood mood(CatLife.Cat cat, float clock, boolean facingYou) {
		float arms = cat.at(CatLife.Place.ARMS);
		CatBody.Mood mood = new CatBody.Mood();
		cat.act(mood);
		mood.lying += arms;
		mood.petted = cat.petted();
		mood.curious = 1F - arms;
		// In your arms its body lies sideways, so it turns its head.
		mood.lookX = (facingYou ? -0.3F : 0.05F) * arms;
		mood.lookY = ((facingYou ? -1.1F : 1.25F) + 0.18F * Mth.sin(clock * 0.8F)) * arms;
		// On a shoulder it leans against your head.
		mood.leaning = cat.side * 0.16F * cat.at(CatLife.Place.SHOULDER) * (0.5F + 0.5F * Mth.sin(clock * 0.5F));
		return mood;
	}

	/** The cats that were sat down, or are on their way there or back. */
	public static void inWorld(PoseStack pose, SubmitNodeCollector collector, Vec3 camera) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		OtherCats.inWorld(pose, collector, camera);
		if (!CatLife.hasCat() || !CatLife.YOURS.inWorld()) {
			return;
		}
		boolean yourself = minecraft.options.getCameraType().isFirstPerson();
		Vec3 at = CatLife.YOURS.position(minecraft.player.getPosition(partialTick()), yourself);
		if (yourself && at.distanceTo(camera) < 1) {
			// Too close to your eyes to be a cat.
			return;
		}
		if (worldCat == null) {
			worldCat = new CatBody();
		}
		inWorld(pose, collector, camera, clock(), CatLife.YOURS, at, worldCat, CatBody.Coat.yours());
	}

	/** The names of the cats, yours and those of others. */
	static void names(NameTags.Tag tag) {
		Minecraft minecraft = Minecraft.getInstance();
		OtherCats.names(tag);
		if (minecraft.player == null || !CatLife.hasCat() || !Settings.shownName(true)) {
			return;
		}
		// Through your own eyes you only see a cat that isn't on you.
		if (CatLife.YOURS.inWorld() || !minecraft.options.getCameraType().isFirstPerson() && !minecraft.player.isInvisible()) {
			String id = NameTags.yourCat();
			name(tag, CatLife.YOURS, minecraft.player, NameTags.cat(id));
		}
	}

	/** On the ground the name is above the cat. On a player it is beside it, so it isn't in the way of the player's own name. */
	static void name(NameTags.Tag tag, CatLife.Cat cat, net.minecraft.world.entity.player.Player owner, String name) {
		Vec3 feet = owner.getPosition(partialTick());
		if (cat.inWorld()) {
			tag.show(name, cat.position(feet, false).add(0, mix(HEAD_SIZE, WORLD_SIZE, cat.at(CatLife.Place.GROUND)) * 0.95 + 0.16, 0), 0F);
			return;
		}
		double low = owner.isCrouching() ? 0.3 : 0;
		double high = 2.12 * cat.at(CatLife.Place.HEAD) + 1.72 * cat.at(CatLife.Place.SHOULDER) + 1.2 * cat.at(CatLife.Place.ARMS);
		tag.show(name, feet.add(0, high * owner.getScale() - low, 0), 0.36F + 0.22F * cat.at(CatLife.Place.SHOULDER) + 0.25F * cat.at(CatLife.Place.ARMS));
	}

	static float partialTick() {
		return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
	}

	/** Draws a cat out in the world. When you are close, it looks at you. */
	static void inWorld(PoseStack pose, SubmitNodeCollector collector, Vec3 camera, float clock, CatLife.Cat cat, Vec3 at, CatBody body, CatBody.Coat coat) {
		Minecraft minecraft = Minecraft.getInstance();
		float seated = cat.at(CatLife.Place.GROUND);
		CatBody.Mood mood = mood(cat, clock, false);
		Vec3 eyes = minecraft.player.getEyePosition(partialTick()).subtract(at.add(0, 0.55, 0));
		float near = seated * (1F - ease((float) eyes.length(), 7F, 9F));
		// Not while it dozes or lies on its back.
		float looking = near * (1F - 0.75F * Math.min(1F, mood.sleepy)) * (1F - mood.back());
		float yaw = Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(eyes.z, eyes.x)) - 90F - cat.facing);
		mood.lookY += looking * Mth.clamp(yaw, -75F, 75F) * PI / 180F;
		mood.lookX += looking * Mth.clamp((float) -Mth.atan2(eyes.y, eyes.horizontalDistance()), -0.7F, 0.5F);
		mood.curious *= 1F - 0.8F * near;
		body.move(clock, mood);
		pose.pushPose();
		pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
		pose.mulPose(new Matrix4f().rotateY(PI - cat.facing * PI / 180F).scale(-1F, -1F, 1F).scale(mix(HEAD_SIZE, WORLD_SIZE, seated)));
		body.submit(pose, collector, coat, clock, Compat.light(minecraft.level, BlockPos.containing(at.x, at.y + 0.3, at.z)), OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	/** Where the cat is right now, compared to the player. In between while it hops. */
	private static Matrix4f place(CatLife.Cat cat, PlayerModel model, float top, boolean armor) {
		float head = cat.at(CatLife.Place.HEAD);
		float shoulder = cat.at(CatLife.Place.SHOULDER);
		float arms = cat.at(CatLife.Place.ARMS);
		PoseStack onHead = new PoseStack();
		model.head.translateAndRotate(onHead);
		onHead.translate(0F, top, 0F);
		PoseStack onShoulder = new PoseStack();
		model.body.translateAndRotate(onShoulder);
		onShoulder.translate(7.1F * cat.side / 16F, (armor ? -0.9F : 0.1F) / 16F, -0.3F / 16F);
		PoseStack inArms = new PoseStack();
		model.body.translateAndRotate(inArms);
		inArms.mulPose(inArms());

		float hop = cat.air() / 16F;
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
		if (cat.hoppingBy(CatLife.Place.SHOULDER)) {
			at.x += 2F * hop * cat.side;
		}
		if (cat.hoppingBy(CatLife.Place.ARMS)) {
			// Around the face, not through it.
			at.z -= 7F * hop;
		}
		at.y -= 4F * hop;
		return new Matrix4f().translation(at).rotate(turn == null ? new Quaternionf() : turn).scale(HEAD_SIZE * head + SHOULDER_SIZE * shoulder + ARMS_SIZE * arms);
	}

	private static Matrix4f inArms() {
		return new Matrix4f().translation(IN_ARMS.x / 16F, IN_ARMS.y / 16F, IN_ARMS.z / 16F).rotateY(-PI / 2);
	}

	/** Bends a player's arms around the cat or the pet. An arm with something in the hand keeps doing its own thing. */
	public static void bendArms(PlayerModel model, AvatarRenderState state) {
		Minecraft minecraft = Minecraft.getInstance();
		if (state.isInvisible || minecraft.player == null) {
			return;
		}
		CatLife.Cat cat = state.id != minecraft.player.getId() ? OtherCats.of(state.id) : CatLife.hasCat() ? CatLife.YOURS : null;
		float pet = Pets.inArms(state.id);
		float petPetting = Pets.petted(state.id);
		// While one of them makes room for the other, the arms stay where they are.
		float amount = Math.min(1F, (cat == null ? 0F : cat.at(CatLife.Place.ARMS)) + pet);
		float petting = cat == null ? 0F : cat.petted();
		if (amount <= 0F && petting <= 0F && petPetting <= 0F) {
			return;
		}
		boolean right = state.mainArm == HumanoidArm.RIGHT;
		boolean busy = !(right ? state.rightHandItemStack : state.leftHandItemStack).isEmpty();
		float main = busy ? 0F : amount * (1F - Mth.sin(Compat.swing(state) * PI));
		bend(model.rightArm, model, -1, right ? main : amount);
		bend(model.leftArm, model, 1, right ? amount : main);
		if (petting > 0F) {
			float shoulder = cat.at(CatLife.Place.SHOULDER);
			// It takes the hand on the other side to reach a shoulder.
			petWithArm(model, petting, shoulder > 0.5F ? cat.side == 1 : right, cat.at(CatLife.Place.HEAD), shoulder, cat.at(CatLife.Place.ARMS), cat.at(CatLife.Place.GROUND));
		}
		if (petPetting > 0F) {
			petWithArm(model, petPetting, right, 0F, 0F, pet, 1F - pet);
		}
	}

	/** One hand goes over the fur of the cat or the pet, wherever it is. The last four say how much of it is where. */
	private static void petWithArm(PlayerModel model, float amount, boolean useRight, float head, float shoulder, float arms, float ground) {
		float stroke = Mth.sin(clock() * 7F);
		ModelPart arm = useRight ? model.rightArm : model.leftArm;
		int side = useRight ? -1 : 1;
		float up = -2.75F * head - 2.2F * shoulder - 1.25F * arms - 0.95F * ground;
		float across = 0.15F * head + 0.75F * shoulder + 0.45F * arms + 0.1F * ground;
		arm.xRot = mix(arm.xRot, up + 0.12F * stroke + (ground > 0F ? model.body.xRot : 0F), amount);
		arm.yRot = mix(arm.yRot, (across + 0.2F * stroke) * side, amount);
		arm.zRot = mix(arm.zRot, 0.15F * side * head, amount);
	}

	/** Moves your own hand in front of your eyes while it pets a cat or a pet that isn't in your arms. */
	public static void petWithHand(PoseStack pose, int side) {
		float cat = CatLife.hasCat() ? CatLife.petted() * (1F - CatLife.YOURS.at(CatLife.Place.ARMS)) : 0F;
		float amount = Math.max(cat, petPetting() * (1F - petInYourArms()));
		if (amount > 0F) {
			float stroke = Mth.sin(clock() * 7F);
			float up = cat > 0F ? 1F - CatLife.YOURS.at(CatLife.Place.GROUND) : 0F;
			pose.translate(side * (-0.22F + 0.12F * stroke) * amount, (0.12F + 0.25F * up + 0.03F * stroke) * amount, -0.12F * amount);
		}
	}

	private static void bend(ModelPart arm, PlayerModel model, int side, float amount) {
		arm.xRot = mix(arm.xRot, ARM_X + model.body.xRot + rock(), amount);
		arm.yRot = mix(arm.yRot, ARM_Y * side, amount);
		arm.zRot = mix(arm.zRot, 0F, amount);
	}

	private static float rock() {
		return Mth.sin(clock() * 1.3F) * 0.03F;
	}

	/** Draws an arm of the player the way the game does, but turned like {@code pose}. */
	public interface Arm {
		void draw(PoseStack pose, HumanoidArm arm);
	}

	/** How much of the way the cat or the pet is into your arms, from 0 to 1. What you hold goes out of sight meanwhile. */
	public static float inYourArms() {
		return Math.min(1F, catInYourArms() + petInYourArms());
	}

	private static float catInYourArms() {
		return CatLife.hasCat() ? CatLife.YOURS.at(CatLife.Place.ARMS) : 0F;
	}

	private static float petInYourArms() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.player == null ? 0F : Pets.inArms(minecraft.player.getId());
	}

	private static float petPetting() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.player == null ? 0F : Pets.petted(minecraft.player.getId());
	}

	/** Whether the cat or the pet is in the way of the player's own empty hand. */
	public static boolean handsFull() {
		return inYourArms() > 0F;
	}

	/** The cat or the pet in your arms as you see it yourself. It comes up from below the screen and looks at you. */
	public static void firstPerson(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm main, float swing, Arm arm) {
		if (!handsFull()) {
			return;
		}
		float cats = catInYourArms();
		float pets = petInYourArms();
		float petting = Math.max(cats > 0F ? CatLife.petted() : 0F, pets > 0F ? petPetting() : 0F);
		pose.pushPose();
		view(pose, inYourArms());
		for (HumanoidArm each : HumanoidArm.values()) {
			pose.pushPose();
			viewArm(pose, each == HumanoidArm.RIGHT ? -1 : 1, each == main ? swing : 0F, each == main ? petting : 0F);
			arm.draw(pose, each);
			pose.popPose();
		}
		pose.popPose();
		if (cats > 0F) {
			if (firstPersonCat == null) {
				firstPersonCat = new CatBody();
			}
			CatBody cat = firstPersonCat;
			float clock = clock();
			cat.move(clock, mood(CatLife.YOURS, clock, true));
			pose.pushPose();
			view(pose, cats);
			pose.mulPose(inArms().scale(ARMS_SIZE));
			cat.submit(pose, collector, CatBody.Coat.yours(), clock, light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		if (pets > 0F) {
			pose.pushPose();
			view(pose, pets);
			Pets.firstPerson(pose, collector, light);
			pose.popPose();
		}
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
		float stroke = Mth.sin(clock() * 7F);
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

	static final class Ears {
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
