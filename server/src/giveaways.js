import { DAY, LIMITS, MINUTE, SECOND, bytes, text } from "./clean.js";

const KEEP = 3 * DAY;

/** A number from 0 to below `count`, each as likely as the others. */
export function random(count) {
	const limit = 2 ** 32 - 2 ** 32 % count;
	const box = new Uint32Array(1);
	do {
		crypto.getRandomValues(box);
	} while (box[0] >= limit); // The last few numbers would make the first ones more likely.
	return box[0] % count;
}

/** Takes up to `count` different ones out of the list. */
export function pick(list, count) {
	const left = [...list];
	const picked = [];
	while (picked.length < count && left.length > 0) {
		const at = random(left.length);
		picked.push(left[at]);
		left[at] = left.at(-1);
		left.pop();
	}
	return picked;
}

/** Giveaways. They end by the Durable Object's alarm, also when everybody sleeps. */
export class Giveaways {
	timer = null;

	constructor(room) {
		this.room = room;
		// `clear` is when it gets deleted, `won` the winners' uuids as JSON.
		room.sql("CREATE TABLE IF NOT EXISTS giveaways (id TEXT PRIMARY KEY, prize TEXT NOT NULL, host TEXT NOT NULL, hostName TEXT NOT NULL, ends INTEGER NOT NULL, winners INTEGER NOT NULL, entries INTEGER NOT NULL DEFAULT 0, done INTEGER NOT NULL DEFAULT 0, clear INTEGER, won TEXT NOT NULL DEFAULT '[]') WITHOUT ROWID");
		room.sql("CREATE TABLE IF NOT EXISTS entries (give TEXT NOT NULL, uuid TEXT NOT NULL, PRIMARY KEY (give, uuid)) WITHOUT ROWID");
		// Winners who don't know it yet.
		room.sql("CREATE TABLE IF NOT EXISTS wins (uuid TEXT NOT NULL, give TEXT NOT NULL, prize TEXT NOT NULL, PRIMARY KEY (uuid, give)) WITHOUT ROWID");
	}

	running(id) {
		return typeof id === "string" ? this.room.sql("SELECT * FROM giveaways WHERE id = ? AND done = 0", id)[0] : undefined;
	}

	// ---- Telling players

	/** The list without `joined`, which is different for everybody. Running ones first, and not more than fits in a message. */
	list() {
		const rows = this.room.sql("SELECT * FROM giveaways");
		rows.sort((a, b) => a.done - b.done || (a.done ? b.ends - a.ends : a.ends - b.ends));
		const list = rows.slice(0, LIMITS.giveawaysShown).map((row) => ({
			id: row.id, prize: row.prize, host: row.hostName, ends: row.ends, winners: row.winners, entries: row.entries, joined: false, done: row.done === 1,
			won: JSON.parse(row.won).map((uuid) => this.room.sql("SELECT name FROM players WHERE uuid = ?", uuid)[0]?.name).filter(Boolean),
		}));
		while (list.at(-1)?.done && bytes(JSON.stringify(list)) > LIMITS.message - 200) {
			list.pop();
		}
		return list;
	}

	tell(session, list = this.list()) {
		session.joined ??= new Set(list.length === 0 ? [] : this.room.sql(
			`SELECT give FROM entries WHERE uuid = ? AND give IN (${list.map(() => "?")})`, session.uuid, ...list.map((each) => each.id)).map((row) => row.give));
		this.room.send(session, { t: "giveaways", list: list.map((each) => ({ ...each, joined: session.joined.has(each.id) })) });
	}

	tellAll() {
		clearTimeout(this.timer);
		this.timer = null;
		const list = this.list();
		for (const session of this.room.online.values()) {
			this.tell(session, list);
		}
	}

	/** Tells everybody soon, so that a hundred players joining at once don't mean a hundred lists for everybody. */
	tellAllSoon() {
		this.timer ??= setTimeout(() => this.tellAll(), 3 * SECOND);
	}

	/** Tells a player what they won while they were away. */
	tellWins(session) {
		for (const { give, prize } of this.room.sql("SELECT give, prize FROM wins WHERE uuid = ?", session.uuid)) {
			if (this.room.send(session, { t: "give.won", id: give, prize })) {
				this.room.sql("DELETE FROM wins WHERE uuid = ? AND give = ?", session.uuid, give);
			}
		}
	}

	// ---- What players do

	async join(session, id) {
		if (!await this.room.hasRealName(session)) {
			return;
		}
		const giveaway = this.running(id);
		if (!giveaway || giveaway.ends <= Date.now()) {
			return this.room.note(session, "This giveaway is over.");
		}
		if (giveaway.host === session.uuid) {
			return this.room.note(session, "You can't win your own giveaway.");
		}
		this.change(session, id, "INSERT OR IGNORE INTO entries VALUES (?, ?) RETURNING give", 1);
	}

