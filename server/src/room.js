import { DAY, LIMITS, MINUTE, SECOND, bytes, cleanLooks, cleanUuid, ipGroup, packUuids, text, unpackUuids } from "./clean.js";
import { Chat } from "./chat.js";
import { Friends } from "./friends.js";
import { Giveaways } from "./giveaways.js";
import { MojangKeys, checkHello, lookUpName, signedName, toBase64 } from "./identity.js";
import { Ranks, isStaff } from "./ranks.js";

/**
 * Players only see each other's looks if both have the other one on their watch list. In the game that is always so, as
 * you are near each other. Without it, anyone could watch any player to find out when they play and where their cat sits.
 */
const BOTH_WATCH = true;

const OPEN = 1;

/** Everybody who is online: logging in, looks, and who gets to do what. */
export class Room {
	/** Socket -> session. This and everything in it is only in memory, see save(). */
	sessions = new Map();
	/** Uuid -> session, only those who proved who they are. */
	online = new Map();
	/** Uuid -> the sessions that watch this player. */
	watchers = new Map();
	swept = 0;

	constructor(state, env) {
		this.state = state;
		this.admins = new Set(String(env.ADMINS ?? "").toLowerCase().split(",").map((each) => each.trim()).filter(Boolean)
			.map((each) => each.replace(/^(.{8})-?(.{4})-?(.{4})-?(.{4})-?([0-9a-f]{12})$/, "$1-$2-$3-$4-$5")));
		this.sql("CREATE TABLE IF NOT EXISTS players (uuid TEXT PRIMARY KEY, name TEXT NOT NULL, lower TEXT NOT NULL, confirmed INTEGER NOT NULL, checked INTEGER NOT NULL) WITHOUT ROWID");
		this.sql("CREATE INDEX IF NOT EXISTS players_lower ON players (lower)");
		this.sql("CREATE TABLE IF NOT EXISTS meta (name TEXT PRIMARY KEY, value TEXT NOT NULL) WITHOUT ROWID");
		this.friends = new Friends(this);
		this.giveaways = new Giveaways(this);
		this.ranks = new Ranks(this);
		this.chat = new Chat(this);
		this.mojang = new MojangKeys(
			() => JSON.parse(this.sql("SELECT value FROM meta WHERE name = 'keys'")[0]?.value ?? "null"),
			(keys) => this.sql("INSERT OR REPLACE INTO meta VALUES ('keys', ?)", JSON.stringify(keys)));
		// After sleeping the sockets are still there, but we forgot who they are.
		for (const socket of state.getWebSockets()) {
			if (socket.readyState === OPEN) {
				this.session(socket);
			}
		}
	}

	sql(query, ...values) {
		return this.state.storage.sql.exec(query, ...values).toArray();
	}

	// ---- Connections

	connect(request) {
		this.sweep();
		const tag = `ip:${ipGroup(request.headers.get("CF-Connecting-IP") ?? "")}`;
		if (this.sessions.size >= LIMITS.sockets) {
			return new Response("Full, try again later.\n", { status: 503 });
		}
		if (this.state.getWebSockets(tag).filter((socket) => socket.readyState === OPEN).length >= LIMITS.socketsPerIp) {
			return new Response("Too many connections from you.\n", { status: 429 });
		}
		const [client, socket] = Object.values(new WebSocketPair());
		this.state.acceptWebSocket(socket, [tag]);
		const nonce = toBase64(crypto.getRandomValues(new Uint8Array(32)));
		const session = this.add(socket, { host: new URL(request.url).hostname.toLowerCase(), nonce, born: Date.now() });
		this.save(session);
		this.send(session, { t: "nonce", nonce });
		return new Response(null, { status: 101, webSocket: client });
	}

	/** Who a socket belongs to, from memory or from its attachment. Undefined if it was closed by us. */
	session(socket) {
		const saved = this.sessions.has(socket) ? null : socket.deserializeAttachment();
		return saved ? this.add(socket, saved) : this.sessions.get(socket);
	}

