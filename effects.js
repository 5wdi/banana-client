// The effects from the "Coming soon" page: waving letters, sliding pills and ripples.
const calm = matchMedia("(prefers-reduced-motion: reduce)").matches;
const $ = q => document.querySelector(q), $$ = q => [...document.querySelectorAll(q)];
const isWhite = () => document.documentElement.classList.contains("white");

/** Where something is on the page. Measured once and kept, because measuring in every frame is slow. */
const Place = (() => {
  let kept = new Map();
  const forget = () => { kept = new Map(); };
  addEventListener("resize", forget); new ResizeObserver(forget).observe(document.body); document.fonts.ready.then(forget);
  return el => { let b = kept.get(el); if (!b) { const r = el.getBoundingClientRect(); kept.set(el, b = {x: r.left + scrollX, y: r.top + scrollY, w: r.width, h: r.height}); } return b; };
})();
/** Runs once per frame while scrolling. */
const onScroll = run => { let due = false; const go = () => { due = false; run(); }; const ask = () => { if (!due) { due = true; requestAnimationFrame(go); } }; addEventListener("scroll", ask, {passive: true}); addEventListener("resize", ask); };

/** Every letter moves up and lights up a moment after the one before it. */
function wave(el) {
  const text = el.textContent;
  let n = 0;
  el.setAttribute("aria-label", text);
  if (!/^H\d$/.test(el.tagName)) el.setAttribute("role", "img");
  el.replaceChildren(...text.split(" ").flatMap((word, i) => {
    const w = document.createElement("span");
    w.className = "word";
    w.ariaHidden = "true";
    for (const letter of word) {
      const s = document.createElement("span");
      s.textContent = s.dataset.l = letter;
      s.style.setProperty("--n", -n++);
      w.append(s);
    }
    n++;
    return i ? [" ", w] : [w];
  }));
}
$$(".wave").forEach(wave);
// Letters you can't see stand still, that keeps the page smooth.
const sight = new IntersectionObserver(list => { for (const e of list) e.target.classList.toggle("away", !e.isIntersecting); });
$$(".wave").forEach(e => sight.observe(e));

/** Moves the yellow pill in a row of buttons behind the chosen one. */
function slide(row, chosen) {
  const pill = row.querySelector(".pill");
  for (const b of row.querySelectorAll("a,button")) b.classList.toggle("on", b === chosen);
  pill.style.width = chosen.offsetWidth + "px";
  pill.style.height = chosen.offsetHeight + "px";
  pill.style.transform = `translate(${chosen.offsetLeft}px,${chosen.offsetTop}px)`;
}

// A click spreads over whatever was clicked.
document.addEventListener("pointerdown", e => {
  const el = e.target.closest?.(".btn,.card,.choice");
  if (!el || calm) return;
  const box = el.getBoundingClientRect(), r = document.createElement("span"), size = box.width * 2.2;
  r.className = "ripple";
  r.style.cssText = `left:${e.clientX - box.left}px;top:${e.clientY - box.top}px;width:${size}px;height:${size}px`;
  r.onanimationend = () => r.remove();
  el.append(r);
});

// Which section is on screen
{
  const nav = $("#nav"), links = [...nav.querySelectorAll("a")], parts = links.map(l => $(l.hash));
  let now;
  const look = () => {
    const at = innerHeight * .4;
    let link = links[0];
    links.forEach((l, i) => { if (Place(parts[i]).y - scrollY < at) link = l; });
    if (link === now) return;
    now = link;
    slide(nav, link);
    nav.scrollTo({left: link.offsetLeft - nav.clientWidth / 2 + link.offsetWidth / 2, behavior: calm ? "auto" : "smooth"});
  };
  const again = () => { now = null; look(); };
  onScroll(look);
  addEventListener("resize", again);
  document.fonts.ready.then(again);
  look();
}

// The client and the PC tilt up from the table while you scroll to them.
{
  const tilts = $$("[data-tilt]"), was = new Map(), go = () => {
    for (const el of tilts) {
      const p = calm ? 1 : Math.max(0, Math.min(1, (innerHeight * 1.02 - Place(el).y + scrollY) / (innerHeight * .74))), e = 1 - (1 - p) ** 2;
      if (was.get(el) === e) continue;
      was.set(el, e); el.firstElementChild.style.transform = e === 1 ? "" : `perspective(1500px) rotateX(${(1 - e) * +el.dataset.tilt}deg) scale(${.84 + .16 * e})`;
    }
  };
  onScroll(go); go();
}
// A soft light under the mouse on every panel.
document.addEventListener("pointermove", e => { const el = e.target.closest?.(".glass"); if (el) { const b = Place(el); el.style.setProperty("--gx", e.pageX - b.x + "px"); el.style.setProperty("--gy", e.pageY - b.y + "px"); } }, {passive: true});
// Whatever is off the screen stops moving, so it costs nothing.
{
  const eyes = new IntersectionObserver(list => { for (const e of list) e.target.classList.toggle("off", !e.isIntersecting); }, {rootMargin: "60px"});
  for (const el of $$(".dots,.scan,.pulse,#stage")) eyes.observe(el);
}