	quit(session, id) {
		if (this.running(id)) {
			this.change(session, id, "DELETE FROM entries WHERE give = ? AND uuid = ? RETURNING give", -1);
		}
	}

	change(session, id, query, by) {
		if (this.room.sql(query, id, session.uuid).length > 0) {
			this.room.sql("UPDATE giveaways SET entries = entries + ? WHERE id = ?", by, id);
			session.joined?.[by > 0 ? "add" : "delete"](id);
			this.tellAllSoon();
		}
		this.tell(session);
	}

	// ---- What admins do

	async start(session, message) {
		const { room } = this;
		const prize = text(message.prize, 81);
		const { minutes, winners } = message;
		if (!prize || [...prize].length > 80) {
			return room.note(session, "The prize needs 1 to 80 letters.");
		}
		if (!Number.isInteger(minutes) || minutes < 1 || minutes > 30 * DAY / MINUTE) {
			return room.note(session, "A giveaway can take 1 minute to 30 days.");
		}
		if (!Number.isInteger(winners) || winners < 1 || winners > 20) {
			return room.note(session, "A giveaway can have 1 to 20 winners.");
		}
		if (room.sql("SELECT COUNT(*) AS count FROM giveaways WHERE done = 0")[0].count >= LIMITS.giveaways) {
			return room.note(session, `There can only be ${LIMITS.giveaways} giveaways at a time.`);
		}
		room.sql("INSERT INTO giveaways (id, prize, host, hostName, ends, winners) VALUES (?, ?, ?, ?, ?, ?)",
			crypto.randomUUID().slice(0, 13), prize, session.uuid, session.name, Date.now() + minutes * MINUTE, winners);
		this.tellAll();
		await this.schedule();
	}

	async end(session, id) {
		const giveaway = this.running(id);
		if (!giveaway) {
			return this.room.note(session, "This giveaway is over.");
		}
		this.draw(giveaway);
		this.tellAll();
		await this.schedule();
	}

	async cancel(session, id) {
		if (!this.running(id)) {
			return this.room.note(session, "This giveaway is over.");
		}
		this.delete(id);
		this.tellAll();
		await this.schedule();
	}

	// ---- The end

	draw({ id, host, prize, winners }) {
		const { room } = this;
		const players = room.sql("SELECT uuid FROM entries WHERE give = ? AND uuid <> ?", id, host).map((row) => row.uuid);
		const won = pick(players, winners);
		const now = Date.now();
		room.sql("UPDATE giveaways SET done = 1, ends = ?, clear = ?, won = ? WHERE id = ?", now, now + KEEP, JSON.stringify(won), id);
		for (const uuid of won) {
			room.sql("INSERT INTO wins VALUES (?, ?, ?)", uuid, id, prize);
			if (room.online.has(uuid)) {
				this.tellWins(room.online.get(uuid));
			}
		}
	}

	delete(id) {
		this.room.sql("DELETE FROM entries WHERE give = ?", id);
		this.room.sql("DELETE FROM giveaways WHERE id = ?", id);
	}

	async alarm() {
		const now = Date.now();
		const due = this.room.sql("SELECT * FROM giveaways WHERE done = 0 AND ends <= ?", now);
		const old = this.room.sql("SELECT id FROM giveaways WHERE done = 1 AND clear <= ?", now);
		due.forEach((giveaway) => this.draw(giveaway));
		old.forEach(({ id }) => this.delete(id));
		if (due.length + old.length > 0) {
			this.tellAll();
		}
		await this.schedule();
	}

	/** Sets the alarm to the next thing to do. Every change costs a write, so only if it isn't right already. */
	async schedule() {
		const { storage } = this.room.state;
		const next = this.room.sql("SELECT MIN(CASE done WHEN 0 THEN ends ELSE clear END) AS next FROM giveaways")[0].next;
		const set = await storage.getAlarm();
		if (next === null) {
			if (set !== null) {
				await storage.deleteAlarm();
			}
		} else if (next !== set) {
			await storage.setAlarm(next);
		}
	}

	/** Deletes a player from all giveaways, and the ones they host. */
	forget(uuid) {
		const { room } = this;
		room.sql("SELECT id FROM giveaways WHERE host = ?", uuid).forEach(({ id }) => this.delete(id));
		for (const { id, won, done } of room.sql("SELECT id, won, done FROM giveaways")) {
			const joined = room.sql("DELETE FROM entries WHERE give = ? AND uuid = ? RETURNING give", id, uuid).length > 0;
			if (joined && !done) {
				room.sql("UPDATE giveaways SET entries = entries - 1 WHERE id = ?", id);
			}
			if (won.includes(uuid)) {
				room.sql("UPDATE giveaways SET won = ? WHERE id = ?", JSON.stringify(JSON.parse(won).filter((each) => each !== uuid)), id);
			}
		}
		room.sql("DELETE FROM wins WHERE uuid = ?", uuid);
	}
}
