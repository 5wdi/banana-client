// A small block world at sunset, made from scratch: own terrain, own textures, own light. Walk, jump, break and place.
const BlockWorld = canvas => {
  const X = 80, Z = 80, Y = 44, SEA = 12, CH = 16, blocks = new Uint8Array(X * Y * Z);
  const [AIR, GRASS, DIRT, STONE, SAND, LOG, LEAF, PINK, PLANK, BANANA_BLOCK, FLOWER, ROSE, WEED, WATER] = Array(14).keys();
  const inside = (x, y, z) => x >= 0 && z >= 0 && x < X && z < Z && y >= 0 && y < Y;
  const get = (x, y, z) => inside(x, y, z) ? blocks[x + X * (z + Z * y)] : y < 0 ? STONE : AIR, set = (x, y, z, b) => { if (inside(x, y, z)) blocks[x + X * (z + Z * y)] = b; };
  const hard = (x, y, z) => { const b = get(x, y, z); return b > 0 && b < FLOWER; };
  const hash = (x, z) => { const s = Math.sin(x * 127.1 + z * 311.7) * 43758.5453; return s - Math.floor(s); };
  const noise = (x, z) => { const i = Math.floor(x), j = Math.floor(z), a = x - i, b = z - j, u = a * a * (3 - 2 * a), v = b * b * (3 - 2 * b); return (hash(i, j) * (1 - u) + hash(i + 1, j) * u) * (1 - v) + (hash(i, j + 1) * (1 - u) + hash(i + 1, j + 1) * u) * v; };

  // --- the land: a lake in a valley, hills around it ---
  const top = [];
  for (let z = 0; z < Z; z++) for (let x = 0; x < X; x++) {
    const lake = Math.hypot((x - 38) / 21, (z - 40) / 15), rim = Math.max(Math.abs(x - 40), 40 - z) / 40;
    let h = 13.4 + 6 * noise(x / 13, z / 13) * Math.min(1, Math.max(0, lake - .8)) + 2 * noise(x / 5 + 40, z / 5) * Math.min(1, Math.max(0, lake - .9)) + 13 * Math.max(0, rim - .5) ** 1.6 * (1 + noise(x / 7, z / 7 + 30));
    if (lake < 1) h = 13 - 6 * (1 - lake) ** .7;
    h = Math.min(Y - 14, Math.floor(h)); top[x + X * z] = h;
    for (let y = 0; y <= h; y++) set(x, y, z, h <= SEA ? (y > h - 3 ? SAND : STONE) : y === h ? (h > 24 ? STONE : GRASS) : y > h - 4 ? DIRT : STONE);
    for (let y = h + 1; y <= SEA - 1; y++) set(x, y, z, WATER);
    const r = hash(x + 9, z + 5), field = noise(x / 6 + 9, z / 6);
    if (get(x, h, z) === GRASS) { if (r > .965) set(x, h + 1, z, field > .5 ? FLOWER : ROSE); else if (r > .76 && field > .35) set(x, h + 1, z, WEED); }
  }
  const tree = (x, z, kind) => {
    const h = top[x + X * z], tall = 4 + Math.floor(hash(x, z) * 3); if (get(x, h, z) !== GRASS) return;
    for (let y = -3; y <= 2; y++) for (let a = -3; a <= 3; a++) for (let b = -3; b <= 3; b++) { const wide = y < -2 ? 1.6 : y < 1 ? 2.9 : y < 2 ? 2.1 : 1.1; if (Math.hypot(a, b) + hash(x + a * 7 + y, z + b * 3) * .5 < wide && !hard(x + a, h + tall + y + 1, z + b)) set(x + a, h + tall + y + 1, z + b, kind); }
    for (let y = 1; y <= tall; y++) set(x, h + y, z, LOG);
  };
  for (let i = 0, spots = []; i < 900; i++) {
    const x = 4 + Math.floor(hash(i, 1) * 72), z = 4 + Math.floor(hash(i, 2) * 72);
    if (Math.hypot(x - 40, z - 62) < 7 || Math.abs(x - 38) < 9 && z > 44 && z < 66 || spots.some(s => Math.hypot(s[0] - x, s[1] - z) < 6.5) || top[x + X * z] > 23) continue;
    spots.push([x, z]); tree(x, z, noise(x / 11 + 5, z / 11) > .5 ? PINK : LEAF);
  }
  tree(30, 57, PINK); tree(48, 56, PINK);
  for (let z = 45; z < 56; z++) for (const x of [38, 39]) { set(x, SEA, z, PLANK); if (z % 4 === 1) for (let y = SEA - 1; y > 5 && !hard(x, y, z); y--) set(x, y, z, LOG); }
  for (const [x, y, z] of [[44, 1, 57], [45, 1, 57], [44, 2, 57]]) set(x, top[44 + X * 57] + y, z, BANANA_BLOCK);

  // --- textures, 16 x 16 pixels each ---
  const art = document.createElement("canvas"), g = art.getContext("2d"); art.width = 256; art.height = 16;
  const px = (tile, paint) => { for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const c = paint(x, y, hash(x + tile * 31, y + 7), hash((x >> 1) + tile * 17, (y >> 1) + 3)); if (c) { g.fillStyle = `rgb(${c.map(v => Math.round(v)).join()})`; g.fillRect(tile * 16 + x, y, 1, 1); } } };
  const tone = (c, n, a) => c.map(v => v * (1 - a / 2 + n * a)), G = [126, 178, 62], D = [134, 92, 60];
  px(0, (x, y, n, m) => tone(G, n * .6 + m * .4, .3)); px(1, (x, y, n, m) => y < 3 + (hash(x, 4) * 3 | 0) ? tone(G, n, .26) : tone(D, n * .5 + m * .5, .36)); px(2, (x, y, n, m) => tone(D, n * .5 + m * .5, .36));
  px(3, (x, y, n, m) => tone([132, 128, 140], m * .7 + n * .3, .3)); px(4, (x, y, n) => tone([236, 210, 150], n, .13));
  px(5, (x, y, n) => tone([104, 72, 48], hash(x, 2) * .7 + n * .3, x % 4 ? .3 : .7)); px(6, (x, y, n) => tone([176, 134, 84], (Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)) | 0) % 2 * .7 + n * .3, .3));
  px(7, (x, y, n, m) => m > .86 ? [44, 84, 34] : tone([92, 148, 54], n, .55)); px(8, (x, y, n, m) => m > .88 ? [196, 74, 112] : tone([250, 142, 176], n, .32)); px(9, (x, y, n) => tone([196, 146, 88], n * .5 + hash(1, y >> 2) * .5, y % 4 === 3 ? .1 : .24).map(v => y % 4 === 3 ? v * .68 : v));
  px(10, (x, y, n) => { // the logo in a frame
    if (!(x % 15 && y % 15)) return [255, 196, 48];
    const c = BANANA.substr((Math.floor((y - 1.5) * 3.08) * 40 + Math.floor((x - 1.5) * 3.08)) * 3, 3);
    return x > 1 && x < 15 && y > 1 && c.length === 3 && c[0] !== "." ? [...c].map(v => parseInt(v, 16) * 17) : tone([74, 50, 34], n, .2);
  });
  const plant = (tile, petal) => px(tile, (x, y, n) => { if ((x === 7 || x === 8 && y > 11) && y > 7 || y === 11 && x === 9 || y === 12 && x === 6) return tone([86, 144, 48], n, .3); const d = Math.hypot(x - 7, y - 5); return d < 1.2 ? [255, 246, 190] : d < 3.3 && n > .12 ? tone(petal, n, .2) : null; });
  plant(11, [255, 206, 54]); plant(12, [255, 104, 156]); px(13, (x, y, n) => hash(x, 8) > .42 && y > 15 - 11 * hash(x, 5) ? tone([128, 180, 62], y / 16, .5) : null); px(14, () => [255, 210, 63]);
  // top, bottom, sides
  const TILE = {[GRASS]: [0, 2, 1], [DIRT]: [2, 2, 2], [STONE]: [3, 3, 3], [SAND]: [4, 4, 4], [LOG]: [6, 6, 5], [LEAF]: [7, 7, 7], [PINK]: [8, 8, 8], [PLANK]: [9, 9, 9], [BANANA_BLOCK]: [10, 10, 10], [FLOWER]: 11, [ROSE]: 12, [WEED]: 13};

  const self = {x: 40.5, y: 15, z: 61.5, yaw: 0, pitch: 0, speed: 0, target: null, menu: true, w: 0, h: 0, step() {}, draw() {}, hit() {}};
  const gl = canvas.getContext("webgl", {alpha: false, antialias: false});
  if (!gl) return self;
  const SKY = `
uniform vec3 E,R,U,F;uniform vec2 S;uniform float now;
const vec3 sun=vec3(-.2425,.1358,-.9606);
float h2(vec2 p){p=fract(p*vec2(123.34,456.21));p+=dot(p,p+45.32);return fract(p.x*p.y);}
vec3 sky(vec3 d){
  float s=max(0.,dot(d,sun)),y=max(0.,d.y);
  vec3 c=mix(mix(vec3(.80,.36,.46),vec3(1.,.66,.33),pow(s,2.)),mix(vec3(.50,.25,.52),vec3(.90,.40,.40),s*s),smoothstep(0.,.26,y));
  c=mix(c,vec3(.17,.12,.36),smoothstep(.14,.85,y));
  return c+vec3(1.,.55,.18)*pow(s,8.)*.35+vec3(1.,.78,.4)*pow(s,60.)*.45;
}
vec3 bright(vec3 d,vec3 c){vec3 a=normalize(cross(sun,vec3(0,1,0))),b=cross(a,sun);vec2 q=abs(vec2(dot(d,a),dot(d,b)));return dot(d,sun)>0.&&max(q.x,q.y)<.062?vec3(1.,.95,.74):c;}
`;
  const world = shaders(gl, `precision highp float;attribute vec3 p;attribute vec2 uv;attribute vec2 l;varying vec2 t,v;varying vec4 m;${SKY}
void main(){vec3 d=p-E;float z=dot(d,F),far=length(d);t=uv;v=l;d/=far;m=vec4(sky(vec3(d.x,max(d.y,.01),d.z)),1.-exp(-pow(far/46.,2.2)));gl_Position=vec4(dot(d,R)*S.x,dot(d,U)*S.y,(z*200.1-20.)/199.9,z);}`, `precision mediump float;varying vec2 t,v;varying vec4 m;uniform sampler2D T;
void main(){vec4 c=texture2D(T,t);if(c.a<.5)discard;gl_FragColor=vec4(mix(c.rgb*(vec3(.66,.52,.68)*v.x+vec3(1.02,.66,.36)*v.y),m.rgb,m.a),1.);}`);
  const water = shaders(gl, `precision highp float;attribute vec3 p;varying vec3 w;${SKY}
void main(){vec3 d=p-E;float z=dot(d,F);w=p;gl_Position=vec4(dot(d,R)*S.x,dot(d,U)*S.y,(z*200.1-20.)/199.9,z);}`, `precision highp float;varying vec3 w;${SKY}
void main(){
  vec3 d=w-E;float far=length(d);d/=far;vec2 q=floor(w.xz*8.)/8.;
  vec2 k=vec2(sin(q.x*2.1+now*1.3+sin(q.y*1.7+now*.7)*2.),cos(q.y*2.6-now*1.1+sin(q.x*1.3)*2.))*.034+(h2(q+floor(now*3.)*.01)-.5)*.045;
  vec3 r=reflect(d,normalize(vec3(k.x,1.,k.y)));r.y=abs(r.y);
  vec3 c=bright(r,sky(r));float f=.38+.6*pow(1.-max(0.,-d.y),2.);
  c=mix(vec3(.16,.16,.34),c,f);gl_FragColor=vec4(mix(c,sky(vec3(d.x,.01,d.z)),1.-exp(-pow(far/50.,2.4))),.9);
}`);
  const air = shaders(gl, "attribute vec2 p;varying vec2 q;void main(){q=p;gl_Position=vec4(p,.99999,1.);}", `precision highp float;varying vec2 q;${SKY}
float cloud(vec2 p){vec2 i=floor(p/7.),f=floor(i/3.);return step(.60,h2(f)*.62+h2(i)*.38);}
void main(){
  vec3 d=normalize(F+R*q.x/S.x+U*q.y/S.y);vec3 c=bright(d,sky(d));
  if(d.y>.35&&h2(floor(d.xz/d.y*70.))>.993)c+=.45*smoothstep(.35,.7,d.y);
  if(d.y>.03){float a=smoothstep(.03,.16,d.y);vec2 go=vec2(now*.7,0.);float s=max(0.,dot(d,sun));
    float hi=cloud(E.xz+d.xz/d.y*31.+go),lo=cloud(E.xz+d.xz/d.y*28.+go);
    c=mix(c,mix(vec3(.96,.72,.76),vec3(1.,.86,.62),s*s),hi*a*.8);c=mix(c,mix(vec3(.80,.50,.64),vec3(1.,.70,.50),s*s),lo*a*.85);}
  gl_FragColor=vec4(c,1.);
}`);
  const picture = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, picture); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, art); gl.generateMipmap(gl.TEXTURE_2D);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST_MIPMAP_LINEAR); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);

  // --- walls you can see, with soft corners and shadows ---
  const FACES = [[[0, 1, 0], [[0, 1, 1], [1, 1, 1], [1, 1, 0], [0, 1, 0]], 1, .62], [[0, -1, 0], [[0, 0, 0], [1, 0, 0], [1, 0, 1], [0, 0, 1]], .5, 0], [[0, 0, 1], [[0, 0, 1], [1, 0, 1], [1, 1, 1], [0, 1, 1]], .86, .06], [[0, 0, -1], [[1, 0, 0], [0, 0, 0], [0, 1, 0], [1, 1, 0]], .8, .7], [[1, 0, 0], [[1, 0, 1], [1, 0, 0], [1, 1, 0], [1, 1, 1]], .74, .05], [[-1, 0, 0], [[0, 0, 0], [0, 0, 1], [0, 1, 1], [0, 1, 0]], .82, .55]];
  const UV = [[0, 1], [1, 1], [1, 0], [0, 0]], DARK = [.5, .68, .85, 1], sun = [-.62, .5, -.6];
  const FLAT = [0, 1, 2, 0, 2, 3], FLIP = [1, 2, 3, 1, 3, 0], AO = [0, 0, 0, 0];
  const NEAR = FACES.map(([n, corners]) => { const [i, j] = [0, 1, 2].filter(k => !n[k]); return corners.map(c => { const p = [0, 0, 0], q = [0, 0, 0], r = [0, 0, 0]; p[i] = r[i] = c[i] * 2 - 1; q[j] = r[j] = c[j] * 2 - 1; return [...p, ...q, ...r]; }); });
  const lit = (x, y, z) => { for (let i = 1; i < 26; i++) { const Yy = y + sun[1] * i * .9; if (Yy > Y) return 1; if (hard(Math.floor(x + sun[0] * i * .9), Math.floor(Yy), Math.floor(z + sun[2] * i * .9))) return 0; } return 1; };
  function mesh(cx, cz) {
    const sides = [[], [], [], [], [], []], sea = [];
    for (let z = cz * CH; z < cz * CH + CH; z++) for (let x = cx * CH; x < cx * CH + CH; x++) for (let y = 0; y < Y; y++) {
      const b = get(x, y, z); if (!b) continue;
      if (b === WATER) { if (get(x, y + 1, z) === AIR) for (const i of [0, 1, 2, 0, 2, 3]) { const c = FACES[0][1][i]; sea.push(x + c[0], y + .86, z + c[2]); } continue; }
      if (b >= FLOWER) {
        const s = lit(x + .5, y + .5, z + .5) * .6, out = sides[0];
        for (const [a0, b0, a1, b1] of [[.1, .1, .9, .9], [.9, .9, .1, .1], [.1, .9, .9, .1], [.9, .1, .1, .9]]) { const q = [[a0, 0, b0], [a1, 0, b1], [a1, 1, b1], [a0, 1, b0]]; for (const i of [0, 1, 2, 0, 2, 3]) out.push(x + q[i][0], y + q[i][1] * .92, z + q[i][2], (TILE[b] + .01 + UV[i][0] * .98) / 16, .01 + UV[i][1] * .98, .55 + .45 * q[i][1], s); }
        continue;
      }
      for (let f = 0; f < 6; f++) {
        const [n, corners, shade, direct] = FACES[f], nx = x + n[0], ny = y + n[1], nz = z + n[2];
        if (nx < 0 || nz < 0 || nx >= X || nz >= Z || ny < 0 || hard(nx, ny, nz)) continue;
        const out = sides[f], tile = TILE[b][f < 2 ? f : 2], s = direct && lit(nx + .5, ny + .5, nz + .5) * direct, ao = AO;
        for (let i = 0; i < 4; i++) { const k = NEAR[f][i], a = hard(nx + k[0], ny + k[1], nz + k[2]), e = hard(nx + k[3], ny + k[4], nz + k[5]); ao[i] = DARK[a && e ? 0 : 3 - a - e - hard(nx + k[6], ny + k[7], nz + k[8])]; }
        const flip = ao[0] + ao[2] < ao[1] + ao[3];
        for (let q = 0; q < 6; q++) { const i = (flip ? FLIP : FLAT)[q], c = corners[i]; out.push(x + c[0], y + c[1], z + c[2], (tile + .01 + UV[i][0] * .98) / 16, .01 + UV[i][1] * .98, shade * ao[i], s * ao[i]); }
      }
    }
    return {sides, sea};
  }
  const chunks = [], seaBuffer = gl.createBuffer(); let seaCount = 0;
  const upload = (c, list) => { gl.bindBuffer(gl.ARRAY_BUFFER, c.buffer); const all = new Float32Array(list.reduce((n, l) => n + l.length, 0)); let at = 0; c.parts = list.map(l => { all.set(l, at); const part = [at / 7, l.length / 7]; at += l.length; return part; }); gl.bufferData(gl.ARRAY_BUFFER, all, gl.STATIC_DRAW); };
  // Built a piece at a time, so the page never stops for it.
  { const sea = []; let n = 0; const all = X / CH * (Z / CH), piece = () => {
    const until = performance.now() + 7;
    do { const cx = n % (X / CH), cz = Math.floor(n / (X / CH)), m = mesh(cx, cz), c = {cx, cz, buffer: gl.createBuffer()}; upload(c, m.sides); chunks.push(c); for (const v of m.sea) sea.push(v); n++; } while (n < all && performance.now() < until);
    if (n < all) setTimeout(piece, 8); else { gl.bindBuffer(gl.ARRAY_BUFFER, seaBuffer); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(sea), gl.STATIC_DRAW); seaCount = sea.length / 3; }
  }; piece(); }
  const change = (x, y, z, b) => { set(x, y, z, b); for (const c of chunks) if (x >= c.cx * CH - 1 && x <= c.cx * CH + CH && z >= c.cz * CH - 1 && z <= c.cz * CH + CH) upload(c, mesh(c.cx, c.cz).sides); };

  // --- walking ---
  const floor = (x, z, y) => { for (let v = Math.min(Y - 1, Math.floor(y)); v >= 0; v--) if (hard(Math.floor(x), v, Math.floor(z))) return v + 1; return 0; };
  const free = (x, y, z) => { for (const a of [-.28, .28]) for (const b of [-.28, .28]) for (const h of [.05, 1.5]) if (hard(Math.floor(x + a), Math.floor(y + h), Math.floor(z + b))) return false; return true; };
  self.y = floor(self.x, self.z, 30); let fall = 0, eyeY = self.y, bits = [];
  self.step = (dt, ahead, side, jump) => {
    const swim = get(Math.floor(self.x), Math.floor(self.y + .4), Math.floor(self.z)) === WATER, len = Math.hypot(ahead, side) || 1, v = swim ? 2.4 : 4.3, s = Math.sin(self.yaw), c = Math.cos(self.yaw), px0 = self.x, pz0 = self.z;
    const go = (dx, dz) => { const nx = Math.max(3, Math.min(X - 3, self.x + dx)), nz = Math.max(3, Math.min(Z - 3, self.z + dz)); if (free(nx, self.y, nz)) { self.x = nx; self.z = nz; } else if (free(nx, self.y + 1, nz) && free(self.x, self.y + 1, self.z)) { self.x = nx; self.z = nz; self.y = Math.floor(self.y + 1.001); fall = 0; } };
    go((s * ahead + c * side) / len * v * dt, 0); go(0, (-c * ahead + s * side) / len * v * dt);
    const under = Math.max(...[-.28, .28].flatMap(a => [-.28, .28].map(b => floor(self.x + a, self.z + b, self.y + .1)))), ground = self.y <= under + .001;
    if (swim) fall = jump ? 3 : Math.max(-1.2, fall - 6 * dt); else if (ground && jump) fall = 8.2; else if (!ground) fall -= 25 * dt;
    self.y += fall * dt; if (self.y <= under) { self.y = under; if (fall < 0) fall = 0; }
    self.speed += (Math.hypot(self.x - px0, self.z - pz0) / Math.max(dt, .001) - self.speed) * Math.min(1, dt * 9);
    eyeY += (self.y - eyeY) * Math.min(1, dt * (fall ? 30 : 13)); if (Math.abs(eyeY - self.y) > 1.2) eyeY = self.y;
    for (const b of bits) { b.v[1] -= 18 * dt; b.p = b.p.map((q, i) => q + b.v[i] * dt); b.life -= dt; if (hard(...b.p.map(Math.floor))) b.v = [0, 0, 0]; } bits = bits.filter(b => b.life > 0);
  };
  const look = () => { const s = Math.sin(self.yaw), c = Math.cos(self.yaw), a = Math.sin(self.pitch), b = Math.cos(self.pitch); return {E: [self.x, eyeY + 1.62 + (self.lift || 0), self.z], R: [c, 0, s], U: [-s * a, b, c * a], F: [s * b, a, -c * b]}; };
  let lens = [1, 1];
  /** The block under the mouse, at most 6 blocks away. */
  self.aim = (mx, my) => {
    const {E, R, U, F} = look(), d = [0, 1, 2].map(i => F[i] + R[i] * mx / lens[0] + U[i] * my / lens[1]), l = Math.hypot(...d), cell = E.map(Math.floor), step = d.map(Math.sign), next = d.map((v, i) => v ? ((v > 0 ? cell[i] + 1 : cell[i]) - E[i]) / (v / l) : 1e9), each = d.map(v => v ? Math.abs(l / v) : 1e9);
    self.target = null;
    for (let i = 0; i < 24; i++) { const a = next[0] < next[1] ? (next[0] < next[2] ? 0 : 2) : next[1] < next[2] ? 1 : 2; if (next[a] > 6) return; const before = [...cell]; cell[a] += step[a]; next[a] += each[a]; const b = get(...cell); if (b && b !== WATER) { self.target = {cell, before, b}; return; } }
  };
  self.hit = place => {
    const t = self.target; if (!t) return false;
    if (place) { const [x, y, z] = t.b >= FLOWER ? t.cell : t.before; if (Math.abs(x + .5 - self.x) < .8 && Math.abs(z + .5 - self.z) < .8 && y > self.y - 1 && y < self.y + 2) return false; change(x, y, z, BANANA_BLOCK); return true; }
    const [x, y, z] = t.cell; if (y < 2) return false;
    const tile = Array.isArray(TILE[t.b]) ? TILE[t.b][2] : TILE[t.b];
    for (let i = 0; i < 26; i++) bits.push({p: [x + Math.random(), y + Math.random(), z + Math.random()], v: [(Math.random() - .5) * 5, Math.random() * 5 + 1, (Math.random() - .5) * 5], life: .5 + Math.random() * .5, tile, u: Math.random() * .75, w: Math.random() * .75});
    change(x, y, z, AIR); if (get(x, y + 1, z) >= FLOWER && get(x, y + 1, z) < WATER) change(x, y + 1, z, AIR);
    return true;
  };

  const loose = gl.createBuffer(), quad = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, quad); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
  // With the menu open the world is drawn small and blurred, both on the graphics card.
  const BLUR = shaders(gl, "attribute vec2 p;varying vec2 q;void main(){q=p*.5+.5;gl_Position=vec4(p,0.,1.);}", `precision mediump float;varying vec2 q;uniform sampler2D T;uniform vec2 s;
void main(){vec3 c=texture2D(T,q).rgb*.16;for(int i=0;i<12;i++){float a=float(i)*2.4,r=.9+float(i)*.36;c+=texture2D(T,q+vec2(cos(a),sin(a))*r*s).rgb*.07;}gl_FragColor=vec4(c*1.02,1.);}`);
  const shot = gl.createTexture(), deep = gl.createRenderbuffer(), into = gl.createFramebuffer(); let shotW = 0, shotH = 0;
  const small = (w, h) => {
    gl.bindFramebuffer(gl.FRAMEBUFFER, into); if (shotW === w && shotH === h) return; shotW = w; shotH = h;
    gl.bindTexture(gl.TEXTURE_2D, shot); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, w, h, 0, gl.RGBA, gl.UNSIGNED_BYTE, null); for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
    gl.bindRenderbuffer(gl.RENDERBUFFER, deep); gl.renderbufferStorage(gl.RENDERBUFFER, gl.DEPTH_COMPONENT16, w, h); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, shot, 0); gl.framebufferRenderbuffer(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.RENDERBUFFER, deep);
  };
  const point = (s, list, stride) => { for (let i = 0; i < 4; i++) gl.disableVertexAttribArray(i); let at = 0; for (const [n, size] of list) { const l = s.a(n); gl.enableVertexAttribArray(l); gl.vertexAttribPointer(l, size, gl.FLOAT, false, stride * 4, at * 4); at += size; } };
  const WORLD = [["p", 3], ["uv", 2], ["l", 2]], spot = (list, x, y, z, s, tile, u, w, light) => { for (const [n, corners, shade] of FACES) for (const i of [0, 1, 2, 0, 2, 3]) { const c = corners[i]; list.push(x + c[0] * s[0], y + c[1] * s[1], z + c[2] * s[2], (tile + u + UV[i][0] * .2) / 16, w + UV[i][1] * .2, shade * light, .25 * light); } };
  let drawn = 0; const front = (a, b) => a.far - b.far;
  self.draw = now => {
    const cw = self.w, ch = self.h; if (!cw || !ch) return;
    if (self.menu && now - drawn < 31) return; drawn = now; // blurred: 30 pictures a second look the same
    const q = self.menu ? 1 / 4 : Math.min(devicePixelRatio, Math.sqrt(8e5 / Math.max(1, cw * ch))) * Quality.scale, w = Math.max(2, Math.round(cw * q)), h = Math.max(2, Math.round(ch * q));
    if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
    if (self.menu) small(w, h); else gl.bindFramebuffer(gl.FRAMEBUFFER, null);
    gl.bindTexture(gl.TEXTURE_2D, picture); gl.viewport(0, 0, w, h); lens = [1.32 * h / w, 1.32]; if (w < h) lens = [1.5, 1.5 * w / h];
    const v = look(), use = s => { gl.useProgram(s.p); for (const k of "ERUF") gl.uniform3fv(s.u[k], v[k]); gl.uniform2fv(s.u.S, lens); if (s.u.now) gl.uniform1f(s.u.now, now / 1000 % 3600); };
    gl.enable(gl.DEPTH_TEST); gl.enable(gl.CULL_FACE); gl.disable(gl.BLEND); gl.clear(gl.DEPTH_BUFFER_BIT | gl.COLOR_BUFFER_BIT);
    use(world);
    for (const c of chunks) { const dx = c.cx * CH + 8 - v.E[0], dy = 16 - v.E[1], dz = c.cz * CH + 8 - v.E[2]; c.far = dx * v.F[0] + dy * v.F[1] + dz * v.F[2]; c.out = c.far < -18 || Math.abs(dx * v.R[0] + dz * v.R[2]) > Math.max(0, c.far) / lens[0] + 24; }
    chunks.sort(front); // near ones first, so hidden walls cost nothing
    for (const c of chunks) if (!c.out) { gl.bindBuffer(gl.ARRAY_BUFFER, c.buffer); point(world, WORLD, 7);
      const x = c.cx * CH, z = c.cz * CH, see = [true, true, v.E[2] > z, v.E[2] < z + CH, v.E[0] > x, v.E[0] < x + CH]; // sides that face away are skipped
      for (let f = 0, from = 0, n = 0; f <= 6; f++) { if (f < 6 && see[f]) { if (!n) from = c.parts[f][0]; n += c.parts[f][1]; } else if (n) { gl.drawArrays(gl.TRIANGLES, from, n); n = 0; } } }
    const list = [];
    for (const b of bits) spot(list, ...b.p, Array(3).fill(.14 * Math.min(1, b.life * 3)), b.tile, b.u, b.w, 1);
    if (self.target && !self.menu) { const [x, y, z] = self.target.cell, t = .018, o = -.004, k = 1.008; for (const a of [0, 1, 2]) for (const m of [0, 1]) for (const n of [0, 1]) { const p = [x + o, y + o, z + o], s = [t, t, t]; s[a] = k; p[(a + 1) % 3] += m * (k - t); p[(a + 2) % 3] += n * (k - t); spot(list, ...p, s, 14, .4, .4, 1.5); } }
    if (list.length) { gl.bindBuffer(gl.ARRAY_BUFFER, loose); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(list), gl.DYNAMIC_DRAW); point(world, WORLD, 7); gl.drawArrays(gl.TRIANGLES, 0, list.length / 7); }
    gl.depthFunc(gl.LEQUAL); use(air); gl.bindBuffer(gl.ARRAY_BUFFER, quad); point(air, [["p", 2]], 2); gl.drawArrays(gl.TRIANGLES, 0, 3); gl.depthFunc(gl.LESS);
    gl.enable(gl.BLEND); gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA); gl.disable(gl.CULL_FACE); use(water); gl.bindBuffer(gl.ARRAY_BUFFER, seaBuffer); point(water, [["p", 3]], 3); gl.drawArrays(gl.TRIANGLES, 0, seaCount);
    if (self.menu) { gl.bindFramebuffer(gl.FRAMEBUFFER, null); gl.disable(gl.BLEND); gl.disable(gl.DEPTH_TEST); gl.useProgram(BLUR.p); gl.uniform2f(BLUR.u.s, 1 / w, 1 / h); gl.bindTexture(gl.TEXTURE_2D, shot); gl.bindBuffer(gl.ARRAY_BUFFER, quad); point(BLUR, [["p", 2]], 2); gl.drawArrays(gl.TRIANGLES, 0, 3); }
  };
  return self;
};
