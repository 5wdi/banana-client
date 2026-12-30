package com.bananaos.client;

import com.bananaos.BananaOs;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/**
 * A cat in the shape of Minecraft's own, with the lights around its body. It stands on 0 with y pointing down and looks
 * along negative z. The game draws later than it is asked to, so every cat on the screen needs one of its own.
 */
final class CatBody {
	private static final ResourceLocation BANANAS = BananaOs.id("textures/cosmetics/bananas.png");
	private static final ResourceLocation JAKES_CAT = BananaOs.id("textures/cosmetics/jakes_cat.png");
	private static final ResourceLocation FIVES_CAT = BananaOs.id("textures/cosmetics/5wdis_cat.png");
	private static final ResourceLocation[] LIGHTS = {BananaOs.id("textures/cosmetics/lights_colorful.png"), BananaOs.id("textures/cosmetics/lights_warm.png"), BananaOs.id("textures/cosmetics/lights_banana.png")};
	private static final float PI = (float) Math.PI;
	private static final int FULL_BRIGHT = 0xF000F0;
	private static final int COLORS = 4;
	/** Seconds until the cat starts over. */
	private static final float ROUTINE = 36F;
	/** The middle of the body while lying down, where it rolls around. */
	private static final float MIDDLE = 21F;

	/** How a cat looks: its fur, which lights it wears and how they blink. */
	record Coat(ResourceLocation fur, int lights, int twinkle) {
		/** By the id of the cat's module, or null for a cat this version doesn't know. */
		@Nullable
		static Coat of(String cat, int lights, int twinkle) {
			ResourceLocation fur = switch (cat) {
				case "head_cat" -> BANANAS;
				case "jakes_cat" -> JAKES_CAT;
				case "5wdis_cat" -> FIVES_CAT;
				default -> null;
			};
			return fur == null ? null : new Coat(fur, lights, twinkle);
		}

		/** The one you picked for your own cat. */
		static Coat yours() {
			return new Coat(Modules.FIVES_CAT.isOn() ? FIVES_CAT : Modules.JAKES_CAT.isOn() ? JAKES_CAT : BANANAS, Modules.CAT_LIGHTS.chosen(), Modules.CAT_TWINKLE.chosen());
		}
	}

	/** What the cat is up to. Everything goes from 0 to 1, except the angles. */
	static final class Mood {
		float lying;
		/** From 0 over PI, on its back, to twice that. */
		float roll;
		float petted;
		/** Where it looks, on top of what it does by itself. */
		float lookX;
		float lookY;
		/** How much of its own looking around is left. */
		float curious = 1F;
		float leaning;
		/** While lying: the tail around its body, its eyes half closed with the head down, and all legs stretched. */
		float curl;
		float sleepy;
		float stretch;
		/** Something it does for a moment while it sits. */
		Act act = Act.NONE;
		/** How far it is with that, from 0 to 1, and how much of it to see. */
		float done;
		float acting;

		/** How much of a thing it does right now. */
		float acts(Act which) {
			return this.act == which ? this.acting * (1F - Math.min(1F, this.lying)) * (1F - this.petted) : 0F;
		}

		/** How much of it is on its back. */
		float back() {
			return Math.max(0F, 1F - Math.abs(this.roll - PI) / PI);
		}
	}

	/** Small things a cat does while it sits, with the seconds they take. */
	enum Act {
		NONE(1F), WASH(4.2F), YAWN(2.6F), SCRATCH(2.8F), POUNCE(2.6F), SPIN(1.5F), BEG(3.6F), SWISH(3F), SHAKE(1.1F), PEEK(3.2F), DANCE(4F);

		final float takes;

		Act(float takes) {
			this.takes = takes;
		}

		/** Picks one that suits the moment: on a head or a shoulder there is no room for the wild ones all the time. */
		static Act any(int number) {
			Act[] all = values();
			return all[1 + Math.floorMod(number, all.length - 1)];
		}
	}

