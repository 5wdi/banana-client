// The player, the cat ears and the cat: the same boxes and moves as in the mod, drawn with WebGL.
const Cat3D = (() => {
  const PI = Math.PI, {sin, cos, abs} = Math;
  const mix = (a, b, t) => a + (b - a) * t;
  const ease = (time, from, to) => { const t = Math.min(1, Math.max(0, (time - from) / (to - from))); return t * t * t * (t * (t * 6 - 15) + 10); };
  const twitch = (time, every, start) => { const t = (time + start) % every; return t < .45 ? sin(t / .45 * PI * 4) * (1 - t / .45) : 0; };

  // [texture x, texture y, x, y, z, width, height, depth]; y points down
  const box = (u, v, x, y, z, w, h, d) => {
    const X = x + w, Y = y + h, Z = z + d, p = [[x, y, z], [X, y, z], [X, Y, z], [x, Y, z], [x, y, Z], [X, y, Z], [X, Y, Z], [x, Y, Z]];
    const a = u + d, b = a + w, c = b + d, e = v + d, f = e + h;
    return [[[5, 4, 0, 1], a, v, b, e], [[2, 3, 7, 6], b, e, b + w, v], [[0, 4, 7, 3], u, e, a, f], [[1, 0, 3, 2], a, e, b, f], [[5, 1, 2, 6], b, e, c, f], [[4, 5, 6, 7], c, e, c + w, f]]
      .flatMap(([i, u1, v1, u2, v2]) => { const q = [[u2, v1], [u1, v1], [u1, v2], [u2, v2]].map((t, k) => [...p[i[k]], ...t]); return [q[0], q[1], q[2], q[2], q[3], q[0]]; });
  };
  const part = (boxes = [], x = 0, y = 0, z = 0) => ({mesh: Float32Array.from(boxes.flatMap(b => box(...b)).flat()), pos: [x, y, z], rot: [0, 0, 0], size: [1, 1, 1], kids: []});
  const add = (to, p) => (to.kids.push(p), p);

  const SKIN = 64; // the player's texture sits below the cat's
  const TALL = 192, LIGHTS = [[0, 128], [32, 128], [0, 160]]; // and the Christmas lights below that
  const painted = new Promise(done => {
    const c = document.createElement("canvas"), g = c.getContext("2d");
    c.width = 64; c.height = TALL;
    const r = (color, x, y, w, h) => { g.fillStyle = color; g.fillRect(x, y + SKIN, w, h); };
    // a player in a banana hoodie
r("#ffd23f", 0, 0, 64, 64);
    // head: skin, hair, eyes, blush, smile
    r("#f0bd94", 0, 0, 32, 16); r("#5a3820", 8, 8, 8, 3); r("#5a3820", 9, 11, 2, 1); r("#5a3820", 14, 11, 1, 1);
    r("#ffffff", 9, 12, 1, 1); r("#3b2314", 10, 12, 1, 1); r("#3b2314", 13, 12, 1, 1); r("#ffffff", 14, 12, 1, 1); r("#ff9a9a", 9, 13, 1, 1); r("#ff9a9a", 14, 13, 1, 1); r("#b8604e", 11, 14, 2, 1);
    // the hood is a second, bigger box with a hole for the face; a stem on top
    r("#ffd23f", 32, 0, 32, 16); r("#f5b81f", 32, 14, 32, 2); r("#e8a312", 40, 8, 8, 8); r("#ffe27a", 40, 8, 8, 1); g.clearRect(41, SKIN + 9, 6, 7); r("#8a6426", 43, 3, 2, 3); r("#a8c43c", 42, 4, 1, 1); r("#a8c43c", 45, 4, 1, 1);
    // hoodie
    r("#f5b81f", 16, 31, 24, 1); r("#e8a312", 21, 26, 6, 4); r("#ffe27a", 21, 26, 6, 1); r("#fff6d8", 22, 20, 1, 4); r("#fff6d8", 25, 20, 1, 4); r("#8a6426", 22, 24, 1, 1); r("#8a6426", 25, 24, 1, 1);
    for (const [x, y] of [[40, 16], [32, 48]]) { r("#ffd23f", x, y, 16, 14); r("#e8a312", x, y + 12, 16, 2); r("#f0bd94", x, y + 14, 16, 2); r("#f0bd94", x + 8, y, 4, 4); }
    for (const [x, y] of [[0, 16], [16, 48]]) { r("#3a4260", x, y, 16, 13); r("#2f3650", x, y + 4, 4, 9); r("#ffffff", x, y + 13, 16, 2); r("#ff9f1c", x, y + 15, 16, 1); r("#ff9f1c", x + 8, y, 4, 4); }
    // small differences from pixel to pixel, like hand-drawn skins have
    const skin = g.getImageData(0, SKIN, 64, 64);
    for (let i = 0; i < skin.data.length; i += 4) { const n = 1 - ((Math.sin(i * 12.99) * 43758.5) % 1) * .045; for (let k = 0; k < 3; k++) skin.data[i + k] *= n; }
    g.putImageData(skin, 0, SKIN);
    const load = src => new Promise(ok => { const i = new Image(); i.onload = () => ok(i); i.src = src; });
    Promise.all([EARS, CATS_FUR.cat, CATS_FUR.jake, CATS_FUR.five, ...CAT_LIGHTS].map(load)).then(([ears, bananas, jake, five, ...lights]) => {
      g.drawImage(ears, 0, 0); lights.forEach((l, i) => g.drawImage(l, ...LIGHTS[i]));
      const wearing = fur => { const t = document.createElement("canvas"), k = t.getContext("2d"); t.width = c.width; t.height = c.height; k.drawImage(c, 0, 0); k.clearRect(0, 0, 64, 32); k.drawImage(fur, 0, 0); return t; };
      done({skin: c, cat: wearing(bananas), jake: wearing(jake), five: wearing(five)});
    });
  });
  painted.then(({skin: c}) => { const f = document.querySelector("#face"); f.getContext("2d").drawImage(c, 8, SKIN + 8, 8, 8, 0, 0, 8, 8); });

  function build() {
    const S = SKIN, root = part(), all = {root};
    all.body = add(root, part([[16, 16 + S, -4, 0, -2, 8, 12, 4]]));
    all.armR = add(root, part([[40, 16 + S, -3, -2, -2, 4, 12, 4]], -5, 2)); all.armL = add(root, part([[32, 48 + S, -1, -2, -2, 4, 12, 4]], 5, 2));
    add(root, part([[0, 16 + S, -2, 0, -2, 4, 12, 4]], -1.95, 12)); add(root, part([[16, 48 + S, -2, 0, -2, 4, 12, 4]], 1.95, 12));
    all.head = add(root, part([[0, S, -4, -8, -4, 8, 8, 8]]));
    const hood = add(all.head, part([[32, S, -4, -8, -4, 8, 8, 8]], 0, .42, .1)); hood.size = [1.12, 1.1, 1.12];

    const widths = [3.4, 2.8, 2, 1], ear = [...widths.map((w, i) => [0, 40, -w / 2, -.85 * (i + 1), 0, w, .85, 1]), ...widths.slice(0, 3).map((w, i) => [0, 48, -(w - 1.2) / 2, -.85 * (i + 1), -.12, w - 1.2, .85, .2])];
    all.ears = add(all.head, part([], 0, -8.42)); all.earL = add(all.ears, part(ear)); all.earR = add(all.ears, part(ear));

    // Three cats in the shape of Minecraft's own, painted in other colors: Bananas, Jakes Cat and 5wdis Cat
    const cat = () => {
      const m = {root: add(root, part()), glows: [], on: [], off: []}, whole = m.all = add(m.root, part());
      m.head = add(whole, part([[0, 0, -2.5, -2, -3, 5, 4, 5], [0, 24, -1.5, 0, -4, 3, 2, 2], [0, 10, -2, -3, 0, 1, 1, 2], [6, 10, 1, -3, 0, 1, 1, 2]]));
      m.lids = add(m.head, part([[24, 24, -2.5, -1, -3.05, 2, 1, .1], [24, 24, .5, -1, -3.05, 2, 1, .1]]));
      m.body = add(whole, part([[20, 0, -2, 3, -8, 4, 16, 6]]));
      m.legs = [0, 1, 2, 3].map(i => add(whole, part([i < 2 ? [40, 0, -1, 0, 0, 2, 10, 2] : [8, 13, -1, 0, 1, 2, 6, 2]])));
      m.tail = add(whole, part([[0, 15, -.5, 0, 0, 1, 8, 1]])); m.tip = add(m.tail, part([[4, 15, -.5, 0, 0, 1, 8, 1]], 0, 7.6));
      // Christmas lights: one wire winds around the body four times, another one hangs in front of the chest
      const wire = (to, b, pos, rot) => { const w = add(to, part(b, ...pos)); w.rot = rot; w.light = 1; }, tilt = .178, spots = [];
      const bulbs = (to, list) => { for (let c = 0; c < 4; c++) {
        const mine = list.filter((_, i) => i % 4 === c), make = (v, w, h) => add(to, part(mine.map(([x, y, z]) => [c * 8, v, x - w / 2, y - h / 2, z - w / 2, w, h, w])));
        const on = make(0, 1, 1.2), off = make(8, 1, 1.2), glow = make(16, 1.9, 2.1); on.light = off.light = 2; glow.light = 3; on.color = off.color = glow.color = c; m.on.push(on, glow); m.off.push(off);
      } };
      const around = m.around = add(m.body, part()), chest = m.chest = add(whole, part());
      for (let turn = 0; turn < 4; turn++) {
        const y = 4.4 + turn * 3.6, across = [[0, 26, -2.25, -.2, -.2, 4.5, .4, .4]], along = [[0, 26, -.2, -.2, -3.2, .4, .4, 6.4]];
        wire(around, across, [0, y + .36, -1.95], [0, 0, tilt]); wire(around, along, [2.05, y + 1.26, -5], [tilt, 0, 0]);
        wire(around, across, [0, y + 2.16, -8.05], [0, 0, -tilt]); wire(around, along, [-2.05, y + 3.06, -5], [-tilt, 0, 0]);
        spots.push([turn % 2 ? -.8 : .8, y + .5, -1.5], [2.5, y + 1, -3.5], [2.5, y + 1.55, -6.5], [0, y + 2.2, -8.5], [-2.5, y + 2.8, -6.5], [-2.5, y + 3.35, -3.5]);
      }
      bulbs(around, spots);
      wire(chest, [[0, 26, -1.4, -.2, -.2, 2.8, .4, .4]], [1.25, .35, 0], [0, 0, -.41]); wire(chest, [[0, 26, -1.4, -.2, -.2, 2.8, .4, .4]], [-1.25, .35, 0], [0, 0, .41]);
      wire(chest, [[0, 26, 2.2, -.4, 0, .4, .4, 4], [0, 26, -2.6, -.4, 0, .4, .4, 4]], [0, 0, 0], [0, 0, 0]);
      bulbs(chest, [[-2.4, .4, -.3], [-1.2, 1, -.4], [0, 1.5, -.4], [1.2, 1, -.4], [2.4, .4, -.3]]);
      return m;
    };
    all.cats = {cat: cat(), jake: cat(), five: cat()};
    return all;
  }

  // The cat lives on your head, visits a shoulder now and then, and sits in your arms while you hold it.
  const HOP = .6, between = (a, b) => a + Math.random() * (b - a);
  const life = () => {
    const l = {from: "head", to: "head", side: 1, at: -9, routine: 4.5, next: 10, held: false, petted: 9};
    /** How much it is at a place, from 0 to 1. */
    l.on = place => { const t = ease(l.at, 0, HOP); return (l.to === place ? t : 0) + (l.from === place ? 1 - t : 0); };
    l.hop = to => { l.from = l.to; l.to = to; l.at = 0; if (to === "head") l.routine = 0; if (to === "shoulder") { l.side = Math.random() < .5 ? 1 : -1; l.next = between(12, 22); } else l.next = Math.random() < .5 ? 22 : 40; };
    l.pet = () => { l.petted = l.petted < 1.8 ? .25 : 0; };
    l.step = time => {
      l.at += time; l.routine += time; l.petted += time;
      if (l.at < HOP) return;
      if (l.held !== (l.to === "arms")) l.hop(l.held ? "arms" : "head");
      else if (!l.held && (l.next -= time) < 0) l.hop(l.to === "head" ? "shoulder" : "head");
    };
    l.at = HOP; return l;
  };

  /** Sits and looks around, lies down, rolls onto its back, paws at the air, rolls on and sits up again. */
  function move(m, clock, l, c) {
    const routine = l.routine, side = c ? 2.7 + .8 * l.on("head") : 2.7, breath = sin(clock * 1.6) * .03;
    m.earL.pos = [side, .1, -1]; m.earL.rot = [0, -.15, .2 + breath + .28 * twitch(clock, 4.3, 0)];
    m.earR.pos = [-side, .1, -1]; m.earR.rot = [0, .15, -.2 - breath - .28 * twitch(clock, 5.9, 2.1)];
    m.armR.rot = [sin(clock * 1.2) * .05, 0, .06 + sin(clock * 1.7) * .03]; m.armL.rot = [-sin(clock * 1.2) * .05, 0, -.06 - sin(clock * 1.7) * .03];

    if (!c) return;
    const arms = l.on("arms"), shoulder = l.on("shoulder"), head = l.on("head"), rock = sin(clock * 1.3) * .03;
    [[m.armR, -1], [m.armL, 1]].forEach(([arm, s]) => { arm.rot = [mix(arm.rot[0], ARMS.x + rock, arms), mix(0, ARMS.y * s, arms), mix(arm.rot[2], 0, arms)]; });
    m.arms = arms; m.shoulder = shoulder;
    const hop = sin(PI * ease(l.at, 0, HOP)), spots = [
      [head, times(local(m.head), at(0, -8.36, 0))],
      [shoulder, at(7.1 * l.side, .1, -.3, 0, .8)],
      [arms, at(...ARMS.cat.slice(0, 3), ARMS.cat[3], ARMS.cat[4])]];
    const spot = Array.from({length: 12}, (_, i) => spots.reduce((v, [w, q]) => v + w * q[i], 0)), scale = .6 * head + .48 * shoulder + .62 * arms;
    for (let i = 0; i < 3; i++) { const long = Math.hypot(spot[i], spot[i + 4], spot[i + 8]) || 1; for (let k = 0; k < 3; k++) spot[i + k * 4] *= scale / long; }
    spot[3] += hop * 2 * l.side * (l.to === "shoulder" || l.from === "shoulder"); spot[7] -= hop * 4; spot[11] -= hop * 7 * (l.to === "arms" || l.from === "arms");
    c.root.matrix = spot;
    const t = routine % 18, lying = Math.min(1, (ease(t, 6, 7) - ease(t, 16, 17)) * head + arms), roll = PI * (ease(t, 7.8, 9) + ease(t, 13.8, 15)) * head;
    const back = Math.max(0, 1 - abs(roll - PI) / PI), playing = back * back, breathe = sin(clock * 2.4), petted = ease(l.petted, 0, .25) - ease(l.petted, 1.8, 2.3), MIDDLE = 21;
    // The body is a box, so its middle has to rise while it rolls over an edge.
    c.all.pos = [sin(roll) * 1.2, MIDDLE - 24 - (3 * abs(cos(roll)) + 2 * abs(sin(roll)) - 3), 0]; c.all.rot = [0, 0, roll + playing * .12 * sin(clock * 3.1)];
    c.body.pos = [0, mix(8, 16, lying) - MIDDLE, mix(-5, -10, lying)]; c.body.rot = [mix(PI / 4, PI / 2, lying), 0, 0]; c.body.size = [1 + .02 * breathe, 1, 1 + .015 * breathe];
    c.head.pos = [0, mix(mix(11.7, 17.4, lying), 20.4, playing) - MIDDLE, mix(-8, -9, lying)];
    c.head.rot = [mix(.1 * lying, -.25, back) + .04 * breathe + .05 * arms - .22 * petted,
      (sin(clock * .7) + sin(clock * 1.13)) * .3 * (1 - arms) * (1 - .6 * lying) * (1 - petted) + (ARMS.look + .18 * sin(clock * .8)) * arms + playing * .3 * sin(clock * 1.9) + .1 * petted * sin(clock * 3.4),
      .1 * sin(clock * .9) * (1 - petted) + l.side * .16 * shoulder * (.5 + .5 * sin(clock * .5)) + playing * .2 * sin(clock * 1.4) + petted * .28 * sin(clock * 4.2)];
    c.lids.hide = !(petted > .35 || back > .8 && clock % 5 < 3 || clock % 3.7 < .14 || clock % 5.3 < .1);
    c.legs.forEach((leg, i) => {
      const front = i < 2, side = i % 2 ? -1 : 1, paws = (front ? -.35 : .3) + .45 * sin(clock * 5.2 + i * 1.7);
      leg.pos = [mix(front ? 1.2 : 1.1, front ? 1.2 : 1.7, lying) * side, mix(mix(front ? 14.2 : 21, front ? 21.9 : 20.9, lying), front ? 18.1 : 22, back) - MIDDLE, mix(mix(front ? -7 : 1, front ? -1 : 8, lying), front ? -5 : 5, back)];
      leg.rot = [mix(front ? mix(-.157, -PI / 2, lying) : -PI / 2, paws, back), 0, back * side * -.25];
      if (front && back <= 0) leg.pos[1] -= petted * (1 - lying) * .7 * Math.max(0, side * sin(clock * 6)); // kneads
    });
    c.chest.pos = [0, mix(15.5, 19.2, lying) - MIDDLE, mix(-8.9, -7.4, lying)];
    const sway = sin(clock * 2.2);
    c.tail.pos = [0, mix(23, 21, lying) - MIDDLE, mix(6, 8.4, lying)]; c.tail.rot = [mix(1.728, 1.45, lying) + .75 * petted, .3 * sway + .5 * lying, 0];
    c.tip.rot = [mix(.94, .1, lying) - .5 * petted + .12 * sway, 0, .45 * sin(clock * 2.2 - .9)];
    // The colors take turns.
    const lit = i => (Math.floor(clock * 1.4) + i) % 2 === 0; for (const b of c.on) b.hide = !lit(b.color); for (const b of c.off) b.hide = lit(b.color);
  }

  // 3x4 matrices: where the part's axes and middle end up
  const local = p => {
    const [a, b, c] = p.rot, [sa, ca, sb, cb, sc, cc] = [sin(a), cos(a), sin(b), cos(b), sin(c), cos(c)], [x, y, z] = p.size;
    const r = [cc * cb * x, (cc * sb * sa - sc * ca) * y, (cc * sb * ca + sc * sa) * z, p.pos[0], sc * cb * x, (sc * sb * sa + cc * ca) * y, (sc * sb * ca - cc * sa) * z, p.pos[1], -sb * x, cb * sa * y, cb * ca * z, p.pos[2]];
    return r;
  };
  const times = (m, r) => {
    const o = [];
    for (let i = 0; i < 3; i++) for (let j = 0; j < 4; j++) o.push(m[i * 4] * r[j] + m[i * 4 + 1] * r[4 + j] + m[i * 4 + 2] * r[8 + j] + (j === 3 ? m[i * 4 + 3] : 0));
    return o;
  };

  const place = (m, p) => times(m, p.matrix || local(p));
  const at = (x, y, z, turn = 0, size = 1) => local({pos: [x, y, z], rot: [0, turn, 0], size: [size, size, size]});
  /** Holding the cat: how the arms bend, and where the cat lies [x, y, z, turn, size]. */
  const ARMS = {x: -.75, y: .55, cat: [1.2, 6.5, -5.4, -PI / 2, 1], look: 1.25};

  /** @param view how close to look: {y: middle, zoom: pixels of a skin that fit in the height, turn: true to turn slowly} */
  return function (canvas, view) {
    const gl = canvas.getContext("webgl", {alpha: true, antialias: true}), m = build();
    const self = {ears: true, cat: "cat", lights: 0, life: life(), lookX: 0, lookY: 0, spin: 0, draw() {}};
    if (!gl) return self;
    const shader = (type, text) => { const s = gl.createShader(type); gl.shaderSource(s, text); gl.compileShader(s); return s; };
    const program = gl.createProgram();
    gl.attachShader(program, shader(gl.VERTEX_SHADER, "attribute vec4 p,t;varying vec4 v;void main(){gl_Position=p;v=t;}"));
    gl.attachShader(program, shader(gl.FRAGMENT_SHADER, "precision mediump float;uniform sampler2D s;uniform float f,g;varying vec4 v;void main(){vec4 c=texture2D(s,v.xy);if(c.a<.5)discard;float a=f>0.?smoothstep(.01,.24,gl_FragCoord.y/f):1.;if(g>0.){gl_FragColor=vec4(c.rgb*g*a,0.);return;}gl_FragColor=vec4(a*(c.rgb*(vec3(.62,.56,.66)+vec3(.52,.48,.36)*v.z)+(c.rgb*.7+.12)*vec3(1.,.28,.42)*v.w),a);}"));
    gl.linkProgram(program); gl.useProgram(program);
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    for (const [name, size, at] of [["p", 4, 0], ["t", 4, 16]]) { const a = gl.getAttribLocation(program, name); gl.enableVertexAttribArray(a); gl.vertexAttribPointer(a, size, gl.FLOAT, false, 32, at); }
    const fade = gl.getUniformLocation(program, "f"), glow = gl.getUniformLocation(program, "g"), size = p => p.mesh.length / 5 * 8 + p.kids.reduce((s, k) => s + size(k), 0), out = new Float32Array(size(m.root)), T = new Float32Array(18);
    gl.bufferData(gl.ARRAY_BUFFER, out, gl.DYNAMIC_DRAW); gl.enable(gl.DEPTH_TEST);
    let area = [canvas.clientWidth, canvas.clientHeight]; new ResizeObserver(() => { area = [canvas.clientWidth, canvas.clientHeight]; }).observe(canvas);
    let ready = false, before = 0, yaw = -.45, pitch = 0;
    const furs = {}; let worn = "cat"; // Bananas is "cat", Jakes Cat is "jake", 5wdis Cat is "five"
    painted.then(all => { for (const which of ["five", "jake", "cat"]) {
      gl.bindTexture(gl.TEXTURE_2D, furs[which] = gl.createTexture());
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, all[which]);
      for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.NEAREST], [gl.TEXTURE_MAG_FILTER, gl.NEAREST], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
      } ready = true;
    });
    self.draw = now => {
      const dpr = Math.min(1.5, devicePixelRatio) * Quality.scale, w = Math.round(area[0] * dpr), h = Math.round(area[1] * dpr);
      if (!ready || !w || !h) return;
      if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
      const step = Math.min(.1, (now - before) / 1000); before = now; self.life.step(step);
      const clock = now / 1000, follow = 1 - Math.exp(-step * 7);
      m.head.rot = [pitch * .8, self.lookX * .25, 0];
      move(m, clock, self.life, m.cats[self.cat]);
      if (self.cat && self.cat !== worn) gl.bindTexture(gl.TEXTURE_2D, furs[worn = self.cat]);
      yaw += ((self.lookX * .7 + self.spin + (view.turn ? sin(clock * .45) * .5 : 0)) - yaw) * follow; pitch += (self.lookY * .35 - pitch) * follow;
      let n = 0; const low = view.fade ? ease(m.arms || 0, 0, 1) : 0, scale = 2 / (view.zoom + 3 * low), middle = view.y + 5.4 * low + 1.6 * (view.fade ? m.shoulder || 0 : 0), far = 90, tilt = .16 + pitch * .3, wide = scale * h / w;
      const glows = [], walk = (p, mat, late) => {
        if (p.hide || p.light && !self.lights || p === m.ears && !self.ears || p === m.cats.cat.root && self.cat !== "cat" || p === m.cats.jake.root && self.cat !== "jake" || p === m.cats.five.root && self.cat !== "five") return;
        if (p.light === 3 && !late) { glows.push([p, mat]); return; } // light comes on top of everything else
        const a = place(mat, p), q = p.mesh, [tu, tv] = p.light ? LIGHTS[self.lights - 1] : [0, 0];
        for (let i = 0; i < q.length; i += 30) { // one side of a box: turn it, then see how the light falls on it
          for (let k = 0; k < 6; k++) { const o = i + k * 5, x = q[o], y = q[o + 1], z = q[o + 2]; T[k * 3] = a[0] * x + a[1] * y + a[2] * z + a[3]; T[k * 3 + 1] = a[4] * x + a[5] * y + a[6] * z + a[7]; T[k * 3 + 2] = a[8] * x + a[9] * y + a[10] * z + a[11]; }
          const ex = T[3] - T[0], ey = T[4] - T[1], ez = T[5] - T[2], fx = T[6] - T[0], fy = T[7] - T[1], fz = T[8] - T[2], X = ey * fz - ez * fy, Y = ez * fx - ex * fz, Z = ex * fy - ey * fx, l = (Z > 0 ? -1 : 1) * (Math.sqrt(X * X + Y * Y + Z * Z) || 1);
          const key = Math.max(0, (-.50 * X - .66 * Y - .56 * Z) / l), rim = Math.max(0, (.93 * X + .12 * Y - .1 * Z) / l) ** 1.5 * .55;
          for (let k = 0; k < 6; k++) { const o = i + k * 5, z = T[k * 3 + 2], W = 1 + z / far; out[n++] = T[k * 3] * wide; out[n++] = -T[k * 3 + 1] * scale; out[n++] = z / 100 * W; out[n++] = W; out[n++] = (q[o + 3] + tu) / 64; out[n++] = (q[o + 4] + tv) / TALL; out[n++] = p.light > 1 ? 1 : key; out[n++] = p.light > 1 ? 0 : rim; }
        }
        for (const k of p.kids) walk(k, a);
      };
      const [sy, cy, sx, cx] = [sin(yaw), cos(yaw), sin(tilt), cos(tilt)];
      // look from the front, a bit from above
      const eye = [cy, 0, sy, 0, sy * sx * -1, cx, cy * sx, 0, -sy * cx, -sx, cy * cx, 0];
      eye[7] = -cx * middle; eye[11] = sx * middle;
      walk(m.root, eye); const solid = n; for (const [p, mat] of glows) walk(p, mat, true);
      gl.viewport(0, 0, w, h); gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
      gl.uniform1f(fade, view.fade ? h : 0); gl.uniform1f(glow, 0); gl.bufferSubData(gl.ARRAY_BUFFER, 0, out.subarray(0, n)); gl.drawArrays(gl.TRIANGLES, 0, solid / 8);
      if (n > solid) { gl.uniform1f(glow, .8); gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE); gl.depthMask(false); gl.drawArrays(gl.TRIANGLES, solid / 8, (n - solid) / 8); gl.depthMask(true); gl.disable(gl.BLEND); }
    };
    return self;
  };
})();