	add(socket, { watch, ...saved }) {
		const session = { looks: null, rank: "", chat: false, budget: LIMITS.newWatches, budgetAt: 0, ...saved, socket, watch: new Set(), seen: 0, windowStart: 0, messages: 0, adds: [], joined: null };
		this.sessions.set(socket, session);
		if (session.uuid) {
			this.online.set(session.uuid, session);
		}
		for (const uuid of unpackUuids(watch ?? [])) {
			this.addWatch(session, uuid);
		}
		return session;
	}

	/** Keeps what we need after sleeping with the socket (16 KB at most, this is up to 5). It is never written to the database. */
	save({ socket, host, nonce, born, uuid, name, confirmed, rank, chat, looks, budget, budgetAt, watch }) {
		const small = { host, nonce, born, uuid, name, confirmed, rank, chat, budget, budgetAt };
		try {
			socket.serializeAttachment({ ...small, looks, watch: packUuids(watch) });
		} catch {
			// Too big after all: better forget the looks than who it is.
			socket.serializeAttachment(small);
		}
	}

	send(session, message) {
		try {
			session.socket.send(JSON.stringify(message));
			return true;
		} catch {
			return false; // Just closed.
		}
	}

	note(session, note) {
		this.send(session, { t: "note", text: note });
	}

	/** Says why, and closes. */
	refuse(session, why) {
		this.send(session, { t: "no", why });
		this.leave(session, 4000, "no");
	}

	closed(socket) {
		const session = this.session(socket);
		if (session) {
			this.leave(session, 1000, "bye");
		}
	}

	/** @param replaced true when the same player just came again, so friends don't need to know */
	leave(session, code, reason, replaced = false) {
		const { socket, uuid } = session;
		this.sessions.delete(socket);
		session.left = true;
		try {
			socket.serializeAttachment(null);
			socket.close(code, reason);
		} catch {
			// Closed already.
		}
		if (uuid && this.online.get(uuid) === session) {
			for (const other of this.watchers.get(uuid) ?? []) {
				if (session.looks && this.sees(other, session)) {
					this.send(other, { t: "gone", uuid });
				}
			}
			this.online.delete(uuid);
			if (!replaced) {
				this.friends.tellFriends(session, "friend.off");
			}
		}
		for (const other of session.watch) {
			this.removeWatch(session, other);
		}
		this.chat.leave(session);
	}

	/** Closes connections that never said hello or went silent. Without a timer, as that would keep us awake. */
	sweep() {
		const now = Date.now();
		this.swept = now;
		for (const session of [...this.sessions.values()]) {
			const pinged = this.state.getWebSocketAutoResponseTimestamp(session.socket)?.getTime() ?? 0;
			if (now - session.born > LIMITS.hello && !session.uuid && !session.busy) {
				this.refuse(session, "That took too long.");
			} else if (now - Math.max(session.born, session.seen, pinged) > LIMITS.silence) {
				this.leave(session, 1001, "silent");
			}
		}
	}

	// ---- Messages

	async message(socket, data) {
		const session = this.session(socket);
		if (!session) {
			return;
		}
		if (typeof data !== "string" || data.length > LIMITS.message || bytes(data) > LIMITS.message) {
			return this.leave(session, 1009, "too big");
		}
		if (!this.inTime(session)) {
			return;
		}
		if (Date.now() - this.swept > MINUTE) {
			this.sweep();
		}
		try {
			const message = JSON.parse(data);
			if (message !== null && typeof message === "object" && !session.left) {
				await this.handle(session, message);
			}
		} catch (error) {
			if (!(error instanceof SyntaxError)) {
				console.error(error);
				this.note(session, "Something went wrong on the Banana Client server.");
			}
		}
	}

	/** Whether this player isn't sending too much. */
	inTime(session) {
		const now = Date.now();
		session.seen = now;
		if (now - session.windowStart > LIMITS.window) {
			session.windowStart = now;
			session.messages = 0;
		}
		session.messages++;
		if (session.messages > LIMITS.kick) {
			this.leave(session, 1008, "too many messages");
		} else if (session.messages === LIMITS.warn + 1) {
			this.note(session, "Slow down a bit!");
		}
		return session.messages <= LIMITS.warn;
	}

