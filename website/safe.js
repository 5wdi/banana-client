// The pictures of the PC, the file check and the download picker.
{
  const VERSION = "1.10.0", FILES = document.documentElement.dataset.files, DISCORD = "https://discord.gg/bananaclient";
  const KINDS = {
    os: {name: "Banana OS + mod menu", text: "Minecraft's title screen turns into a PC with a desktop and a Start menu. The whole mod menu is included."},
    client: {name: "Just the mod menu", text: "Only the Right Shift menu: 14 UI modules, 5 visuals, cosmetics and Edit UI. Your title screen stays normal."}};
  // Update these when a new version comes out: SHA-256 of each file.
  const NOW = [
    ["os", "1.21.11", "2d2df92db8285707d9f57c6034eaaa719bad02d19aeea8fbd48d4f37576968cc", 1130272], ["os", "26.3", "2ef58834059e70ed85524495dacbd231f7ee78cbc04c18aaf4cd25191e503c8c", 1156909],
    ["client", "1.21.11", "bb7218dbaa5de97929d4b4bb67223f73b465592d1d8539d1e6a06438fe7b3f41", 595981], ["client", "26.3", "b4b9cd8a3fa27aa7b65a222fb39cfcd472b864df230fe6a952b71ef1bdfb6fd3", 621929]];
  const OLD = {
    "e8ded285fb63043f57c4ab365f704bb07358837364e882627634eaac8a0c0d8b": "1.9.0 for 1.21.11", "23c4b09f50440290460a3fbb6295966d1a05d6af33569395e941adff5a785e8a": "1.9.0 for 26.3", "134e8b0034df4e47139f28a3ca7afdb09a3ce7b04727080f1961a7d7b08e16c9": "1.9.0 for 1.21.11", "05ce01b490deb35dc52524c3650405c9b0d0283cec98376f6febbbdf9a803e5b": "1.9.0 for 26.3",
    "17b1b31ad723a793f525532d2604b6c05afd8c6931f740118cb6c73c66d198be": "1.8.0 for 1.21.11", "5a271c2d6556578512b6ca5f97f8aff0d03e0ef079638ff3344d12af4d995160": "1.8.0 for 26.3", "fd25fdf2e996807d0920382f69bad91ce9b521c00a2b2b1b3e3bdcd21f8c913a": "1.8.0 for 1.21.11, just the menu", "d25b3b44b4e21fd5bdab446829bb4dea38ecaf760b92df236475d392e24058d8": "1.8.0 for 26.3, just the menu",
    "cf8ec76d593715b7d651686a84957db64cc43f004752ea2f597fa777ffe03c60": "1.7.1 for 1.21.11", "2fdebe1bd34c47afa9af45e33237e3aa841c459b90f2d6ff41778475f623bf3d": "1.7.1 for 26.3", "7c1c12374b7467c7ce88f3ef607e1ae68d1e745bc9c58304db35b08e6578cebd": "1.7.1 for 1.21.11, just the menu", "f8a3f922519d4ee2d648c9110c9f297fb3fc74e9cad8277580d9c970f552beb2": "1.7.1 for 26.3, just the menu",
    "c21af06f293ed4d1636f5b9c79ba9b7e4d60e575fa9d4d050aa93ecd3224f57b": "1.7.0 for 1.21.11", "55335fa4c2f129764f9d1d1ddd7541fb41b23569f2c112cb7d5886fac173486a": "1.7.0 for 26.3", "0373bd413befd7d2af7ba4a3428d8e3b20d417fe18c5b06c060577afecf0b0e7": "1.7.0 for 1.21.11, just the menu", "d95ebd689ec6cb41720d116b47a3d6719a63f74e415d79b148162cba697eed4d": "1.7.0 for 26.3, just the menu",
    "c5f49b1062e8ebc7b4aeee393b9a03c878e69ecfc5d58118beb6c075a9e8a76a": "1.6.1 for 1.21.11", "d80993c33732726facda954f6b009a8dc35072a0b7182ce990523e2970c32cf8": "1.6.1 for 26.3", "8669be35e24c9e64e792ab0ef5e2224e12a40fa1837261539cce46c613d1cdd3": "1.6.1 for 1.21.11, just the menu", "4e55ec5f50ce4275981341547b567759cee9520ccf7e6c2217fa650f738572bc": "1.6.1 for 26.3, just the menu",
    "026e7c27607862300c0367e03841bdca17e239dcead8b9baa7ca5f406d1a6d06": "1.6.0 for 1.21.11", "4c5108792a232e27a709587a97c1ec9b785b3a5204627107f17d96fcfc0c05a6": "1.6.0 for 26.3", "482501c7dfcf899e524bcaed7621db720e8a7e931a770ca64ce5c507af15171d": "1.6.0 for 1.21.11, just the menu", "f47c312c876ae809fe9ee12899f36a12e9083f4bde21a353b7fb42e6fd478601": "1.6.0 for 26.3, just the menu",
    "be91a31c28677a355e682a279e7328c98c01b3cc000ac58c908b6f357ad973cd": "1.5.0 for 1.21.11", "85e7ffc178056dd70f6e1905275577f84624a0676d7b51b88df7d10903f6d887": "1.5.0 for 26.3", "19bf34242dae4fd3e7fef61f27e2c67e0a9ac58e80130767f6a2e95808fe432d": "1.5.0 for 1.21.11, just the menu", "2f74876de21ea5e8f5a06d47300c1bc7274538a1e3638d1bd123af72d1df5315": "1.5.0 for 26.3, just the menu",
    "0e137f9248c3f5de37f3d83f7ced169adb8527b3b5eced6f15741ea082d9bfaa": "1.2.1 for 1.21.11", "b33fdd845eeaf63305022c273112828f600dbd7534f932789a62a599aefe9d5f": "1.3.0 for 1.21.11", "ad76f919777b4f200ca70a4cfc7a656b03f8a74ba002cd92673a0a7ae76da9e4": "1.4.0 for 1.21.11", "2269f4f63d75f2dfc456b9f7e919ed8c4b10c575077b14ca3cda2648640bcabb": "1.4.1 for 1.21.11",
    "e36f719a27f08bd7bd71d53c867a3fbfb4ff0599fff61abb67609e2fc06c0942": "1.2.1 for 26.3", "99dedff795b668f6cf88937a1ab84972b4d81d2df84e97024d0d0471a3301393": "1.3.0 for 26.3", "4cdbd5140a8e22344db5140bf96eaaaf208bb36c7ae8be02e5644f50a4e9e141": "1.4.0 for 26.3", "712e2319c215400d671fb3637f5b3caccbe71167d6b7e3d474bc3e54af66b70a": "1.4.1 for 26.3"};

  // --- the PC ---
  const SHOTS = [["boot", "Starting up"], ["lock-screen", "Lock screen"], ["sign-in", "Sign in"], ["desktop", "Desktop"], ["start-menu", "Start menu"], ["settings", "Settings"], ["quick-settings", "Quick settings"], ["create-world", "Making a world"]];
  const thumbs = $("#thumbs"), layers = SHOTS.map(([f, n], i) => { const img = new Image(); img.src = `img/${f}.jpg`; img.alt = "Banana OS: " + n; img.width = 1280; img.height = 720; $("#screen").append(img); return img; });
  thumbs.innerHTML = SHOTS.map(([f, n], i) => `<button data-i="${i}"><img src="img/${f}.jpg" alt="" width="160" height="90" loading="lazy"><span>${n}</span></button>`).join("");
  let shot = 3, near = false, touched = false;
  const showShot = i => { shot = i; layers.forEach((l, k) => { l.classList.toggle("on", k === i); l.ariaHidden = k !== i; }); [...thumbs.children].forEach((b, k) => { b.classList.toggle("on", k === i); b.ariaPressed = k === i; }); };
  showShot(shot);
  thumbs.onclick = e => { const b = e.target.closest("button"); if (b) { touched = true; showShot(+b.dataset.i); } };
  // It starts up by itself when you get there, until you pick a picture.
  new IntersectionObserver(([e]) => { if (e.isIntersecting && !near && !touched && !calm) showShot(0); near = e.isIntersecting; }, {threshold: .35}).observe($("#screen"));
  if (!calm) setInterval(() => { if (near && !touched && !document.hidden) showShot((shot + 1) % SHOTS.length); }, 2600);

  // --- what the mod does ---
  $("#facts").innerHTML = [
    ["wifi", "It never goes online", "There's no internet code in it, so it has no way to send anything. The PC version has one link, our Discord invite, and it only opens when you click it."],
    ["shield", "It never touches your login", "It asks Minecraft for your name and your skin so it can show them. It never asks for the login token, which is what a RAT wants."],
    ["layout", "It saves one file", "Your menu settings go in config/bananaos-client.json. You can open it in Notepad and read it."],
    ["keyboard", "Your keys stay in the game", "Keystrokes lights up while a key is down. It doesn't save or send what you press."]
  ].map(([i, t, d]) => `<div class="glass"><span class="tile"><i class="i i-${i}"></i></span><b>${t}</b><p>${d}</p></div>`).join("");
  $("#hashes").innerHTML = NOW.map(([k, mc, h]) => `<div><span><b>${KINDS[k].name}, ${mc}</b><code>${h}</code></span><button class="btn plain small" data-copy="${h}">Copy</button></div>`).join("");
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
  tiles(201, [], "Banana OS 1.10.0 for 1.21.11: all 201 code files looked at, nothing found");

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
    if (file.size > 2e8) return result.replaceChildren(verdict("warn", "?", "That file is too big", "Banana files are about 1 MB."));
    result.replaceChildren(verdict("warn", "…", "Checking " + file.name, "Reading every file inside it."));
    try {
      const bytes = new Uint8Array(await file.arrayBuffer()), hash = [...new Uint8Array(await crypto.subtle.digest("SHA-256", bytes))].map(b => b.toString(16).padStart(2, "0")).join("");
      const real = NOW.find(r => r[2] === hash), old = OLD[hash], found = {bad: new Set(), classes: 0, jars: 0, hits: LOOK.map(() => new Set()), urls: new Set(), programs: new Set()};
      let opened = true;
      try { await scan(bytes, found); } catch { opened = false; }
      const rows = [
        real ? verdict("good", "✓", "This is the real file", `${KINDS[real[0]].name} ${VERSION} for Minecraft ${real[1]}. Every byte matches.`)
          : old ? verdict("warn", "✓", "This is a real file, but an old one", `Banana OS ${old}. Get ${VERSION} below.`)
          : verdict("bad", "!", "This is not one of our files", "Don't put it in your mods folder if somebody told you it's Banana Client. Get the real one below.")];
      if (opened) {
        tiles(found.classes, [...found.bad], `${file.name}: ${found.classes} code file${found.classes === 1 ? "" : "s"} looked at, ${found.bad.size ? `something found in ${found.bad.size}` : "nothing found"}`);
        LOOK.forEach(([name], i) => { const h = [...found.hits[i]]; rows.push(line(i + 1, name, h.length ? h.slice(0, 3).join(", ") + (h.length > 3 ? ` and ${h.length - 3} more` : "") : "None found", h.length)); });
        rows.push(line(8, "Programs packed inside", [...found.programs].join(", ") || "None found", found.programs.size), line(9, "Web addresses", [...found.urls].slice(0, 6).join(", ") || "None"), line(10, "Looked through", `${found.classes} code file${found.classes === 1 ? "" : "s"}`));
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
  let kind = "os", mc = "1.21.11";
  $("#kinds").innerHTML = Object.entries(KINDS).map(([k, v]) => `<button class="choice glass" data-kind="${k}"><span class="peek"><img src="img/${k === "os" ? "start-menu" : "menu"}.jpg" alt="" width="${k === "os" ? 1280 : 898}" height="${k === "os" ? 720 : 588}"></span><b>${v.name}</b><span>${v.text}</span></button>`).join("");
  const paint = () => {
    $$(".choice").forEach(b => { b.classList.toggle("on", b.dataset.kind === kind); b.ariaPressed = b.dataset.kind === kind; });
    slide($("#versions"), $(`#versions [data-mc="${mc}"]`));
    const f = NOW.find(r => r[0] === kind && r[1] === mc), name = `banana-${kind}-mc${mc}-${VERSION}.jar`, a = $("#get");
    if (FILES) { a.href = FILES + name; a.download = name; a.textContent = `Download for ${mc}`; $("#getinfo").textContent = `${name}, ${(f[3] / 1048576).toFixed(1)} MB`; }
    else { a.href = DISCORD; a.target = "_blank"; a.rel = "noopener"; a.textContent = "Get it in our Discord"; $("#getinfo").textContent = `Put on our BANA tag, open #download and pick ${KINDS[kind].name}, then ${mc}. Version ${VERSION}.`; }
  };
  $("#kinds").onclick = e => { const b = e.target.closest("[data-kind]"); if (b) { kind = b.dataset.kind; paint(); } };
  $("#versions").onclick = e => { const b = e.target.closest("[data-mc]"); if (b) { mc = b.dataset.mc; paint(); } };
  paint(); addEventListener("resize", paint); document.fonts.ready.then(paint);

  // Unpack the pictures one by one while nothing else happens, so scrolling to them doesn't stop the page.
  addEventListener("load", async () => { await new Promise(r => setTimeout(r, 1800)); for (const img of [...$$(".peek img"), ...layers]) { try { await img.decode(); } catch {} await new Promise(r => setTimeout(r, 60)); } });
}
