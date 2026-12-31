import { DAY, MINUTE, SECOND, cleanUuid, text } from "./clean.js";
import { isStaff } from "./ranks.js";

const LONGEST = 200;
const SHOWN = 50;
const KEEP = DAY;
/** Time between two messages, and how many fit in half a minute. */
const PAUSE = 1.2 * SECOND;
const MANY = 8;
const REPORTS = 3;
const LONGEST_MUTE = 7 * DAY;

/** Words nobody should have to read. The first ones count inside of other words too, the others are parts of fine words like "grape". */
const BAD = [/n+i+g{2,}(e+r|a|u)/, /f+a+g{2,}(o|i)t/, /r+e+t+a+r+d+(s|e|$)/, /t+r+a+n{2,}y/, /p+a?e+d+o+(ph|f)i+l/, /^(rapist|raping|raped|rape|kys|kike|spic|chink|fag|fags|faggot|coon|cunt)s?$/];
const LOOK_ALIKES = { 0: "o", 1: "i", 3: "e", 4: "a", 5: "s", 7: "t", 8: "b", "@": "a", $: "s", "!": "i", "|": "i" };
const LINK = /https?:|www\.|discord\s*\.?\s*gg|\b[a-z0-9-]{2,}\s?(\.|\(dot\)|\[dot\])\s?(com|net|org|gg|io|me|xyz|ru|co|tv|link|shop|store|app|dev|info|site|online|club|cc|to|ly|be|de|uk|us|fr|nl)\b|\d{1,3}(\.\d{1,3}){3}/i;

/** Whether a message has something in it that nobody should have to read. */
export function isBad(message) {
	const plain = message.toLowerCase().normalize("NFKD").replace(/\p{M}/gu, "").replace(/[0134578@$!|]/g, (each) => LOOK_ALIKES[each]);
	const words = plain.split(/[^a-z]+/).filter(Boolean);
	// "n i g ..." letter by letter is one word too.
	const spelled = plain.replace(/\b([a-z])[^a-z]+(?=[a-z]\b)/g, "$1").split(/[^a-z]+/).filter(Boolean);
	return [...words, ...spelled].some((word) => BAD.some((bad) => bad.test(word))) || /kill? ?(your|ur) ?self/.test(words.join(" "));
}

/** The live chat of everybody with Banana Client. Only who asked to join gets it. */
export class Chat {
	constructor(room) {
		this.room = room;
		room.sql("CREATE TABLE IF NOT EXISTS chat (id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL, name TEXT NOT NULL, rank TEXT NOT NULL, text TEXT NOT NULL, at INTEGER NOT NULL)");
		room.sql("CREATE TABLE IF NOT EXISTS reports (message INTEGER NOT NULL, uuid TEXT NOT NULL, PRIMARY KEY (message, uuid)) WITHOUT ROWID");
		room.sql("CREATE TABLE IF NOT EXISTS mutes (uuid TEXT PRIMARY KEY, until INTEGER NOT NULL) WITHOUT ROWID");
	}

	members() {
		return [...this.room.online.values()].filter((session) => session.chat);
	}

	tellAll(message) {
		this.members().forEach((session) => this.room.send(session, message));
	}

	count() {
		this.tellAll({ t: "chat.count", count: this.members().length });
	}

	async join(session) {
		if (session.chat || !await this.room.hasRealName(session)) {
			return;
		}
		session.chat = true;
		this.room.save(session);
		this.room.sql("DELETE FROM chat WHERE at < ?", Date.now() - KEEP);
		const list = this.room.sql("SELECT * FROM (SELECT id, uuid, name, rank, text, at FROM chat ORDER BY id DESC LIMIT ?) ORDER BY id", SHOWN);
		this.room.send(session, { t: "chat.log", list, until: this.mutedUntil(session.uuid) });
		this.count();
	}

	leave(session) {
		if (session.chat) {
			session.chat = false;
			if (!session.left) {
				this.room.save(session);
			}
			this.count();
		}
	}

	mutedUntil(uuid) {
		const until = this.room.sql("SELECT until FROM mutes WHERE uuid = ?", uuid)[0]?.until ?? 0;
		return until > Date.now() ? until : 0;
	}

