/* Cinematic scenery for Safar: layered night city, moving traffic, light trails,
   street lamps, sun rays, lens flare and drifting bokeh. Pure DOM/SVG/canvas, no libraries.
   Exposes window.SafarScene = { buildScene, buildBackdrop, startBokeh }. */
(() => {
  'use strict';

  const SVG_NS = 'http://www.w3.org/2000/svg';
  let uid = 0;

  function mulberry32(seed) {
    return function () {
      seed |= 0; seed = seed + 0x6D2B79F5 | 0;
      let t = Math.imul(seed ^ seed >>> 15, 1 | seed);
      t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t;
      return ((t ^ t >>> 14) >>> 0) / 4294967296;
    };
  }
  function div(cls, style) {
    const el = document.createElement('div');
    if (cls) el.className = cls;
    if (style) el.setAttribute('style', style);
    return el;
  }
  function svgEl(name, attrs) {
    const el = document.createElementNS(SVG_NS, name);
    for (const [k, v] of Object.entries(attrs)) el.setAttribute(k, v);
    return el;
  }
  function fromHtml(html) {
    const wrapper = document.createElement('div');
    wrapper.innerHTML = html;
    return wrapper.firstElementChild;
  }

  /* ---------- building blocks ---------- */

  function skyline(seed, minH, maxH, fill, lit) {
    const rnd = mulberry32(seed);
    const svg = svgEl('svg', { viewBox: '0 0 1200 240', preserveAspectRatio: 'none' });
    let x = 0;
    while (x < 1200) {
      const w = 36 + rnd() * 64;
      const height = minH + rnd() * (maxH - minH);
      const top = 240 - height;
      svg.append(svgEl('rect', { x: x.toFixed(1), y: top.toFixed(1), width: w.toFixed(1), height: height.toFixed(1), fill }));
      if (rnd() < 0.18) {   // antenna
        svg.append(svgEl('rect', { x: (x + w / 2).toFixed(1), y: (top - 16).toFixed(1), width: 2, height: 16, fill }));
        if (lit) svg.append(svgEl('circle', { cx: (x + w / 2 + 1).toFixed(1), cy: (top - 16).toFixed(1), r: 2, fill: '#ff5d5d', class: 'beacon' }));
      }
      if (lit) {
        for (let wy = top + 10; wy < 228; wy += 15) {
          for (let wx = x + 7; wx < x + w - 9; wx += 13) {
            if (rnd() < 0.22) {
              const win = svgEl('rect', { x: wx.toFixed(1), y: wy, width: 5, height: 7, fill: rnd() < 0.2 ? '#9fd4ff' : '#ffd27a', class: 'window-lit' });
              win.style.animationDelay = (rnd() * 6).toFixed(1) + 's';
              svg.append(win);
            }
          }
        }
      }
      x += w + rnd() * 5;
    }
    return svg;
  }

  function mountains(seed, fill) {
    const rnd = mulberry32(seed);
    const phase = [rnd() * 6, rnd() * 6, rnd() * 6];
    let d = 'M0 240 L0 120';
    for (let x = 0; x <= 1200; x += 20) {
      const y = 120 + Math.sin(x / 140 + phase[0]) * 34 + Math.sin(x / 61 + phase[1]) * 16 + Math.sin(x / 23 + phase[2]) * 5;
      d += ' L' + x + ' ' + y.toFixed(1);
    }
    d += ' L1200 240 Z';
    const svg = svgEl('svg', { viewBox: '0 0 1200 240', preserveAspectRatio: 'none' });
    svg.append(svgEl('path', { d, fill }));
    return svg;
  }

  function layer(svgFactory, heightCss, seconds, extraClass) {
    const track = div('parallax ' + (extraClass || ''), '--h:' + heightCss + ';--t:' + seconds + 's');
    track.append(svgFactory(), svgFactory());
    return track;
  }

  function carHtml(id) {
    return '<svg class="veh-svg" viewBox="0 0 220 72" xmlns="http://www.w3.org/2000/svg">' +
      '<defs><linearGradient id="' + id + '" x1="0" x2="1"><stop offset="0" stop-color="#ffeab0" stop-opacity=".9"/><stop offset="1" stop-color="#ffeab0" stop-opacity="0"/></linearGradient></defs>' +
      '<polygon points="206,44 480,12 480,76" fill="url(#' + id + ')"/>' +
      '<path d="M8 52v-8c0-6 5-9 12-10l30-5c10-13 24-18 44-18h28c20 0 34 6 44 22l30 5c9 2 14 6 14 12v2z" fill="#0c0f17" stroke="#2c374c" stroke-width="2"/>' +
      '<path d="M58 30c8-9 20-13 36-13h22v18H58z" fill="#1d2a40" opacity=".9"/><path d="M124 17h6c12 1 22 8 28 18h-34z" fill="#1d2a40" opacity=".9"/>' +
      '<circle cx="204" cy="44" r="5" fill="#fff4cf"/><circle cx="12" cy="46" r="4" fill="#ff5d6c"/>' +
      '<circle cx="52" cy="56" r="14" fill="#05070a" stroke="#3b475c" stroke-width="3"/><circle cx="52" cy="56" r="5" fill="#3b475c"/>' +
      '<circle cx="164" cy="56" r="14" fill="#05070a" stroke="#3b475c" stroke-width="3"/><circle cx="164" cy="56" r="5" fill="#3b475c"/></svg>';
  }

  // An auto-rickshaw: a little piece of home on the road
  function autoHtml(id) {
    return '<svg class="veh-svg" viewBox="0 0 160 84" xmlns="http://www.w3.org/2000/svg">' +
      '<defs><linearGradient id="' + id + '" x1="0" x2="1"><stop offset="0" stop-color="#ffeab0" stop-opacity=".9"/><stop offset="1" stop-color="#ffeab0" stop-opacity="0"/></linearGradient></defs>' +
      '<polygon points="146,52 400,22 400,84" fill="url(#' + id + ')"/>' +
      '<path d="M12 62V34c0-14 8-20 24-20h58c12 0 20 6 24 18l14 20v10z" fill="#0c0f17" stroke="#2c374c" stroke-width="2"/>' +
      '<path d="M100 20c8 0 14 5 18 14l10 16H100z" fill="#1d2a40" opacity=".9"/>' +
      '<rect x="18" y="32" width="68" height="18" rx="3" fill="#13202f"/>' +
      '<rect x="12" y="54" width="130" height="9" fill="#1e8a43"/>' +
      '<circle cx="144" cy="52" r="4.5" fill="#fff4cf"/><circle cx="14" cy="50" r="3.5" fill="#ff5d6c"/>' +
      '<circle cx="34" cy="68" r="13" fill="#05070a" stroke="#3b475c" stroke-width="3"/><circle cx="34" cy="68" r="4.5" fill="#3b475c"/>' +
      '<circle cx="124" cy="68" r="13" fill="#05070a" stroke="#3b475c" stroke-width="3"/><circle cx="124" cy="68" r="4.5" fill="#3b475c"/></svg>';
  }

  function vehicle(kind, opts) {
    const id = 'beam' + (++uid);
    const wrap = div('veh ' + (opts.back ? 'back' : 'fwd'),
      'bottom:calc(var(--road-h) * ' + opts.lane + ');width:' + opts.width + ';animation-duration:' + opts.seconds + 's;animation-delay:' + opts.delay + 's');
    const svg = fromHtml(kind === 'auto' ? autoHtml(id) : carHtml(id));
    if (opts.back) svg.classList.add('flip');
    wrap.append(svg);
    return wrap;
  }

  function lamp(delay, seconds) {
    const el = div('lamp', 'animation-duration:' + seconds + 's;animation-delay:' + delay + 's');
    el.innerHTML = '<svg viewBox="0 0 80 400" preserveAspectRatio="xMidYMax meet">' +
      '<defs><radialGradient id="lg' + (++uid) + '"><stop offset="0" stop-color="#ffe2a0" stop-opacity=".95"/><stop offset="1" stop-color="#ffb060" stop-opacity="0"/></radialGradient></defs>' +
      '<rect x="36" y="46" width="5" height="354" fill="#04050a"/><path d="M38 52 Q38 22 66 22 L72 22" stroke="#04050a" stroke-width="5" fill="none"/>' +
      '<rect x="62" y="20" width="16" height="7" rx="3" fill="#0a0c14"/>' +
      '<ellipse cx="70" cy="30" rx="6" ry="3" fill="#fff0c8"/></svg><i class="lamp-glow"></i>';
    return el;
  }

  /* ---------- the hero scene (login screen and dashboard banner) ---------- */

  function buildScene(container, mini) {
    container.textContent = '';
    const rnd = mulberry32(7);
    const inner = div('scene-inner');

    const stars = div('stars');
    const count = mini ? 24 : 110;
    for (let i = 0; i < count; i++) {
      const star = document.createElement('span');
      const size = rnd() < 0.14 ? 3 : 2;
      star.style.cssText = 'left:' + (rnd() * 100).toFixed(1) + '%;top:' + (rnd() * 52).toFixed(1) +
        '%;width:' + size + 'px;height:' + size + 'px;animation-delay:' + (rnd() * 4).toFixed(2) + 's';
      stars.append(star);
    }

    inner.append(div('aurora'), stars, div('sun'));
    if (!mini) {
      inner.append(div('rays'));
      inner.append(div('cloud c1'), div('cloud c2'), div('cloud c3'));
    }
    inner.append(layer(() => mountains(5, '#1b1030'), '56%', 200, 'far'));
    inner.append(layer(() => skyline(11, 40, 140, '#1d1438', false), '46%', 150, 'far'));
    inner.append(layer(() => skyline(23, 50, 150, '#0a0b14', true), '36%', 80));
    if (!mini) inner.append(layer(() => skyline(37, 30, 100, '#05060b', true), '24%', 46));
    inner.append(div('fog'));

    const road = div('road');
    const mirror = div('mirror-wrap');
    mirror.append(layer(() => skyline(23, 50, 150, '#0a0b14', true), 'calc(var(--road-h) * 3)', 80));
    road.append(mirror, div('wet'));
    inner.append(road);

    // light trails (long-exposure look)
    const trails = [
      ['10%', '#ffe9b0', 5.5, 0], ['24%', '#ff6b6b', 7.5, -3], ['38%', '#ffffff', 4.8, -1.5],
      ['52%', '#ffb347', 9, -6], ['66%', '#ff6b6b', 6.2, -4]
    ];
    trails.slice(0, mini ? 2 : 5).forEach(t => inner.append(
      div('trail', 'bottom:calc(var(--road-h) * ' + (parseFloat(t[0]) / 100 * 0.85 + 0.05).toFixed(2) + ');--c:' + t[1] +
        ';animation-duration:' + t[2] + 's;animation-delay:' + t[3] + 's')));

    // traffic: cars and autos in two lanes
    inner.append(vehicle('car', { lane: 0.12, width: 'clamp(110px,14vw,190px)', seconds: 24, delay: -9, back: false }));
    inner.append(vehicle('car', { lane: 0.56, width: 'clamp(60px,7vw,100px)', seconds: 30, delay: -4, back: true }));
    if (!mini) {
      inner.append(vehicle('auto', { lane: 0.1, width: 'clamp(90px,11vw,150px)', seconds: 36, delay: -26, back: false }));
      inner.append(vehicle('auto', { lane: 0.58, width: 'clamp(50px,6vw,84px)', seconds: 40, delay: -22, back: true }));
      inner.append(lamp(-2, 11), lamp(-8, 11));
    }
    inner.append(div('flare'));

    container.append(inner, div('vignette'));
  }

  /* ---------- dashboard backdrop: soft blobs, a faint city, light streaks ---------- */

  function buildBackdrop(container) {
    container.textContent = '';
    container.append(div('blob b1'), div('blob b2'), div('blob b3'));
    const city = div('backdrop-city');
    city.append(layer(() => skyline(51, 40, 170, '#0b0e1a', true), '100%', 160));
    container.append(city, div('streak s1'), div('streak s2'), div('streak s3'), div('vignette'));
  }

  /* ---------- drifting bokeh on one fixed canvas ---------- */

  function startBokeh(canvas) {
    const ctx = canvas.getContext('2d');
    const rnd = mulberry32(99);
    const palette = [[255, 200, 120], [255, 140, 80], [120, 170, 255], [255, 230, 190]];
    let w = 0, h = 0, dpr = 1;
    const dots = [];

    function resize() {
      dpr = Math.min(window.devicePixelRatio || 1, 2);
      w = window.innerWidth; h = window.innerHeight;
      canvas.width = w * dpr; canvas.height = h * dpr;
      canvas.style.width = w + 'px'; canvas.style.height = h + 'px';
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    }
    for (let i = 0; i < 46; i++) {
      dots.push({
        x: rnd(), y: rnd(), r: 5 + rnd() * 34, a: 0.04 + rnd() * 0.11,
        vx: (rnd() - 0.5) * 0.00006, vy: -(0.00004 + rnd() * 0.00018),
        c: palette[Math.floor(rnd() * palette.length)], p: rnd() * 6
      });
    }
    resize();
    window.addEventListener('resize', resize);

    let last = performance.now();
    function frame(now) {
      const dt = Math.min(64, now - last); last = now;
      if (!document.hidden) {
        ctx.clearRect(0, 0, w, h);
        ctx.globalCompositeOperation = 'lighter';
        for (const d of dots) {
          d.x += d.vx * dt; d.y += d.vy * dt; d.p += dt * 0.0012;
          if (d.y < -0.1) { d.y = 1.1; d.x = Math.random(); }
          if (d.x < -0.1) d.x = 1.1; if (d.x > 1.1) d.x = -0.1;
          const px = d.x * w, py = d.y * h, pulse = 0.75 + 0.25 * Math.sin(d.p);
          const g = ctx.createRadialGradient(px, py, 0, px, py, d.r);
          g.addColorStop(0, 'rgba(' + d.c.join(',') + ',' + (d.a * pulse).toFixed(3) + ')');
          g.addColorStop(0.7, 'rgba(' + d.c.join(',') + ',' + (d.a * pulse * 0.5).toFixed(3) + ')');
          g.addColorStop(1, 'rgba(' + d.c.join(',') + ',0)');
          ctx.fillStyle = g;
          ctx.beginPath(); ctx.arc(px, py, d.r, 0, Math.PI * 2); ctx.fill();
        }
      }
      requestAnimationFrame(frame);
    }
    requestAnimationFrame(frame);
  }

  window.SafarScene = { buildScene, buildBackdrop, startBokeh };
})();
