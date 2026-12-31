# Banana Client online

The small server that lets players with Banana Client see each other's cosmetics, be friends, talk in the Live Chat and join giveaways. It runs on [Cloudflare Workers](https://developers.cloudflare.com/workers/), and the free plan is enough. The messages are described in the mod's protocol, this folder is the server's side of it.

## Set it up (about 5 minutes, free)

1. Make an account at [cloudflare.com](https://dash.cloudflare.com/sign-up) if you have none. You don't need a credit card.
2. Click this button:

   [![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/5wdi/banana-client/tree/main/server)

3. Connect your GitHub account when it asks. Cloudflare puts a copy of this folder there.
4. At **ADMINS**, write the Minecraft names of everyone who can make giveaways, with commas between, like `Steve, Alex`. Leave everything else as it is and click the button to create and deploy.
5. When it is done, open the address you get. It looks like `https://banana-client-online.yourname.workers.dev`. It should say "Banana Client online works."
6. The address for the mod is the same, but with `wss://` at the start and `/v1` at the end: `wss://banana-client-online.yourname.workers.dev/v1`. Put it into `online.json` on the website:

   ```json
   {"server": "wss://banana-client-online.yourname.workers.dev/v1", "discord": ""}
   ```

## Change the admins later

In the [Cloudflare dashboard](https://dash.cloudflare.com): **Workers & Pages** > **banana-client-online** > **Settings** > **Variables and Secrets** > edit **ADMINS** > **Deploy**. The admins have to rejoin to see their buttons.

Also write the same names at `ADMINS` in `wrangler.jsonc`, in the copy that Cloudflare made in your GitHub. Whenever that copy changes, the names from that file are used again.

If a name changes, it stops being an admin. A uuid works too and never changes.

## Discord roles

The banana next to your name is gold for owners, purple for boosters, and so on. In the mod you get a code in the Friends tab, and you type it in our Discord with `/link`. The Discord bot then tells this server your role, and nothing else: no Discord name or id ever comes here.

The bot signs everything it says with a key that only it has. Its public half is `BOT` at the top of `src/ranks.js`. If you run your own server and bot, put your own key there.

## What is saved

| Saved | For how long |
|---|---|
| Your Minecraft uuid and name | Until you delete it |
| Your friends and friend requests | Until you or they remove them |
| Which giveaways you joined, and won | Until 3 days after the giveaway ends |
| A prize you don't know about yet | Until you come online |
| Your role from Discord, if you linked it | Until you type `/unlink` there |
| What you write in the Live Chat | 1 day, then it goes when the next person opens the chat |
| Who reported a message, and who staff muted | 1 day, and until the mute is over |

**Not saved:** your IP address, which Minecraft server you play on, what you wear and who is around you. Those last two, and your IP to limit connections, are only kept while you are connected. The server never gets your Minecraft login: the mod proves who you are with the chat key that Mojang gives every player.

To delete everything about you, the mod sends `{"t":"forget"}`. The server deletes it all, also the giveaways you host, and closes the connection. If you connect again, your uuid and name are saved again.

Two players only see each other's cosmetics if both are around each other. So nobody can use this to find out when somebody plays, except their friends.

## Limits

2000 players online at once, 4 connections per home, 200 friends, 50 open requests, the newest 500 chat messages, 10 giveaways at a time. They are all in `src/clean.js`.

Cloudflare's free plan stops at 100,000 requests a day, and 20 messages count as one. If that is ever too little, the server stops until midnight UTC and the mod just shows no cosmetics of others.

## The files

| File | What it does |
|---|---|
| `src/index.js` | The front door, and the Durable Object that sleeps while nobody talks |
| `src/room.js` | Who is online, logging in, looks |
| `src/identity.js` | Checks with Mojang's keys that a player is real |
| `src/keys.js` | Mojang's public keys, for when Mojang doesn't answer the server |
| `src/friends.js` | Friends and requests |
| `src/ranks.js` | What the Discord bot says about roles, and the codes to link |
| `src/chat.js` | The Live Chat, what can't be said there, reports and mutes |
| `src/giveaways.js` | Giveaways and picking the winners |
| `src/clean.js` | Limits, and making everything from players safe |

With [Node.js](https://nodejs.org) you can also run `npm run dev` to try it on your PC and `npm run deploy` to put it online.
