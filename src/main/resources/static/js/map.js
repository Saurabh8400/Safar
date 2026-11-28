/* A small schematic route map drawn in SVG (no map tiles, works offline).
   SafarMap.routeMap({ markers:[{lat,lng,kind,label}], lines:[{from,to,dashed}] }) */
(() => {
  'use strict';
  const NS = 'http://www.w3.org/2000/svg';
  let uid = 0;

  function el(name, attrs, text) {
    const e = document.createElementNS(NS, name);
    for (const [k, v] of Object.entries(attrs || {})) e.setAttribute(k, v);
    if (text) e.textContent = text;
    return e;
  }
  const clip = (s, n) => (s && s.length > n ? s.slice(0, n - 1) + '\u2026' : s || '');

  function routeMap(config) {
    const W = 560, H = 250, PAD = 44;
    const id = ++uid;
    const markers = config.markers.filter(m => m.lat != null && m.lng != null);
    const svg = el('svg', { viewBox: '0 0 ' + W + ' ' + H, class: 'route-map', role: 'img', 'aria-label': 'Route map' });

    const defs = el('defs');
    const bg = el('linearGradient', { id: 'mapbg' + id, x1: 0, y1: 0, x2: 1, y2: 1 });
    bg.append(el('stop', { offset: 0, 'stop-color': '#121a2b' }), el('stop', { offset: 1, 'stop-color': '#0b0f1a' }));
    const glow = el('filter', { id: 'mapglow' + id, x: '-20%', y: '-20%', width: '140%', height: '140%' });
    glow.append(el('feGaussianBlur', { stdDeviation: 3, result: 'b' }));
    const merge = el('feMerge'); merge.append(el('feMergeNode', { in: 'b' }), el('feMergeNode', { in: 'SourceGraphic' }));
    glow.append(merge);
    defs.append(bg, glow);
    svg.append(defs, el('rect', { x: 0, y: 0, width: W, height: H, rx: 16, fill: 'url(#mapbg' + id + ')' }));

    for (let x = 28; x < W; x += 40) svg.append(el('line', { x1: x, y1: 0, x2: x, y2: H, stroke: 'rgba(255,255,255,.04)' }));
    for (let y = 22; y < H; y += 40) svg.append(el('line', { x1: 0, y1: y, x2: W, y2: y, stroke: 'rgba(255,255,255,.04)' }));

    if (markers.length === 0) return svg;

    // Project latitude/longitude to the picture (longitude shrinks with latitude)
    const lats = markers.map(m => m.lat), lngs = markers.map(m => m.lng);
    const midLat = (Math.min(...lats) + Math.max(...lats)) / 2;
    const k = Math.cos(midLat * Math.PI / 180);
    const spanX = Math.max((Math.max(...lngs) - Math.min(...lngs)) * k, 0.004);
    const spanY = Math.max(Math.max(...lats) - Math.min(...lats), 0.004);
    const scale = Math.min((W - 2 * PAD) / spanX, (H - 2 * PAD) / spanY);
    const offX = (W - spanX * scale) / 2, offY = (H - spanY * scale) / 2;
    const pt = m => ({
      x: offX + (m.lng - Math.min(...lngs)) * k * scale,
      y: offY + (Math.max(...lats) - m.lat) * scale
    });
    const pts = markers.map(pt);

    (config.lines || []).forEach(line => {
      const a = pts[line.from], b = pts[line.to];
      if (!a || !b) return;
      const mx = (a.x + b.x) / 2, my = (a.y + b.y) / 2;
      const dx = b.x - a.x, dy = b.y - a.y, len = Math.hypot(dx, dy) || 1;
      const cx = mx - dy / len * len * 0.14, cy = my + dx / len * len * 0.14;
      const d = 'M' + a.x.toFixed(1) + ' ' + a.y.toFixed(1) + ' Q' + cx.toFixed(1) + ' ' + cy.toFixed(1) + ' ' + b.x.toFixed(1) + ' ' + b.y.toFixed(1);
      if (line.dashed) {
        svg.append(el('path', { d, fill: 'none', stroke: 'rgba(255,255,255,.35)', 'stroke-width': 2.5, 'stroke-dasharray': '2 7', 'stroke-linecap': 'round' }));
      } else {
        svg.append(el('path', { d, fill: 'none', stroke: '#f4b740', 'stroke-width': 7, opacity: .22, filter: 'url(#mapglow' + id + ')' }));
        svg.append(el('path', { d, fill: 'none', stroke: '#f4b740', 'stroke-width': 3, 'stroke-linecap': 'round', 'stroke-dasharray': '10 8', class: 'route-flow' }));
      }
    });

    markers.forEach((m, i) => {
      const p = pts[i];
      const g = el('g', { transform: 'translate(' + p.x.toFixed(1) + ' ' + p.y.toFixed(1) + ')' });
      if (m.kind === 'pickup') {
        g.append(el('circle', { r: 14, fill: 'none', stroke: '#3ddc97', 'stroke-width': 2, opacity: .5, class: 'ping' }),
          el('circle', { r: 7, fill: '#3ddc97', stroke: '#06140d', 'stroke-width': 2 }));
      } else if (m.kind === 'dest') {
        g.append(el('path', { d: 'M0 -13 L11 0 L0 13 L-11 0 Z', fill: '#f4b740', stroke: '#1b1203', 'stroke-width': 2 }),
          el('circle', { r: 3, fill: '#1b1203' }));
      } else {
        g.append(el('circle', { r: 14, fill: '#0c0f17', stroke: '#f4b740', 'stroke-width': 2 }),
          el('rect', { x: -7, y: -3, width: 14, height: 7, rx: 2.5, fill: '#f4b740' }),
          el('circle', { cx: -4, cy: 5, r: 2, fill: '#0c0f17', stroke: '#f4b740', 'stroke-width': 1 }),
          el('circle', { cx: 4, cy: 5, r: 2, fill: '#0c0f17', stroke: '#f4b740', 'stroke-width': 1 }));
      }
      const below = m.kind === 'driver';
      g.append(el('text', {
        y: below ? 30 : -20, 'text-anchor': 'middle', fill: '#dfe5f2', 'font-size': 12,
        'font-family': 'Inter, system-ui, sans-serif', 'font-weight': 600, 'paint-order': 'stroke', stroke: '#0b0f1a', 'stroke-width': 3
      }, clip(m.label, 24)));
      svg.append(g);
    });
    return svg;
  }

  window.SafarMap = { routeMap };
})();
