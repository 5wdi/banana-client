// The file check and the download picker.
{
  const VERSION = "2.2.1", FILES = document.documentElement.dataset.files, DISCORD = "https://discord.gg/bananaclient";
  // Update these when a new version comes out: SHA-256 of each file.
  const NOW = [["1.21.10", "0e74722db448414fc0bb6980fc6d7f9e5305acb42b93f53f36784c89faeb4194", 1010758], ["1.21.11", "54e9f414c9c00c8e86feefdd084ab82001cd86bd2e23c5ed9ea1613acba57e26", 1093950], ["26.2", "2196d68fbb07ef3f1885444e32274139ee20fa84b66d28a3f309c866f379147b", 1081513], ["26.3", "26d503c391ee6be987fd73b289f67da4c7515437e01fefb012ddbcd6ace5b6cb", 1120447]];
  const OLD = {
    "ea6449ae6ac18d4035ab526d5d434fbe657b3d66c3ff84bb3244a767d9537c5e": "2.2.0 for 1.21.10, just the menu", "c424faece34433b24e94a0b0a576aa80f8f0d753f1a7c737331fee4d1b466f1c": "2.2.0 for 1.21.11, just the menu", "d3585f015fc6b30afd6e9bfe75dd3134e551d6360df8413ffc8a70d30f82bbdf": "2.2.0 for 26.2, just the menu", "6300c459e71ae910ad7ba89559a0a97560eb4c8789e8d1b25f7a8b42c4b18054": "2.2.0 for 26.3, just the menu",
    "3fff24c8bd54ee3f5ea402a5668cc8991d3b2b67957df724f8048461dcd6e73c": "2.1.3 for 1.21.10, just the menu", "a6f2ef9ae38a03543aba1ccb8e0b2824bff5b8fa3733df11c22d7e4c7a278101": "2.1.3 for 1.21.11, just the menu", "c76fe5e108a36fa8933a415f026ea38aa506a475fe322cd58c5ec1456c59faa4": "2.1.3 for 26.2, just the menu", "4dd558b2e084d543df3c5c1152ed04a3c84709906e71ddf6e3a2fb7e5cc69feb": "2.1.3 for 26.3, just the menu",
    "2cff1718b4f89b6098f87f85f998d8196f40f79d06f6dc379976eace96896508": "2.1.2 for 1.21.10, just the menu", "6e87ad49d4fb3803654a9c9a097d5067c8201239e69b911dc402d9f977b2c133": "2.1.2 for 1.21.11, just the menu", "569c76f3d9cbae045bf33dfc3b56989948d74b754bae9507ed5596ac14f04f79": "2.1.2 for 26.2, just the menu", "d4b83cc9f8d12775d488d1733d03ae2f73b462a715422bbf4a4633c35cd47d97": "2.1.2 for 26.3, just the menu",
    "52ace3a242cd50d63af576755ef4d8956d0bfaf6e2fc5f9402d65413030ac0e3": "2.1.1 for 1.21.10, just the menu", "42ced8f70300c47ef590c87c00f01ae954ca14ab8950d9fd9058937c9d4d4ccc": "2.1.1 for 1.21.11, just the menu", "7463d49706db924209a8912862eb298a3c0b500ad3e8d26f247718a6dacaa70c": "2.1.1 for 26.2, just the menu", "5b8a4fb9107bcd6c86e2f78c15be0a359fa86b7d383d6b6c104e0d17f56ef990": "2.1.1 for 26.3, just the menu",
    "49b56eb88d408834a21f7b305718438a9418aeb2fb6f572b56bd283419641bfa": "2.1.0 for 1.21.10, just the menu", "b2a22c3aa5b91c5efefdfbcc9f148379d27bc6fb9415aeebe423ab7898666a8e": "2.1.0 for 1.21.11, just the menu", "c07b05818cae60cf368e1de93490aa631b2989660784d2c05dcd3824d45151e9": "2.1.0 for 26.2, just the menu", "3fd0c45e83523a711fc5e4e336f3d22dd7fb4496792379e18efb01a7f13b7eff": "2.1.0 for 26.3, just the menu",
    "c501c310c7afbdb885f7b3965afb887cf66e1c0854a1df2a53e9570b820f889f": "2.0.0 for 1.21.10, just the menu", "1fb6c797107df72f1ba2f0505bd2fd38808093b83664540f841378a64e74d39a": "2.0.0 for 1.21.11, just the menu", "9a2066c2f31f5bb5fadb81bd8bd97f72f3a5f2e9f5db6f5dcbfc2993494f518c": "2.0.0 for 26.2, just the menu", "16860a42cbf58681a3343f3eb828d024dc123951a200c16d0c2402e3d4856cfd": "2.0.0 for 26.3, just the menu",
    "9f324efec60818c4001fcdb8781453c6640cb22933aa6d4de2c2a9cb93179102": "1.11.0 for 1.21.11, just the menu", "be43cff97d1ef3fc663b43d503e4344ad49ef295d13d76edacbe17acc3048c35": "1.11.0 for 26.3, just the menu",
    "2d2df92db8285707d9f57c6034eaaa719bad02d19aeea8fbd48d4f37576968cc": "1.10.0 for 1.21.11", "2ef58834059e70ed85524495dacbd231f7ee78cbc04c18aaf4cd25191e503c8c": "1.10.0 for 26.3", "bb7218dbaa5de97929d4b4bb67223f73b465592d1d8539d1e6a06438fe7b3f41": "1.10.0 for 1.21.11, just the menu", "b4b9cd8a3fa27aa7b65a222fb39cfcd472b864df230fe6a952b71ef1bdfb6fd3": "1.10.0 for 26.3, just the menu",
    "e8ded285fb63043f57c4ab365f704bb07358837364e882627634eaac8a0c0d8b": "1.9.0 for 1.21.11", "23c4b09f50440290460a3fbb6295966d1a05d6af33569395e941adff5a785e8a": "1.9.0 for 26.3", "134e8b0034df4e47139f28a3ca7afdb09a3ce7b04727080f1961a7d7b08e16c9": "1.9.0 for 1.21.11, just the menu", "05ce01b490deb35dc52524c3650405c9b0d0283cec98376f6febbbdf9a803e5b": "1.9.0 for 26.3, just the menu",
    "17b1b31ad723a793f525532d2604b6c05afd8c6931f740118cb6c73c66d198be": "1.8.0 for 1.21.11", "5a271c2d6556578512b6ca5f97f8aff0d03e0ef079638ff3344d12af4d995160": "1.8.0 for 26.3", "fd25fdf2e996807d0920382f69bad91ce9b521c00a2b2b1b3e3bdcd21f8c913a": "1.8.0 for 1.21.11, just the menu", "d25b3b44b4e21fd5bdab446829bb4dea38ecaf760b92df236475d392e24058d8": "1.8.0 for 26.3, just the menu",
    "cf8ec76d593715b7d651686a84957db64cc43f004752ea2f597fa777ffe03c60": "1.7.1 for 1.21.11", "2fdebe1bd34c47afa9af45e33237e3aa841c459b90f2d6ff41778475f623bf3d": "1.7.1 for 26.3", "7c1c12374b7467c7ce88f3ef607e1ae68d1e745bc9c58304db35b08e6578cebd": "1.7.1 for 1.21.11, just the menu", "f8a3f922519d4ee2d648c9110c9f297fb3fc74e9cad8277580d9c970f552beb2": "1.7.1 for 26.3, just the menu",
    "c21af06f293ed4d1636f5b9c79ba9b7e4d60e575fa9d4d050aa93ecd3224f57b": "1.7.0 for 1.21.11", "55335fa4c2f129764f9d1d1ddd7541fb41b23569f2c112cb7d5886fac173486a": "1.7.0 for 26.3", "0373bd413befd7d2af7ba4a3428d8e3b20d417fe18c5b06c060577afecf0b0e7": "1.7.0 for 1.21.11, just the menu", "d95ebd689ec6cb41720d116b47a3d6719a63f74e415d79b148162cba697eed4d": "1.7.0 for 26.3, just the menu",
    "c5f49b1062e8ebc7b4aeee393b9a03c878e69ecfc5d58118beb6c075a9e8a76a": "1.6.1 for 1.21.11", "d80993c33732726facda954f6b009a8dc35072a0b7182ce990523e2970c32cf8": "1.6.1 for 26.3", "8669be35e24c9e64e792ab0ef5e2224e12a40fa1837261539cce46c613d1cdd3": "1.6.1 for 1.21.11, just the menu", "4e55ec5f50ce4275981341547b567759cee9520ccf7e6c2217fa650f738572bc": "1.6.1 for 26.3, just the menu",
    "026e7c27607862300c0367e03841bdca17e239dcead8b9baa7ca5f406d1a6d06": "1.6.0 for 1.21.11", "4c5108792a232e27a709587a97c1ec9b785b3a5204627107f17d96fcfc0c05a6": "1.6.0 for 26.3", "482501c7dfcf899e524bcaed7621db720e8a7e931a770ca64ce5c507af15171d": "1.6.0 for 1.21.11, just the menu", "f47c312c876ae809fe9ee12899f36a12e9083f4bde21a353b7fb42e6fd478601": "1.6.0 for 26.3, just the menu",
    "be91a31c28677a355e682a279e7328c98c01b3cc000ac58c908b6f357ad973cd": "1.5.0 for 1.21.11", "85e7ffc178056dd70f6e1905275577f84624a0676d7b51b88df7d10903f6d887": "1.5.0 for 26.3", "19bf34242dae4fd3e7fef61f27e2c67e0a9ac58e80130767f6a2e95808fe432d": "1.5.0 for 1.21.11, just the menu", "2f74876de21ea5e8f5a06d47300c1bc7274538a1e3638d1bd123af72d1df5315": "1.5.0 for 26.3, just the menu",
    "0e137f9248c3f5de37f3d83f7ced169adb8527b3b5eced6f15741ea082d9bfaa": "1.2.1 for 1.21.11", "b33fdd845eeaf63305022c273112828f600dbd7534f932789a62a599aefe9d5f": "1.3.0 for 1.21.11", "ad76f919777b4f200ca70a4cfc7a656b03f8a74ba002cd92673a0a7ae76da9e4": "1.4.0 for 1.21.11", "2269f4f63d75f2dfc456b9f7e919ed8c4b10c575077b14ca3cda2648640bcabb": "1.4.1 for 1.21.11",
    "e36f719a27f08bd7bd71d53c867a3fbfb4ff0599fff61abb67609e2fc06c0942": "1.2.1 for 26.3", "99dedff795b668f6cf88937a1ab84972b4d81d2df84e97024d0d0471a3301393": "1.3.0 for 26.3", "4cdbd5140a8e22344db5140bf96eaaaf208bb36c7ae8be02e5644f50a4e9e141": "1.4.0 for 26.3", "712e2319c215400d671fb3637f5b3caccbe71167d6b7e3d474bc3e54af66b70a": "1.4.1 for 26.3"};

  // --- what the mod does ---
  $("#facts").innerHTML = [
    ["wifi", "It asks before it goes online", "Friends, the Live Chat, giveaways and seeing each other's cats and pets need our server. The menu asks you once, and you can say no. Then it only reads one small file from this website, for your Discord status."],
    ["shield", "It never touches your login", "It asks Minecraft for your name and your skin so it can show them. It never asks for the login token, which is what a RAT wants. If you go online, it shows who you are with the key Minecraft uses to sign chat."],
    ["layout", "It saves one file", "Your menu settings go in config/bananaos-client.json. You can open it in Notepad and read it."],
    ["keyboard", "Your keys stay in the game", "Keystrokes lights up while a key is down. It doesn't save or send what you press."]
  ].map(([i, t, d]) => `<div class="glass"><span class="tile"><i class="i i-${i}"></i></span><b>${t}</b><p>${d}</p></div>`).join("");
  $("#hashes").innerHTML = NOW.map(([mc, h]) => `<div><span><b>Banana Client for ${mc}</b><code>${h}</code></span><button class="btn plain small" data-copy="${h}">Copy</button></div>`).join("");
  $("#hashes").onclick = async e => {
    const b = e.target.closest("[data-copy]"); if (!b) return;
    try { await navigator.clipboard.writeText(b.dataset.copy); b.textContent = "Copied"; }
    catch { getSelection().selectAllChildren(b.parentNode.querySelector("code")); b.textContent = "Selected"; }
    setTimeout(() => { b.textContent = "Copy"; }, 1500);
  };

  // --- the check ---
  const LOOK = [
    ["Internet code", /java\/net\/(?:URL|URLConnection|HttpURLConnection|Socket|ServerSocket|DatagramSocket|InetAddress|InetSocketAddress)\b|java\/net\/http\/|java\/nio\/channels\/(?:Asynchronous)?(?:Server)?SocketChannel|io\/netty\/|javax\/net\/|okhttp3?\/|org\/apache\/http/g],
    ["Reads your login token", /getAccessToken|getSessionId|accessToken|method_1674|method_1675|launcher_accounts|launcher_profiles/g],
    ["Discord webhooks or Telegram bots", /api\/webhooks|discordapp\.com\/api|discord\.com\/api|api\.telegram\.org/g],
    ["Browser or Discord data", /Local Storage|leveldb|Login Data|\\?User Data|LOCALAPPDATA|discordcanary|cookies\.sqlite/g],
    ["Starts other programs", /java\/lang\/ProcessBuilder|powershell|cmd\.exe|\.exec\b/g],
    ["Takes screenshots or records keys", /java\/awt\/Robot|jnativehook|com\/sun\/jna/g],
    ["Loads hidden code", /URLClassLoader|defineClass|javax\/crypto\//g]];

  // Every code file is one tile. The light goes over them one by one, and a tile turns red if something is found in it.
  const wall = $("#wall"), tiles = (count, bad = [], text = "") => {
    const n = Math.min(count, 420); wall.innerHTML = Array.from({length: n}, (_, i) => `<i${bad.includes(i) ? ' class="hit"' : ""}></i>`).join("");
    $("#walltext").textContent = text;
  };
  tiles(244, [], "Drop a file in, and every code file in it becomes one tile");

  async function unpack(bytes) { // reads a .jar, which is a zip
    const v = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength), out = [];
    let end = bytes.length - 22;
    while (end >= 0 && v.getUint32(end, true) !== 0x06054b50) end--;
    if (end < 0) throw Error("not a jar");
    for (let i = v.getUint16(end + 10, true), at = v.getUint32(end + 16, true); i--;) {
      if (v.getUint32(at, true) !== 0x02014b50) throw Error("broken jar");
      const how = v.getUint16(at + 10, true), size = v.getUint32(at + 20, true), n = v.getUint16(at + 28, true), from = v.getUint32(at + 42, true);
      const name = new TextDecoder().decode(bytes.subarray(at + 46, at + 46 + n));
      at += 46 + n + v.getUint16(at + 30, true) + v.getUint16(at + 32, true);
      if (name.endsWith("/")) continue;
      const start = from + 30 + v.getUint16(from + 26, true) + v.getUint16(from + 28, true), raw = bytes.subarray(start, start + size);
      out.push({name, read: async () => how ? new Uint8Array(await new Response(new Blob([raw]).stream().pipeThrough(new DecompressionStream("deflate-raw"))).arrayBuffer()) : raw});
    }
    return out;
  }
  async function scan(bytes, found, inside = "") {
    for (const f of await unpack(bytes)) {
      if (/\.(exe|dll|bat|cmd|ps1|vbs|scr|so|dylib)$/i.test(f.name)) found.programs.add(f.name);
      if (/\.jar$/i.test(f.name)) { found.jars++; await scan(await f.read(), found, f.name.split("/").pop()); continue; }
      if (/\.(png|ogg|ttf|jpg|jpeg)$/i.test(f.name)) continue;
      const data = await f.read(), isClass = data[0] === 0xca && data[1] === 0xfe && data[2] === 0xba && data[3] === 0xbe, text = new TextDecoder("latin1").decode(data);
      if (isClass) found.classes++;
      if (isClass) LOOK.forEach(([, find], i) => { for (const hit of text.match(find) || []) found.bad.add(found.classes - 1), found.hits[i].add(`${hit} in ${f.name.split("/").pop()}`); });
      if (!inside && !/ofl|license/i.test(f.name)) for (const url of text.match(/https?:\/\/[\w.-]+(?:\/[\w./?=&%-]*)?/g) || []) found.urls.add(url.replace(/^https?:\/\//, ""));
    }
  }
  const result = $("#result"), make = (tag, cls, text) => { const e = document.createElement(tag); e.className = cls; if (text !== undefined) e.textContent = text; return e; };
  const verdict = (kind, sign, title, text) => { const d = make("div", "verdict " + kind), t = make("span", ""); t.append(make("b", "", title), document.createTextNode(text)); d.append(make("i", "", sign), t); return d; };
  const line = (n, name, value, hit) => { const d = make("div", "line"); d.style.setProperty("--n", n); d.append(make("span", "", name), make("span", hit ? "hit" : "", value)); return d; };

  async function check(file) {
    if (!file) return;
    if (file.size > 2e8) return result.replaceChildren(verdict("warn", "?", "That file is too big", "Banana files are smaller than 2 MB."));
    result.replaceChildren(verdict("warn", "…", "Checking " + file.name, "Reading every file inside it."));
    try {
      const bytes = new Uint8Array(await file.arrayBuffer()), hash = [...new Uint8Array(await crypto.subtle.digest("SHA-256", bytes))].map(b => b.toString(16).padStart(2, "0")).join("");
      const real = NOW.find(r => r[1] === hash), old = OLD[hash], found = {bad: new Set(), classes: 0, jars: 0, hits: LOOK.map(() => new Set()), urls: new Set(), programs: new Set()};
      let opened = true;
      try { await scan(bytes, found); } catch { opened = false; }
      const rows = [
        real ? verdict("good", "✓", "This is the real file", `Banana Client ${VERSION} for Minecraft ${real[0]}. Every byte matches.`)
          : old ? verdict("warn", "✓", "This is a real file, but an old one", `${old.includes("just the menu") ? "Banana Client " + old.split(",")[0] : "Banana OS " + old}. Get Banana Client ${VERSION} below.`)
          : verdict("bad", "!", "This is not one of our files", "Don't put it in your mods folder if somebody told you it's Banana Client. Get the real one below.")];
      if (opened) {
        tiles(found.classes, [...found.bad], `${file.name}: ${found.classes} code file${found.classes === 1 ? "" : "s"} looked at, ${found.bad.size ? `something found in ${found.bad.size}` : "nothing found"}`);
        LOOK.forEach(([name], i) => { const h = [...found.hits[i]]; rows.push(line(i + 1, name, h.length ? h.slice(0, 3).join(", ") + (h.length > 3 ? ` and ${h.length - 3} more` : "") : "None found", h.length)); });
        rows.push(line(8, "Programs packed inside", [...found.programs].join(", ") || "None found", found.programs.size), line(9, "Web addresses", [...found.urls].slice(0, 6).join(", ") || "None"), line(10, "Looked through", `${found.classes} code file${found.classes === 1 ? "" : "s"}`));
        if (real) rows.push(make("p", "tips", "The internet code is for friends, giveaways and seeing each other, and for your Discord status. It never reads your login token, and all of the code is on GitHub."));
        if (!real && !old) rows.push(make("p", "tips", "Other mods can have internet code for good reasons, like checking for updates. This part shows what's in the file. It can't prove that a file from somebody else is safe."));
      } else rows.push(line(1, "Couldn't open it", "It isn't a working .jar", true));
      const fp = make("div", "line"); fp.style.setProperty("--n", 11); fp.append(make("code", "", "SHA-256 " + hash)); rows.push(fp);
      result.replaceChildren(...rows);
    } catch { result.replaceChildren(verdict("warn", "?", "Couldn't read that file", "Try it again, or use VirusTotal below.")); }
  }
  const drop = $("#drop"), input = $("#jar");
  input.onchange = () => { check(input.files[0]); input.value = ""; };
  drop.ondragover = e => { e.preventDefault(); drop.classList.add("over"); };
  drop.ondragleave = () => drop.classList.remove("over");
  drop.ondrop = e => { e.preventDefault(); drop.classList.remove("over"); check(e.dataTransfer.files[0]); };
  // A file dropped next to the box shouldn't replace the page.
  for (const t of ["dragover", "drop"]) addEventListener(t, e => e.preventDefault());

  // --- download ---
  let mc = "1.21.11";
  const paint = () => {
    slide($("#versions"), $(`#versions [data-mc="${mc}"]`));
    const f = NOW.find(r => r[0] === mc), name = `banana-client-mc${mc}-${VERSION}.jar`, a = $("#get");
    if (FILES) { a.href = FILES + name; a.download = name; a.textContent = `Download for ${mc}`; $("#getinfo").textContent = `${name}, ${(f[2] / 1048576).toFixed(1)} MB`; }
    else { a.href = DISCORD; a.target = "_blank"; a.rel = "noopener"; a.textContent = "Get it in our Discord"; $("#getinfo").textContent = `Put on our BANA tag, open #download and pick Minecraft ${mc}. Version ${VERSION}.`; }
  };
  $("#versions").onclick = e => { const b = e.target.closest("[data-mc]"); if (b) { mc = b.dataset.mc; paint(); } };
  paint(); addEventListener("resize", paint); document.fonts.ready.then(paint);
}
