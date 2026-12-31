import { MINUTE, SECOND, cleanUuid } from "./clean.js";

/** What our Discord bot signs with. Only its public half is here, so nobody can pretend to be the bot. */
const BOT = "a11294a48e192e79e192ef33b8017936e9e244bfd40e21e629cf60ce51edf720";
const PATHS = ["/discord/link", "/discord/ranks"];
const BIGGEST = 512 * 1024;
const LATE = 5 * MINUTE;
const CODE_TIME = 10 * MINUTE;
/** Without letters and numbers that look the same. */
const LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

export const RANKS = ["MEMBER", "TESTER", "BOOSTER", "STAFF", "OWNER"];
export const isStaff = (rank) => rank === "STAFF" || rank === "OWNER";

const answer = (status, body) => new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

const fromHex = (hex) => Uint8Array.from(hex.match(/../g) ?? [], (each) => parseInt(each, 16));

/** Checks a request of the bot before anything else hears of it. Gives the message inside, or null. */
export async function fromBot(request, path, now = Date.now(), key = BOT) {
	const signature = request.headers.get("X-Signature") ?? "";
	if (!PATHS.includes(path) || request.method !== "POST" || !/^[0-9a-f]{128}$/.test(signature) || Number(request.headers.get("Content-Length") ?? 0) > BIGGEST) {
		return null;
	}
	const body = await request.text();
	if (body.length > BIGGEST) {
		return null;
	}
	try {
		const bot = await crypto.subtle.importKey("raw", fromHex(key), { name: "Ed25519" }, false, ["verify"]);
		if (!await crypto.subtle.verify("Ed25519", bot, fromHex(signature), new TextEncoder().encode(`bananaclient-discord-v1\n${path}\n${body}`))) {
			return null;
		}
		const message = JSON.parse(body);
		return Number.isSafeInteger(message?.at) && Math.abs(now - message.at) < LATE ? message : null;
	} catch {
		return null;
	}
}

/** Who is what in our Discord. Players link their account with a code from the game; the bot tells us their role, but never who they are there. */
export class Ranks {
	constructor(room) {
		this.room = room;
		room.sql("CREATE TABLE IF NOT EXISTS ranks (uuid TEXT PRIMARY KEY, rank TEXT NOT NULL) WITHOUT ROWID");
	}

	of(uuid) {
		return this.room.sql("SELECT rank FROM ranks WHERE uuid = ?", uuid)[0]?.rank ?? "";
	}

	/** Gives a player a code to type in Discord. */
	code(session) {
		// 248 is 8 times the letters, so each one is as likely as the others.
		let code = "";
		while (code.length < 8) {
			const [byte] = crypto.getRandomValues(new Uint8Array(1));
			code += byte < 248 ? LETTERS[byte % LETTERS.length] : "";
		}
		// Not only in memory, as that is gone after sleeping. Every player has one code at a time.
		this.room.sql("INSERT OR REPLACE INTO meta VALUES ('code ' || ?, ?)", session.uuid, JSON.stringify({ code, until: Date.now() + CODE_TIME }));
		this.room.send(session, { t: "link.code", code, seconds: CODE_TIME / SECOND });
	}

	take(code) {
		const now = Date.now();
		for (const { name, value } of this.room.sql("SELECT name, value FROM meta WHERE name LIKE 'code %'")) {
			const saved = JSON.parse(value);
			const right = saved.code === code && saved.until >= now;
			if (right || saved.until < now) {
				this.room.sql("DELETE FROM meta WHERE name = ?", name);
			}
			if (right) {
				return name.slice("code ".length);
			}
		}
		return null;
	}

	/** Something the bot says, which was checked already. */
	hear(path, message) {
		// Every message counts once, so one that somebody caught can't be sent again.
		const last = Number(this.room.sql("SELECT value FROM meta WHERE name = 'bot'")[0]?.value ?? 0);
		if (message.at <= last) {
			return answer(409, { error: "old" });
		}
		this.room.sql("INSERT OR REPLACE INTO meta VALUES ('bot', ?)", String(message.at));
		return path === "/discord/link" ? this.link(message) : this.replace(message);
	}

	link({ code, rank }) {
		const uuid = typeof code === "string" && RANKS.includes(rank) ? this.take(code.toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 8)) : null;
		if (!uuid) {
			return answer(404, { error: "code" });
		}
		this.set(uuid, rank);
		const session = this.room.online.get(uuid);
		if (session) {
			this.room.send(session, { t: "linked", rank });
		}
		return answer(200, { uuid, name: this.room.sql("SELECT name FROM players WHERE uuid = ?", uuid)[0]?.name ?? session?.name ?? "" });
	}

	/** The whole list. Whoever isn't on it anymore has no rank. */
	replace({ ranks }) {
		if (ranks === null || typeof ranks !== "object" || Array.isArray(ranks)) {
			return answer(400, { error: "ranks" });
		}
		const wanted = new Map(Object.entries(ranks).filter(([uuid, rank]) => cleanUuid(uuid) === uuid && RANKS.includes(rank)));
		for (const { uuid } of this.room.sql("SELECT uuid FROM ranks")) {
			if (!wanted.has(uuid)) {
				this.set(uuid, "");
			}
		}
		wanted.forEach((rank, uuid) => this.set(uuid, rank));
		return answer(200, { count: wanted.size });
	}

	set(uuid, rank) {
		if (this.of(uuid) === rank) {
			return;
		}
		if (rank) {
			this.room.sql("INSERT OR REPLACE INTO ranks VALUES (?, ?)", uuid, rank);
		} else {
			this.room.sql("DELETE FROM ranks WHERE uuid = ?", uuid);
		}
		const session = this.room.online.get(uuid);
		if (session) {
			session.rank = rank;
			this.room.tellRank(session);
		}
	}

	forget(uuid) {
		this.room.sql("DELETE FROM ranks WHERE uuid = ?", uuid);
		this.room.sql("DELETE FROM meta WHERE name = 'code ' || ?", uuid);
	}
}
