import { DurableObject } from "cloudflare:workers";
import { mojangHealth } from "./identity.js";
import { fromBot } from "./ranks.js";
import { Room } from "./room.js";

/** The front door. Everybody gets sent to the one and only room. */
export default {
	async fetch(request, env) {
		const path = new URL(request.url).pathname;
		if (path === "/v1" && request.method === "GET" && request.headers.get("Upgrade")?.toLowerCase() === "websocket") {
			return env.ONLINE.get(env.ONLINE.idFromName("main")).fetch(request);
		}
		if (path === "/health" && request.method === "GET") {
			return new Response(await mojangHealth());
		}
		if (path.startsWith("/discord/")) {
			// Only our own bot gets past here, so nobody else can keep the room awake.
			const message = await fromBot(request, path);
			return message ? env.ONLINE.get(env.ONLINE.idFromName("main")).fetch(new Request(request.url, { method: "POST", body: JSON.stringify(message) })) : new Response("No.\n", { status: 403 });
		}
		return path === "/" ? new Response("Banana Client online works.\n") : new Response("Nothing here.\n", { status: 404 });
	},
};

/**
 * The room as a Durable Object. It sleeps (hibernates) while nobody says anything, which costs nothing: the connections
 * stay open, but the memory is gone afterwards. So this never uses long timers, and Room can rebuild itself.
 */
export class Online extends DurableObject {
	constructor(state, env) {
		super(state, env);
		// Answered by Cloudflare without waking us up.
		state.setWebSocketAutoResponse(new WebSocketRequestResponsePair("ping", "pong"));
		this.room = new Room(state, env);
	}

	fetch(request) {
		const path = new URL(request.url).pathname;
		return path === "/v1" ? this.room.connect(request) : request.json().then((message) => this.room.ranks.hear(path, message));
	}

	webSocketMessage(socket, message) {
		return this.room.message(socket, message);
	}

	webSocketClose(socket) {
		this.room.closed(socket);
	}

	webSocketError(socket) {
		this.room.closed(socket);
	}

	alarm() {
		return this.room.giveaways.alarm();
	}
}