	handle(session, message) {
		if (message.t === "hello") {
			return this.hello(session, message);
		}
		if (!session.uuid) {
			return;
		}
		switch (message.t) {
			case "looks": return this.wear(session, message.looks);
			case "watch": return this.watch(session, message.uuids);
			case "forget": return this.forget(session);
			case "friend.add": return this.friends.ask(session, message.name);
			case "friend.accept": return this.friends.accept(session, cleanUuid(message.uuid));
			case "friend.decline": return this.friends.remove(session, cleanUuid(message.uuid), ["in"]);
			case "friend.remove": return this.friends.remove(session, cleanUuid(message.uuid), ["friend", "out"]);
			case "link.code": return this.ranks.code(session);
			case "chat.join": return this.chat.join(session);
			case "chat.leave": return this.chat.leave(session);
			case "chat.say": return this.chat.say(session, message.text);
			case "chat.report": return this.chat.report(session, message.id);
			case "chat.delete": return this.chat.delete(session, message.id);
			case "chat.mute": return this.chat.mute(session, message.uuid, message.minutes);
			case "give.join": return this.giveaways.join(session, message.id);
			case "give.leave": return this.giveaways.quit(session, message.id);
			case "give.new": return this.isAdmin(session) && this.giveaways.start(session, message);
			case "give.end": return this.isAdmin(session) && this.giveaways.end(session, message.id);
			case "give.cancel": return this.isAdmin(session) && this.giveaways.cancel(session, message.id);
		}
	}

	// ---- Who is who

	async hello(session, message) {
		if (session.uuid || session.busy) {
			return;
		}
		// Every nonce works once, so an answer somebody recorded is worth nothing.
		const nonce = session.nonce;
		session.nonce = null;
		session.busy = true;
		this.save(session);
		if (!nonce || Date.now() - session.born > LIMITS.hello) {
			return this.refuse(session, "That took too long.");
		}
		const uuid = cleanUuid(message.uuid);
		const wrong = await checkHello(message, uuid, session.host, nonce, this.mojang);
		if (wrong) {
			return session.left || this.refuse(session, wrong);
		}
		const { name, confirmed } = await this.findName(uuid, text(message.name, 16) || "Player", await signedName(uuid, message.profile, this.profileKeys));
		if (session.left) {
			return;
		}
		const before = this.online.get(uuid);
		if (before) {
			this.send(before, { t: "no", why: "You joined from somewhere else." });
			this.leave(before, 4000, "no", true);
		}
		Object.assign(session, { uuid, name, confirmed, rank: this.ranks.of(uuid), born: Date.now(), busy: false });
		this.online.set(uuid, session);
		this.save(session);
		this.tellRank(session, "welcome");
		this.friends.tell(session);
		this.giveaways.tell(session);
		this.giveaways.tellWins(session);
		if (!before) {
			this.friends.tellFriends(session, "friend.on");
		}
	}

	/** Tells a player what they are, and everybody around them. */
	tellRank(session, type = "rank") {
		this.send(session, { t: type, admin: this.isAdmin(session), staff: this.chat.mayModerate(session), rank: session.rank });
		this.save(session);
		for (const watcher of this.watchers.get(session.uuid) ?? []) {
			this.show(session, watcher);
		}
	}

	/** The name from Mojang, best the one that is signed. If Mojang can't be reached the last one it told us, or else what the client claims, but not confirmed. */
	async findName(uuid, claimed, signed = null) {
		const known = this.sql("SELECT * FROM players WHERE uuid = ?", uuid)[0];
		// Mojang doesn't like many questions, so the same name is only looked up once a day. Admins always are.
		if (!signed && known?.confirmed && known.name === claimed && Date.now() - known.checked < DAY && !this.admins.has(claimed.toLowerCase())) {
			return { name: known.name, confirmed: true };
		}
		const name = signed ?? await lookUpName(uuid);
		if (name && known?.confirmed && known.name === name && Date.now() - known.checked < DAY) {
			return { name, confirmed: true };
		}
		if (name) {
			// Names move on: whoever had this one before doesn't have it now.
			this.sql("UPDATE players SET confirmed = 0 WHERE lower = ? AND uuid <> ? AND confirmed = 1", name.toLowerCase(), uuid);
			this.sql("INSERT INTO players VALUES (?1, ?2, ?3, 1, ?4) ON CONFLICT (uuid) DO UPDATE SET name = ?2, lower = ?3, confirmed = 1, checked = ?4",
				uuid, name, name.toLowerCase(), Date.now());
			return { name, confirmed: true };
		}
		return known?.confirmed ? { name: known.name, confirmed: true } : { name: claimed, confirmed: false };
	}