{
  const canvas = $("#bigcat"), big = Cat3D(canvas, {y: -7.4, zoom: 27, turn: true, fade: true});
  let seen = false, held = null, rolling = false; // rolling: it hops onto the head first
  const eyes = new IntersectionObserver(([e]) => { const was = seen; seen = e.isIntersecting; if (seen && !was) requestAnimationFrame(frame); });
  const frame = now => { big.draw(now); if (rolling && big.life.to === "head" && big.life.at > 1) { rolling = false; big.life.routine = 5.9; } if (seen && !calm) requestAnimationFrame(frame); };
  eyes.observe(canvas);
  if (calm) setTimeout(() => big.draw(3000), 400);
  addEventListener("pointermove", e => {
    if (!seen) return;
    const p = Place(canvas), b = {left: p.x, top: p.y - scrollY, width: p.w, height: p.h};
    if (held !== null) { big.spin -= (e.clientX - held) / 90; held = e.clientX; }
    else { big.lookX = Math.max(-1, Math.min(1, -(e.clientX - b.left - b.width / 2) / b.width)); big.lookY = Math.max(-1, Math.min(1, (e.clientY - b.top - b.height / 2) / b.height)); }
  }, {passive: true});
  canvas.onpointerdown = e => { held = e.clientX; canvas.setPointerCapture(e.pointerId); };
  canvas.onpointerup = canvas.onpointercancel = () => { held = null; };
  // Bananas, Jakes Cat or 5wdis Cat
  const pick = $("#pick"), choose = b => { big.cat = b.dataset.cat; for (const o of pick.querySelectorAll("button")) { o.classList.toggle("on", o === b); o.ariaPressed = o === b; } slide(pick, b); if (calm) big.draw(3000); };
  pick.onclick = e => { const b = e.target.closest("button"); if (b) choose(b); };
  new ResizeObserver(() => slide(pick, pick.querySelector(".on"))).observe(pick);
  // Christmas lights
  const lights = $("#lights"), light = b => { big.lights = +b.dataset.light; for (const o of lights.querySelectorAll("button")) { o.classList.toggle("on", o === b); o.ariaPressed = o === b; } slide(lights, b); if (calm) big.draw(3000); };
  lights.onclick = e => { const b = e.target.closest("button"); if (b) light(b); };
  new ResizeObserver(() => slide(lights, lights.querySelector(".on"))).observe(lights); light(lights.querySelector(".on"));
  // Petting the cat
  $("#pet").onclick = () => { const b = canvas.getBoundingClientRect(); canvas.onclick({clientX: b.left + b.width / 2, clientY: b.top + b.height * .3}); };
  canvas.onclick = e => {
    const b = canvas.parentNode.getBoundingClientRect(); big.life.pet(); if (calm) { big.life.petted = 1; big.draw(3000); }
    for (let i = 0; i < 7; i++) {
      const h = document.createElement("i"); h.className = "heart"; h.style.cssText = `left:${e.clientX - b.left + (Math.random() - .5) * 90}px;top:${e.clientY - b.top + (Math.random() - .5) * 40}px;--s:${.6 + Math.random()};--x:${(Math.random() - .5) * 120}px;animation-delay:${i * 70}ms`;
      h.onanimationend = () => h.remove(); if (!calm) canvas.parentNode.append(h);
    }
  };
  // Pick it up with the button or the same key as in the menu
  const hold = $("#hold"), carry = on => { big.life.held = on; hold.textContent = on ? "Put it down" : "Pick it up"; hold.ariaPressed = on; if (calm) { big.life.hop(on ? "arms" : "head"); big.life.at = 1; big.draw(3000); } };
  hold.onclick = () => carry(!big.life.held);
  addEventListener("catkey", () => { if (seen) carry(!big.life.held); });
  const home = () => { if (big.life.held) carry(false); if (big.life.to !== "head") { big.life.next = 0; return false; } return big.life.at >= .6; };
  // Continue from the pose it is in, so it never jumps.
  $("#roll").onclick = () => { if (!home() && !calm) { rolling = true; return; } if (calm) { big.life.routine = 11.4; big.draw(3000); return; } const t = big.life.routine % 18; if (t < 6 || t > 17) big.life.routine = 5.9; else if (t < 7.8) big.life.routine = 7.8; else if (t > 9 && t < 13.8) big.life.routine = 13.8; else if (t >= 15 && t < 16) big.life.routine = 7.8; };
  $("#sit").onclick = () => { rolling = false; home(); if (calm) { big.life.routine = 4.5; big.draw(3000); return; } const t = big.life.routine % 18; if (t > 7 && t < 7.8) big.life.routine = 16; else if (t > 9 && t < 13.8) big.life.routine = 13.8; };
}