	/** Which thing it does when. It goes by the clock alone, so it needs no memory. */
	static void act(Mood mood, float seconds, float amount) {
		int often = Modules.CAT_MOVES.chosen();
		// Seconds from the start of one thing to the start of the next.
		float every = often == 0 ? 14F : often == 1 ? 7F : 4.6F;
		int number = (int) (seconds / every);
		// Always another one than before, in an order that looks random.
		Act act = Act.any(number * 7 + number / 10 * 3);
		float time = seconds - number * every - 0.4F;
		if (amount <= 0F || time <= 0F || time >= act.takes) {
			return;
		}
		mood.act = act;
		mood.done = time / act.takes;
		mood.acting = Cosmetics.ease(time, 0F, 0.35F) * (1F - Cosmetics.ease(time, act.takes - 0.4F, act.takes)) * amount;
	}

	/** What a cat does where it was sat down. It sits, and now and then lies down for a while and sits up again. */
	static final class Rest {
		private enum Trick {
			NONE, ROLL, STRETCH
		}

		/** Seconds it takes to lie down, to sit up and to turn onto its back. */
		private static final float DOWN = 1.4F;
		private static final float UP = 1.3F;
		private static final float TURN = 1.2F;
		private static final int STRETCHING = 2400;
		private static final RandomSource RANDOM = RandomSource.create();

		/** When it lies down, sits up again and does its trick in between, in milliseconds. */
		private long down;
		private long up;
		private long trickAt;
		private int trickTime;
		private Trick trick = Trick.NONE;

		/** It just sat down. The first time it doesn't take long until it lies down. */
		void start(long now) {
			this.plan(now + 6000 + RANDOM.nextInt(12_000));
		}

		private void plan(long down) {
			int stays = 15_000 + RANDOM.nextInt(25_001);
			this.down = down;
			this.up = down + stays;
			this.trick = Trick.values()[RANDOM.nextInt(3)];
			this.trickTime = this.trick == Trick.ROLL ? 4400 + RANDOM.nextInt(2500) : STRETCHING;
			this.trickAt = down + 3500 + RANDOM.nextInt(stays - 5500 - this.trickTime);
		}

		/** Someone who stands makes it sit up. With someone who crouches next to it, it stays where it is. */
		void petted(long now, boolean crouching) {
			long later = now + 8000;
			if (now < this.down) {
				long wait = Math.max(0, later - this.down);
				this.down += wait;
				this.up += wait;
				this.trickAt += wait;
			} else if (now < this.up && crouching) {
				this.up = Math.max(this.up, later);
			} else if (now < this.up) {
				long ready = now + 900;
				if (now < this.trickAt - 1500) {
					this.trick = Trick.NONE;
				} else if (this.trick != Trick.NONE) {
					// Not in the middle of a roll.
					ready = Math.max(ready, this.trickAt + this.trickTime + 300);
				}
				this.up = Math.min(this.up, ready);
			}
		}

		void apply(Mood mood, long now, float amount) {
			if (now > this.up + 2000) {
				this.plan(now + 15_000 + RANDOM.nextInt(30_000));
			}
			if (amount <= 0F) {
				return;
			}
			float lain = (now - this.down) / 1000F;
			float risen = (now - this.up) / 1000F;
			float calm = Cosmetics.ease(lain, 2.5F, 5F) * (1F - Cosmetics.ease(risen, -1F, 0.4F));
			if (this.trick != Trick.NONE) {
				float time = (now - this.trickAt) / 1000F;
				float end = this.trickTime / 1000F;
				calm *= 1F - Cosmetics.ease(time, -1.5F, 0F) + Cosmetics.ease(time, end, end + 2F);
				if (this.trick == Trick.STRETCH) {
					mood.stretch += Cosmetics.ease(time, 0F, 0.8F) * (1F - Cosmetics.ease(time, end - 0.8F, end)) * amount;
				} else if (time < end) {
					mood.roll += turned(PI * (Cosmetics.ease(time, 0F, TURN) + Cosmetics.ease(time, end - TURN, end)), amount);
				}
			}
			mood.lying += Cosmetics.ease(lain, 0F, DOWN) * (1F - Cosmetics.ease(risen, 0F, UP)) * amount;
			mood.curl += calm * amount;
			mood.sleepy += calm * amount;
		}
	}

	private final ModelPart root;
	private final ModelPart all;
	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart lids;
	private final ModelPart[] legs = new ModelPart[4];
	private final ModelPart tail;
	private final ModelPart tailTip;
	/** The lights around its body, and those across its chest. */
	private final ModelPart around;
	private final ModelPart chest;