	/** For things where others see your name: it has to be confirmed. Asks Mojang again if it isn't. */
	async hasRealName(session) {
		if (!session.confirmed && Date.now() - (session.asked ?? 0) > 30 * SECOND) {
			session.asked = Date.now();
			Object.assign(session, await this.findName(session.uuid, session.name));
			if (!session.left) {
				this.save(session);
			}
		}
		if (!session.confirmed) {
			this.note(session, "Mojang can't be reached to check your name. Try again in a minute.");
		}
		return session.confirmed && !session.left;
	}

	isAdmin({ uuid, name, confirmed, rank }) {
		return rank === "OWNER" || this.admins.has(uuid) || (confirmed && this.admins.has(name.toLowerCase()));
	}

	/** Deletes everything we know about a player. */
	forget(session) {
		const { uuid } = session;
		this.giveaways.forget(uuid);
		this.chat.forget(uuid);
		this.ranks.forget(uuid);
		const friends = this.friends.forget(uuid);
		this.sql("DELETE FROM players WHERE uuid = ?", uuid);
		this.send(session, { t: "no", why: "Everything about you is deleted." });
		this.leave(session, 4000, "no", true);
		for (const friend of friends) {
			this.friends.tell(this.online.get(friend));
		}
		this.giveaways.tellAll();
	}

	// ---- Looks

	sees(watcher, player) {
		return watcher.watch.has(player.uuid) && (!BOTH_WATCH || player.watch.has(watcher.uuid));
	}

	show(player, watcher) {
		if (player.looks && this.sees(watcher, player)) {
			this.send(watcher, { t: "looks", uuid: player.uuid, looks: this.allowed(player) });
		}
	}

	/** What others see of a player: some things are only for some ranks. */
	allowed({ looks, rank }) {
		const cape = looks.cape === "GOLD" && !isStaff(rank) || looks.cape === "BOOSTER" && !isStaff(rank) && rank !== "BOOSTER" ? "MEMBER" : looks.cape;
		return { ...looks, cape, emote: rank === "OWNER" ? looks.emote : "", rank };
	}

	wear(session, from) {
		const looks = cleanLooks(from);
		if (!looks || JSON.stringify(looks) === JSON.stringify(session.looks)) {
			return;
		}
		session.looks = looks;
		this.save(session);
		for (const watcher of this.watchers.get(session.uuid) ?? []) {
			this.show(session, watcher);
		}
	}

	watch(session, uuids) {
		if (!Array.isArray(uuids)) {
			return;
		}
		const wanted = new Set(uuids.slice(0, LIMITS.watch).map(cleanUuid).filter((uuid) => uuid && uuid !== session.uuid));
		for (const uuid of [...session.watch].filter((uuid) => !wanted.has(uuid))) {
			const other = this.online.get(uuid);
			if (BOTH_WATCH && other && session.looks && this.sees(other, session)) {
				this.send(other, { t: "gone", uuid: session.uuid });
			}
			this.removeWatch(session, uuid);
		}
		const now = Date.now();
		session.budget = Math.min(LIMITS.newWatches, session.budget + (now - session.budgetAt) / SECOND * LIMITS.newWatchesPerSecond);
		session.budgetAt = now;
		for (const uuid of [...wanted].filter((uuid) => !session.watch.has(uuid)).slice(0, Math.floor(session.budget))) {
			session.budget--;
			this.addWatch(session, uuid);
			const other = this.online.get(uuid);
			if (other) {
				this.show(other, session);
				if (BOTH_WATCH) {
					this.show(session, other);
				}
			}
		}
		this.save(session);
	}

	addWatch(session, uuid) {
		session.watch.add(uuid);
		this.watchers.set(uuid, (this.watchers.get(uuid) ?? new Set()).add(session));
	}

	removeWatch(session, uuid) {
		session.watch.delete(uuid);
		const watchers = this.watchers.get(uuid);
		watchers?.delete(session);
		if (watchers?.size === 0) {
			this.watchers.delete(uuid);
		}
	}
}
