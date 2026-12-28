// The light behind the page, the sparks, and the cubes that build a banana, a shield, an arrow and a star while you scroll.
// Everything is drawn into one picture, so the browser has only one big layer to move.
function shaders(gl, vertex, fragment) {
  const p = gl.createProgram();
  for (const [type, text] of [[gl.VERTEX_SHADER, vertex], [gl.FRAGMENT_SHADER, fragment]]) {
    const s = gl.createShader(type); gl.shaderSource(s, text); gl.compileShader(s);
    if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) console.error(gl.getShaderInfoLog(s));
    gl.attachShader(p, s);
  }
  gl.linkProgram(p); gl.useProgram(p);
  const u = {}, known = {};
  for (let i = gl.getProgramParameter(p, gl.ACTIVE_UNIFORMS); i--;) { const n = gl.getActiveUniform(p, i).name; u[n] = gl.getUniformLocation(p, n); }
  return {p, u, a: n => known[n] ??= gl.getAttribLocation(p, n)};
}
// Not reaching what the screen can show (60, 120, 144...)? Then the 3D is drawn a bit smaller until it does.
const Quality = {scale: 1, frame: 1000 / 60};
if (!calm) {
  let last = 0, times = [], slow = 0;
  const count = now => {
    requestAnimationFrame(count);
    if (last) times.push(now - last); last = now;
    if (times.length < 60) return;
    times.sort((a, b) => a - b);
    const quick = times[12], middle = times[30]; times = [];
    if (quick > 5) Quality.frame = Math.min(Quality.frame, quick);
    slow = middle < 120 && middle > Quality.frame * 1.3 ? slow + 1 : 0; // over 120 means the page is just in the background
    if (slow === 2 && Quality.scale > .55) { Quality.scale -= .15; slow = 0; }
  };
  setTimeout(() => requestAnimationFrame(count), 2500);
}