	CatBody() {
		this.root = LayerDefinition.create(mesh(), 64, 32).bakeRoot();
		this.all = this.root.getChild("all");
		this.body = this.all.getChild("body");
		this.head = this.all.getChild("head");
		this.lids = this.head.getChild("lids");
		for (int i = 0; i < 4; i++) {
			this.legs[i] = this.all.getChild("leg" + i);
		}
		this.tail = this.all.getChild("tail");
		this.tailTip = this.tail.getChild("tip");
		ModelPart lights = LayerDefinition.create(lights(), 32, 32).bakeRoot();
		this.around = lights.getChild("around");
		this.chest = lights.getChild("chest");
	}

	private static MeshDefinition mesh() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition all = mesh.getRoot().addOrReplaceChild("all", CubeListBuilder.create(), PartPose.ZERO);
		all.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-2.5F, -2F, -3F, 5F, 4F, 5F)
			.texOffs(0, 24).addBox(-1.5F, 0F, -4F, 3F, 2F, 2F)
			.texOffs(0, 10).addBox(-2F, -3F, 0F, 1F, 1F, 2F)
			.texOffs(6, 10).addBox(1F, -3F, 0F, 1F, 1F, 2F), PartPose.ZERO)
			.addOrReplaceChild("lids", CubeListBuilder.create().texOffs(24, 24).addBox(-2.5F, -1F, -3.05F, 2F, 1F, 0.1F).texOffs(24, 24).addBox(0.5F, -1F, -3.05F, 2F, 1F, 0.1F), PartPose.ZERO);
		all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(20, 0).addBox(-2F, 3F, -8F, 4F, 16F, 6F), PartPose.ZERO);
		for (int i = 0; i < 4; i++) {
			CubeListBuilder leg = CubeListBuilder.create();
			all.addOrReplaceChild("leg" + i, i < 2 ? leg.texOffs(40, 0).addBox(-1F, 0F, 0F, 2F, 10F, 2F) : leg.texOffs(8, 13).addBox(-1F, 0F, 1F, 2F, 6F, 2F), PartPose.ZERO);
		}
		all.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 15).addBox(-0.5F, 0F, 0F, 1F, 8F, 1F), PartPose.ZERO)
			.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(4, 15).addBox(-0.5F, 0F, 0F, 1F, 8F, 1F), PartPose.offset(0F, 7.6F, 0F));
		return mesh;
	}

	/** One wire winds around the body four times, and another one hangs down in front of the chest. */
	private static MeshDefinition lights() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition around = mesh.getRoot().addOrReplaceChild("around", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition wire = around.addOrReplaceChild("wire", CubeListBuilder.create(), PartPose.ZERO);
		CubeListBuilder across = CubeListBuilder.create().texOffs(0, 26).addBox(-2.25F, -0.2F, -0.2F, 4.5F, 0.4F, 0.4F);
		CubeListBuilder along = CubeListBuilder.create().texOffs(0, 26).addBox(-0.2F, -0.2F, -3.2F, 0.4F, 0.4F, 6.4F);
		// It climbs just as much on every side, so the pieces meet at the edges.
		float tilt = 0.178F;
		float[][] places = new float[24][];
		for (int turn = 0; turn < 4; turn++) {
			float y = 4.4F + turn * 3.6F;
			wire.addOrReplaceChild("back" + turn, across, PartPose.offsetAndRotation(0F, y + 0.36F, -1.95F, 0F, 0F, tilt));
			wire.addOrReplaceChild("left" + turn, along, PartPose.offsetAndRotation(2.05F, y + 1.26F, -5F, tilt, 0F, 0F));
			wire.addOrReplaceChild("belly" + turn, across, PartPose.offsetAndRotation(0F, y + 2.16F, -8.05F, 0F, 0F, -tilt));
			wire.addOrReplaceChild("right" + turn, along, PartPose.offsetAndRotation(-2.05F, y + 3.06F, -5F, -tilt, 0F, 0F));
			float[][] each = {{turn % 2 == 0 ? 0.8F : -0.8F, y + 0.5F, -1.5F}, {2.5F, y + 1F, -3.5F}, {2.5F, y + 1.55F, -6.5F}, {0F, y + 2.2F, -8.5F}, {-2.5F, y + 2.8F, -6.5F}, {-2.5F, y + 3.35F, -3.5F}};
			System.arraycopy(each, 0, places, turn * each.length, each.length);
		}
		bulbs(around, places);

		PartDefinition chest = mesh.getRoot().addOrReplaceChild("chest", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition string = chest.addOrReplaceChild("wire", CubeListBuilder.create(), PartPose.ZERO);
		CubeListBuilder half = CubeListBuilder.create().texOffs(0, 26).addBox(-1.4F, -0.2F, -0.2F, 2.8F, 0.4F, 0.4F);
		string.addOrReplaceChild("left", half, PartPose.offsetAndRotation(1.25F, 0.35F, 0F, 0F, 0F, -0.41F));
		string.addOrReplaceChild("right", half, PartPose.offsetAndRotation(-1.25F, 0.35F, 0F, 0F, 0F, 0.41F));
		string.addOrReplaceChild("back", CubeListBuilder.create().texOffs(0, 26).addBox(2.2F, -0.4F, 0F, 0.4F, 0.4F, 4F).texOffs(0, 26).addBox(-2.6F, -0.4F, 0F, 0.4F, 0.4F, 4F), PartPose.ZERO);
		bulbs(chest, new float[][] {{-2.4F, 0.4F, -0.3F}, {-1.2F, 1F, -0.4F}, {0F, 1.5F, -0.4F}, {1.2F, 1F, -0.4F}, {2.4F, 0.4F, -0.3F}});
		return mesh;
	}

	/** Bulbs in turns of all the colors, each of them lit, not lit and as a glow. */
	private static void bulbs(PartDefinition parent, float[][] places) {
		PartDefinition bulbs = parent.addOrReplaceChild("bulbs", CubeListBuilder.create(), PartPose.ZERO);
		PartDefinition glows = parent.addOrReplaceChild("glows", CubeListBuilder.create(), PartPose.ZERO);
		CubeListBuilder[] on = new CubeListBuilder[COLORS];
		CubeListBuilder[] off = new CubeListBuilder[COLORS];
		CubeListBuilder[] glow = new CubeListBuilder[COLORS];
		for (int i = 0; i < COLORS; i++) {
			on[i] = CubeListBuilder.create();
			off[i] = CubeListBuilder.create();
			glow[i] = CubeListBuilder.create();
		}
		for (int i = 0; i < places.length; i++) {
			int each = i % COLORS;
			float[] at = places[i];
			on[each].texOffs(each * 8, 0).addBox(at[0] - 0.5F, at[1] - 0.6F, at[2] - 0.5F, 1F, 1.2F, 1F);
			off[each].texOffs(each * 8, 8).addBox(at[0] - 0.5F, at[1] - 0.6F, at[2] - 0.5F, 1F, 1.2F, 1F);
			glow[each].texOffs(each * 8, 16).addBox(at[0] - 0.95F, at[1] - 1.05F, at[2] - 0.95F, 1.9F, 2.1F, 1.9F);
		}
		for (int i = 0; i < COLORS; i++) {
			bulbs.addOrReplaceChild("on" + i, on[i], PartPose.ZERO);
			bulbs.addOrReplaceChild("off" + i, off[i], PartPose.ZERO);
			glows.addOrReplaceChild("glow" + i, glow[i], PartPose.ZERO);
		}
	}

	/** The cat's own day: sits and looks around, lies down, rolls onto its back, paws at the air, rolls on and sits up again. */
	static void routine(Mood mood, float seconds, float amount) {
		if (amount <= 0F) {
			return;
		}
		float t = seconds % ROUTINE;
		// Lies down twice, and only the first time it rolls over. The second time it dozes with its tail around it.
		mood.lying += (Cosmetics.ease(t, 6F, 7F) - Cosmetics.ease(t, 16F, 17F) + Cosmetics.ease(t, 26F, 27.4F) - Cosmetics.ease(t, 34F, 35.2F)) * amount;
		mood.roll += turned(PI * (Cosmetics.ease(t, 7.8F, 9F) + Cosmetics.ease(t, 13.8F, 15F)), amount);
		float calm = (Cosmetics.ease(t, 27.4F, 29F) - Cosmetics.ease(t, 32F, 33F)) * amount;
		mood.curl += calm;
		mood.sleepy += calm;
		mood.stretch += (Cosmetics.ease(t, 33F, 33.6F) - Cosmetics.ease(t, 34F, 34.6F)) * amount;
	}

	/** A part of a roll. It fades out to the side it is closer to, as all the way around is the same as not at all. */
	private static float turned(float roll, float amount) {
		return roll > PI ? 2 * PI - (2 * PI - roll) * amount : roll * amount;
	}

	private static void put(ModelPart part, float x, float y, float z, float xRot) {
		part.setPos(x, y, z);
		part.xRot = xRot;
		part.yRot = 0F;
		part.zRot = 0F;
	}

	private static float mix(float a, float b, float amount) {
		return a + (b - a) * amount;
	}

	void move(float clock, Mood mood) {
		float lying = Mth.clamp(mood.lying, 0F, 1F);
		float back = mood.back();
		float playing = back * back;
		float petted = mood.petted;
		float breathe = Mth.sin(clock * 2.4F);
		float curl = Mth.clamp(mood.curl, 0F, 1F);
		float sleepy = Mth.clamp(mood.sleepy, 0F, 1F) * (1F - petted);
		float stretch = Mth.clamp(mood.stretch, 0F, 1F);
		// It shivers a little while it stretches.
		float reach = stretch * (2F + 0.12F * Mth.sin(clock * 24F));

		// The body is a box, so its middle has to rise while it rolls over an edge.
		float rise = 3F * Math.abs(Mth.cos(mood.roll)) + 2F * Math.abs(Mth.sin(mood.roll)) - 3F;
		this.all.setPos(Mth.sin(mood.roll) * 1.2F, MIDDLE - 24F - rise, 0F);
		this.all.zRot = mood.roll + playing * 0.12F * Mth.sin(clock * 3.1F);

		// The numbers for sitting are the game's own.
		put(this.body, 0F, mix(8F, 16F, lying) - MIDDLE, mix(-5F, -10F, lying), mix(PI / 4, PI / 2, lying));
		this.body.xScale = 1F + 0.02F * breathe;
		this.body.yScale = 1F + 0.05F * stretch;
		this.body.zScale = 1F + 0.015F * breathe;

		float look = (Mth.sin(clock * 0.7F) + Mth.sin(clock * 1.13F)) * 0.3F * mood.curious * (1F - 0.6F * lying) * (1F - petted) * (1F - 0.85F * sleepy);
		put(this.head, 0F, mix(mix(11.7F, 17.4F, lying), 20.4F, playing) + 1.7F * sleepy - MIDDLE, mix(-8F, -9F, lying) - 0.4F * stretch, 0F);
		this.head.xRot = mix(mix(0F, 0.1F, lying), -0.25F, back) + 0.04F * breathe + mood.lookX * (1F - 0.5F * petted) - 0.22F * petted + 0.06F * sleepy - 0.3F * stretch;
		this.head.yRot = look + mood.lookY + playing * 0.3F * Mth.sin(clock * 1.9F) + 0.1F * petted * Mth.sin(clock * 3.4F);
		this.head.zRot = 0.1F * Mth.sin(clock * 0.9F) * (1F - petted) + mood.leaning + playing * 0.2F * Mth.sin(clock * 1.4F) + petted * 0.28F * Mth.sin(clock * 4.2F);
		// Blinks now and then, and squeezes its eyes shut when it is happy.
		boolean blinks = petted > 0.35F || back > 0.8F && clock % 5F < 3F || clock % 3.7F < 0.14F || clock % 5.3F < 0.1F;
		// Half open while it dozes, and sometimes really asleep.
		float shut = blinks ? 1F : Math.min(1F, sleepy * (0.55F + 0.45F * Mth.clamp(1.6F * Mth.sin(clock * 0.45F), 0F, 1F)) + stretch);
		this.lids.visible = shut > 0.02F;
		this.lids.y = shut - 1F;
		this.lids.yScale = shut;

		for (int i = 0; i < 4; i++) {
			boolean front = i < 2;
			float side = i % 2 == 0 ? 1F : -1F;
			ModelPart leg = this.legs[i];
			float sitX = (front ? 1.2F : 1.1F) * side;
			float lieX = (front ? 1.2F : 1.7F) * side;
			// Sitting, then lying on its belly.
			put(leg, mix(sitX, lieX, lying), mix(front ? 14.2F : 21F, front ? 21.9F : 20.9F, lying) - MIDDLE, mix(front ? -7F : 1F, front ? -1F : 8F, lying) + (front ? -reach : reach), front ? mix(-0.157F, -PI / 2, lying) : -PI / 2);
			// On its back they stick out and paw at the air.
			float paws = (front ? -0.35F : 0.3F) + 0.45F * Mth.sin(clock * 5.2F + i * 1.7F);
			leg.xRot = mix(leg.xRot, paws, back);
			leg.y = mix(leg.y, (front ? 18.1F : 22F) - MIDDLE, back);
			leg.z = mix(leg.z, front ? -5F : 5F, back);
			leg.zRot = back * side * -0.25F;
		}
		this.act(clock, mood);
		if (petted > 0F && lying < 1F && back <= 0F) {
			// Kneads with its front paws.
			this.legs[0].y -= petted * (1F - lying) * 0.7F * Math.max(0F, Mth.sin(clock * 6F));
			this.legs[1].y -= petted * (1F - lying) * 0.7F * Math.max(0F, -Mth.sin(clock * 6F));
		}

		put(this.chest, 0F, mix(15.5F, 19.2F, lying) - MIDDLE, mix(-8.9F, -7.4F, lying), 0F);

		float sway = Mth.sin(clock * 2.2F);
		put(this.tail, 0F, mix(23F, 21F, lying) - MIDDLE, mix(6F, 8.4F, lying) + 0.8F * stretch, mix(mix(1.728F, 1.45F, lying), 1.3F, curl) + 0.75F * petted * (1F - curl));
		this.tail.yRot = mix(0.3F * sway + 0.5F * lying, 1.75F + 0.04F * sway, curl);
		this.tailTip.xRot = mix(mix(0.94F, 0.1F, lying) - 0.5F * petted + 0.12F * sway, 0.05F, curl);
		// Around its side, and only the tip still moves.
		this.tailTip.zRot = mix(0.45F, 0.14F, curl) * Mth.sin(clock * 2.2F - 0.9F) - 1.65F * curl;
		this.actTail(clock, mood);
	}

	private void eyes(float shut) {
		this.lids.visible = shut > 0.02F;
		this.lids.y = shut - 1F;
		this.lids.yScale = shut;
	}

	/** Changes how it sits into what it does right now. */
	private void act(float clock, Mood mood) {
		this.all.yRot = 0F;
		for (ModelPart leg : this.legs) {
			leg.yScale = 1F;
		}
		float amount = mood.acts(mood.act);
		if (amount <= 0F) {
			return;
		}
		float t = mood.done;
		ModelPart paw = this.legs[0];
		ModelPart other = this.legs[1];
		switch (mood.act) {
			case WASH -> {
				// Lifts a paw to its mouth, licks it, and then wipes over its ear.
				float wipe = Cosmetics.ease(t, 0.5F, 0.6F) * (1F - Cosmetics.ease(t, 0.92F, 1F));
				float lick = Mth.sin(clock * 11F);
				float rub = Mth.sin(clock * 7F);
				paw.xRot = mix(paw.xRot, -2.0F - 0.38F * wipe + 0.1F * lick * (1F - wipe) + 0.3F * rub * wipe, amount);
				paw.yScale = mix(1F, 0.62F + 0.14F * wipe, amount);
				paw.zRot = mix(paw.zRot, 0.12F - 0.62F * wipe, amount);
				paw.x += 0.9F * wipe * amount;
				paw.y -= 0.8F * amount;
				this.head.xRot += amount * (0.34F + 0.13F * lick * (1F - wipe) + 0.1F * wipe);
				this.head.yRot = mix(this.head.yRot, -0.22F, amount);
				this.head.zRot = mix(this.head.zRot, 0.1F + (0.28F + 0.12F * rub) * wipe, amount);
				this.eyes(Math.max(this.lids.visible ? this.lids.yScale : 0F, amount * (0.55F + 0.45F * wipe)));
			}
			case YAWN -> {
				float wide = Mth.sin(t * PI);
				this.head.xRot = mix(this.head.xRot, -0.62F * wide, amount);
				this.head.yRot *= 1F - amount;
				this.head.y -= 0.5F * wide * amount;
				this.body.yScale += 0.04F * wide * amount;
				this.eyes(Math.max(this.lids.visible ? this.lids.yScale : 0F, wide * amount));
			}
			case SCRATCH -> {
				// A back paw goes behind the ear, very quickly.
				ModelPart back = this.legs[2];
				float fast = Mth.sin(clock * 34F);
				// Beside the head, on the side where that leg is.
				float side = back.x < 0F ? -1F : 1F;
				back.x = mix(back.x, 3.3F * side, amount);
				back.y = mix(back.y, this.head.y + 4.4F, amount);
				back.z = mix(back.z, this.head.z + 5.2F, amount);
				back.xRot = mix(back.xRot, -2.5F + 0.26F * fast, amount);
				back.zRot = mix(back.zRot, 0.12F * side, amount);
				this.head.zRot = mix(this.head.zRot, (0.38F + 0.05F * fast) * side, amount);
				this.head.xRot += 0.16F * amount;
				this.head.yRot = mix(this.head.yRot, 0.25F, amount);
				this.all.zRot += 0.07F * amount;
				this.eyes(Math.max(this.lids.visible ? this.lids.yScale : 0F, 0.8F * amount));
			}
			case POUNCE -> {
				// Gets low, wiggles, and jumps.
				float low = Cosmetics.ease(t, 0F, 0.2F) * (1F - Cosmetics.ease(t, 0.62F, 0.68F));
				float jump = Mth.clamp((t - 0.64F) / 0.28F, 0F, 1F);
				float air = Mth.sin(jump * PI);
				this.all.yRot += low * 0.13F * Mth.sin(clock * 19F) * amount;
				this.all.y -= 5.2F * air * amount;
				this.body.xRot += (0.2F * low - 0.12F * air) * amount;
				this.head.y += (2.4F * low - 0.6F * air) * amount;
				this.head.z -= 0.9F * low * amount;
				this.head.yRot *= 1F - low * amount;
				paw.xRot += (-0.5F * low - 0.75F * air) * amount;
				other.xRot += (-0.5F * low - 0.75F * air) * amount;
				paw.y += 1.3F * low * amount;
				other.y += 1.3F * low * amount;
			}
			case SPIN -> {
				// Once around itself, after its own tail.
				float air = Math.abs(Mth.sin(t * PI * 3F));
				this.all.yRot += 2F * PI * Cosmetics.ease(t, 0.08F, 0.92F);
				this.all.y -= 1.3F * air * amount;
				this.head.yRot = mix(this.head.yRot, 0.75F, amount);
				paw.xRot += 0.3F * Mth.sin(clock * 21F) * amount;
				other.xRot -= 0.3F * Mth.sin(clock * 21F) * amount;
			}
			case BEG, DANCE -> {
				// Up on its back legs, waving both front paws.
				boolean dances = mood.act == Act.DANCE;
				float beat = clock * (dances ? 7.5F : 6F);
				float sway = Mth.sin(beat * 0.5F);
				this.body.y = mix(this.body.y, 3.9F - MIDDLE, amount);
				this.body.z = mix(this.body.z, 4.1F, amount);
				this.body.xRot = mix(this.body.xRot, 0.2F, amount);
				this.head.y = mix(this.head.y, 5.7F - MIDDLE, amount);
				this.head.z = mix(this.head.z, -1.9F, amount);
				this.head.xRot = mix(this.head.xRot, dances ? 0.05F * Mth.sin(beat) : -0.08F, amount);
				for (int i = 0; i < 2; i++) {
					ModelPart front = this.legs[i];
					float side = i == 0 ? 1F : -1F;
					float wave = Mth.sin(beat + (dances ? i * PI : 0F));
					front.y = mix(front.y, 8.4F - MIDDLE, amount);
					front.z = mix(front.z, -1.2F, amount);
					front.xRot = mix(front.xRot, -1.25F + 0.4F * wave, amount);
					front.zRot = mix(front.zRot, -0.16F * side, amount);
					front.yScale = mix(1F, 0.72F, amount);
				}
				if (dances) {
					this.all.zRot += 0.13F * sway * amount;
					this.all.y -= 0.9F * Math.abs(Mth.sin(beat * 0.5F)) * amount;
					this.head.zRot = mix(this.head.zRot, -0.24F * sway, amount);
				} else {
					this.head.zRot = mix(this.head.zRot, 0.16F * sway, amount);
				}
			}
			case SHAKE -> {
				float shake = Mth.sin(clock * 38F) * (1F - t);
				this.all.yRot += 0.16F * shake * amount;
				this.head.zRot += 0.38F * shake * amount;
				this.eyes(Math.max(this.lids.visible ? this.lids.yScale : 0F, amount));
			}
			case PEEK -> {
				// Leans forward and looks to one side, then to the other.
				float side = Cosmetics.ease(t, 0.1F, 0.25F) - 2F * Cosmetics.ease(t, 0.45F, 0.6F);
				this.head.z -= 1.5F * amount;
				this.head.y += 0.9F * amount;
				this.head.xRot = mix(this.head.xRot, 0.5F, amount);
				this.head.yRot = mix(this.head.yRot, 0.75F * side, amount);
				this.head.zRot = mix(this.head.zRot, 0.18F * side, amount);
				this.body.xRot += 0.08F * amount;
			}
			default -> {
			}
		}
	}

	/** The tail goes along with it. */
	private void actTail(float clock, Mood mood) {
		float swish = mood.acts(Act.SWISH);
		float excited = mood.acts(Act.POUNCE) + 0.7F * mood.acts(Act.DANCE) + 0.5F * mood.acts(Act.BEG);
		float fast = Mth.sin(clock * 9F);
		// Straight up and quick, like a cat that sees a bird.
		this.tail.xRot = mix(this.tail.xRot, 2.5F, 0.85F * swish) + 0.35F * excited;
		this.tail.yRot += (0.75F * swish + 0.4F * excited) * fast;
		this.tail.zRot += 0.35F * swish * Mth.sin(clock * 9F - 0.6F);
		this.tailTip.xRot = mix(this.tailTip.xRot, 0.35F + 0.3F * Mth.sin(clock * 4.5F), swish);
		this.tailTip.zRot += 0.8F * swish * Mth.sin(clock * 9F - 1.2F);
	}

	void submit(PoseStack pose, SubmitNodeCollector collector, Coat coat, float clock, int light, int overlay) {
		collector.submitModelPart(this.root, pose, RenderType.entityCutout(coat.fur), light, overlay, null);
		if (coat.lights <= 0) {
			return;
		}
		ResourceLocation texture = LIGHTS[Math.min(LIGHTS.length, coat.lights) - 1];
		pose.pushPose();
		this.root.translateAndRotate(pose);
		this.all.translateAndRotate(pose);
		this.submitLights(this.chest, pose, collector, texture, coat.twinkle, clock, light, overlay);
		this.body.translateAndRotate(pose);
		this.submitLights(this.around, pose, collector, texture, coat.twinkle, clock, light, overlay);
		pose.popPose();
	}

	/** The bulbs shine by themselves, however dark it is. */
	private void submitLights(ModelPart string, PoseStack pose, SubmitNodeCollector collector, ResourceLocation texture, int twinkle, float clock, int light, int overlay) {
		ModelPart bulbs = string.getChild("bulbs");
		ModelPart glows = string.getChild("glows");
		int step = twinkle == 0 ? 0 : (int) (clock * (twinkle == 1 ? 1.4F : 4F));
		for (int i = 0; i < COLORS; i++) {
			boolean lit = twinkle == 0 || (step + i) % 2 == 0;
			bulbs.getChild("on" + i).visible = lit;
			bulbs.getChild("off" + i).visible = !lit;
			glows.getChild("glow" + i).visible = lit;
		}
		pose.pushPose();
		string.translateAndRotate(pose);
		collector.submitModelPart(string.getChild("wire"), pose, RenderType.entityCutout(texture), light, overlay, null);
		collector.submitModelPart(bulbs, pose, RenderType.entityCutout(texture), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
		collector.submitModelPart(glows, pose, RenderType.eyes(texture), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
		pose.popPose();
	}
}
