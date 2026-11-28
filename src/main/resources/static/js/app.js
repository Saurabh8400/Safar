/* Safar front-end: plain JavaScript, no frameworks.
   Login/register -> dashboard for RIDER or DRIVER.
   Rider: pick places -> choose Cab/Auto/Bike -> search -> driver accepts -> share PIN -> ride -> driver finishes.
   Driver: set location -> go online -> accept request -> go to pickup -> enter PIN -> ride -> finish. */
(() => {
  'use strict';

  const TOKEN_KEY = 'safar_token';
  const GPS_LABEL = 'My GPS location';
  const $ = (selector, root = document) => root.querySelector(selector);

  const TYPES = {
    CAB: { label: 'Cab', icon: 'car' },
    AUTO: { label: 'Auto', icon: 'auto' },
    BIKE: { label: 'Bike', icon: 'bike' }
  };
  const ACTIVE = ['SEARCHING', 'ACCEPTED', 'IN_PROGRESS'];

  const freshDraft = () => ({ from: '', to: '', gps: null, options: null, selectedType: null, text: '', lang: 'hi-IN' });

  const state = {
    token: null, user: null,
    locations: [], bookings: [], offers: [], cab: null,
    draft: freshDraft(), speak: true, notice: null,
    filter: 'ALL', regRole: 'RIDER',
    sceneBuilt: false, backdropBuilt: false, modal: null,
    pollTimer: null, beatTimer: null, tickTimer: null,
    sig: '', seenOffers: new Set()
  };
  try { state.token = localStorage.getItem(TOKEN_KEY); } catch (e) { /* storage blocked */ }

  /* ============================ helpers ============================ */

  // Tiny element builder. Text is always added as text (never HTML), which prevents XSS.
  function h(tag, props, ...kids) {
    const el = document.createElement(tag);
    for (const [key, value] of Object.entries(props || {})) {
      if (value === null || value === undefined || value === false) continue;
      if (key === 'class') el.className = value;
      else if (key.startsWith('on')) el.addEventListener(key.slice(2).toLowerCase(), value);
      else el.setAttribute(key, value === true ? '' : value);
    }
    kids.flat().forEach(kid => {
      if (kid === null || kid === undefined || kid === false) return;
      el.append(typeof kid === 'number' ? String(kid) : kid);
    });
    return el;
  }
  function clear(el) { while (el.firstChild) el.removeChild(el.firstChild); }

  const ICONS = {
    mic: '<path d="M12 3a3 3 0 0 0-3 3v6a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3z"/><path d="M19 11a7 7 0 0 1-14 0M12 18v3"/>',
    swap: '<path d="M7 4 3 8l4 4M3 8h14M17 20l4-4-4-4M21 16H7"/>',
    car: '<path d="M5 16l1.5-5a2 2 0 0 1 1.9-1.4h7.2a2 2 0 0 1 1.9 1.4L19 16"/><path d="M3 16h18v3H3zM7 19v2M17 19v2"/>',
    auto: '<path d="M3 15V8.5A1.5 1.5 0 0 1 4.5 7H12c1.7 0 3 .9 3.7 2.4L17 12h3a1 1 0 0 1 1 1v2"/><path d="M3 15h18M9 7v5h6"/><circle cx="7" cy="17.5" r="2"/><circle cx="17.5" cy="17.5" r="2"/>',
    bike: '<circle cx="5.5" cy="16.5" r="3"/><circle cx="18.5" cy="16.5" r="3"/><path d="M5.5 16.5 9 10h5l4.5 6.5M14 10l-1.5-3H10M14 10h2.5l1.5-2"/>',
    pin: '<path d="M12 21s7-6.2 7-11a7 7 0 1 0-14 0c0 4.8 7 11 7 11z"/><circle cx="12" cy="10" r="2.5"/>',
    history: '<path d="M3 12a9 9 0 1 0 3-6.7L3 8"/><path d="M3 3v5h5M12 7v5l3 2"/>',
    nav: '<path d="M3 11l18-8-8 18-2-8z"/>'
  };
  // Static strings only (never user data), so innerHTML is safe here
  function icon(name) {
    const span = h('span', { class: 'icon' });
    span.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">' + ICONS[name] + '</svg>';
    return span;
  }
  const vIcon = type => icon((TYPES[type] || TYPES.CAB).icon);
  const vLabel = type => (TYPES[type] || TYPES.CAB).label;

  const money = n => '\u20B9' + Math.round(Number(n) || 0).toLocaleString('en-IN');
  function fmtDate(iso) {
    if (!iso) return '';
    const d = new Date(iso);
    return isNaN(d) ? '' : d.toLocaleString('en-IN', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' });
  }
  function greeting() {
    const hour = new Date().getHours();
    return hour < 5 ? 'Late night' : hour < 12 ? 'Good morning' : hour < 17 ? 'Good afternoon' : 'Good evening';
  }
  const plate = text => h('span', { class: 'plate' }, text);
  const isActive = b => ACTIVE.includes(b.tripStatus);
  const activeRide = () => state.bookings.find(isActive) || null;
  const isRider = () => state.user && state.user.role === 'RIDER';

  function toast(message, type) {
    const el = h('div', { class: 'toast ' + (type || '') }, message);
    $('#toasts').append(el);
    setTimeout(() => el.remove(), 4600);
  }

  function speak(message, lang) {
    if (!state.speak || !('speechSynthesis' in window)) return;
    const utterance = new SpeechSynthesisUtterance(message);
    utterance.lang = lang || 'en-IN';
    speechSynthesis.cancel();
    speechSynthesis.speak(utterance);
  }

  // Two-tone chime for a new ride request
  let audioCtx = null;
  function chime() {
    try {
      audioCtx = audioCtx || new (window.AudioContext || window.webkitAudioContext)();
      const t = audioCtx.currentTime;
      [880, 1175, 880, 1175].forEach((freq, i) => {
        const osc = audioCtx.createOscillator(), gain = audioCtx.createGain(), at = t + i * 0.2;
        osc.type = 'sine'; osc.frequency.value = freq;
        gain.gain.setValueAtTime(0.0001, at);
        gain.gain.exponentialRampToValueAtTime(0.25, at + 0.02);
        gain.gain.exponentialRampToValueAtTime(0.0001, at + 0.18);
        osc.connect(gain); gain.connect(audioCtx.destination);
        osc.start(at); osc.stop(at + 0.2);
      });
    } catch (e) { /* audio blocked */ }
  }
  function systemNotify(title, body) {
    try {
      if ('Notification' in window && Notification.permission === 'granted' && document.hidden) new Notification(title, { body });
    } catch (e) { /* ignore */ }
  }

  // Browser GPS. Needs https or localhost, and the user's permission.
  function getPosition() {
    return new Promise((resolve, reject) => {
      if (!navigator.geolocation) return reject(new Error('This browser cannot share your location.'));
      navigator.geolocation.getCurrentPosition(
        p => resolve({ lat: p.coords.latitude, lng: p.coords.longitude }),
        err => reject(new Error(err.code === 1
          ? 'Location permission was blocked. Please allow it, or choose a place from the list.'
          : 'Could not get your location. Please choose a place from the list.')),
        { enableHighAccuracy: true, timeout: 10000, maximumAge: 15000 });
    });
  }
  const mapsLink = (lat, lng, text) => h('a', {
    class: 'maps-link', target: '_blank', rel: 'noopener',
    href: 'https://www.google.com/maps/dir/?api=1&destination=' + lat + ',' + lng
  }, icon('nav'), text);

  /* ============================== API ============================== */

  async function api(path, options) {
    const opts = options || {};
    const headers = { 'Content-Type': 'application/json' };
    if (state.token) headers.Authorization = 'Bearer ' + state.token;

    const response = await fetch(path, {
      method: opts.method || 'GET',
      headers,
      body: opts.body ? JSON.stringify(opts.body) : undefined
    });

    let data = null;
    try { data = await response.json(); } catch (e) { /* empty body */ }

    if (response.status === 401 && state.token) {   // session ended
      logout(true);
      throw new Error('Your session has ended. Please log in again.');
    }
    if (!response.ok) throw new Error((data && data.message) || 'Something went wrong');
    return data;
  }

  function saveSession(token) {
    state.token = token;
    try { localStorage.setItem(TOKEN_KEY, token); } catch (e) { /* ignore */ }
  }
  function clearSession() {
    state.token = null; state.user = null; state.bookings = []; state.offers = []; state.cab = null;
    state.draft = freshDraft(); state.notice = null; state.sig = ''; state.seenOffers = new Set();
    try { localStorage.removeItem(TOKEN_KEY); } catch (e) { /* ignore */ }
  }

  /* ============================ AUTH VIEW ============================ */

  function resetAuthForms() {
    state.regRole = 'RIDER';
    document.querySelectorAll('.seg').forEach(s => s.classList.toggle('active', s.dataset.role === 'RIDER'));
    $('#register-form').classList.remove('hide-rider');
    document.querySelectorAll('.tab').forEach(t => t.classList.toggle('active', t.dataset.tab === 'login'));
    $('#login-form').hidden = false;
    $('#register-form').hidden = true;
    setAuthError('');
  }

  function showAuth() {
    stopLoops();
    closeModal();
    resetAuthForms();
    $('#app-view').hidden = true;
    $('#auth-view').hidden = false;
    if (!state.sceneBuilt) { SafarScene.buildScene($('#auth-scene'), false); state.sceneBuilt = true; }
  }

  function setAuthError(message) { $('#auth-error').textContent = message || ''; }

  function initAuth() {
    const loginForm = $('#login-form');
    const registerForm = $('#register-form');

    document.querySelectorAll('.tab').forEach(tab => tab.addEventListener('click', () => {
      document.querySelectorAll('.tab').forEach(t => t.classList.toggle('active', t === tab));
      const isLogin = tab.dataset.tab === 'login';
      loginForm.hidden = !isLogin;
      registerForm.hidden = isLogin;
      setAuthError('');
    }));

    document.querySelectorAll('.seg').forEach(seg => seg.addEventListener('click', () => {
      state.regRole = seg.dataset.role;
      document.querySelectorAll('.seg').forEach(s => s.classList.toggle('active', s === seg));
      registerForm.classList.toggle('hide-rider', state.regRole === 'DRIVER');
    }));

    loginForm.addEventListener('submit', async event => {
      event.preventDefault();
      const email = $('#login-email').value.trim();
      const password = $('#login-password').value;
      if (!email || !password) return setAuthError('Please enter your email and password.');
      await submitAuth(loginForm, '/auth/login', { email, password });
    });

    registerForm.addEventListener('submit', async event => {
      event.preventDefault();
      const name = $('#reg-name').value.trim();
      const email = $('#reg-email').value.trim();
      const password = $('#reg-password').value;
      const age = parseInt($('#reg-age').value, 10);
      const gender = $('#reg-gender').value || null;

      if (!name || !email || !password || !age) return setAuthError('Please fill in all the fields.');
      if (password.length < 8) return setAuthError('Password must be at least 8 characters.');
      if (state.regRole === 'RIDER' && !gender) return setAuthError('Please select your gender.');

      await submitAuth(registerForm, '/auth/register', {
        name, email, password, age,
        role: state.regRole,
        gender: state.regRole === 'RIDER' ? gender : null
      });
    });
  }

  async function submitAuth(form, path, body) {
    const button = form.querySelector('button[type="submit"]');
    const label = button.textContent;
    button.disabled = true;
    button.textContent = 'Please wait\u2026';
    setAuthError('');
    try {
      const data = await api(path, { method: 'POST', body });
      saveSession(data.token);
      state.user = data.user;
      form.reset();
      await enterApp();
    } catch (error) {
      setAuthError(error.message);
    } finally {
      button.disabled = false;
      button.textContent = label;
    }
  }

  /* ============================== APP ============================== */

  function refreshUserChip() {
    const u = state.user;
    $('#user-name').textContent = u.name;
    $('#user-role').textContent = u.role.toLowerCase();
    $('#user-avatar').textContent = u.name.trim().charAt(0).toUpperCase();
  }

  async function enterApp() {
    $('#auth-view').hidden = true;
    $('#app-view').hidden = false;
    if (!state.backdropBuilt) { SafarScene.buildBackdrop($('#backdrop')); state.backdropBuilt = true; }
    refreshUserChip();

    try {
      applyData(await fetchData(true), false);
    } catch (error) {
      toast(error.message, 'err');
    }
    renderApp();
    startLoops();
  }

  async function fetchData(withLocations) {
    const driver = state.user.role === 'DRIVER';
    const [bookings, offers, cab, locations] = await Promise.all([
      api('/booking/my'),
      driver ? api('/booking/offers') : Promise.resolve([]),
      driver ? api('/cab/mine').catch(() => null) : Promise.resolve(null),
      withLocations ? api('/location/all') : Promise.resolve(null)
    ]);
    return { bookings, offers, cab, locations };
  }

  // Applies fresh server data. Returns true when something visible changed (so the page must be redrawn).
  function applyData(data, fromPoll) {
    const previous = activeRide();
    if (data.locations) state.locations = data.locations;

    data.offers.forEach(offer => {
      if (!state.seenOffers.has(offer.bookingId)) {
        state.seenOffers.add(offer.bookingId);
        chime();
        toast('New ride request: ' + offer.pickup + ' \u2192 ' + offer.destination, 'ok');
        systemNotify('New ride request', offer.pickup + ' \u2192 ' + offer.destination + ' \u00B7 ' + money(offer.billAmount));
      }
    });

    state.bookings = data.bookings;
    state.offers = data.offers;
    if (state.user.role === 'DRIVER') state.cab = data.cab;

    // Something happened to the ride while we were not looking
    if (fromPoll && previous) {
      const now = state.bookings.find(b => b.bookingId === previous.bookingId);
      if (now && now.tripStatus === 'COMPLETED' && isRider()) {
        state.notice = { tone: 'ok', title: 'You have arrived', text: 'Your ride is complete. Fare ' + money(now.billAmount) + '. Thank you for riding with Safar!' };
      } else if (now && now.tripStatus === 'NO_DRIVER') {
        state.notice = { tone: 'warn', title: 'No driver found', text: 'No ' + vLabel(now.vehicleType).toLowerCase() + ' accepted your request in time. Please try again.' };
      } else if (now && now.tripStatus === 'CANCELLED' && !isRider()) {
        state.notice = { tone: 'warn', title: 'Ride cancelled', text: 'The rider cancelled this ride. You are available for new requests.' };
      }
    }

    const sig = signature();
    const changed = sig !== state.sig;
    state.sig = sig;
    return changed;
  }

  // What the page shows. If this does not change we do not redraw (so typing is never interrupted).
  function signature() {
    const rider = isRider();
    const rides = state.bookings.map(b => [b.bookingId, b.tripStatus,
      rider && b.tripStatus === 'ACCEPTED' ? Math.round((b.driverLat || 0) * 1000) + ',' + Math.round((b.driverLng || 0) * 1000) : '']);
    const cab = state.cab ? [state.cab.available, state.cab.vehicleType, state.cab.cabNumber, state.cab.cabModel, state.cab.latitude == null] : null;
    return JSON.stringify([rides, state.offers.map(o => o.bookingId), cab, !!state.notice]);
  }

  async function refresh() {
    applyData(await fetchData(false), false);
    renderApp();
  }

  /* ---------- background loops: poll, location heartbeat, 1-second clock ---------- */

  function startLoops() {
    stopLoops();
    const poll = async () => {
      if (!state.user) return;
      try {
        const changed = applyData(await fetchData(false), true);
        if (changed) renderApp(); else updateLive();
      } catch (e) { /* network hiccup: try again next time */ }
      if (state.user) state.pollTimer = setTimeout(poll, pollDelay());
    };
    state.pollTimer = setTimeout(poll, pollDelay());
    state.beatTimer = setInterval(heartbeat, 20000);
    state.tickTimer = setInterval(tick, 1000);
  }
  function stopLoops() {
    clearTimeout(state.pollTimer);
    clearInterval(state.beatTimer);
    clearInterval(state.tickTimer);
    state.pollTimer = state.beatTimer = state.tickTimer = null;
  }
  // Fast while something is happening, slow when idle
  function pollDelay() {
    const online = state.user && state.user.role === 'DRIVER' && state.cab && state.cab.available;
    return (activeRide() || online || state.offers.length) ? 3000 : 12000;
  }

  // Driver: keep the position fresh so nearby riders can be matched to us
  async function heartbeat() {
    const cab = state.cab;
    if (!state.user || state.user.role !== 'DRIVER' || !cab || cab.latitude == null) return;
    if (!cab.available && !activeRide()) return;
    try {
      if (cab.locationLabel === GPS_LABEL) {
        try {
          const pos = await getPosition();
          state.cab = await api('/cab/location', { method: 'PUT', body: { latitude: pos.lat, longitude: pos.lng } });
        } catch (e) {
          state.cab = await api('/cab/heartbeat', { method: 'POST' });
        }
      } else {
        state.cab = await api('/cab/heartbeat', { method: 'POST' });
      }
      updateLive();
    } catch (e) { /* ignore */ }
  }

  function tick() {
    document.querySelectorAll('[data-expires]').forEach(el => {
      const left = Math.max(0, Math.round((Number(el.dataset.expires) - Date.now()) / 1000));
      el.textContent = left + 's';
      const card = el.closest('.offer');
      if (card) {
        card.classList.toggle('expired', left === 0);
        card.querySelectorAll('button').forEach(b => { b.disabled = left === 0; });
      }
    });
    document.querySelectorAll('[data-since]').forEach(el => {
      el.textContent = (Number(el.dataset.base) + Math.floor((Date.now() - Number(el.dataset.t0)) / 1000)) + 's';
    });
  }

  // Small updates that do not need a full redraw
  function updateLive() {
    const label = $('#loc-label');
    if (label && state.cab) label.textContent = state.cab.latitude == null ? 'Not set yet' : (state.cab.locationLabel || 'Unknown');
    const eta = $('#live-eta');
    const ride = activeRide();
    if (eta && ride && ride.driverToPickupKm != null) {
      eta.textContent = ride.driverToPickupKm + ' km away \u00B7 about ' + ride.driverEtaMinutes + ' min';
    }
  }

  async function logout(silent) {
    const token = state.token;
    clearSession();
    if (token && !silent) {
      try { await fetch('/auth/logout', { method: 'POST', headers: { Authorization: 'Bearer ' + token } }); } catch (e) { /* ignore */ }
    }
    showAuth();
  }

  /* ============================ page layout ============================ */

  function renderApp() {
    const main = $('#app-main');
    clear(main);
    main.append(bannerEl(), statsEl());
    if (state.notice) main.append(noticeEl());

    const ride = activeRide();
    if (isRider()) {
      main.append(ride ? riderRidePanel(ride) : bookingCard());
    } else if (!state.cab) {
      main.append(registerVehicleCard());
    } else {
      state.offers.forEach(offer => main.append(offerCard(offer)));
      main.append(h('div', { class: 'grid two' }, ride ? driverRidePanel(ride) : waitingCard(), vehicleCard()));
    }
    main.append(historyCard());
    animateCounts(main);
    tick();
  }

  function bannerEl() {
    const first = state.user.name.split(' ')[0];
    const scene = h('div', { class: 'scene', 'aria-hidden': 'true' });
    SafarScene.buildScene(scene, true);
    const today = new Date().toLocaleDateString('en-IN', { weekday: 'long', day: 'numeric', month: 'long' });
    let line;
    if (isRider()) {
      line = activeRide() ? 'Your ride is in motion. Details are below.' : 'Where to today? Speak it, type it, or pick it.';
    } else if (!state.cab) {
      line = 'Register your vehicle to start receiving rides.';
    } else {
      line = state.cab.available ? 'You are online. Ride requests will appear here.' : 'You are offline. Go online to receive ride requests.';
    }
    return h('section', { class: 'banner' }, scene,
      h('div', { class: 'banner-copy' },
        h('p', { class: 'eyebrow' }, today),
        h('h1', {}, greeting() + ', ' + first),
        h('p', { class: 'muted' }, line)));
  }

  function statsEl() {
    const done = state.bookings.filter(b => b.tripStatus === 'COMPLETED');
    const total = done.reduce((sum, b) => sum + Number(b.billAmount), 0);
    const cards = [
      ['Total rides', state.bookings.length, ''],
      ['Completed', done.length, ''],
      [isRider() ? 'Total spent' : 'Earnings', total, '\u20B9'],
      ['Active now', state.bookings.filter(isActive).length, '', true]
    ];
    return h('div', { class: 'stats' }, cards.map((c, i) =>
      h('div', { class: 'stat' + (c[3] ? ' accent' : ''), style: 'animation-delay:' + (i * 80) + 'ms' },
        h('small', {}, c[0]),
        h('strong', { 'data-count': Math.round(c[1]), 'data-prefix': c[2] }, c[2] + '0'))));
  }

  function animateCounts(root) {
    root.querySelectorAll('[data-count]').forEach(el => {
      const target = Number(el.dataset.count);
      const prefix = el.dataset.prefix || '';
      const start = performance.now();
      const step = now => {
        const t = Math.min(1, (now - start) / 900);
        el.textContent = prefix + Math.round(target * (1 - Math.pow(1 - t, 3))).toLocaleString('en-IN');
        if (t < 1) requestAnimationFrame(step);
      };
      requestAnimationFrame(step);
    });
  }

  function noticeEl() {
    const n = state.notice;
    const done = h('button', { class: 'btn ghost small', type: 'button' }, 'Dismiss');
    done.addEventListener('click', () => { state.notice = null; state.sig = ''; renderApp(); });
    return h('section', { class: 'card notice ' + (n.tone === 'warn' ? 'warn' : '') },
      h('div', {}, h('h3', {}, n.title), h('p', {}, n.text)), done);
  }

  const legs = (pickup, destination, pickupNote) => h('div', { class: 'legs' },
    h('div', { class: 'leg' }, h('i', { class: 'dotp' }),
      h('div', {}, h('small', {}, 'Pickup'), h('strong', {}, pickup), pickupNote ? h('div', { class: 'vmeta' }, pickupNote) : null)),
    h('div', { class: 'leg' }, h('i', { class: 'dotd' }),
      h('div', {}, h('small', {}, 'Destination'), h('strong', {}, destination))));

  /* ====================== RIDER: plan and book ====================== */

  function bookingCard() {
    const d = state.draft;
    const status = h('p', { class: 'status', role: 'status' });
    const setStatus = message => { status.textContent = message || ''; };
    const optionsBox = h('div', { class: 'options' });
    const confirmBox = h('div');
    const gpsRow = h('div', { class: 'gps-row' });

    const placeOptions = placeholder => [h('option', { value: '' }, placeholder)]
      .concat(state.locations.map(name => h('option', { value: name }, name)));
    const fromSel = h('select', { 'aria-label': 'Pickup' }, placeOptions('Choose pickup'));
    const toSel = h('select', { 'aria-label': 'Destination' }, placeOptions('Choose destination'));
    fromSel.value = d.from;
    toSel.value = d.to;

    const lang = h('select', { 'aria-label': 'Voice language' },
      h('option', { value: 'hi-IN' }, '\u0939\u093F\u0928\u094D\u0926\u0940'),
      h('option', { value: 'en-IN' }, 'English'));
    lang.value = d.lang;
    lang.addEventListener('change', () => { d.lang = lang.value; });
    const text = h('input', { type: 'text', placeholder: 'e.g. Charbagh se airport jana hai', autocomplete: 'off', value: d.text });
    const speakBox = h('input', { type: 'checkbox' });
    speakBox.checked = state.speak;
    speakBox.addEventListener('change', () => { state.speak = speakBox.checked; });

    /* ---- pickup by GPS ---- */
    const gpsBtn = h('button', { class: 'btn ghost small', type: 'button' }, icon('pin'), ' Use my current location');
    const gpsClear = h('button', { class: 'link-btn', type: 'button' }, 'Use a place instead');
    gpsBtn.addEventListener('click', async () => {
      gpsBtn.disabled = true;
      setStatus('Finding your location\u2026');
      try {
        d.gps = await getPosition();
        d.from = '';
        fromSel.value = '';
        setStatus('');
        renderGps();
        loadOptions();
      } catch (error) {
        setStatus(error.message);
      } finally {
        gpsBtn.disabled = false;
      }
    });
    gpsClear.addEventListener('click', () => { d.gps = null; renderGps(); loadOptions(); });

    function renderGps() {
      clear(gpsRow);
      fromSel.disabled = !!d.gps;
      swapBtn.disabled = !!d.gps;
      if (d.gps) gpsRow.append(h('span', { class: 'gps-note' }, icon('pin'), 'Using your live location'), gpsClear);
      else gpsRow.append(gpsBtn);
    }

    /* ---- ride options (Cab / Auto / Bike) ---- */
    let seq = 0;
    async function loadOptions() {
      const mine = ++seq;
      d.options = null;
      if (!d.to || (!d.gps && !d.from)) { renderOptions(); return; }
      if (!d.gps && d.from === d.to) {
        renderOptions();
        setStatus('Pickup and destination are the same place.');
        return;
      }
      setStatus('');
      renderOptions(true);
      try {
        const result = await api('/ride/options', {
          method: 'POST',
          body: {
            pickup: d.from || null,
            pickupLat: d.gps ? d.gps.lat : null,
            pickupLng: d.gps ? d.gps.lng : null,
            destination: d.to
          }
        });
        if (mine !== seq) return;
        d.options = result;
        const chosen = result.options.find(o => o.vehicleType === d.selectedType);
        if (!chosen || !chosen.available) d.selectedType = null;
        renderOptions();
      } catch (error) {
        if (mine !== seq) return;
        renderOptions();
        setStatus(error.message);
      }
    }

    function renderOptions(loading) {
      clear(optionsBox);
      clear(confirmBox);
      if (loading) {
        optionsBox.append(h('div', { class: 'skeleton' }), h('div', { class: 'skeleton' }), h('div', { class: 'skeleton' }));
        return;
      }
      if (!d.options) {
        optionsBox.append(h('div', { class: 'options-empty' }, 'Choose your pickup and destination to see Cab, Auto and Bike.'));
        return;
      }
      const result = d.options;
      optionsBox.append(h('div', { class: 'trip-line' },
        h('span', {}, result.pickup + ' \u2192 ' + result.destination), h('strong', {}, result.distanceKm + ' km')));

      result.options.forEach((opt, i) => {
        const selected = d.selectedType === opt.vehicleType;
        const seats = opt.seats + (opt.seats > 1 ? ' seats' : ' seat');
        const card = h('button', {
          class: 'vcard' + (selected ? ' selected' : ''), type: 'button', disabled: !opt.available,
          'aria-pressed': String(selected), style: 'animation-delay:' + (i * 70) + 'ms'
        },
          h('span', { class: 'vicon' }, vIcon(opt.vehicleType)),
          h('div', {},
            h('div', { class: 'vname' }, opt.label),
            h('div', { class: 'vmeta' + (opt.available ? ' ok' : '') },
              opt.available ? opt.etaMinutes + ' min away \u00B7 ' + seats : 'None nearby \u00B7 ' + seats)),
          h('span', { class: 'vfare' }, money(opt.fare)));
        card.addEventListener('click', () => { d.selectedType = opt.vehicleType; renderOptions(); });
        optionsBox.append(card);
      });

      const picked = result.options.find(o => o.vehicleType === d.selectedType);
      const confirm = h('button', { class: 'btn gold block', type: 'button', disabled: !picked },
        picked ? 'Confirm ' + picked.label + ' \u00B7 ' + money(picked.fare) : 'Choose a ride type');
      confirm.addEventListener('click', async () => {
        confirm.disabled = true;
        confirm.textContent = 'Requesting\u2026';
        try {
          await api('/booking/request', {
            method: 'POST',
            body: {
              pickup: d.from || null,
              pickupLat: d.gps ? d.gps.lat : null,
              pickupLng: d.gps ? d.gps.lng : null,
              destination: d.to,
              vehicleType: d.selectedType
            }
          });
          state.draft = freshDraft();
          state.notice = null;
          await refresh();
        } catch (error) {
          toast(error.message, 'err');
          renderOptions();
        }
      });
      confirmBox.append(confirm);
    }

    /* ---- place pickers ---- */
    const swapBtn = h('button', { class: 'swap', type: 'button', 'aria-label': 'Swap pickup and destination' }, icon('swap'));
    swapBtn.addEventListener('click', () => {
      const keep = d.from;
      d.from = d.to; d.to = keep;
      fromSel.value = d.from; toSel.value = d.to;
      loadOptions();
    });
    fromSel.addEventListener('change', () => { d.from = fromSel.value; loadOptions(); });
    toSel.addEventListener('change', () => { d.to = toSel.value; loadOptions(); });

    /* ---- voice and typing ---- */
    async function runParse(spoken) {
      d.text = spoken;
      setStatus('Understanding your request\u2026');
      try {
        const data = await api('/voice/parse', {
          method: 'POST',
          body: { text: spoken, pickup: d.from || null, pickupProvided: !!d.gps }
        });
        setStatus(data.message);
        speak(data.message, lang.value);
        if (data.understood) {
          if (data.pickup) { d.from = data.pickup; d.gps = null; fromSel.value = d.from; renderGps(); }
          d.to = data.destination;
          toSel.value = d.to;
          loadOptions();
        }
      } catch (error) {
        setStatus(error.message);
      }
    }
    const findBtn = h('button', { class: 'btn ghost', type: 'button' }, 'Find');
    const submitText = () => { const value = text.value.trim(); if (value) runParse(value); };
    findBtn.addEventListener('click', submitText);
    text.addEventListener('keydown', event => { if (event.key === 'Enter') submitText(); });

    const mic = h('button', { class: 'orb', type: 'button', 'aria-label': 'Speak your ride request' }, icon('mic'));
    const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!Recognition) {
      mic.disabled = true;
      setStatus('Voice input needs Chrome or Edge. You can type or pick places.');
    } else {
      const recognition = new Recognition();
      recognition.interimResults = false;
      recognition.maxAlternatives = 1;
      recognition.onresult = event => {
        const spoken = event.results[0][0].transcript;
        text.value = spoken;
        runParse(spoken);
      };
      recognition.onerror = event => { mic.classList.remove('listening'); setStatus('Mic problem: ' + event.error); };
      recognition.onend = () => mic.classList.remove('listening');
      mic.addEventListener('click', () => {
        try {
          recognition.lang = lang.value;
          recognition.start();
          mic.classList.add('listening');
          setStatus('Listening\u2026');
        } catch (e) { /* already listening */ }
      });
    }

    const card = h('section', { class: 'card' },
      h('h2', {}, 'Plan your ride'),
      h('p', { class: 'sub' }, 'Say where you want to go, or choose your places.'),
      h('div', { class: 'plan' },
        h('div', {},
          h('div', { class: 'voice' }, mic, h('p', { class: 'voice-hint' }, '\u201CCharbagh se airport jana hai\u201D')),
          h('div', { class: 'row' }, text, lang, findBtn),
          status,
          h('div', { class: 'divider' }, 'or choose places'),
          h('div', { class: 'pick' }, h('label', {}, 'From', fromSel), swapBtn, h('label', {}, 'To', toSel)),
          gpsRow,
          h('label', { class: 'checkline' }, speakBox, 'Read replies aloud')),
        h('div', {},
          h('h3', {}, 'Choose your ride'),
          optionsBox,
          confirmBox)));

    renderGps();
    renderOptions();
    if (d.to && (d.gps || d.from)) loadOptions();
    return card;
  }

  /* ====================== RIDER: live ride ====================== */

  function personCard(b) {
    return h('div', { class: 'person' },
      h('span', { class: 'avatar lg' }, (b.driverName || '?').charAt(0).toUpperCase()),
      h('div', {},
        h('strong', {}, b.driverName),
        h('small', {}, vLabel(b.vehicleType) + ' \u00B7 ' + (b.vehicleModel || '')),
        h('div', {}, plate(b.vehicleNumber))));
  }

  function mapFor(b, mode) {
    const markers = [];
    const lines = [];
    if (mode === 'toPickup') {
      if (b.driverLat != null) markers.push({ lat: b.driverLat, lng: b.driverLng, kind: 'driver', label: 'Driver' });
      const pickupAt = markers.length;
      markers.push({ lat: b.pickupLat, lng: b.pickupLng, kind: 'pickup', label: b.pickup });
      markers.push({ lat: b.destLat, lng: b.destLng, kind: 'dest', label: b.destination });
      if (pickupAt === 1) lines.push({ from: 0, to: 1 });
      lines.push({ from: pickupAt, to: pickupAt + 1, dashed: true });
    } else {
      markers.push({ lat: b.pickupLat, lng: b.pickupLng, kind: 'pickup', label: b.pickup });
      markers.push({ lat: b.destLat, lng: b.destLng, kind: 'dest', label: b.destination });
      lines.push({ from: 0, to: 1 });
      if (b.driverLat != null) markers.push({ lat: b.driverLat, lng: b.driverLng, kind: 'driver', label: 'Driver' });
    }
    return SafarMap.routeMap({ markers, lines });
  }

  function cancelButton(b, label) {
    const btn = h('button', { class: 'btn danger block', type: 'button' }, label);
    btn.addEventListener('click', async () => {
      if (!window.confirm(isRider() ? 'Cancel this ride?' : 'Give up this ride? It will be offered to another driver.')) return;
      btn.disabled = true;
      try {
        await api('/booking/' + b.bookingId + '/cancel', { method: 'PUT' });
        toast(isRider() ? 'Ride cancelled.' : 'Ride released.', 'ok');
        await refresh();
      } catch (error) {
        toast(error.message, 'err');
        btn.disabled = false;
      }
    });
    return btn;
  }

  function riderRidePanel(b) {
    const label = vLabel(b.vehicleType);

    if (b.tripStatus === 'SEARCHING') {
      return h('section', { class: 'card' }, h('div', { class: 'ride single' }, h('div', {},
        h('div', { class: 'radar' }, h('i'), h('i'), h('i'), h('span', { class: 'radar-core' }, vIcon(b.vehicleType))),
        h('h2', {}, 'Searching for the nearest ' + label.toLowerCase() + '\u2026'),
        h('p', { class: 'muted' }, 'Asking drivers near ' + b.pickup + ' one by one, nearest first.'),
        h('p', { class: 'muted' }, 'Searching for ',
          h('strong', { 'data-since': '1', 'data-base': String(b.searchingSeconds || 0), 'data-t0': String(Date.now()) }, '0s')),
        legs(b.pickup, b.destination),
        h('div', { class: 'trip-line' }, h('span', {}, b.tripDistanceKm + ' km'), h('strong', {}, money(b.billAmount))),
        cancelButton(b, 'Cancel search'))));
    }

    const pinDigits = h('div', { class: 'pin' }, String(b.startPin || '').split('').map(c => h('span', {}, c)));

    if (b.tripStatus === 'ACCEPTED') {
      return h('section', { class: 'card active pop' }, h('div', { class: 'ride' },
        h('div', {},
          h('div', { class: 'live' }, h('i'), 'Driver accepted'),
          h('h2', {}, 'Your ' + label.toLowerCase() + ' is on the way'),
          h('span', { class: 'eta-chip', id: 'live-eta' },
            b.driverToPickupKm != null ? b.driverToPickupKm + ' km away \u00B7 about ' + b.driverEtaMinutes + ' min' : 'Driver is heading to you'),
          personCard(b),
          h('div', { class: 'pinbox' },
            h('small', {}, 'Share this PIN with your driver to start the ride'), pinDigits,
            h('small', {}, 'Ride #' + b.bookingId)),
          legs(b.pickup, b.destination),
          h('div', { class: 'trip-line' }, h('span', {}, b.tripDistanceKm + ' km'), h('strong', {}, money(b.billAmount))),
          cancelButton(b, 'Cancel ride')),
        h('div', {}, mapFor(b, 'toPickup'))));
    }

    // IN_PROGRESS
    return h('section', { class: 'card active pop' }, h('div', { class: 'ride' },
      h('div', {},
        h('div', { class: 'live' }, h('i'), 'Ride in progress'),
        h('h2', {}, 'Heading to ' + b.destination),
        personCard(b),
        legs(b.pickup, b.destination),
        h('div', { class: 'trip-line' }, h('span', {}, b.tripDistanceKm + ' km'), h('strong', {}, money(b.billAmount))),
        h('p', { class: 'muted' }, 'Your driver will finish the ride when you reach your destination.')),
      h('div', {}, mapFor(b, 'inProgress'))));
  }

  /* ====================== DRIVER: requests and rides ====================== */

  function offerCard(o) {
    const expires = Date.now() + (o.offerSecondsLeft || 0) * 1000;
    const label = vLabel(o.vehicleType);
    const accept = h('button', { class: 'btn gold', type: 'button' }, 'Accept ride');
    const decline = h('button', { class: 'btn ghost', type: 'button' }, 'Decline');

    accept.addEventListener('click', async () => {
      accept.disabled = decline.disabled = true;
      try {
        await api('/booking/' + o.bookingId + '/accept', { method: 'PUT' });
        toast('Ride accepted. Head to the pickup point.', 'ok');
      } catch (error) {
        toast(error.message, 'err');
      }
      try { await refresh(); } catch (e) { /* ignore */ }
    });
    decline.addEventListener('click', async () => {
      accept.disabled = decline.disabled = true;
      try { await api('/booking/' + o.bookingId + '/decline', { method: 'PUT' }); } catch (error) { toast(error.message, 'err'); }
      try { await refresh(); } catch (e) { /* ignore */ }
    });

    return h('section', { class: 'card offer' },
      h('div', { class: 'offer-head' },
        h('div', {}, h('p', { class: 'eyebrow' }, 'New ride request'),
          h('h2', {}, label + ' ride \u00B7 ' + money(o.billAmount))),
        h('div', { class: 'count', 'data-expires': String(expires), 'aria-label': 'Seconds left to answer' }, (o.offerSecondsLeft || 0) + 's')),
      h('div', { class: 'offer-cols' },
        legs(o.pickup, o.destination, o.driverToPickupKm != null ? o.driverToPickupKm + ' km from you \u00B7 about ' + o.driverEtaMinutes + ' min' : null),
        h('div', { class: 'facts' },
          h('div', { class: 'fact' }, h('small', {}, 'Rider'), h('strong', {}, o.riderName)),
          h('div', { class: 'fact' }, h('small', {}, 'Trip distance'), h('strong', {}, o.tripDistanceKm + ' km')),
          h('div', { class: 'fact' }, h('small', {}, 'You earn'), h('strong', {}, money(o.billAmount))))),
      h('div', { class: 'offer-actions' }, decline, accept));
  }

  function driverRidePanel(b) {
    if (b.tripStatus === 'ACCEPTED') {
      const pin = h('input', { class: 'pin-input', type: 'text', inputmode: 'numeric', maxlength: '4', placeholder: '\u2022\u2022\u2022\u2022', autocomplete: 'off', 'aria-label': 'Rider PIN' });
      pin.addEventListener('input', () => { pin.value = pin.value.replace(/\D/g, ''); });
      const message = h('p', { class: 'form-msg', role: 'status' });
      const start = h('button', { class: 'btn gold block', type: 'button' }, 'Start ride');
      start.addEventListener('click', async () => {
        if (!/^\d{4}$/.test(pin.value)) { message.className = 'form-msg err'; message.textContent = 'Enter the 4-digit PIN from the rider.'; return; }
        start.disabled = true;
        message.textContent = '';
        try {
          await api('/booking/' + b.bookingId + '/start', { method: 'PUT', body: { pin: pin.value } });
          toast('Ride started. Drive safe!', 'ok');
          await refresh();
        } catch (error) {
          message.className = 'form-msg err';
          message.textContent = error.message;
          start.disabled = false;
          pin.select();
        }
      });

      return h('section', { class: 'card active pop' }, h('div', { class: 'ride' },
        h('div', {},
          h('div', { class: 'live' }, h('i'), 'Ride accepted'),
          h('h2', {}, 'Pick up ' + b.riderName),
          legs(b.pickup, b.destination, b.driverToPickupKm != null ? b.driverToPickupKm + ' km from you \u00B7 about ' + b.driverEtaMinutes + ' min' : null),
          mapsLink(b.pickupLat, b.pickupLng, 'Open pickup in Google Maps'),
          h('div', { class: 'pinbox' },
            h('small', {}, 'Ask the rider for their 4-digit PIN'), h('div', { class: 'pin-wrap' }, pin), message,
            start),
          h('div', { class: 'ride-actions' }, cancelButton(b, 'I can\u2019t make it'))),
        h('div', {}, mapFor(b, 'toPickup'))));
    }

    // IN_PROGRESS: only the driver can finish
    const finish = h('button', { class: 'btn ok block', type: 'button' }, 'Finish ride');
    finish.addEventListener('click', async () => {
      if (!window.confirm('Have you reached ' + b.destination + '? This ends the ride.')) return;
      finish.disabled = true;
      try {
        await api('/booking/' + b.bookingId + '/complete', { method: 'PUT' });
        toast('Ride finished. You earned ' + money(b.billAmount) + '. You are available again.', 'ok');
        await refresh();
      } catch (error) {
        toast(error.message, 'err');
        finish.disabled = false;
      }
    });
    return h('section', { class: 'card active pop' }, h('div', { class: 'ride' },
      h('div', {},
        h('div', { class: 'live' }, h('i'), 'Ride in progress'),
        h('h2', {}, 'Take ' + b.riderName + ' to ' + b.destination),
        legs(b.pickup, b.destination),
        mapsLink(b.destLat, b.destLng, 'Open destination in Google Maps'),
        h('div', { class: 'trip-line' }, h('span', {}, b.tripDistanceKm + ' km'), h('strong', {}, money(b.billAmount))),
        h('div', { class: 'ride-actions' }, finish)),
      h('div', {}, mapFor(b, 'inProgress'))));
  }

  function waitingCard() {
    const online = state.cab && state.cab.available;
    return h('section', { class: 'card' },
      h('h2', {}, 'Ride requests'),
      online
        ? h('div', { class: 'empty' },
            h('div', { class: 'radar' }, h('i'), h('i'), h('i'), h('span', { class: 'radar-core' }, vIcon(state.cab.vehicleType))),
            h('h3', {}, 'You are online'), h('p', {}, 'Waiting for the next ride request nearby.'))
        : h('div', { class: 'empty' },
            h('span', { class: 'big-icon' }, icon('pin')),
            h('h3', {}, 'You are offline'), h('p', {}, 'Set your location and go online to receive ride requests.')));
  }

  /* ====================== DRIVER: vehicle and location ====================== */

  function registerVehicleCard() {
    let type = 'CAB';
    const segs = Object.keys(TYPES).map(key => {
      const btn = h('button', { class: 'seg' + (key === type ? ' active' : ''), type: 'button' }, icon(TYPES[key].icon), TYPES[key].label);
      btn.addEventListener('click', () => {
        type = key;
        segs.forEach(s => s.classList.toggle('active', s === btn));
      });
      return btn;
    });
    const number = h('input', { type: 'text', placeholder: 'UP32 AB 1234', maxlength: '15', autocomplete: 'off' });
    const model = h('input', { type: 'text', placeholder: 'e.g. Maruti Swift Dzire', autocomplete: 'off' });
    const error = h('p', { class: 'form-error', role: 'alert' });
    const submit = h('button', { class: 'btn gold', type: 'submit' }, 'Register my vehicle');

    const form = h('form', { class: 'form', novalidate: true },
      h('div', { class: 'segmented three' }, segs),
      h('div', { class: 'two-col' }, h('label', {}, 'Vehicle number', number), h('label', {}, 'Vehicle model', model)),
      submit, error);

    form.addEventListener('submit', async event => {
      event.preventDefault();
      if (!number.value.trim() || !model.value.trim()) {
        error.textContent = 'Please fill in the vehicle number and model.';
        return;
      }
      submit.disabled = true;
      error.textContent = '';
      try {
        state.cab = await api('/cab/register', {
          method: 'POST',
          body: { vehicleType: type, cabNumber: number.value.trim().toUpperCase(), cabModel: model.value.trim() }
        });
        toast('Vehicle registered. Now set your location and go online.', 'ok');
        state.sig = '';
        renderApp();
      } catch (err) {
        error.textContent = err.message;
        submit.disabled = false;
      }
    });

    return h('section', { class: 'card' },
      h('h2', {}, 'Register your vehicle'),
      h('p', { class: 'sub' }, 'Choose what you drive. Riders can book Cab, Auto and Bike.'),
      form);
  }

  function vehicleCard() {
    const cab = state.cab;
    const onTrip = !!activeRide();
    const mode = onTrip ? 'busy' : cab.available ? 'free' : 'off';
    const label = onTrip ? 'On a ride' : cab.available ? 'Online' : 'Offline';
    const hint = onTrip
      ? 'Finish your current ride to change your status.'
      : cab.available ? 'Nearby riders can be matched to you.' : 'You will not receive requests while offline.';

    // location controls
    const gpsBtn = h('button', { class: 'btn ghost small', type: 'button' }, icon('pin'), ' Use my GPS');
    gpsBtn.addEventListener('click', async () => {
      gpsBtn.disabled = true;
      try {
        const pos = await getPosition();
        state.cab = await api('/cab/location', { method: 'PUT', body: { latitude: pos.lat, longitude: pos.lng } });
        toast('Location set from GPS.', 'ok');
        state.sig = '';
        renderApp();
      } catch (error) {
        toast(error.message, 'err');
        gpsBtn.disabled = false;
      }
    });
    const placeSel = h('select', { 'aria-label': 'Choose a place' },
      [h('option', { value: '' }, 'Or choose a place')].concat(state.locations.map(n => h('option', { value: n }, n))));
    const placeBtn = h('button', { class: 'btn ghost small', type: 'button' }, 'Set');
    placeBtn.addEventListener('click', async () => {
      if (!placeSel.value) return toast('Choose a place first.', 'err');
      placeBtn.disabled = true;
      try {
        state.cab = await api('/cab/location', { method: 'PUT', body: { place: placeSel.value } });
        toast('Location set to ' + state.cab.locationLabel + '.', 'ok');
        state.sig = '';
        renderApp();
      } catch (error) {
        toast(error.message, 'err');
        placeBtn.disabled = false;
      }
    });

    const toggle = h('button', { class: 'btn block ' + (cab.available ? 'ghost' : 'ok'), type: 'button', disabled: onTrip },
      cab.available ? 'Go offline' : 'Go online');
    toggle.addEventListener('click', async () => {
      toggle.disabled = true;
      try {
        if (!cab.available && 'Notification' in window && Notification.permission === 'default') Notification.requestPermission();
        state.cab = await api('/cab/availability', { method: 'PUT', body: { available: !cab.available } });
        toast(state.cab.available ? 'You are online. Ride requests will appear here.' : 'You are offline.', 'ok');
        state.sig = '';
        renderApp();
      } catch (error) {
        toast(error.message, 'err');
        toggle.disabled = false;
      }
    });

    const editBtn = h('button', { class: 'btn ghost block', type: 'button' }, 'Edit vehicle details');
    editBtn.addEventListener('click', openVehicleEditor);

    return h('section', { class: 'card' },
      h('div', { class: 'cab-title' },
        h('div', {}, h('span', { class: 'vbadge' }, vIcon(cab.vehicleType), vLabel(cab.vehicleType)), h('h2', {}, 'Your vehicle')),
        h('span', { class: 'cab-state ' + mode }, label)),
      h('div', { class: 'facts' },
        h('div', { class: 'fact' }, h('small', {}, 'Number'), plate(cab.cabNumber)),
        h('div', { class: 'fact' }, h('small', {}, 'Model'), h('strong', {}, cab.cabModel))),
      h('div', { class: 'locbox' },
        h('div', { class: 'loc-label' }, h('small', {}, 'Your location: '),
          h('strong', { id: 'loc-label' }, cab.latitude == null ? 'Not set yet' : (cab.locationLabel || 'Unknown'))),
        h('div', { class: 'row' }, gpsBtn),
        h('div', { class: 'row', style: 'margin-top:8px' }, placeSel, placeBtn)),
      h('div', { class: 'cab-actions' }, toggle, h('p', { class: 'cab-hint' }, hint), editBtn));
  }

  /* ============================ history ============================ */

  function historyCard() {
    const rider = isRider();
    const list = h('div', { class: 'trips' });
    const filters = ['ALL', 'ACTIVE', 'COMPLETED', 'CANCELLED'];
    const labels = { ALL: 'All', ACTIVE: 'Active', COMPLETED: 'Completed', CANCELLED: 'Cancelled' };
    const chipText = { IN_PROGRESS: 'in progress', NO_DRIVER: 'no driver' };
    const bar = h('div', { class: 'filters' });

    const matches = b => {
      if (state.filter === 'ALL') return true;
      if (state.filter === 'ACTIVE') return isActive(b);
      if (state.filter === 'CANCELLED') return b.tripStatus === 'CANCELLED' || b.tripStatus === 'NO_DRIVER';
      return b.tripStatus === state.filter;
    };

    function renderList() {
      clear(list);
      const rows = state.bookings.filter(matches);
      if (rows.length === 0) {
        list.append(h('div', { class: 'empty' },
          h('span', { class: 'big-icon' }, icon('history')),
          h('h3', {}, 'Nothing here yet'),
          h('p', {}, rider ? 'Your rides will show up here.' : 'Your rides will show up here.')));
        return;
      }
      rows.forEach((b, i) => list.append(
        h('div', { class: 'trip', style: 'animation-delay:' + Math.min(i, 8) * 40 + 'ms' },
          h('span', { class: 'trip-ico' }, vIcon(b.vehicleType)),
          h('div', {},
            h('div', { class: 'trip-route' }, b.pickup + ' \u2192 ' + b.destination),
            h('div', { class: 'trip-sub' },
              [fmtDate(b.bookedAt), b.tripDistanceKm + ' km', rider ? (b.vehicleNumber || '') : b.riderName].filter(Boolean).join(' \u00B7 '))),
          h('div', { class: 'trip-right' },
            h('span', { class: 'trip-fare' }, money(b.billAmount)),
            h('span', { class: 'status-chip ' + b.tripStatus }, chipText[b.tripStatus] || b.tripStatus.toLowerCase())))));
    }

    filters.forEach(key => {
      const btn = h('button', { class: 'filter' + (state.filter === key ? ' active' : ''), type: 'button' }, labels[key]);
      btn.addEventListener('click', () => {
        state.filter = key;
        bar.querySelectorAll('.filter').forEach(el => el.classList.toggle('active', el === btn));
        renderList();
      });
      bar.append(btn);
    });
    renderList();

    return h('section', { class: 'card' },
      h('div', { class: 'history-head' }, h('h2', {}, 'Ride history'), bar), list);
  }

  /* ===================== dialogs: profile and vehicle ===================== */

  function closeModal() {
    if (state.modal) {
      state.modal.remove();
      state.modal = null;
      document.removeEventListener('keydown', onEscape);
    }
  }
  function onEscape(event) { if (event.key === 'Escape') closeModal(); }

  function openModal(title, sections) {
    closeModal();
    const close = h('button', { class: 'modal-close', type: 'button', 'aria-label': 'Close' }, '\u00D7');
    close.addEventListener('click', closeModal);
    const modal = h('div', { class: 'modal glass', role: 'dialog', 'aria-modal': 'true', 'aria-label': title },
      h('div', { class: 'modal-head' }, h('h2', {}, title), close), sections);
    const backdrop = h('div', { class: 'modal-backdrop' }, modal);
    backdrop.addEventListener('mousedown', event => { if (event.target === backdrop) closeModal(); });
    document.addEventListener('keydown', onEscape);
    document.body.append(backdrop);
    state.modal = backdrop;
  }

  const field = (label, input) => h('label', {}, label, input);

  // A small form with its own Save button and an inline success/error message
  function section(title, fields, buttonLabel, onSubmit) {
    const message = h('p', { class: 'form-msg', role: 'status' });
    const button = h('button', { class: 'btn gold', type: 'submit' }, buttonLabel);
    const form = h('form', { class: 'form modal-section', novalidate: true }, h('h3', {}, title), fields, button, message);
    form.addEventListener('submit', async event => {
      event.preventDefault();
      button.disabled = true;
      message.className = 'form-msg';
      message.textContent = '';
      try {
        message.textContent = (await onSubmit()) || 'Saved.';
        message.className = 'form-msg ok';
      } catch (error) {
        message.textContent = error.message;
        message.className = 'form-msg err';
      } finally {
        button.disabled = false;
      }
    });
    return form;
  }

  function vehicleSection(title) {
    const cab = state.cab;
    const type = h('select', {}, Object.keys(TYPES).map(k => h('option', { value: k }, TYPES[k].label)));
    type.value = cab.vehicleType;
    const number = h('input', { type: 'text', maxlength: '15', autocomplete: 'off', value: cab.cabNumber });
    const model = h('input', { type: 'text', autocomplete: 'off', value: cab.cabModel });
    return section(title, [
      field('Vehicle type', type),
      h('div', { class: 'two-col' }, field('Vehicle number', number), field('Vehicle model', model))
    ], 'Save vehicle details', async () => {
      if (!number.value.trim() || !model.value.trim()) throw new Error('Please fill in the number and model.');
      state.cab = await api('/cab/mine', {
        method: 'PUT',
        body: { vehicleType: type.value, cabNumber: number.value.trim().toUpperCase(), cabModel: model.value.trim() }
      });
      state.sig = '';
      renderApp();
      return 'Vehicle details updated.';
    });
  }

  function openVehicleEditor() {
    openModal('Edit vehicle details', [vehicleSection('Your vehicle')]);
  }

  function openProfile() {
    const u = state.user;
    const rider = u.role === 'RIDER';

    const name = h('input', { type: 'text', autocomplete: 'name', value: u.name });
    const email = h('input', { type: 'email', value: u.email, disabled: true });
    const age = h('input', { type: 'number', min: rider ? '18' : '21', max: '100', value: String(u.age) });
    const gender = h('select', {}, ['MALE', 'FEMALE', 'OTHER'].map(g =>
      h('option', { value: g }, g.charAt(0) + g.slice(1).toLowerCase())));
    if (u.gender) gender.value = u.gender;

    const personal = section('Personal details', [
      field('Full name', name),
      field('Email (your login, cannot be changed)', email),
      h('div', { class: 'two-col' }, field('Age', age), rider ? field('Gender', gender) : null)
    ], 'Save changes', async () => {
      const body = { name: name.value.trim(), age: parseInt(age.value, 10), gender: rider ? gender.value : null };
      if (!body.name || !body.age) throw new Error('Please enter your name and age.');
      state.user = await api('/auth/profile', { method: 'PUT', body });
      refreshUserChip();
      if (state.cab) { try { state.cab = await api('/cab/mine'); } catch (e) { /* keep old */ } }
      state.sig = '';
      renderApp();
      return 'Profile updated.';
    });

    const current = h('input', { type: 'password', autocomplete: 'current-password' });
    const next = h('input', { type: 'password', autocomplete: 'new-password' });
    const again = h('input', { type: 'password', autocomplete: 'new-password' });
    const password = section('Change password', [
      field('Current password', current),
      h('div', { class: 'two-col' }, field('New password', next), field('Repeat new password', again))
    ], 'Update password', async () => {
      if (!current.value || !next.value) throw new Error('Please fill in all the password fields.');
      if (next.value.length < 8) throw new Error('New password must be at least 8 characters.');
      if (next.value !== again.value) throw new Error('The new passwords do not match.');
      await api('/auth/password', { method: 'PUT', body: { currentPassword: current.value, newPassword: next.value } });
      current.value = next.value = again.value = '';
      return 'Password changed. Other devices were logged out.';
    });

    openModal('Your profile', [personal, !rider && state.cab ? vehicleSection('Vehicle details') : null, password]);
  }

  /* ============================== start ============================== */

  async function boot() {
    SafarScene.startBokeh($('#bokeh'));
    initAuth();
    $('#logout-btn').addEventListener('click', () => logout(false));
    $('#profile-btn').addEventListener('click', openProfile);
    if (state.token) {
      try {
        state.user = await api('/auth/me');
        await enterApp();
        return;
      } catch (e) { clearSession(); }
    }
    showAuth();
  }
  boot();
})();