{
  const rnd = (i, k) => { const s = Math.sin(i * 127.1 + k * 311.7) * 43758.5453; return s - Math.floor(s); };
  /** Turns a flat picture into rounded blocks: the further from the edge, the thicker. Only the outside is kept. */
  function solid(w, h, color, thick) {
    const deep = Array.from({length: h}, (_, y) => Array.from({length: w}, (_, x) => color(x, y) ? 1 : 0)), at = (x, y) => deep[y]?.[x] || 0;
    for (let ring = 1; ring < 9; ring++) { const more = []; for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) if (at(x, y) === ring && Math.min(at(x - 1, y), at(x + 1, y), at(x, y - 1), at(x, y + 1)) >= ring) more.push([x, y]); for (const [x, y] of more) deep[y][x] = ring + 1; }
    const z = (x, y) => at(x, y) ? Math.round(thick * Math.sqrt(1 - (1 - Math.min(1, at(x, y) / 8)) ** 2)) : -1, out = [];
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) for (let d = z(x, y), i = -d; i <= d && d >= 0; i++)
      if (Math.abs(i) === d || Math.abs(i) > Math.min(z(x - 1, y), z(x + 1, y), z(x, y - 1), z(x, y + 1))) out.push([x - w / 2 + .5, y - h / 2 + .5, i, ...color(x, y)]);
    return out.map((v, i) => [rnd(i, 9), v]).sort((a, b) => a[0] - b[0]).map(v => v[1]);
  }
  const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t), Y = [1, .84, .27], O = [1, .57, .09], P = [1, .36, .58], W = [1, .97, .86];
  const near = (x, y, ax, ay, bx, by) => { const t = Math.max(0, Math.min(1, ((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / ((bx - ax) ** 2 + (by - ay) ** 2))); return Math.hypot(x - ax - t * (bx - ax), y - ay - t * (by - ay)); };
  const shapes = {
    banana: solid(40, 40, (x, y) => { const c = BANANA.substr((y * 40 + x) * 3, 3); return x >= 0 && x < 40 && c[0] !== "." && c.length === 3 ? [...c].map(v => (parseInt(v, 16) / 15) ** 1.15) : null; }, 6),
    shield: solid(32, 36, (x, y) => {
      const u = Math.abs(x - 15.5), side = y < 15 ? 15 : 15 * Math.sqrt(Math.max(0, 1 - ((y - 15) / 21) ** 2)) ** 1.15;
      if (u > side || y < 3 - u * .28) return null;
      return Math.min(near(x, y, 8, 17, 13.5, 23), near(x, y, 13.5, 23, 23, 11)) < 2 ? W : mix(mix(Y, O, y / 36), P, u > side - 2 ? .35 : 0);
    }, 5),
    arrow: solid(34, 38, (x, y) => { const u = Math.abs(x - 16.5); return y < 15 && u < 5 || y >= 13 && y < 28 && u < 28 - y ? mix(Y, O, y / 28) : y > 31 && u < 16 || y > 26 && u < 16 && u > 11.5 ? mix(O, P, .45) : null; }, 4),
    star: solid(40, 40, (x, y) => {
      const big = Math.abs(x - 17) ** .62 + Math.abs(y - 21) ** .62, small = Math.abs(x - 33) ** .62 + Math.abs(y - 6) ** .62;
      return big < 17.5 ** .62 ? mix(W, mix(Y, O, y / 40), Math.min(1, big / 3.2)) : small < 6.6 ** .62 ? P : null;
    }, 5)};
  // Blocks that stay hidden at every angle the shape turns to go to the end of the list.
  for (const name in shapes) {
    const list = shapes[name], seen = new Uint8Array(list.length), G = 132, depth = new Float32Array(G * G);
    for (const y of [-1.05, -.7, -.35, 0, .35, .7, 1.05]) for (const x of [-.4, -.12, .16]) {
      const cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y); depth.fill(-99);
      const at = list.map(v => { const z = v[0] * -sy + v[1] * sx * cy + v[2] * cx * cy; return [Math.round((v[0] * cy + v[1] * sx * sy + v[2] * cx * sy) * 2 + G / 2), Math.round((v[1] * cx - v[2] * sx) * 2 + G / 2), z]; });
      for (const [a, b, z] of at) for (let j = -1; j < 1; j++) for (let i = -1; i < 1; i++) { const o = (b + j) * G + a + i; if (z > depth[o]) depth[o] = z; }
      at.forEach(([a, b, z], n) => { if (seen[n]) return; for (let j = -1; j < 1; j++) for (let i = -1; i < 1; i++) if (z > depth[(b + j) * G + a + i] - 2.2) seen[n] = 1; });
    }
    shapes[name] = [...list.filter((_, n) => seen[n]), ...list.filter((_, n) => !seen[n])]; shapes[name].seen = seen.reduce((a, b) => a + b, 0);
  }
  const AMBIENT = 28, SPARKS = 34, TRAIL = 36, N = Math.max(...Object.values(shapes).map(s => s.length)) + AMBIENT;
  const data = list => { // x y z size r g b per cube; size 0 means it isn't part of the shape
    const f = new Float32Array(N * 7);
    for (let i = AMBIENT; i < N; i++) f.set(list && list[i - AMBIENT] ? [...list[i - AMBIENT].slice(0, 3), 1, ...list[i - AMBIENT].slice(3)] : [0, 0, 0, 0, ...Y], i * 7);
    for (let i = 0; i < AMBIENT; i++) f.set([0, 0, 0, 0, ...[Y, O, P][i % 3]], i * 7);
    return f;
  };
  const c = $("#sky"), gl = c.getContext("webgl", {alpha: false, antialias: false}), inst = gl?.getExtension("ANGLE_instanced_arrays");
  if (inst) {
    const LIGHT = shaders(gl, "attribute vec2 v;void main(){gl_Position=vec4(v,0.,1.);}", `precision highp float;
uniform vec2 r;uniform float t,s,w;uniform vec3 L;uniform vec2 m;
float h(vec2 p){p=fract(p*vec2(123.34,456.21));p+=dot(p,p+45.32);return fract(p.x*p.y);}
float n(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*f*(f*(f*6.-15.)+10.);return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+vec2(1,1)),f.x),f.y);}
float fbm(vec2 p){float a=.5,v=0.;for(int i=0;i<4;i++){v+=a*n(p);p=mat2(1.6,1.2,-1.2,1.6)*p;a*=.5;}return v;}
void main(){
  vec2 q=gl_FragCoord.xy/r,k=vec2(r.x/r.y,1.),p=(q-.5)*k;
  vec2 b=p*.85+vec2(0.,-(s+8.9)*.32);
  float x=fbm(b*1.1+vec2(t*.035,-t*.02)),y=fbm(b*1.2+x*2.3+vec2(5.2,1.3-t*.045)),f=fbm(b*.8+vec2(x,y)*1.7+t*.02);
  float silk=exp(-pow((f-.5)*13.,2.)),fine=exp(-pow((f-.56)*42.,2.)),body=smoothstep(.36,.72,y);
  float light=exp(-length((q-L.xy)*k)*2.6)*L.z,mouse=exp(-length((q-m)*k)*5.);
  vec3 yel=vec3(1.,.74,.16),ora=vec3(1.,.42,.06),pin=vec3(1.,.2,.42),vio=vec3(.30,.10,.52);
  vec3 tone=mix(pin,mix(ora,yel,smoothstep(.45,.65,x)),smoothstep(.34,.56,y));
  float e=silk*(.25+.75*body)*(.62+.9*light)+fine*body*.4;
  vec3 d=vec3(.030,.018,.046)+vio*.26*smoothstep(.3,.7,x)+pin*.10*smoothstep(.45,.75,y)+tone*e*.86+mix(pin*.6+ora*.4,yel,light*light)*light*.40+mix(pin,yel,.6)*mouse*.09;
  d*=1.-.35*smoothstep(.35,1.05,length(p));
  vec3 l=mix(vec3(1.,.985,.945),mix(vec3(1.,.72,.78),vec3(1.,.83,.36),smoothstep(.35,.6,y)),clamp(e*1.25+light*.5+mouse*.2,0.,.85));
  gl_FragColor=vec4(mix(d,l,w)+(h(gl_FragCoord.xy+t)-.5)/160.,1.);
}`);
    const SHOW = shaders(gl, "attribute vec2 v;varying vec2 q;void main(){q=v*.5+.5;gl_Position=vec4(v,.9999,1.);}", `precision highp float;varying vec2 q;uniform sampler2D T;
float h(vec2 p){return fract(sin(dot(p,vec2(12.9898,78.233)))*43758.5453);}
void main(){gl_FragColor=vec4(texture2D(T,q).rgb+(h(gl_FragCoord.xy)-.5)/90.,1.);}`);
    const SPARK = shaders(gl, `precision highp float;attribute vec4 d;uniform vec2 r;uniform float now,px;varying float a;
void main(){
  vec2 p;float s;
  if(d.w<0.){float up=fract(now/(9.+11.*d.y)+d.x*7.);p=vec2(d.x+.02*sin(now/1.7+d.z),1.05-1.1*up)*r;s=6.+13.*d.y;a=max(0.,sin(up*3.1416)*(.45+.55*sin(now/.6+d.z*2.4)));}
  else{float age=(now-d.w)/.9;p=d.xy+vec2(d.z*age,-34.*age);s=9.;a=age>=0.&&age<1.?.8*(1.-age):0.;}
  gl_Position=vec4(p.x/r.x*2.-1.,1.-p.y/r.y*2.,0.,1.);gl_PointSize=a>0.?s*px:0.;
}`, "precision mediump float;varying float a;void main(){float l=length(gl_PointCoord-.5)*2.;float g=max(0.,1.-l);gl_FragColor=vec4(vec3(1.,.82+.1*g,.25+.4*g*g),a*g*(.35+.65*g)*1.3);}");
    const LOOK = `precision highp float;varying vec3 vc,vn,vp;varying float vg;uniform float w;
void main(){
  vec3 n=normalize(vn),e=abs(vp);float edge=max(min(e.x,e.y),max(min(e.x,e.z),min(e.y,e.z)));
  float key=max(0.,dot(n,normalize(vec3(-.5,-.75,.55)))),rim=max(0.,dot(n,normalize(vec3(.95,.3,.05)))),front=max(0.,n.z);
  float shine=pow(max(0.,dot(n,normalize(vec3(-.32,-.42,.85)))),26.);
  vec3 c=vc*(.34+.78*key+.34*front)+vc*vec3(1.,.35,.3)*rim*.5+vec3(1.,.9,.65)*shine*.28;
  c=mix(c,c*c*.75,smoothstep(.80,.98,edge)*.5);
  c=mix(c,vc*1.25+.08,vg*.55);
  gl_FragColor=vec4(c,1.);
}`;
    const FLY = shaders(gl, `precision highp float;
attribute vec3 p,n;attribute vec4 A,B,s;attribute vec3 ca,cb;
uniform vec2 r;uniform float now,k,roll;uniform vec3 CA,CB,mouse;uniform mat3 MA,MB;
varying vec3 vc,vn,vp;varying float vg;
mat3 spin(vec3 a){vec3 c=cos(a),s=sin(a);return mat3(c.y*c.z,c.y*s.z,-s.y,s.x*s.y*c.z-c.x*s.z,s.x*s.y*s.z+c.x*c.z,s.x*c.y,c.x*s.y*c.z+s.x*s.z,c.x*s.y*s.z-s.x*c.z,c.x*c.y);}
void main(){
  float d=s.w*.42,q=clamp((k-d)/.58,0.,1.);q=q*q*q*(q*(q*6.-15.)+10.);
  float up=fract(now/(16.+16.*s.y)+s.x*7.+roll*(.12+.3*s.z)),there=step(s.w,-.5);
  vec3 drift=vec3((s.x+.03*sin(now*.5+s.z*30.))*r.x,(1.1-1.2*up)*r.y,0.);float small=there*(6.+17.*s.z*s.z)*min(1.,.3+r.x/1700.)*sin(up*3.1416);
  vec3 la=MA*(A.xyz*CA.z),lb=MB*(B.xyz*CB.z);float fa=1500./(1500.-la.z),fb=1500./(1500.-lb.z);
  float ia=step(.5,A.w),ib=step(.5,B.w);
  vec3 pa=mix(drift,vec3(CA.xy+la.xy*fa,la.z),ia),pb=mix(drift,vec3(CB.xy+lb.xy*fb,lb.z),ib);
  float za=mix(small,CA.z*fa,ia),zb=mix(small,CB.z*fb,ib),in_=mix(ia,ib,q),go=sin(q*3.1416);
  vec3 o=mix(pa,pb,q)+go*vec3(cos(s.x*40.+q*3.),sin(s.y*40.+q*3.),s.z*2.-1.)*(90.+190.*s.y);
  vec2 away=o.xy-mouse.xy;float f=exp(-dot(away,away)/9500.)*mouse.z*in_*(1.-there);
  o.xy+=normalize(away+.01)*f*58.*(.4+s.y);o.z+=f*150.*s.z;
  float loose=1.-in_*(1.-go);
  mat3 T=spin((s.xyz*6.28+now*(s.zxy-.3)*1.2)*there+(s.xyz-.5)*(go*9.+f*5.));
  mat3 M=mat3(mix(MA[0],MB[0],q),mix(MA[1],MB[1],q),mix(MA[2],MB[2],q));if(there>.5)M=mat3(1.);
  vec3 v=M*(T*p)*mix(za,zb,q)*(1.-.35*go);
  vn=M*(T*n);vc=mix(ca,cb,q);vp=p*2.;vg=max(there,go*.7);
  gl_Position=vec4((o.x+v.x)/r.x*2.-1.,1.-(o.y+v.y)/r.y*2.,-(o.z+v.z)/3000.,1.);
}`, LOOK);
    const STAND = shaders(gl, `precision highp float;
attribute vec3 p,n;attribute vec4 B,s;attribute vec3 cb;
uniform vec2 r;uniform vec3 CB,mouse;uniform mat3 MB;
varying vec3 vc,vn,vp;varying float vg;
mat3 spin(vec3 a){vec3 c=cos(a),s=sin(a);return mat3(c.y*c.z,c.y*s.z,-s.y,s.x*s.y*c.z-c.x*s.z,s.x*s.y*s.z+c.x*c.z,s.x*c.y,c.x*s.y*c.z+s.x*s.z,c.x*s.y*s.z-s.x*c.z,c.x*c.y);}
void main(){
  vec3 l=MB*(B.xyz*CB.z);float f=1500./(1500.-l.z);vec3 o=vec3(CB.xy+l.xy*f,l.z),P=p,m=n;
  if(mouse.z>0.){vec2 away=o.xy-mouse.xy;float g=exp(-dot(away,away)/9500.)*mouse.z;if(g>.002){mat3 T=spin((s.xyz-.5)*g*5.);P=T*p;m=T*n;o.xy+=normalize(away+.01)*g*58.*(.4+s.y);o.z+=g*150.*s.z;}}
  vec3 v=MB*P*(CB.z*f);vn=MB*m;vc=cb;vp=p*2.;vg=0.;
  gl_Position=vec4((o.x+v.x)/r.x*2.-1.,1.-(o.y+v.y)/r.y*2.,-(o.z+v.z)/3000.,1.);
}`, LOOK);

    const floats = (list, usage = gl.STATIC_DRAW) => { const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b); gl.bufferData(gl.ARRAY_BUFFER, list, usage); return b; };
    const cube = [], order = [];
    for (const axis of [0, 1, 2]) for (const side of [-1, 1]) {
      const at = cube.length / 6;
      for (const [x, y] of [[-1, -1], [1, -1], [1, 1], [-1, 1]]) { const v = [0, 0, 0], n = [0, 0, 0]; v[axis] = side / 2; n[axis] = side; v[(axis + 1) % 3] = x / 2; v[(axis + 2) % 3] = y / 2; cube.push(...v, ...n); }
      order.push(...(side > 0 ? [0, 1, 2, 0, 2, 3] : [0, 2, 1, 0, 3, 2]).map(i => at + i));
    }
    for (let side = 0; side < 8; side++) for (const axis of [0, 1, 2]) order.push(...order.slice((axis * 2 + (side >> axis & 1)) * 6, (axis * 2 + (side >> axis & 1)) * 6 + 6)); // the 3 sides that face you, for every way a shape can turn
    const box = floats(new Float32Array(cube)), index = gl.createBuffer(); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, index); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint16Array(order), gl.STATIC_DRAW);
    const seeds = new Float32Array(N * 4);
    for (let i = 0; i < N; i++) seeds.set(i < AMBIENT ? [(i * .618) % 1, (i * .755) % 1, rnd(i, 3), -1] : [rnd(i, 1), rnd(i, 2), rnd(i, 3), rnd(i, 4)], i * 4);
    const seedBuffer = floats(seeds), buffers = {none: floats(data())}, quad = floats(new Float32Array([-1, -1, 3, -1, -1, 3]));
    for (const s in shapes) buffers[s] = floats(data(shapes[s]));
    const sparks = new Float32Array((SPARKS + TRAIL) * 4).fill(0);
    for (let i = 0; i < SPARKS; i++) sparks.set([i * .6180339887 % 1, i * .7548776662 % 1, i, -1], i * 4);
    const sparkBuffer = floats(sparks, gl.DYNAMIC_DRAW);
    const attr = (l, size, stride, at, each) => { if (l < 0) return; gl.enableVertexAttribArray(l); gl.vertexAttribPointer(l, size, gl.FLOAT, false, stride * 4, at * 4); inst.vertexAttribDivisorANGLE(l, each); };
    const flat = (b, l, size) => { for (let i = 0; i < 8; i++) { gl.disableVertexAttribArray(i); inst.vertexAttribDivisorANGLE(i, 0); } gl.bindBuffer(gl.ARRAY_BUFFER, b); attr(l, size, size, 0, 0); };

    // the slow light is painted small, then stretched
    const small = gl.createTexture(), into = gl.createFramebuffer(); let sw = 0, sh = 0;
    gl.bindTexture(gl.TEXTURE_2D, small);
    for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);

    const spots = $$("[data-cubes]"), rest = {name: "none", el: null};
    let from = rest, to = rest, began = -9, mx = -999, my = -999, power = 0, first = true, white = +isWhite(), gx = .5, gy = .5, ax = .7, ay = .5, soft = 0, last = 0, lightAt = -9, drawn = -9, scrolled = -1, trail = 0, trailAt = 0;
    addEventListener("pointermove", e => {
      mx = e.clientX; my = e.clientY; power = e.pointerType === "mouse" ? 1 : .7;
      const now = performance.now();
      if (calm || e.pointerType !== "mouse" || now - trailAt < 50) return;
      trailAt = now; const i = SPARKS + trail++ % TRAIL;
      sparks.set([mx, my, (Math.random() - .5) * 40, now / 1000 % 9000], i * 4); gl.bindBuffer(gl.ARRAY_BUFFER, sparkBuffer); gl.bufferSubData(gl.ARRAY_BUFFER, i * 16, sparks.subarray(i * 4, i * 4 + 4));
    }, {passive: true});
    document.addEventListener("pointerleave", () => { power = 0; });
    const wanted = () => {
      let best = rest, off = innerHeight * .72;
      for (const el of spots) { const b = Place(el), d = Math.abs(b.y - scrollY + b.h / 2 - innerHeight / 2); if (d < off && b.w) { off = d; best = el.spot ??= {name: el.dataset.cubes, el}; } }
      return best;
    };
    const where = s => { if (!s.el) return [innerWidth / 2, innerHeight / 2, 1]; const b = Place(s.el); return [b.x + b.w / 2, b.y - scrollY + b.h / 2, Math.min(b.w, b.h) / 41]; };
    const turn = (now, name) => { // slow turning, plus a lean towards the mouse
      const y = Math.sin(now * .55) * .62 + (mx > 0 ? (mx / innerWidth - .5) * .5 : 0), x = -.12 + Math.sin(now * .4) * .1 + (my > 0 ? (my / innerHeight - .5) * -.3 : 0), z = name === "banana" ? Math.sin(now * .7) * .07 : 0;
      const [sx, cx, sy, cy, sz, cz] = [Math.sin(x), Math.cos(x), Math.sin(y), Math.cos(y), Math.sin(z), Math.cos(z)];
      return new Float32Array([cy * cz, cy * sz, -sy, sx * sy * cz - cx * sz, sx * sy * sz + cx * cz, sx * cy, cx * sy * cz + sx * sz, cx * sy * sz - sx * cz, cx * cy]);
    };
    const h2 = () => innerHeight / 2;
    const paint = ms => {
      if (!calm) requestAnimationFrame(paint);
      const now = ms / 1000, still = to === rest && from === rest;
      // Nothing but slow sparks on screen: half the frames are enough.
      if (!calm && still && scrollY === scrolled && now - drawn < .03 && wanted() === rest) return;
      const step = now - drawn; drawn = now; scrolled = scrollY;
      // Never more than 1.3 million pixels: the blocks look the same and it stays quick, on 4K too.
      const dpr = Math.min(1.25, devicePixelRatio, Math.sqrt(1.3e6 / (innerWidth * innerHeight))) * Quality.scale, w = Math.round(innerWidth * dpr), h = Math.round(innerHeight * dpr);
      if (c.width !== w || c.height !== h) { c.width = w; c.height = h; }
      const ease = s => calm ? 1 : 1 - Math.exp(-Math.min(step, 1) * s);
      let k = calm ? 1 : Math.min(1, (now - began) / (first ? 2.3 : 1.7));
      const next = wanted();
      if (k === 1) from = to;
      if (k === 1 && next !== to) { from = to; to = next; began = now; k = calm ? 1 : 0; first = from === rest && to.name === "banana" && now < 6; }
      const bob = Math.sin(now * 1.1) * 7, A = where(from), B = where(to);
      white += (isWhite() - white) * ease(6); gx += ((mx > 0 ? mx / innerWidth : .5) - gx) * ease(5); gy += ((my > 0 ? 1 - my / innerHeight : .5) - gy) * ease(5);
      soft += ((to.el ? .95 : .12) - soft) * ease(2.4); ax += (B[0] / innerWidth - ax) * ease(7); ay += (B[1] / innerHeight - ay) * ease(7);

      gl.disable(gl.DEPTH_TEST); gl.disable(gl.BLEND); gl.disable(gl.CULL_FACE); gl.bindTexture(gl.TEXTURE_2D, small);
      if (calm || now - lightAt > .045) { // the light moves slowly, 20 times a second is plenty
        lightAt = now; const W = 240, H = Math.max(1, Math.round(W * innerHeight / innerWidth));
        if (sw !== W || sh !== H) { sw = W; sh = H; gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, W, H, 0, gl.RGBA, gl.UNSIGNED_BYTE, null); gl.bindFramebuffer(gl.FRAMEBUFFER, into); gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, small, 0); }
        gl.bindFramebuffer(gl.FRAMEBUFFER, into); gl.viewport(0, 0, W, H); gl.useProgram(LIGHT.p); flat(quad, LIGHT.a("v"), 2);
        gl.uniform2f(LIGHT.u.r, W, H); gl.uniform1f(LIGHT.u.t, now % 5000); gl.uniform1f(LIGHT.u.s, scrollY / innerHeight); gl.uniform1f(LIGHT.u.w, white); gl.uniform3f(LIGHT.u.L, ax, 1 - ay, soft); gl.uniform2f(LIGHT.u.m, gx, gy);
        gl.drawArrays(gl.TRIANGLES, 0, 3); gl.bindFramebuffer(gl.FRAMEBUFFER, null);
      }
      gl.viewport(0, 0, w, h); gl.clear(gl.DEPTH_BUFFER_BIT);
      gl.useProgram(SHOW.p); flat(quad, SHOW.a("v"), 2); gl.drawArrays(gl.TRIANGLES, 0, 3);

      gl.useProgram(SPARK.p); flat(sparkBuffer, SPARK.a("d"), 4); gl.enable(gl.BLEND); gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
      gl.uniform2f(SPARK.u.r, innerWidth, innerHeight); gl.uniform1f(SPARK.u.now, now % 9000); gl.uniform1f(SPARK.u.px, dpr); gl.drawArrays(gl.POINTS, 0, SPARKS + TRAIL); gl.disable(gl.BLEND);

      gl.enable(gl.DEPTH_TEST); gl.enable(gl.CULL_FACE); gl.frontFace(gl.CW); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, index);
      const cubes = ({p, u, a}, first, count, at, faces) => { // at: where in the index list, faces: 3 or 6 sides of every cube
        gl.useProgram(p); flat(box, a("p"), 3); attr(a("p"), 3, 6, 0, 0); attr(a("n"), 3, 6, 3, 0);
        gl.bindBuffer(gl.ARRAY_BUFFER, seedBuffer); attr(a("s"), 4, 4, first * 4, 1);
        gl.bindBuffer(gl.ARRAY_BUFFER, buffers[from.name]); attr(a("A"), 4, 7, first * 7, 1); attr(a("ca"), 3, 7, first * 7 + 4, 1);
        gl.bindBuffer(gl.ARRAY_BUFFER, buffers[to.name]); attr(a("B"), 4, 7, first * 7, 1); attr(a("cb"), 3, 7, first * 7 + 4, 1);
        gl.uniform2f(u.r, innerWidth, innerHeight); gl.uniform3f(u.mouse, mx, my, power); gl.uniform3f(u.CB, B[0], B[1] + bob, B[2]); gl.uniformMatrix3fv(u.MB, false, MB);
        if (u.MA) { gl.uniform1f(u.now, now % 9000); gl.uniform1f(u.k, k); gl.uniform1f(u.roll, scrollY / innerHeight); gl.uniform3f(u.CA, A[0], A[1] + bob, A[2]); gl.uniformMatrix3fv(u.MA, false, turn(now, from.name)); }
        inst.drawElementsInstancedANGLE(gl.TRIANGLES, faces * 6, gl.UNSIGNED_SHORT, at * 2, count);
      };
      const MB = turn(now, to.name);
      if (from !== to) cubes(FLY, 0, AMBIENT + Math.max(from === rest ? 0 : shapes[from.name].length, to === rest ? 0 : shapes[to.name].length), 0, 6);
      else {
        cubes(FLY, 0, AMBIENT, 0, 6);
        if (to !== rest && Math.abs(B[1] - h2()) < h2() + B[2] * 24) { // standing still: only the blocks and the sides you can see
          const reach = B[2] * 24 + 260, touched = power > 0 && Math.abs(mx - B[0]) < reach && Math.abs(my - B[1]) < reach, side = (MB[2] > 0) + (MB[5] > 0) * 2 + (MB[8] > 0) * 4;
          cubes(STAND, AMBIENT, touched ? shapes[to.name].length : shapes[to.name].seen, touched ? 0 : 36 + side * 18, touched ? 6 : 3);
        }
      }
    };
    requestAnimationFrame(paint);
    if (calm) { for (const e of ["scroll", "resize"]) addEventListener(e, () => paint(3000), {passive: true}); new MutationObserver(() => paint(3000)).observe(document.documentElement, {attributes: true, attributeFilter: ["class"]}); }
  }
}
