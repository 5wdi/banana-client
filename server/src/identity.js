// Who is it really? See "Proving who you are" in PROTOCOL.md.
import { DAY, MINUTE, SECOND, cleanUuid, packUuids, text } from "./clean.js";
import { BUILT_IN, PROFILE_KEYS } from "./keys.js";

const KEYS = "https://api.minecraftservices.com/publickeys";
const NAMES = ["https://api.minecraftservices.com/minecraft/profile/lookup/", "https://api.mojang.com/user/profile/", "https://sessionserver.mojang.com/session/minecraft/profile/"];

/** A public account to try the names with. */
const TEST_PLAYER = "069a79f444e94726a5befca90e38aaf5";

/** Base64 to bytes, or null if it isn't any. */
export function fromBase64(value) {
	try {
		return typeof value === "string" && value.length > 0 && value.length <= 2048 ? Uint8Array.from(atob(value), (each) => each.charCodeAt(0)) : null;
	} catch {
		return null;
	}
}

export const toBase64 = (data) => btoa(String.fromCharCode(...data));

/** What Mojang signs for a player's key: uuid, when it expires, the key. */
export function certificate(uuid, expires, key) {
	const data = new Uint8Array(24 + key.length);
	data.set(packUuids([uuid]));
	new DataView(data.buffer).setBigInt64(16, BigInt(expires));
	data.set(key, 24);
	return data;
}

export const challenge = (host, nonce) => new TextEncoder().encode(`bananaclient-online-v1\n${host}\n${nonce}`);

const importKey = (key, hash) => crypto.subtle.importKey("spki", key, { name: "RSASSA-PKCS1-v1_5", hash }, false, ["verify"]);
const verify = (key, signature, data) => crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, signature, data);

/** Mojang's public keys. Kept for a day, in the storage too so that waking up doesn't need the internet. */
export class MojangKeys {
	keys = null;
	at = 0;
	tried = -Infinity;
	loading = null;

	/**
	 * @param read gives what `write` got last, or nothing
	 * @param builtIn the keys to start with when Mojang never answered us
	 */
	constructor(read, write, builtIn = BUILT_IN) {
		this.builtIn = builtIn;
		this.read = read;
		this.write = write;
	}

	/** True or false, or null when it can't be told because our keys may be out of date and we can't get newer ones. */
	async signed(signature, data) {
		if (!this.keys) {
			await this.use(this.read() ?? { at: 0, keys: this.builtIn });
		}
		if (this.keys.length === 0 || Date.now() - this.at > DAY) {
			await this.refresh();
		}
		if (await this.matches(signature, data)) {
			return true;
		}
		// Maybe Mojang has new keys.
		if (await this.refresh() && await this.matches(signature, data)) {
			return true;
		}
		return this.keys.length === 0 || Date.now() - this.at > DAY ? null : false;
	}

	async matches(signature, data) {
		for (const key of this.keys) {
			if (await verify(key, signature, data)) {
				return true;
			}
		}
		return false;
	}

	/** Gets new keys, but at most once a minute. True if it got some. */
	refresh() {
		if (this.loading === null) {
			if (Date.now() - this.tried < MINUTE) {
				return false;
			}
			this.tried = Date.now();
			this.loading = this.download().finally(() => this.loading = null);
		}
		return this.loading;
	}

	async download() {
		const answer = await getJson(KEYS);
		const keys = Array.isArray(answer?.playerCertificateKeys) ? answer.playerCertificateKeys.map((each) => each.publicKey) : [];
		if (keys.length === 0) {
			return false;
		}
		try {
			const saved = { at: Date.now(), keys };
			await this.use(saved);
			this.write(saved);
			return true;
		} catch {
			return false;
		}
	}

	async use(saved) {
		const keys = await Promise.all((saved?.keys ?? []).map((key) => importKey(fromBase64(key), "SHA-1")));
		this.keys = keys;
		this.at = saved?.at ?? 0;
	}
}

