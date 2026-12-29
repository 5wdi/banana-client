// A working copy of the in-game menu, over a small world you can walk through.
{
  const TABS = [
    {id: "ui", name: "UI", icon: "layout", text: "Things you see while you play"},
    {id: "cosmetics", name: "Cosmetics", icon: "cat", text: "Dress up your player"},
    {id: "visuals", name: "Visuals", icon: "sparkle", text: "New looks for your game"}];
  const MODULES = [
    ["hotbar", "layout", "Banana Hotbar", "A smooth hotbar with your colors"], ["keystrokes", "keyboard", "Keystrokes", "Your keys light up"], ["fps", "gauge", "FPS", "Frames per second with a live graph"], ["ping", "wifi", "Ping", "How fast the server answers"],
    ["cps", "mouse", "CPS", "Clicks per second, left and right"], ["coordinates", "pin", "Coordinates", "Where you are"], ["compass", "compass", "Compass", "A strip that turns with you"],
    ["clock", "clock", "Clock", "Your real time"], ["armor", "shield", "Armor", "Your armor and its health"], ["potions", "potion", "Potions", "Your effects and the time left"],
    ["speed", "walk", "Speed", "Blocks per second"], ["combo", "swords", "Combo", "Hits in a row without being hurt"], ["memory", "chip", "Memory", "Memory in use"], ["playtime", "hourglass", "Play Time", "Time since you joined"],
    ["zoom", "find", "Zoom", "Hold the key to look closer", "visuals"], ["hand", "eye", "Hand FOV", "Make your hands smaller", "visuals"], ["freelook", "compass", "Free Look", "Look around while you walk on", "visuals"], ["blur", "sparkle", "Banana Blur", "Motion blur when you move", "visuals"], ["chat", "subtitles", "Chat Tweaks", "Time, repeats and your name", "visuals"], ["totem", "sparkle", "Totem Pops", "Your own effect when a totem pops", "visuals"], ["kill", "swords", "Kill Effects", "Something nice when you win a fight", "visuals"],
    ["ears", "ears", "Cat Ears", "Fluffy ears that twitch", "cosmetics"], ["cat", "cat", "Bananas", "The orange cat, on your head", "cosmetics"], ["jake", "cat", "Jakes Cat", "The gray tabby, on your head", "cosmetics"], ["five", "cat", "5wdis Cat", "The brown tabby, on your head", "cosmetics"]
  ].map(([id, icon, name, text, tab = "ui"]) => ({id, icon, name, text, tab}));
  const KEY = "banana-client";
  const state = {on: ["keystrokes", "fps", "compass", "coordinates", "clock", "speed", "ears", "cat"], tab: "ui", snap: true, white: false, places: {}, key: "KeyU"};
  try { const old = JSON.parse(localStorage.getItem(KEY)); for (const k in state) if (old && typeof old[k] === typeof state[k]) state[k] = old[k]; } catch {}
  if (!TABS.some(t => t.id === state.tab) || !Array.isArray(state.on)) Object.assign(state, {tab: "ui", on: []});
  const save = () => { try { localStorage.setItem(KEY, JSON.stringify(state)); } catch {} };
  const isOn = id => state.on.includes(id);
  const icon = n => `<i class="i i-${n}"></i>`;
  const stage = $("#stage"), client = $("#client"), inner = $("#inner"), hud = $("#hud"), clamp = (v, a, b) => Math.max(a, Math.min(b, v));
  let preview = null;

  // --- the menu ---
  const tabs = $("#tabs");
  tabs.insertAdjacentHTML("beforeend", TABS.map(t => `<button data-tab="${t.id}">${icon(t.icon)}${t.name}<em></em></button>`).join(""));
  const card = (m, n) => `<button class="card${isOn(m.id) ? " on" : ""}" data-module="${m.id}" aria-pressed="${isOn(m.id)}" style="--n:${n + 1}"><span class="tile">${icon(m.icon)}</span><span><b>${m.name}</b><small>${m.text}</small></span><i></i></button>`;
  const counts = () => { for (const b of tabs.querySelectorAll("button")) b.querySelector("em").textContent = MODULES.filter(m => m.tab === b.dataset.tab && isOn(m.id)).length || ""; };
  const slideTabs = () => slide(tabs, tabs.querySelector(`[data-tab=${state.tab}]`));

  function openTab(id) {
    state.tab = id; asking = false; save();
    const t = TABS.find(x => x.id === id), list = MODULES.filter(m => m.tab === id).map(card).join("");
    $("#tabname").textContent = t.name; $("#tabtext").textContent = t.text;
    preview = null; inner.scrollTop = 0;
    if (id === "ui") inner.innerHTML = `<div class="cards">${list}</div>`;
    else if (id === "cosmetics") {
      inner.innerHTML = `<div class="wear"><div class="cards">${list}<button class="card key" id="setkey" style="--n:5"><span><b>Pick up the cat</b><small>Click to change the key</small></span><kbd></kbd></button><p>Press F5 in the game to see yourself<br>Only you can see your cosmetics</p></div><div class="preview" style="--n:3"><canvas aria-label="Your player with the cosmetics you turned on"></canvas></div></div>`;
      preview = Cat3D(inner.querySelector("canvas"), {y: 3.6, zoom: 50}); preview.life.held = carried; paintKey();
    } else {
      inner.innerHTML = `<div class="cards">${list}<p class="ingame">You see these in the game</p></div>`;
    }
    slideTabs(); counts();
  }
  const CATS = ["cat", "jake", "five"];
  // The key that picks the cat up
  let carried = false, asking = false;
  const keyName = code => ({Space: "Space", ShiftLeft: "Left Shift", ControlLeft: "Left Ctrl", ControlRight: "Right Ctrl", AltLeft: "Left Alt", AltRight: "Right Alt"})[code] || code.replace(/^(Key|Digit|Arrow)/, "").replace(/^Numpad/, "Num ").replace(/([a-z])([A-Z])/g, "$1 $2");
  const paintKey = () => {
    const b = $("#setkey"); $("#catkey").textContent = keyName(state.key);
    if (b) { b.classList.toggle("asking", asking); b.querySelector("kbd").textContent = asking ? "..." : keyName(state.key); b.querySelector("small").textContent = asking ? "Press a key, or Esc to cancel" : "Click to change the key"; }
  };
  function toggle(id, on = !isOn(id)) {
    if (on && CATS.includes(id)) for (const other of CATS) if (other !== id && isOn(other)) toggle(other, false); // there is room for one cat
    state.on = state.on.filter(x => x !== id);
    if (on) state.on.push(id);
    const b = inner.querySelector(`[data-module=${id}]`);
    if (b) { b.classList.toggle("on", on); b.ariaPressed = on; }
    counts(); widgets(); save();
  }
  tabs.onclick = e => { const b = e.target.closest("button"); if (b && b.dataset.tab !== state.tab) openTab(b.dataset.tab); };
  inner.onclick = e => { if (e.target.closest("#setkey")) { asking = !asking; paintKey(); return; } const b = e.target.closest("[data-module]"); if (b) toggle(b.dataset.module); };
  const spot = document.createElement("i"); spot.className = "spot";
  inner.addEventListener("pointermove", e => { if (spot.parentNode !== inner) inner.append(spot); const b = inner.getBoundingClientRect(); spot.style.transform = `translate(${e.clientX - b.left}px,${e.clientY - b.top + inner.scrollTop}px)`; });

  // White mode paints the whole website, like it paints the whole menu.
  const paintMode = () => { document.documentElement.classList.toggle("white", state.white); $("#light").ariaPressed = state.white; };
  $("#light").onclick = () => { state.white = !state.white; paintMode(); save(); };
  let sure = 0;
  $("#off").onclick = e => {
    const b = e.currentTarget;
    if (sure) { clearTimeout(sure); sure = 0; for (const m of MODULES) if (isOn(m.id)) toggle(m.id, false); b.textContent = "Turn all off"; return; }
    b.textContent = "Are you sure?";
    sure = setTimeout(() => { sure = 0; b.textContent = "Turn all off"; }, 3000);
  };

  const show = mode => { // "menu", "editing" or "" for playing
    stage.classList.toggle("menu", mode === "menu"); stage.classList.toggle("editing", mode === "editing");
    $("#editor").hidden = mode !== "editing"; $("#reopen").hidden = mode !== "";
    if (mode === "editing") paintSnap();
  };
  $("#reopen").onclick = () => show("menu");
  $("#edit").onclick = () => show("editing");
  $("#done").onclick = () => show("menu");

  // Drag the window anywhere that isn't a button.
  const at = {x: 0, y: 0};
  const moveWindow = (x, y) => {
    const w = client.offsetWidth, W = stage.clientWidth, h = client.offsetHeight, H = stage.clientHeight;
    at.x = clamp(x, -(W + w) / 2 + 160, (W + w) / 2 - 160); at.y = clamp(y, -(H - h) / 2, (H + h) / 2 - 60);
    client.style.setProperty("--dx", at.x + "px"); client.style.setProperty("--dy", at.y + "px");
  };
  client.addEventListener("pointerdown", e => {
    if (e.button || e.pointerType === "touch" && e.target.closest(".inner") || e.target.closest("button,canvas") || e.target === inner && e.offsetX > inner.clientWidth) return;
    const x = e.clientX - at.x, y = e.clientY - at.y, go = m => moveWindow(m.clientX - x, m.clientY - y);
    const stop = () => { client.removeEventListener("pointermove", go); client.removeEventListener("pointerup", stop); client.removeEventListener("pointercancel", stop); };
    client.setPointerCapture(e.pointerId);
    client.addEventListener("pointermove", go); client.addEventListener("pointerup", stop); client.addEventListener("pointercancel", stop);
  });

  // --- keys and clicks ---
  const down = {}, clicks = {L: [], R: []}, you = {base: 0, mx: 0, my: 0, yawNow: 0, speed: 0, hits: 0, hitAt: 0}, joined = Date.now();
  let hover = false, seen = false, slot = 0;
  stage.onpointerenter = () => { hover = true; }; stage.onpointerleave = () => { hover = looks = false; you.mx = you.my = 0; };
  const typing = () => /^(INPUT|TEXTAREA|SELECT)$/.test(document.activeElement?.tagName);
  addEventListener("keydown", e => {
    if (asking) { // Right Shift already opens the menu
      if (e.code === "ShiftRight") return;
      if (e.code && e.code !== "Escape") { state.key = e.code; save(); }
      asking = false; paintKey(); e.preventDefault(); return;
    }
    if (e.code === state.key && !e.repeat && !e.ctrlKey && !e.metaKey && !e.altKey && !typing()) { if (seen) { carried = !carried; if (preview) preview.life.held = carried; } dispatchEvent(new Event("catkey")); }
    if (e.code === "ShiftRight" && seen && !typing() && !e.repeat) { show(stage.classList.contains("menu") ? "" : "menu"); return; }
    if (e.code === "Escape" && stage.classList.contains("editing")) show("menu");
    if (e.ctrlKey || e.metaKey || e.altKey || typing()) return;
    if (/^Digit[1-9]$/.test(e.code) && seen) slot = e.code[5] - 1;
    if (/^(Key[WASD]|Space)$/.test(e.code) && (hover || document.activeElement === stage)) {
      if (e.code === "Space" && document.activeElement !== stage && document.activeElement?.closest("#stage button")) return;
      down[e.code] = true; e.preventDefault();
    }
  });
  addEventListener("keyup", e => { delete down[e.code]; });
  addEventListener("blur", () => { for (const k in down) delete down[k]; });
  stage.addEventListener("pointerdown", e => {
    const right = e.button === 2;
    if (e.button === 1) return;
    clicks[right ? "R" : "L"].push(performance.now()); down[right ? "RMB" : "LMB"] = true;
    if (world && e.target.closest("#world,.shade") && !stage.classList.contains("editing")) { look(e); world.aim(you.mx, you.my); if (world.hit(right) && !right) { you.hits++; you.hitAt = performance.now(); } }
  }, true);
  addEventListener("pointerup", () => { delete down.LMB; delete down.RMB; }); addEventListener("pointercancel", () => { delete down.LMB; delete down.RMB; });
  const look = e => { const r = Place(stage.closest("[data-tilt]")), b = {left: r.x, top: r.y - scrollY, width: r.w, height: size.h}; looks = true; you.mx = (e.clientX - b.left) / b.width * 2 - 1; you.my = 1 - (e.clientY - b.top) / b.height * 2; };
  stage.oncontextmenu = e => e.preventDefault();
  stage.addEventListener("pointermove", e => {
    look(e);
    if (preview) { const p = inner.querySelector(".preview").getBoundingClientRect(); preview.lookX = clamp(-(e.clientX - p.left - p.width / 2) / 400, -1, 1); preview.lookY = clamp((e.clientY - p.top - p.height * .3) / 400, -1, 1); }
  });

  // --- what the modules show ---
  const box = html => `<div class="box">${html}</div>`, bar = '<span class="bar"><i></i></span>', two = n => String(n).padStart(2, "0");
  const HTML = {
    hotbar: `<div class="box slots">${"<i></i>".repeat(9)}</div>`,
    keystrokes: '<div class="keys"><span data-k="KeyW">W</span><span data-k="KeyA">A</span><span data-k="KeyS">S</span><span data-k="KeyD">D</span><span class="m" data-k="LMB">LMB<small></small></span><span class="m" data-k="RMB">RMB<small></small></span><span class="s" data-k="Space"></span></div>',
    fps: '<div class="box" style="display:block;width:112px;padding:6px 9px"><b>0</b> <em>FPS</em><canvas width="188" height="44" style="display:block;width:94px;height:22px;margin-top:2px"></canvas></div>',
    ping: box(icon("wifi") + '<b>24 ms</b>'), cps: box(icon("mouse") + "<b></b>"),
    coordinates: '<div class="box" style="display:grid;grid-template-columns:auto 1fr;gap:3px 10px"><span style="color:#ff7a7a">X</span><b></b><span style="color:#7ae58a">Y</span><b></b><span style="color:#7ab4ff">Z</span><b></b></div>',
    compass: '<div class="box" style="padding:0"><canvas width="432" height="68" style="width:216px;height:34px"></canvas></div>', clock: box(icon("clock") + "<b></b>"),
    armor: box(icon("shield") + ["#7be0e0", "#7be0e0", "#ffd23f", "#7be0e0"].map((c, i) => `<span class="bar" style="width:22px"><i style="background:${c};transform:scaleX(${[.9, .72, .38, .84][i]})"></i></span>`).join("")),
    potions: '<div class="box" style="display:block;width:118px"><span style="display:flex;justify-content:space-between">Speed 2<em></em></span><span class="bar" style="width:100%;margin-top:5px"><i style="background:#33ebff"></i></span></div>',
    speed: box(icon("walk") + "<b></b>" + bar), combo: box(icon("swords") + "<b></b><em>combo</em>"), memory: box(icon("chip") + "<b>38%</b>" + bar), playtime: box(icon("hourglass") + "<b></b>")
  };
  const els = {}, pos = {};
  // Where things start: left column, right column or the top, as [side, y]
  const START = {hotbar: [.5, 9999], keystrokes: [0, 16], fps: [0, 172], coordinates: [0, 242], clock: [0, 326], ping: [0, 370], cps: [0, 414], playtime: [0, 458], compass: [.5, 16], speed: [1, 16], combo: [1, 60], memory: [1, 104], armor: [1, 148], potions: [1, 192]};
  // Sizes are kept and only measured again when they change.
  const size = {w: stage.clientWidth, h: stage.clientHeight}, sizes = {}, measure = new ResizeObserver(list => { for (const e of list) { const el = e.target; if (el === stage) { size.w = stage.clientWidth; size.h = stage.clientHeight; } else sizes[el.dataset.hud] = [el.offsetWidth, el.offsetHeight]; } });
  measure.observe(stage);
  const space = id => [Math.max(1, size.w - (sizes[id]?.[0] || 0) - 24), Math.max(1, size.h - (sizes[id]?.[1] || 0) - 24)];
  const goal = id => { // places are kept as a part of the free space, so they fit every screen
    const [w, h] = space(id), p = state.places[id];
    return p ? [12 + clamp(p[0], 0, 1) * w, 12 + clamp(p[1], 0, 1) * h] : [12 + START[id][0] * w, id === "hotbar" ? 12 + h : id === "compass" && size.w < 560 ? 502 : START[id][1]];
  };
  function widgets() {
    for (const m of MODULES) {
      if (m.tab !== "ui") continue;
      if (isOn(m.id) && !els[m.id]) {
        const el = els[m.id] = document.createElement("div");
        el.dataset.hud = m.id; el.innerHTML = HTML[m.id]; hud.append(el); sizes[m.id] = [el.offsetWidth, el.offsetHeight]; measure.observe(el); pos[m.id] = goal(m.id);
      } else if (!isOn(m.id) && els[m.id]) { measure.unobserve(els[m.id]); els[m.id].remove(); delete els[m.id]; }
    }
  }

  // On a phone the keys on screen work as buttons.
  hud.addEventListener("pointerdown", e => {
    const k = e.target.closest("[data-k]")?.dataset.k; if (!k || stage.classList.contains("editing") || k.endsWith("MB")) return;
    down[k] = true; e.preventDefault(); addEventListener("pointerup", () => { delete down[k]; }, {once: true}); addEventListener("pointercancel", () => { delete down[k]; }, {once: true});
  });

  // --- Edit UI ---
  let held = null;
  const guides = ["x", "y"].map(a => { const g = document.createElement("div"); g.className = "guide"; g.hidden = true; g.dataset.axis = a; hud.append(g); return g; });
  const paintSnap = () => {
    stage.classList.toggle("snap", state.snap);
    $("#edittext").textContent = state.snap ? "Drag things around. They jump into line with each other" : "Drag things around. They glide to where you want them";
    slide($("#seg"), $(`#seg [data-snap="${+state.snap}"]`));
  };
  $("#seg").onclick = e => { const b = e.target.closest("button"); if (b) { state.snap = b.dataset.snap === "1"; paintSnap(); save(); } };
  $("#reset").onclick = () => { state.places = {}; save(); };
  /** Lines up with the edges and the middle of the screen and of the other things. */
  function snapTo(id, axis, v) {
    const long = i => sizes[i][axis], all = axis ? size.h : size.w, mine = long(id), lines = [12, all / 2, all - 12];
    for (const o in els) if (o !== id) { const p = goal(o)[axis], s = long(o); lines.push(p, p + s / 2, p + s); }
    let best = 9, to = v, line = null;
    for (const l of lines) for (const part of [0, .5, 1]) { const off = l - (v + mine * part); if (Math.abs(off) < best) { best = Math.abs(off); to = v + off; line = l; } }
    return [to, line];
  }
  hud.addEventListener("pointerdown", e => {
    const el = e.target.closest("[data-hud]");
    if (!el || !stage.classList.contains("editing")) return;
    const id = el.dataset.hud, [x, y] = goal(id);
    held = {id, x: e.clientX - x, y: e.clientY - y};
    el.classList.add("held"); stage.classList.add("dragging"); el.setPointerCapture(e.pointerId); e.preventDefault();
  });
  hud.addEventListener("pointermove", e => {
    if (!held) return;
    const [w, h] = space(held.id), want = [clamp(e.clientX - held.x, 12, 12 + w), clamp(e.clientY - held.y, 12, 12 + h)];
    guides.forEach((g, axis) => {
      const [to, line] = state.snap ? snapTo(held.id, axis, want[axis]) : [want[axis], null];
      want[axis] = to; g.hidden = line === null;
      g.style.cssText = axis ? `left:0;right:0;height:1px;top:${line}px` : `top:0;bottom:0;width:1px;left:${line}px`;
    });
    state.places[held.id] = [clamp((want[0] - 12) / w, 0, 1), clamp((want[1] - 12) / h, 0, 1)];
  });
  const drop = () => { if (!held) return; els[held.id]?.classList.remove("held"); held = null; stage.classList.remove("dragging"); guides.forEach(g => { g.hidden = true; }); save(); };
  hud.addEventListener("pointerup", drop); hud.addEventListener("pointercancel", drop);

  // --- every frame ---
  const history = Array(47).fill(60); let before = 0, fpsAt = 0, frames = 0, fps = 60, tickAt = 0;
  const put = (el, text) => { if (el && el.textContent !== text) el.textContent = text; };
  let world = null, looks = false;
  function frame(now) {
    const step = Math.min(.1, (now - before) / 1000); before = now;
    if (!world) return void (running = false);
    world.menu = stage.classList.contains("menu"); world.w = size.w; world.h = size.h;
    // The view follows the mouse, and keeps turning near the edges.
    const playing = !world.menu, held2 = held !== null;
    if (playing && looks && !held2 && Math.abs(you.mx) > .62) you.base += Math.sign(you.mx) * (Math.abs(you.mx) - .62) * 4.4 * step;
    const yaw = you.base + (playing ? you.mx * .75 : you.mx * .12 + Math.sin(now / 5200) * .1), pitch = playing ? you.my * .75 - .06 : you.my * .05 - .02, f = 1 - Math.exp(-step * 7);
    if (!held2) { world.yaw += (yaw - world.yaw) * f; world.pitch += (pitch - world.pitch) * f; }
    world.lift = (world.lift || 0) + ((world.menu ? 1.6 : 0) - (world.lift || 0)) * f;
    world.step(step, !!down.KeyW - !!down.KeyS, !!down.KeyD - !!down.KeyA, down.Space);
    if (playing && looks && !held2 && !stage.classList.contains("editing")) world.aim(you.mx, you.my); else world.target = null;
    you.speed = world.speed; you.yawNow = world.yaw * 180 / Math.PI;
    if (now - you.hitAt > 3000) you.hits = 0;
    world.draw(now);

    // fps
    frames++;
    if (now - fpsAt > 250) { fps = Math.round(frames * 1000 / (now - fpsAt)); history.push(fps); history.shift(); frames = 0; fpsAt = now; if (els.fps) graph(); }
    // things glide to their place; with Snap they get there almost at once
    for (const id in els) {
      const to = goal(id), p = pos[id], f = calm ? 1 : 1 - Math.exp(-step * (held?.id === id && !state.snap ? 9 : 22));
      p[0] += (to[0] - p[0]) * f; p[1] += (to[1] - p[1]) * f;
      const at = `translate(${p[0].toFixed(1)}px,${p[1].toFixed(1)}px)`; if (els[id].at !== at) els[id].style.transform = els[id].at = at;
    }
    if (els.keystrokes) { const keys = Object.keys(down).join(); if (keys !== els.keystrokes.keys) { els.keystrokes.keys = keys; for (const s of els.keystrokes.querySelectorAll("[data-k]")) s.classList.toggle("down", !!down[s.dataset.k]); } }
    if (els.hotbar && els.hotbar.slot !== slot) { els.hotbar.slot = slot; els.hotbar.querySelector(".slots").style.setProperty("--slot", slot); }
    if (els.compass && (Math.abs((els.compass.yaw ?? 1e9) - you.yawNow) > .25)) { els.compass.yaw = you.yawNow; compass(); }
    if (now - tickAt > 90) { tickAt = now; tick(now); }
    if (preview && stage.classList.contains("menu")) { preview.ears = isOn("ears"); preview.cat = CATS.find(isOn); preview.draw(now); }
    if (seen && !document.hidden) requestAnimationFrame(frame); else running = false;
  }
  function tick(now) {
    for (const s in clicks) clicks[s] = clicks[s].filter(t => now - t < 1000);
    const b = id => els[id]?.querySelectorAll("b") || [], fill = (id, v) => { if (els[id]) els[id].querySelector(".bar i").style.transform = `scaleX(${clamp(v, 0, 1)})`; };
    if (els.keystrokes) { const s = els.keystrokes.querySelectorAll("small"); put(s[0], clicks.L.length + " CPS"); put(s[1], clicks.R.length + " CPS"); }
    put(b("cps")[0], `${clicks.L.length} | ${clicks.R.length}`);
    (world ? [world.x - 168, world.y + 52, world.z + 331] : [0, 0, 0]).forEach((v, i) => put(b("coordinates")[i], String(Math.floor(v))));
    put(b("clock")[0], new Date().toLocaleTimeString([], {hour: "numeric", minute: "2-digit"}));
    put(b("speed")[0], you.speed.toFixed(1) + " b/s"); fill("speed", you.speed / 6); put(b("combo")[0], String(you.hits)); fill("memory", .38);
    const s = Math.floor((Date.now() - joined) / 1000), left = 90 - s % 90;
    put(b("playtime")[0], `${Math.floor(s / 3600)}:${two(Math.floor(s / 60) % 60)}:${two(s % 60)}`);
    if (els.potions) { put(els.potions.querySelector("em"), `${Math.floor(left / 60)}:${two(left % 60)}`); fill("potions", left / 90); }
  }
  function graph() {
    const c = els.fps.querySelector("canvas"), g = c.getContext("2d"), max = Math.max(...history) * 1.1 || 1, w = c.width, h = c.height;
    put(els.fps.querySelector("b"), String(fps)); g.clearRect(0, 0, w, h); g.beginPath();
    history.forEach((v, i) => g.lineTo(i * w / (history.length - 1), h - 3 - v / max * (h - 8)));
    g.strokeStyle = "#ffd23f"; g.lineWidth = 3; g.lineJoin = "round"; g.stroke();
    g.lineTo(w, h); g.lineTo(0, h); const f = g.createLinearGradient(0, 0, 0, h); f.addColorStop(0, "rgba(255,210,63,.45)"); f.addColorStop(1, "rgba(255,210,63,0)"); g.fillStyle = f; g.fill();
  }
  function compass() {
    const c = els.compass.querySelector("canvas"), g = c.getContext("2d"), names = ["N", "NE", "E", "SE", "S", "SW", "W", "NW"], yaw = you.yawNow;
    g.clearRect(0, 0, 432, 68); g.textAlign = "center";
    for (let d = Math.ceil((yaw - 80) / 15) * 15; d <= yaw + 80; d += 15) {
      const x = 216 + (d - yaw) * 2.6, k = ((d % 360) + 360) % 360, near = Math.max(0, 1 - Math.abs(d - yaw) / 78);
      g.globalAlpha = near ** .6;
      if (k % 45) { g.fillStyle = "#aaa"; g.fillRect(x - 1, 22, 2, 14); }
      else { g.fillStyle = Math.abs(d - yaw) < 12 ? "#ffd23f" : "#fff"; g.font = `600 ${k % 90 ? 22 : 27}px Inter`; g.fillText(names[k / 45], x, 38); }
    }
    g.globalAlpha = 1; g.fillStyle = "#ffd23f"; g.fillRect(198, 54, 36, 5);
  }

  let running = false;
  const start = () => { if (!running && world && seen && !document.hidden) { running = true; before = fpsAt = performance.now(); frames = 0; requestAnimationFrame(frame); } };
  const watch = new IntersectionObserver(([e]) => { seen = e.isIntersecting; start(); });
  watch.observe(stage);
  document.addEventListener("visibilitychange", start);
  const fitted = new ResizeObserver(() => { moveWindow(at.x, at.y); slideTabs(); if (!$("#editor").hidden) paintSnap(); });
  fitted.observe(stage);
  // The world is made right after the page is ready, before you scroll to it.
  setTimeout(() => { world = BlockWorld($("#world")); start(); }, 700);
  paintKey(); paintMode(); widgets(); show("menu"); openTab(state.tab);
  document.fonts.ready.then(slideTabs);
}
