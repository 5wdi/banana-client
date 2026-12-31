// Limits, and making things from players safe. Never trust what a client sends.

export const SECOND = 1000;
export const MINUTE = 60 * SECOND;
export const DAY = 24 * 60 * MINUTE;

export const LIMITS = {
	message: 16 * 1024, // bytes
	looks: 1024, // bytes
	sockets: 2000,
	socketsPerIp: 4,
	hello: 20 * SECOND, // time to say hello
	silence: 2 * MINUTE, // the client says "ping" every 30 seconds, so after this it is gone
	window: 5 * SECOND, // more messages than `warn` in this time are ignored, more than `kick` close the connection.
	warn: 30, // the protocol allows 20 looks in 5 seconds already, so this is a bit above
	kick: 60,
	watch: 200, // players you can watch at a time
	newWatches: 600, // new players you can add to that list at once...
	newWatchesPerSecond: 2, // ...and how fast that fills up again
	friends: 200,
	requests: 50,
	friendAdds: 10, // per minute
	giveaways: 10, // running at a time
	giveawaysShown: 20,
};

/** Normal text on one line: no control characters, no Minecraft color codes, cut to a length. */
export function text(value, max) {
	if (typeof value !== "string") {
		return "";
	}
	const clean = value.slice(0, max * 4).replace(/\s+/gu, " ").replace(/\p{C}/gu, "").replace(/§./gu, "").replace(/§/gu, "").trim();
	return [...clean].slice(0, max).join("");
}

export function number(value, min, max, otherwise) {
	return typeof value === "number" && Number.isFinite(value) ? Math.max(min, Math.min(max, value)) : otherwise;
}

const whole = (value, max) => Math.trunc(number(value, 0, max, 0));

/** What a player looks like, with only the fields we know. A new field in Looks.java has to be added here too. */
export function cleanLooks(from) {
	if (from === null || typeof from !== "object" || Array.isArray(from) || bytes(JSON.stringify(from)) > LIMITS.looks) {
		return null;
	}
	const looks = {
		cat: text(from.cat, 32),
		lights: whole(from.lights, 3),
		twinkle: whole(from.twinkle, 2),
		ears: from.ears === true,
		place: text(from.place, 32),
		pet: text(from.pet, 32),
		petSize: number(from.petSize, 0, 4, 1),
		petPlace: text(from.petPlace, 32),
		emote: text(from.emote, 32),
		emoteNumber: whole(from.emoteNumber, 2 ** 31 - 1),
		totem: text(from.totem, 32),
		kill: text(from.kill, 32),
		cape: ["MEMBER", "BOOSTER", "GOLD"].includes(from.cape) ? from.cape : "",
	};
	for (const name of ["spot", "petSpot"]) {
		const spot = from[name];
		if (Array.isArray(spot) && spot.length === 4 && spot.every((each) => Number.isFinite(each) && Math.abs(each) <= 4e7)) {
			looks[name] = spot;
		}
	}
	return looks;
}

export const bytes = (string) => new TextEncoder().encode(string).length;

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;

/** A uuid with dashes in lower case, or null. */
export function cleanUuid(value) {
	const uuid = typeof value === "string" && value.length === 36 ? value.toLowerCase() : "";
	return UUID.test(uuid) ? uuid : null;
}

/** Many uuids as 16 bytes each, to fit into a socket's attachment. */
export function packUuids(uuids) {
	return Uint8Array.from([...uuids].flatMap((uuid) => uuid.replaceAll("-", "").match(/../g).map((hex) => parseInt(hex, 16))));
}

export function unpackUuids(packed) {
	const hex = Array.from(packed, (byte) => byte.toString(16).padStart(2, "0")).join("");
	return (hex.match(/.{32}/g) ?? []).map((one) => one.replace(/^(.{8})(.{4})(.{4})(.{4})/, "$1-$2-$3-$4-"));
}

/** Which connections count as one place. Homes with IPv6 have a whole /64 for themselves, so only its first half counts. */
export function ipGroup(ip) {
	if (!ip.includes(":")) {
		return ip;
	}
	const [start, end] = ip.toLowerCase().split("::").map((half) => half.split(":").filter(Boolean));
	const groups = end === undefined ? start : [...start, ...Array(Math.max(0, 8 - start.length - end.length)).fill("0"), ...end];
	return groups.slice(0, 4).map((group) => group.replace(/^0+(?=.)/, "")).join(":");
}