/** Checks a hello. Gives null if all is good, or what to tell the player. */
export async function checkHello(hello, uuid, host, nonce, mojang) {
	const [key, keySig, sig] = [hello.key, hello.keySig, hello.sig].map(fromBase64);
	if (!uuid || !key || !keySig || !sig || !Number.isSafeInteger(hello.expires)) {
		return "Your Banana Client sent something wrong. Is it up to date?";
	}
	if (hello.expires <= Date.now()) {
		return "Your Minecraft key is too old. Restart Minecraft and check your PC's clock.";
	}
	const real = await mojang.signed(keySig, certificate(uuid, hello.expires, key));
	if (real === null) {
		return "Mojang can't be reached right now. Try again later.";
	}
	try {
		if (real && await verify(await importKey(key, "SHA-256"), sig, challenge(host, nonce))) {
			return null;
		}
	} catch {
		// Not a real key.
	}
	return "Couldn't check that this is your Minecraft account.";
}

let profileKeys = null;

/**
 * The name in a profile that the player's own game got from Mojang, with Mojang's signature on it. So this server doesn't
 * have to ask Mojang, who doesn't answer servers like this one. Gives null if it isn't theirs, isn't signed or is too old.
 */
export async function signedName(uuid, profile, keys = PROFILE_KEYS) {
	const signature = fromBase64(profile?.signature);
	const value = profile?.value;
	if (!signature || typeof value !== "string" || value.length > 4096) {
		return null;
	}
	try {
		const load = () => Promise.all(keys.map((key) => importKey(fromBase64(key), "SHA-1")));
		const known = keys === PROFILE_KEYS ? await (profileKeys ??= load()) : await load();
		const right = await Promise.all(known.map((key) => verify(key, signature, new TextEncoder().encode(value))));
		const inside = JSON.parse(atob(value));
		// Not older than the name lookup, or somebody could come back with the name they had last year.
		if (!right.includes(true) || !Number.isFinite(inside.timestamp) || Math.abs(Date.now() - inside.timestamp) > 2 * DAY) {
			return null;
		}
		return withDashes(inside.profileId) === uuid ? text(inside.profileName, 25) || null : null;
	} catch {
		return null;
	}
}

const withDashes = (id) => cleanUuid(String(id).replace(/^(.{8})(.{4})(.{4})(.{4})(.{12})$/, "$1-$2-$3-$4-$5"));

/** The name Mojang has for a player, or null if Mojang can't be reached. */
export async function lookUpName(uuid) {
	for (const address of NAMES) {
		const profile = await getJson(address + uuid.replaceAll("-", ""));
		const name = text(profile?.name, 25);
		if (name && withDashes(profile.id) === uuid) {
			return name;
		}
	}
	return null;
}

let health = null;

/** What Mojang answers this server, as plain text. Asked at most once a minute, however often somebody looks. */
export function mojangHealth() {
	if (health === null || Date.now() - health.at > MINUTE) {
		const ask = async (address) => {
			try {
				const answer = await fetch(address, { signal: AbortSignal.timeout(5 * SECOND) });
				await answer.body?.cancel();
				return `${new URL(address).host}${new URL(address).pathname.replace(TEST_PLAYER, "...")} ${answer.status}`;
			} catch (error) {
				return `${new URL(address).host} ${error?.name}`;
			}
		};
		health = { at: Date.now(), text: Promise.all([KEYS, ...NAMES.map((each) => each + TEST_PLAYER)].map(ask)).then((lines) => lines.join("\n") + "\n") };
	}
	return health.text;
}

async function getJson(address) {
	try {
		const answer = await fetch(address, { signal: AbortSignal.timeout(5 * SECOND) });
		if (answer.ok) {
			return await answer.json();
		}
		await answer.body?.cancel();
	} catch {
		// Not reachable, too slow or not JSON.
	}
	return null;
}