	say(session, message) {
		const { room } = this;
		if (!session.chat) {
			return;
		}
		const now = Date.now();
		const no = (why) => room.send(session, { t: "chat.no", why });
		const said = text(message, LONGEST);
		if (!said) {
			return;
		}
		if (this.mutedUntil(session.uuid)) {
			return no(`You can't write for ${Math.ceil((this.mutedUntil(session.uuid) - now) / MINUTE)} more minutes.`);
		}
		session.said = (session.said ?? []).filter((each) => now - each.at < 30 * SECOND);
		if (session.said.length >= MANY || now - (session.said.at(-1)?.at ?? 0) < PAUSE) {
			return no("Not so fast, wait a moment.");
		}
		if (session.said.some((each) => each.text === said.toLowerCase())) {
			return no("You just said that.");
		}
		if (!isStaff(session.rank) && LINK.test(said)) {
			return no("Links aren't allowed here, so nobody gets tricked.");
		}
		if (isBad(said)) {
			return no("Please say that in a nicer way.");
		}
		session.said.push({ at: now, text: said.toLowerCase() });
		const entry = { uuid: session.uuid, name: session.name, rank: session.rank, text: said, at: now };
		const [{ id }] = room.sql("INSERT INTO chat (uuid, name, rank, text, at) VALUES (?, ?, ?, ?, ?) RETURNING id", entry.uuid, entry.name, entry.rank, entry.text, entry.at);
		if (id % 100 === 0) {
			room.sql("DELETE FROM chat WHERE id < ?", id - 10 * SHOWN);
			room.sql("DELETE FROM reports WHERE message < ?", id - 10 * SHOWN);
		}
		this.tellAll({ t: "chat", id, ...entry });
	}

	find(id) {
		return Number.isSafeInteger(id) ? this.room.sql("SELECT * FROM chat WHERE id = ?", id)[0] : undefined;
	}

	remove(id) {
		this.room.sql("DELETE FROM chat WHERE id = ?", id);
		this.room.sql("DELETE FROM reports WHERE message = ?", id);
		this.tellAll({ t: "chat.gone", id });
	}

	/** Enough reports take a message away until somebody of the staff looks at it. */
	report(session, id) {
		const message = session.chat && this.find(id);
		if (!message || message.uuid === session.uuid) {
			return;
		}
		this.room.sql("INSERT OR IGNORE INTO reports VALUES (?, ?)", id, session.uuid);
		const { count } = this.room.sql("SELECT COUNT(*) AS count FROM reports WHERE message = ?", id)[0];
		this.members().filter((other) => this.mayModerate(other)).forEach((staff) => this.room.note(staff, `${session.name} reported ${message.name}: ${message.text}`));
		this.room.note(session, "Thanks, our staff was told about it.");
		if (count >= REPORTS && !isStaff(message.rank)) {
			this.remove(id);
		}
	}

	mayModerate(session) {
		return isStaff(session.rank) || this.room.isAdmin(session);
	}

	delete(session, id) {
		if (this.mayModerate(session) && this.find(id)) {
			this.remove(id);
		}
	}

	/** Takes away what somebody wrote, and lets them only read for a while. 0 minutes lets them write again. */
	mute(session, player, minutes) {
		const uuid = cleanUuid(player);
		if (!this.mayModerate(session) || !uuid || uuid === session.uuid || !Number.isFinite(minutes)) {
			return;
		}
		if (isStaff(this.room.ranks.of(uuid)) && session.rank !== "OWNER") {
			return this.room.note(session, "You can't mute the staff.");
		}
		const time = Math.min(LONGEST_MUTE, Math.max(0, minutes * MINUTE));
		if (time > 0) {
			this.room.sql("INSERT OR REPLACE INTO mutes VALUES (?, ?)", uuid, Math.round(Date.now() + time));
			this.room.sql("SELECT id FROM chat WHERE uuid = ?", uuid).forEach(({ id }) => this.remove(id));
		} else {
			this.room.sql("DELETE FROM mutes WHERE uuid = ?", uuid);
		}
		const other = this.room.online.get(uuid);
		if (other?.chat) {
			this.room.send(other, { t: "chat.muted", until: this.mutedUntil(uuid) });
		}
		this.room.note(session, time > 0 ? "They can only read now." : "They can write again.");
	}

	/** A mute stays, or deleting everything would be the way around it. */
	forget(uuid) {
		this.room.sql("SELECT id FROM chat WHERE uuid = ?", uuid).forEach(({ id }) => this.remove(id));
		this.room.sql("DELETE FROM reports WHERE uuid = ?", uuid);
	}
}
