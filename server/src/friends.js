import { LIMITS, MINUTE, text } from "./clean.js";

/**
 * Friends and requests. Every pair is in the table twice, once for each of them (`me`), so everything about a player is in
 * one place. `kind` is "friend", "out" (I asked them) or "in" (they asked me).
 */
export class Friends {
	constructor(room) {
		this.room = room;
		room.sql("CREATE TABLE IF NOT EXISTS links (me TEXT NOT NULL, other TEXT NOT NULL, kind TEXT NOT NULL, PRIMARY KEY (me, other)) WITHOUT ROWID");
	}

	kind(me, other) {
		return this.room.sql("SELECT kind FROM links WHERE me = ? AND other = ?", me, other)[0]?.kind;
	}

	count(me, kind) {
		return this.room.sql("SELECT COUNT(*) AS count FROM links WHERE me = ? AND kind = ?", me, kind)[0].count;
	}

	link(me, other, mine, theirs) {
		this.room.sql("INSERT OR REPLACE INTO links VALUES (?1, ?2, ?3), (?2, ?1, ?4)", me, other, mine, theirs);
	}

	/** Sends a player their whole list, if they are online. */
	tell(session) {
		if (!session) {
			return;
		}
		const lists = { friend: [], in: [], out: [] };
		for (const { uuid, kind, name } of this.room.sql("SELECT other AS uuid, kind, COALESCE(name, '?') AS name FROM links LEFT JOIN players ON players.uuid = links.other WHERE me = ? ORDER BY lower", session.uuid)) {
			lists[kind].push(kind === "friend" ? { uuid, name, online: this.room.online.has(uuid) } : { uuid, name });
		}
		this.room.send(session, { t: "friends", friends: lists.friend, incoming: lists.in, outgoing: lists.out });
	}

	/** Tells friends that somebody came or left. */
	tellFriends({ uuid, name }, type) {
		for (const { other } of this.room.sql("SELECT other FROM links WHERE me = ? AND kind = 'friend'", uuid)) {
			const friend = this.room.online.get(other);
			if (friend) {
				this.room.send(friend, { t: type, uuid, name });
			}
		}
	}

	async ask(session, wanted) {
		const { room } = this;
		const now = Date.now();
		session.adds = session.adds.filter((at) => now - at < MINUTE);
		if (session.adds.push(now) > LIMITS.friendAdds) {
			session.adds.pop();
			return room.note(session, "That's a lot of friends! Wait a minute.");
		}
		if (!await room.hasRealName(session)) {
			return;
		}
		const other = room.sql("SELECT uuid, name FROM players WHERE lower = ? AND confirmed = 1", text(wanted, 25).toLowerCase())[0];
		if (!other) {
			return room.note(session, "No player with that name has used Banana Client online yet.");
		}
		if (other.uuid === session.uuid) {
			return room.note(session, "That's you!");
		}
		switch (this.kind(session.uuid, other.uuid)) {
			case "friend": return room.note(session, `You and ${other.name} are friends already.`);
			case "out": return room.note(session, `You asked ${other.name} already.`);
			case "in": return this.accept(session, other.uuid);
		}
		if (this.count(session.uuid, "friend") >= LIMITS.friends) {
			return room.note(session, "Your friends list is full.");
		}
		if (this.count(session.uuid, "out") >= LIMITS.requests) {
			return room.note(session, "You have too many open requests. Take some back first.");
		}
		if (this.count(other.uuid, "in") >= LIMITS.requests) {
			return room.note(session, `${other.name} has too many open requests.`);
		}
		this.link(session.uuid, other.uuid, "out", "in");
		room.note(session, `You asked ${other.name} to be friends.`);
		this.tellBoth(session, other.uuid);
	}

	accept(session, other) {
		const { room } = this;
		if (!other || this.kind(session.uuid, other) !== "in") {
			return;
		}
		if (this.count(session.uuid, "friend") >= LIMITS.friends) {
			return room.note(session, "Your friends list is full.");
		}
		if (this.count(other, "friend") >= LIMITS.friends) {
			return room.note(session, "Their friends list is full.");
		}
		this.link(session.uuid, other, "friend", "friend");
		this.tellBoth(session, other);
	}

	/** Ends a friendship or a request, if it is one of these kinds. */
	remove(session, other, kinds) {
		if (other && kinds.includes(this.kind(session.uuid, other))) {
			this.room.sql("DELETE FROM links WHERE (me = ?1 AND other = ?2) OR (me = ?2 AND other = ?1)", session.uuid, other);
			this.tellBoth(session, other);
		}
	}

	tellBoth(session, other) {
		this.tell(session);
		this.tell(this.room.online.get(other));
	}

	/** Deletes a player from everybody's lists and gives back who was on theirs. */
	forget(uuid) {
		const others = this.room.sql("SELECT other FROM links WHERE me = ?", uuid).map((row) => row.other);
		for (const other of others) {
			this.room.sql("DELETE FROM links WHERE me = ? AND other = ?", other, uuid);
		}
		this.room.sql("DELETE FROM links WHERE me = ?", uuid);
		return others;
	}
}
