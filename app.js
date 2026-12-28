/**
 * SURAJ V6.4 — openGym Dark Transformation Web App Controller
 * Recomposition • Heavy Phase • Re-anchored Deload (Dec 21, 2026) • Water & Checklist
 */
(function () {
  'use strict';

  const DATA = (typeof ROUTINE_DATA !== 'undefined' ? ROUTINE_DATA : window.ROUTINE_DATA) || {};
  const BODY_PATHS = (typeof window !== 'undefined' && window.BODY_PATHS) || { front: { vb: '0 95 727 1280', p: {} }, back: { vb: '0 95 727 1280', p: {} } };
  const STORAGE_KEY = 'suraj_gym_storage_v3';

  function localDateISO(d = new Date()) {
    const off = d.getTimezoneOffset();
    const local = new Date(d.getTime() - off * 60000);
    return local.toISOString().slice(0, 10);
  }

  function dayKeyFromDate(dateStr) {
    const [y, m, d] = dateStr.split('-').map(Number);
    const dt = new Date(y, (m || 1) - 1, d || 1);
    return ['sunday', 'monday', 'tuesday', 'wednesday', 'thursday', 'friday', 'saturday'][dt.getDay()];
  }

  const defaultSettings = {
    soundEnabled: localStorage.getItem('suraj_timer_sound_enabled') !== 'false',
    restSoundId: 'suraj_default',
    warningCountdownEnabled: true,
    vibrationEnabled: true,
    autoStartRest: true,
    defaultWeightStep: 2.5,
    defaultListView: false,
    expandCuesDefault: false,
    autoAdvanceExercise: false,
    christmasTheme: true,
    snowAnimation: true,
    accentChoice: 'lime',
    forceDeloadMode: false,
    cloudGistToken: '',
    cloudGistId: '',
    cloudAutoSync: true,
    cloudLastSync: '',
    notifEnabled: true,
    notifGymTime: '06:15',
    notifQuietStart: '22:30',
    notifQuietEnd: '05:00',
    notifPreWorkoutEnabled: true,
    notifPostWorkoutEnabled: true,
    notifPostWorkoutTime: '07:45',
    notifLunchEnabled: true,
    notifLunchTime: '13:00',
    notifDinnerEnabled: true,
    notifDinnerTime: '19:45',
    notifWalkEnabled: true,
    notifWalkTime: '20:30',
    notifSleepEnabled: true,
    notifSleepTime: '21:50',
    notifSundayReviewEnabled: true,
    notifSundayReviewTime: '20:00',
    notifCheckInEnabled: true,
    notifCheckInTime: '10:00'
  };

  const SEEDED_WEIGH_INS = [
    { date: '2026-12-13', weightKg: 66.0, waistCm: null, sleepHours: 7.5 },
    { date: '2026-12-27', weightKg: 65.65, waistCm: null, sleepHours: null }
  ];

  const SEEDED_CHECK_INS = [
    { id: 'seed_nov15', date: '2026-11-15', overallPercent: 44, weightKg: 66.0, waistCm: null, notes: 'Program V6.2 audit baseline (+5% from Oct 27).', photos: [] },
    { id: 'seed_dec13', date: '2026-12-13', overallPercent: 50, weightKg: 66.0, waistCm: null, notes: 'Day 175 (Week 25) halfway mark. Mini-cut V6.3 begins Mon Dec 14.', photos: [] }
  ];

  const defaultState = {
    selectedDate: localDateISO(),
    selectedDayId: dayKeyFromDate(localDateISO()),
    selectedWeek: 1,
    checkedSets: {},          // legacy fallback + today's quick sync
    checkedSetsByDate: {},    // { "2026-12-09": { "monday_ex_1_1": true } }
    customSetsByDate: {},     // { "2026-12-09": { "monday_ex_1_1": { weight, reps, rir } } }
    customSetsData: {},       // legacy fallback
    gymSessions: {},          // { "2026-12-09": { inTime, outTime, inMs, durationMinutes, done } }
    weeklyLogs: {},           // { "1": { bodyweight, belly, sleep, notes, lifts } }
    proteinByDate: {},        // { "2026-12-09": 130 }
    mobilityByDate: {},       // { "2026-12-09": true }
    cardioDoneByDate: {},     // { "2026-12-14": true }
    dailyHabitsByDate: {},    // { "2026-12-14": { eggs5, soya38g, milk, proteinMet, water3to4L, nightWalk, noFoodAfter9Pm, sleepHours } }
    weighIns: SEEDED_WEIGH_INS.slice(),
    photoCheckIns: SEEDED_CHECK_INS.slice(),
    customSoundsMeta: [],     // [{ id, name }]
    customProteinSources: [], // [{ id, food, serving, grams }]
    settings: Object.assign({}, defaultSettings)
  };

  let state = loadState();

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const p = JSON.parse(raw);
        const merged = Object.assign({}, defaultState, p);
        merged.settings = Object.assign({}, defaultSettings, p.settings || {});
        if (!Array.isArray(merged.weighIns) || !merged.weighIns.length) merged.weighIns = SEEDED_WEIGH_INS.slice();
        if (!Array.isArray(merged.photoCheckIns) || !merged.photoCheckIns.length) merged.photoCheckIns = SEEDED_CHECK_INS.slice();
        if (!merged.dailyHabitsByDate) merged.dailyHabitsByDate = {};
        if (!merged.cardioDoneByDate) merged.cardioDoneByDate = {};
        // Migrate legacy flat checkedSets to today if present & date map empty
        const today = localDateISO();
        if (p.checkedSets && Object.keys(p.checkedSets).length && !merged.checkedSetsByDate[today]) {
          merged.checkedSetsByDate[today] = Object.assign({}, p.checkedSets);
        }
        if (typeof p.todayProtein === 'number' && p.todayProtein > 0 && p.proteinDate && !merged.proteinByDate[p.proteinDate]) {
          merged.proteinByDate[p.proteinDate] = p.todayProtein;
        }
        return merged;
      }
    } catch (e) {
      console.warn('Could not load state', e);
    }
    return Object.assign({}, defaultState);
  }

  function saveState(triggerCloud = true) {
    try {
      localStorage.setItem('suraj_timer_sound_enabled', state.settings.soundEnabled ? 'true' : 'false');
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
      if (triggerCloud) scheduleCloudSync();
    } catch (e) {
      console.warn('Could not save state', e);
    }
  }

  function applyAccentTheme() {
    const choice = state.settings.accentChoice || 'lime';
    if (choice === 'lime') {
      document.documentElement.removeAttribute('data-accent');
    } else {
      document.documentElement.setAttribute('data-accent', choice);
    }
  }

  // -------------------------------------------------------------
  // UI STATE & NAVIGATION (Exact openGym Back Button History Guard)
  // -------------------------------------------------------------
  let ui = {
    activeView: 'view-home',
    lastRootView: 'view-home',
    hubSubTab: 'guide',
    statsTab: 'overview',
    muscleMode: 'planned',
    selectedMuscle: 'chest',
    calendarYM: localDateISO().slice(0, 7),
    selectedCalendarDate: localDateISO(),
    focusIndex: 0,
    showAllExercises: state.settings.defaultListView,
    swirlTrigger: 0
  };

  const ROOT_VIEWS = new Set(['view-home', 'view-plan', 'view-stats', 'view-hub']);
  let exitArmedAt = -Infinity;
  let exitArmedView = null;

  function showToast(msg) {
    const box = document.getElementById('toast-container');
    if (!box) return;
    box.innerHTML = `<div class="toast-msg">${escHtml(msg)}</div>`;
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => { box.innerHTML = ''; }, 2200);
  }

  function closeTopModalIfAny() {
    const modals = ['tempo-modal', 'custom-food-modal', 'sound-picker-modal', 'weight-step-modal', 'warmup-modal', 'rest-timer-modal'];
    for (const id of modals) {
      const el = document.getElementById(id);
      if (el && el.style.display !== 'none') {
        el.style.display = 'none';
        return true;
      }
    }
    return false;
  }

  function switchView(viewId, pushHistory = true) {
    if (ui.activeView !== viewId) {
      exitArmedAt = -Infinity;
    }
    if (ROOT_VIEWS.has(ui.activeView)) {
      ui.lastRootView = ui.activeView;
    }
    ui.activeView = viewId;

    document.querySelectorAll('.view-section').forEach(el => {
      el.classList.toggle('active', el.id === viewId);
    });
    document.querySelectorAll('.nav-tab').forEach(btn => {
      btn.classList.toggle('active', btn.dataset.view === viewId);
    });

    if (pushHistory && window.history && window.history.pushState) {
      window.history.pushState({ view: viewId }, '');
    }

    renderHeader();
    renderActiveView();
    updateSnowLoopState();
    window.scrollTo({ top: 0, behavior: 'instant' });
  }

  function installBackGuard() {
    if (window.history && window.history.replaceState) {
      window.history.replaceState({ view: 'view-home' }, '');
    }
    window.addEventListener('popstate', () => {
      if (closeTopModalIfAny()) {
        window.history.pushState({ view: ui.activeView }, '');
        return;
      }
      if (ui.activeView === 'view-settings' || ui.activeView === 'view-workout') {
        switchView(ui.lastRootView || 'view-home', false);
        window.history.pushState({ view: ui.activeView }, '');
        return;
      }
      const now = Date.now();
      if (exitArmedView === ui.activeView && now - exitArmedAt < 2000) {
        exitArmedAt = -Infinity;
        return; // Allow exit on second press within 2s
      }
      exitArmedView = ui.activeView;
      exitArmedAt = now;
      showToast('Press back again to exit');
      window.history.pushState({ view: ui.activeView }, '');
    });
  }

  // -------------------------------------------------------------
  // INDEXEDDB STORE FOR CUSTOM UPLOADED SOUNDS (Eigen / openGym style)
  // -------------------------------------------------------------
  const DB_NAME = 'suraj_custom_audio_db';
  function openAudioDb() {
    return new Promise((resolve, reject) => {
      if (!window.indexedDB) return reject('No IndexedDB');
      const req = indexedDB.open(DB_NAME, 1);
      req.onupgradeneeded = () => {
        if (!req.result.objectStoreNames.contains('sounds')) {
          req.result.createObjectStore('sounds', { keyPath: 'id' });
        }
      };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => reject(req.error);
    });
  }

  async function saveCustomAudioBlob(id, name, blob) {
    const db = await openAudioDb();
    return new Promise((resolve, reject) => {
      const tx = db.transaction('sounds', 'readwrite');
      tx.objectStore('sounds').put({ id, name, blob });
      tx.oncomplete = () => resolve(true);
      tx.onerror = () => reject(tx.error);
    });
  }

  async function getCustomAudioBlob(id) {
    try {
      const db = await openAudioDb();
      return await new Promise((resolve) => {
        const tx = db.transaction('sounds', 'readonly');
        const req = tx.objectStore('sounds').get(id);
        req.onsuccess = () => resolve(req.result ? req.result.blob : null);
        req.onerror = () => resolve(null);
      });
    } catch { return null; }
  }

  async function deleteCustomAudioBlob(id) {
    try {
      const db = await openAudioDb();
      const tx = db.transaction('sounds', 'readwrite');
      tx.objectStore('sounds').delete(id);
    } catch {}
  }

  // -------------------------------------------------------------
  // AUDIO ENGINE: Suraj Default + All 6 openGym Sounds + Custom Upload
  // -------------------------------------------------------------
  const BUILTIN_SOUNDS = [
    { id: 'suraj_default', title: 'Suraj Original (Default)', sub: 'Signature 3s warning + gym chime' },
    { id: 'chime', title: 'Chime', sub: 'openGym high-low-high harmonic triad' },
    { id: 'classic', title: 'Classic Beeps', sub: 'Traditional triple tone (880 / 1320 Hz)' },
    { id: 'bell', title: 'Gym Bell', sub: 'Two bright metallic strikes' },
    { id: 'beep', title: 'Watch Beep', sub: 'Crisp double sports-watch beeps' },
    { id: 'whistle', title: 'Coach Whistle', sub: 'Rising two-note referee whistle' },
    { id: 'soft', title: 'Soft Rise', sub: 'Gentle sine tones for headphones' }
  ];

  const REST_SYNTH = {
    chime: { notes: [[1319, 0.16, 0], [988, 0.16, 0.22], [1319, 0.5, 0.44]], peak: 0.9, hold: 0.6, harmonics: [1, 0.6, 0.35, 0.2] },
    classic: { notes: [[880, 0.15, 0], [880, 0.15, 0.25], [1320, 0.4, 0.5]], peak: 0.85, hold: 0.9, harmonics: [1] },
    bell: { notes: [[1319, 0.9, 0], [1047, 1.3, 0.4]], peak: 0.55, hold: 0, harmonics: [1, 0.25, 0.5, 0.1, 0.3] },
    beep: { notes: [[1760, 0.08, 0], [1760, 0.08, 0.13], [1760, 0.08, 0.4], [1760, 0.08, 0.53]], peak: 0.8, hold: 0.8, harmonics: [1, 0.6, 0.35, 0.2] },
    whistle: { notes: [[1300, 0.16, 0, 2100], [1500, 0.42, 0.22, 2500]], peak: 0.7, hold: 0.55, harmonics: [1] },
    soft: { notes: [[659, 0.4, 0], [784, 0.4, 0.2], [988, 0.8, 0.4]], peak: 0.35, hold: 0, harmonics: [1] }
  };

  let audioCtx = null;
  let audioUnlocked = false;

  function unlockAudio() {
    try {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (!audioCtx && AC) audioCtx = new AC();
      if (audioCtx && audioCtx.state === 'suspended') audioCtx.resume();
      if (!audioUnlocked) {
        audioUnlocked = true;
        ['rest-chime-audio', 'rest-warning-audio'].forEach(id => {
          const el = document.getElementById(id);
          if (el) {
            el.volume = 0.01;
            el.play().then(() => { el.pause(); el.currentTime = 0; el.volume = 1; }).catch(() => {});
          }
        });
      }
    } catch {}
  }
  document.addEventListener('pointerdown', unlockAudio, { once: true });

  function playSynthTone(spec) {
    try {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (!AC) return;
      if (!audioCtx) audioCtx = new AC();
      if (audioCtx.state === 'suspended') audioCtx.resume();
      const now = audioCtx.currentTime;
      const wave = audioCtx.createPeriodicWave(
        new Float32Array(spec.harmonics.length + 1),
        Float32Array.from([0, ...spec.harmonics])
      );
      spec.notes.forEach(([freq, dur, when, glideTo]) => {
        const osc = audioCtx.createOscillator();
        const gain = audioCtx.createGain();
        osc.setPeriodicWave(wave);
        osc.frequency.setValueAtTime(freq, now + when);
        if (glideTo) osc.frequency.linearRampToValueAtTime(glideTo, now + when + dur);
        const holdEnd = Math.max(0.02, dur * (spec.hold || 0.02));
        gain.gain.setValueAtTime(0.001, now + when);
        gain.gain.exponentialRampToValueAtTime(spec.peak, now + when + 0.02);
        if (holdEnd > 0.025) gain.gain.setValueAtTime(spec.peak, now + when + holdEnd);
        gain.gain.exponentialRampToValueAtTime(0.001, now + when + dur);
        osc.connect(gain);
        gain.connect(audioCtx.destination);
        osc.start(now + when);
        osc.stop(now + when + dur + 0.02);
      });
    } catch (e) { console.warn('Synth error', e); }
  }

  async function playEndRestSound(soundId = state.settings.restSoundId, previewWarning = false) {
    if (!state.settings.soundEnabled) return;
    if (soundId === 'suraj_default') {
      const warnEl = document.getElementById('rest-warning-audio');
      const chimeEl = document.getElementById('rest-chime-audio');
      if (previewWarning && warnEl) {
        warnEl.currentTime = 0;
        warnEl.volume = 1;
        warnEl.play().catch(() => {});
        setTimeout(() => {
          if (chimeEl) { chimeEl.currentTime = 0; chimeEl.volume = 1; chimeEl.play().catch(() => {}); }
        }, 1200);
        return;
      }
      if (chimeEl) {
        chimeEl.currentTime = 0;
        chimeEl.volume = 1;
        chimeEl.play().catch(() => playSynthTone(REST_SYNTH.chime));
        return;
      }
    }
    if (soundId && soundId.startsWith('u_')) {
      const blob = await getCustomAudioBlob(soundId);
      if (blob) {
        const url = URL.createObjectURL(blob);
        const a = new Audio(url);
        a.onended = () => URL.revokeObjectURL(url);
        a.play().catch(() => {});
        return;
      }
    }
    playSynthTone(REST_SYNTH[soundId] || REST_SYNTH.chime);
  }

  function playWarningBeep() {
    if (!state.settings.soundEnabled || !state.settings.warningCountdownEnabled) return;
    const warnEl = document.getElementById('rest-warning-audio');
    if (warnEl) {
      warnEl.currentTime = 0;
      warnEl.volume = 1;
      warnEl.play().catch(() => {});
    }
  }

  function triggerVibration() {
    if (!state.settings.soundEnabled || !state.settings.vibrationEnabled) return;
    if (navigator.vibrate) {
      navigator.vibrate([220, 120, 220, 120, 420]);
    }
  }

  function getSoundLabel(id) {
    const b = BUILTIN_SOUNDS.find(x => x.id === id);
    if (b) return b.title.replace(' (Default)', '');
    const c = (state.customSoundsMeta || []).find(x => x.id === id);
    return c ? c.name : 'Suraj Original';
  }

  // -------------------------------------------------------------
  // REST TIMER STATE MACHINE
  // -------------------------------------------------------------
  const timer = {
    total: 90,
    remaining: 90,
    running: false,
    exerciseName: 'Rest Timer',
    endTimeMs: 0,
    warned: false,
    intervalId: null
  };

  function startRestTimer(seconds, exName) {
    timer.total = Math.max(5, seconds || 90);
    timer.remaining = timer.total;
    timer.exerciseName = exName || 'Rest Timer';
    timer.running = true;
    timer.warned = false;
    timer.endTimeMs = Date.now() + timer.total * 1000;
    clearInterval(timer.intervalId);
    timer.intervalId = setInterval(tickRestTimer, 250);
    renderTimerUI();
  }

  function tickRestTimer() {
    if (!timer.running) return;
    const left = Math.max(0, Math.ceil((timer.endTimeMs - Date.now()) / 1000));
    timer.remaining = left;
    if (left <= 4 && left >= 1 && !timer.warned) {
      timer.warned = true;
      playWarningBeep();
    }
    if (left <= 0) {
      timer.running = false;
      clearInterval(timer.intervalId);
      playEndRestSound(state.settings.restSoundId, false);
      triggerVibration();
      showToast('Rest complete — next set ready!');
    }
    renderTimerUI();
  }

  function toggleRestTimer() {
    if (timer.running) {
      timer.running = false;
      clearInterval(timer.intervalId);
    } else {
      if (timer.remaining <= 0) timer.remaining = timer.total;
      timer.running = true;
      timer.endTimeMs = Date.now() + timer.remaining * 1000;
      clearInterval(timer.intervalId);
      timer.intervalId = setInterval(tickRestTimer, 250);
    }
    renderTimerUI();
  }

  function adjustRestTimer(delta) {
    if (timer.running) {
      timer.endTimeMs = Math.max(Date.now() + 5000, timer.endTimeMs + delta * 1000);
      timer.remaining = Math.ceil((timer.endTimeMs - Date.now()) / 1000);
    } else {
      timer.remaining = Math.max(5, timer.remaining + delta);
      timer.total = Math.max(timer.total, timer.remaining);
    }
    if (timer.remaining > 4) timer.warned = false;
    renderTimerUI();
  }

  function stopRestTimer() {
    timer.running = false;
    clearInterval(timer.intervalId);
    timer.remaining = timer.total;
    timer.warned = false;
    renderTimerUI();
  }

  function fmtSec(s) {
    const m = Math.floor(s / 60);
    const r = s % 60;
    return `${m}:${String(r).padStart(2, '0')}`;
  }

  function renderTimerUI() {
    const dock = document.getElementById('rest-timer-dock');
    const digits = document.getElementById('timer-dock-digits');
    const exEl = document.getElementById('timer-dock-ex');
    const fill = document.getElementById('timer-dock-progress-fill');
    const playIcon = document.getElementById('dock-play-icon');

    const showDock = timer.running || ui.activeView === 'view-workout';
    if (dock) dock.style.display = (showDock && ui.activeView !== 'view-settings') ? 'block' : 'none';
    if (digits) digits.textContent = fmtSec(timer.remaining);
    if (exEl) exEl.textContent = timer.running ? timer.exerciseName : 'Rest ready • tap to open';
    if (fill) fill.style.width = `${Math.round((timer.remaining / Math.max(1, timer.total)) * 100)}%`;
    if (playIcon) playIcon.textContent = timer.running ? 'pause' : 'play_arrow';

    const rDigits = document.getElementById('timer-ring-digits');
    const rStatus = document.getElementById('timer-ring-status');
    const rSub = document.getElementById('timer-modal-subtitle');
    const rToggle = document.getElementById('btn-timer-toggle-play');
    const rCircle = document.getElementById('timer-ring-progress');
    const muteIcon = document.getElementById('timer-mute-icon');
    if (rDigits) rDigits.textContent = fmtSec(timer.remaining);
    if (rStatus) rStatus.textContent = timer.running ? (timer.remaining <= 4 ? 'Get ready to lift' : '3s chime + vibration at end') : 'Paused';
    if (rSub) rSub.textContent = timer.exerciseName;
    if (rToggle) rToggle.textContent = timer.running ? 'Pause' : 'Start';
    if (muteIcon) muteIcon.textContent = state.settings.soundEnabled ? 'volume_up' : 'volume_off';
    if (rCircle) {
      const circ = 540.35;
      const frac = timer.remaining / Math.max(1, timer.total);
      rCircle.style.strokeDashoffset = String(circ * (1 - frac));
    }
  }

  // -------------------------------------------------------------
  // MUSCLE ENGINE & ANATOMICAL SVG BODYMAP (Exact openGym port)
  // -------------------------------------------------------------
  const MUSCLE_ORDER = [
    'trapezius', 'front-delts', 'side-delts', 'rear-delts', 'chest', 'lats', 'upper-back',
    'biceps', 'triceps', 'forearm', 'abs', 'obliques', 'lower-back',
    'gluteal', 'quadriceps', 'hamstring', 'calves', 'hip-flexors'
  ];
  const INERT_SLUGS = new Set(['head', 'hair', 'neck', 'hands', 'feet', 'knees', 'ankles']);
  const MUSCLE_NAMES = {
    'trapezius': 'Traps', 'front-delts': 'Front Delts', 'side-delts': 'Side Delts', 'rear-delts': 'Rear Delts',
    'chest': 'Chest', 'lats': 'Lats', 'upper-back': 'Upper Back', 'biceps': 'Biceps', 'triceps': 'Triceps',
    'forearm': 'Forearms', 'abs': 'Abs', 'obliques': 'Obliques', 'lower-back': 'Lower Back',
    'gluteal': 'Glutes', 'quadriceps': 'Quads', 'hamstring': 'Hamstrings', 'calves': 'Calves', 'hip-flexors': 'Hip Flexors'
  };
  const WEEKLY_TARGETS = {
    chest: '12–22', lats: '12–20', 'upper-back': '8–16', 'front-delts': '6–14', 'side-delts': '10–16',
    'rear-delts': '8–16', biceps: '10–16', triceps: '10–16', forearm: '4–10', abs: '18–33', obliques: '6–14',
    quadriceps: '10–18', hamstring: '8–14', gluteal: '6–14', calves: '8–14', trapezius: '4–10', 'lower-back': '4–8'
  };

  function musclesForExercise(ex) {
    const n = (ex.name || '').toLowerCase();
    const out = {};
    const add = (slug, w) => { if (!out[slug] || w > out[slug]) out[slug] = w; };
    if (n.includes('incline barbell press') || n.includes('incline dumbbell press')) {
      add('chest', 1); add('front-delts', 0.5); add('triceps', 0.4);
    } else if (n.includes('incline db fly') || n.includes('cable low-to-high')) {
      add('chest', 1); add('front-delts', 0.4);
    } else if (n.includes('decline') || n.includes('flat barbell bench') || n.includes('cable high-to-low')) {
      add('chest', 1); add('triceps', 0.4); add('front-delts', 0.4);
    } else if (n.includes('dips')) {
      add('chest', 1); add('triceps', 0.8); add('front-delts', 0.4);
    } else if (n.includes('lateral raise')) {
      add('side-delts', 1);
    } else if (n.includes('reverse fly') || n.includes('reverse pec deck') || n.includes('face pull')) {
      add('rear-delts', 1); add('upper-back', 0.4); add('trapezius', 0.4);
    } else if (n.includes('shoulder press')) {
      add('front-delts', 1); add('side-delts', 0.7); add('triceps', 0.4);
    } else if (n.includes('skull crusher') || n.includes('tricep')) {
      add('triceps', 1);
    } else if (n.includes('pull-ups') || n.includes('pulldown') || n.includes('pullover')) {
      add('lats', 1); add('upper-back', 0.4); add('biceps', 0.4);
    } else if (n.includes('chin-ups')) {
      add('lats', 1); add('biceps', 0.7); add('upper-back', 0.4);
    } else if (n.includes('row')) {
      add('lats', 1); add('upper-back', 0.9); add('biceps', 0.4); add('rear-delts', 0.4);
    } else if (n.includes('reverse curl')) {
      add('forearm', 1); add('biceps', 0.4);
    } else if (n.includes('curl')) {
      add('biceps', 1); add('forearm', 0.5);
    } else if (n.includes('shrug')) {
      add('trapezius', 1); add('forearm', 0.3);
    } else if (n.includes('heel tap')) {
      add('obliques', 1); add('abs', 0.4);
    } else if (n.includes('crunch') && !n.includes('reverse')) {
      add('abs', 1);
    } else if (n.includes('raise') || n.includes('reverse crunch') || n.includes('ab wheel') || n.includes('plank')) {
      add('abs', 1); add('obliques', 0.4); add('hip-flexors', 0.3);
    } else if (n.includes('squat') || n.includes('leg press')) {
      add('quadriceps', 1); add('gluteal', 0.7);
    } else if (n.includes('romanian deadlift')) {
      add('hamstring', 1); add('gluteal', 0.8); add('lower-back', 0.5);
    } else if (n.includes('leg curl')) {
      add('hamstring', 1);
    } else if (n.includes('calf')) {
      add('calves', 1);
    }
    return out;
  }

  function loadOfDay(dayObj, checkedMap = null, onlyExId = null) {
    const load = {};
    if (!dayObj || !dayObj.exercises) return load;
    dayObj.exercises.forEach(ex => {
      if (onlyExId && ex.id !== onlyExId) return;
      const sets = ex.workingSets || [];
      const active = checkedMap
        ? sets.filter(s => checkedMap[`${dayObj.id}_${ex.id}_${s.set}`]).length
        : sets.length;
      if (active > 0) {
        const mw = musclesForExercise(ex);
        Object.entries(mw).forEach(([slug, factor]) => {
          load[slug] = (load[slug] || 0) + active * factor;
        });
      }
    });
    if (!checkedMap && !onlyExId && dayObj.finisher && /face pull/i.test(dayObj.finisher.name)) {
      load['rear-delts'] = (load['rear-delts'] || 0) + 2;
      load['upper-back'] = (load['upper-back'] || 0) + 0.8;
    }
    return load;
  }

  function loadOfWeeklyPlan() {
    const tot = {};
    (DATA.days || []).forEach(day => {
      Object.entries(loadOfDay(day)).forEach(([s, v]) => { tot[s] = (tot[s] || 0) + v; });
    });
    return tot;
  }

  function loadOfCompletedWeek() {
    const tot = {};
    const now = new Date();
    const dayIdx = (now.getDay() + 6) % 7; // Mon=0
    const monday = new Date(now.getFullYear(), now.getMonth(), now.getDate() - dayIdx);
    for (let i = 0; i < 7; i++) {
      const d = new Date(monday.getFullYear(), monday.getMonth(), monday.getDate() + i);
      const iso = localDateISO(d);
      const checked = state.checkedSetsByDate[iso];
      if (!checked) continue;
      const dayObj = (DATA.days || []).find(x => x.id === dayKeyFromDate(iso));
      if (!dayObj) continue;
      Object.entries(loadOfDay(dayObj, checked)).forEach(([s, v]) => { tot[s] = (tot[s] || 0) + v; });
    }
    return tot;
  }

  function auditLoadMap() {
    const m = {};
    ((DATA.progress && DATA.progress.muscles) || []).forEach(item => {
      const l = item.muscle.toLowerCase();
      const pct = item.percent || 0;
      if (l.includes('back')) { m.lats = pct; m['upper-back'] = pct; m.trapezius = pct * 0.85; }
      else if (l.includes('chest')) m.chest = pct;
      else if (l.includes('arms')) { m.biceps = pct; m.triceps = pct; m.forearm = pct * 0.8; }
      else if (l.includes('shoulder')) { m['side-delts'] = pct; m['front-delts'] = pct; }
      else if (l.includes('rear delt')) m['rear-delts'] = pct;
      else if (l.includes('upper abs')) m.abs = pct;
      else if (l.includes('lower belly')) m.obliques = Math.max(pct, 10);
    });
    m.quadriceps = 48; m.hamstring = 44; m.gluteal = 46; m.calves = 40;
    return m;
  }

  function levelsOf(load) {
    const vals = Object.values(load || {});
    const peak = vals.length ? Math.max(...vals) : 0;
    if (peak <= 0) return {};
    const lv = {};
    Object.entries(load).forEach(([s, v]) => {
      if (v > 0) {
        const r = v / peak;
        lv[s] = r >= 0.78 ? 4 : r >= 0.52 ? 3 : r >= 0.28 ? 2 : 1;
      }
    });
    return lv;
  }

  function regionLevel(levels, slug) {
    const own = levels[slug] || 0;
    if (slug === 'front-delts' || slug === 'rear-delts') {
      return Math.max(own, levels['side-delts'] || 0);
    }
    return own;
  }

  function renderViewSVG(viewData, levels, selectedSlug, interactive) {
    const pMap = viewData.p || {};
    const sil = (pMap['__silhouette__'] || []).map(d => `<path class="bm-sil" d="${d}"/>`).join('');
    const rest = Object.entries(pMap).map(([slug, paths]) => {
      if (slug === '__silhouette__') return '';
      if (INERT_SLUGS.has(slug)) {
        return paths.map(d => `<path class="bm-inert" d="${d}"/>`).join('');
      }
      const lv = regionLevel(levels, slug);
      const sel = selectedSlug === slug ? ' bm-selected' : '';
      const cls = `bm-m${lv ? ` bm-lv-${lv}` : ''}${sel}`;
      return paths.map(d => `<path class="${cls}" data-muscle="${slug}" d="${d}"/>`).join('');
    }).join('');
    return `<svg class="${interactive ? 'bm-svg' : ''}" viewBox="${viewData.vb}" aria-hidden="${!interactive}">${sil}${rest}</svg>`;
  }

  function renderBodyMapPair(load, selectedSlug = null, interactive = true) {
    const levels = levelsOf(load);
    return `<div class="bm-pair">${renderViewSVG(BODY_PATHS.front, levels, selectedSlug, interactive)}${renderViewSVG(BODY_PATHS.back, levels, selectedSlug, interactive)}</div>`;
  }

  function renderMiniBodyMap(load) {
    const levels = levelsOf(load);
    return `<span class="bm-mini">${renderViewSVG(BODY_PATHS.front, levels, null, false)}${renderViewSVG(BODY_PATHS.back, levels, null, false)}</span>`;
  }

  // -------------------------------------------------------------
  // TILL-DATE STATS, VOLUME & CALENDAR HELPERS
  // -------------------------------------------------------------
  function parseW(raw) {
    const s = String(raw || '').replace(',', '.').trim();
    if (!s || /^bw$/i.test(s) || s.toLowerCase().includes('body')) return 0;
    const m = s.match(/(\d+(?:\.\d+)?)/);
    return m ? parseFloat(m[1]) : 0;
  }

  function parseR(raw) {
    const s = String(raw || '').trim();
    const rg = s.match(/(\d+)\s*[-–]\s*(\d+)/);
    if (rg) return Math.round((+rg[1] + +rg[2]) / 2);
    const single = s.match(/(\d+)/);
    return single ? Math.max(1, Math.min(100, +single[1])) : 10;
  }

  // -------------------------------------------------------------
  // DELOAD ENGINE (Every 6th Week from Jun 22 -> Wk 30 = Jan 11-17, 2027) & V6.3 RULES
  // -------------------------------------------------------------
  function parseLocalISO(str) {
    const [y, m, d] = (str || localDateISO()).split('-').map(Number);
    return new Date(y, (m || 1) - 1, d || 1);
  }

  function mondayOf(dt) {
    const dow = (dt.getDay() + 6) % 7;
    return new Date(dt.getFullYear(), dt.getMonth(), dt.getDate() - dow);
  }

  function getProgramWeekNumber(dateStr = state.selectedDate || localDateISO()) {
    const startMon = new Date(2026, 5, 22); // Mon Jun 22, 2026 (Week 1)
    const mon = mondayOf(parseLocalISO(dateStr));
    const diffDays = Math.round((mon - startMon) / 86400000);
    return Math.max(1, Math.floor(diffDays / 7) + 1);
  }

  function getDeloadState(dateStr = state.selectedDate || localDateISO()) {
    // Re-anchored to Mon Dec 21, 2026 (5 training weeks + 1 deload -> Feb 1–7, Mar 15–21, 2027)
    const anchorStr = (DATA && DATA.deloadAnchor) || '2026-12-21';
    const anchorMon = mondayOf(parseLocalISO(anchorStr));
    const dt = parseLocalISO(dateStr);
    const mon = mondayOf(dt);
    const diffDays = Math.round((mon - anchorMon) / 86400000);
    const isScheduled = diffDays >= 0 && (diffDays % 42 === 0);
    const isForced = !!state.settings.forceDeloadMode;
    const isDeloadActive = isScheduled || isForced;

    let nextMon = new Date(anchorMon.getTime());
    if (diffDays >= 0) {
      const steps = isScheduled ? Math.floor(diffDays / 42) + 1 : Math.ceil(diffDays / 42);
      nextMon = new Date(anchorMon.getFullYear(), anchorMon.getMonth(), anchorMon.getDate() + steps * 42);
    }
    const fmt = d => d.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
    const activeMon = isScheduled ? mon : nextMon;
    const activeSun = new Date(activeMon.getFullYear(), activeMon.getMonth(), activeMon.getDate() + 6);
    const nextSun = new Date(nextMon.getFullYear(), nextMon.getMonth(), nextMon.getDate() + 6);
    const daysUntil = Math.max(0, Math.round((nextMon - dt) / 86400000));

    return {
      isDeloadActive,
      isScheduled,
      weekNumber: getProgramWeekNumber(dateStr),
      activeRangeLabel: `${fmt(activeMon)} – ${fmt(activeSun)}`,
      nextDeloadRangeLabel: `${fmt(nextMon)} – ${fmt(nextSun)}`,
      daysUntilNextDeload: daysUntil
    };
  }

  function shiftTimeMinusMinutes(hhmm, minusMin) {
    const parts = String(hhmm || '06:15').split(':');
    const h = parseInt(parts[0], 10) || 6;
    const m = parseInt(parts[1], 10) || 15;
    const tot = ((h * 60 + m - minusMin) % 1440 + 1440) % 1440;
    return `${String(Math.floor(tot / 60)).padStart(2, '0')}:${String(tot % 60).padStart(2, '0')}`;
  }

  function toMinutesOfDay(hhmm) {
    const parts = String(hhmm || '00:00').split(':');
    return (parseInt(parts[0], 10) || 0) * 60 + (parseInt(parts[1], 10) || 0);
  }

  function isInQuietHours(hhmm, qStart, qEnd) {
    const t = toMinutesOfDay(hhmm), qs = toMinutesOfDay(qStart), qe = toMinutesOfDay(qEnd);
    return qs < qe ? (t >= qs && t < qe) : (t >= qs || t < qe);
  }

  function getPreWorkoutStatus(dateStr, workoutObj) {
    const dk = dayKeyFromDate(dateStr);
    if (!workoutObj || !workoutObj.preWorkout || dk === 'wednesday' || dk === 'sunday') {
      return { shouldTake: false, label: 'NO PRE-WORKOUT TODAY', note: 'Wednesday & Sunday skip pre-workout to keep sleep & tolerance clean.' };
    }
    const deload = getDeloadState(dateStr);
    if (deload.isDeloadActive) {
      return { shouldTake: false, label: 'DELOAD: SKIP PRE-WORKOUT', note: `Deload week (${deload.activeRangeLabel}): weights −40%, zero pre-workout.` };
    }
    const wk = getProgramWeekNumber(dateStr);
    if (wk % 4 === 0) {
      return { shouldTake: false, label: '4TH WEEK RESET: SKIP PRE-WORKOUT', note: `Week ${wk} is every 4th week — skip Karnage all week to reset caffeine tolerance.` };
    }
    const preTime = shiftTimeMinusMinutes(state.settings.notifGymTime || '06:15', 35);
    return {
      shouldTake: true,
      label: `YES — 1 SCOOP (100 MG) AT ${preTime}`,
      note: `Take 20–30 min before gym (${state.settings.notifGymTime || '06:15'}). Never 2 scoops, never after 4 PM, skip every 4th week.`
    };
  }

  function resolveDefaultWeight(dateStr, dayKey, ex, setIdx, rawDefaultWeight) {
    const s = String(rawDefaultWeight || '').trim();
    if (!s || /current/i.test(s)) {
      const dates = Object.keys(state.checkedSetsByDate || {}).filter(d => d < dateStr).sort().reverse();
      for (const d of dates) {
        const cust = state.customSetsByDate?.[d]?.[`${dayKey}_${ex.id}_${setIdx}`]?.weight;
        if (cust && !/^bw$/i.test(cust)) return cust;
      }
    }
    return rawDefaultWeight;
  }

  function getProgressionSuggestion(dateStr, dayKey, ex) {
    const deload = getDeloadState(dateStr);
    if (deload.isDeloadActive) return { type: 'deload', msg: 'DELOAD (−40% weights): Same sets & reps, stop shy of failure.' };
    const dates = Object.keys(state.checkedSetsByDate || {})
      .filter(d => d <= dateStr && dayKeyFromDate(d) === dayKey)
      .sort().reverse();
    if (!dates.length) return null;

    const repsPart = String(ex.setsReps || '').split('×')[1] || String(ex.setsReps || '');
    const rangeM = repsPart.match(/(\d+)\s*[–-]\s*(\d+)/);
    const singleM = repsPart.match(/(\d+)/);
    const repMin = rangeM ? +rangeM[1] : (singleM ? +singleM[1] : 8);
    const repMax = rangeM ? +rangeM[2] : repMin;
    const rirNums = (String(ex.rir || '').match(/\d+/g) || []).map(Number);
    const targetRirMax = rirNums.length ? Math.max(...rirNums) : 2;
    const nSets = (ex.workingSets || []).length || 1;

    const recentTwo = [];
    for (const d of dates) {
      const cmap = state.checkedSetsByDate?.[d] || {};
      const allDone = ex.workingSets.every(ws => !!cmap[`${dayKey}_${ex.id}_${ws.set}`]);
      const anyDone = ex.workingSets.some(ws => !!cmap[`${dayKey}_${ex.id}_${ws.set}`]);
      if (!anyDone) continue;
      const reps = ex.workingSets.map(ws => {
        const val = state.customSetsByDate?.[d]?.[`${dayKey}_${ex.id}_${ws.set}`]?.reps || ws.defaultReps || '';
        const m = String(val).match(/\d+/);
        return m ? +m[0] : repMin;
      });
      const rirs = ex.workingSets.map(ws => {
        const rv = state.customSetsByDate?.[d]?.[`${dayKey}_${ex.id}_${ws.set}`]?.rir;
        return rv !== undefined && rv !== '' ? Number(rv) : null;
      }).filter(v => v !== null);
      recentTwo.push({ allDone, reps, rirs });
      if (recentTwo.length >= 2) break;
    }
    if (!recentTwo.length) return null;

    const latest = recentTwo[0];
    const hitTop = latest.allDone && latest.reps.every(r => r >= repMax) && (!latest.rirs.length || latest.rirs.every(r => r <= targetRirMax));
    if (hitTop && !/60\s*s|\bs\b/i.test(ex.setsReps || '')) {
      const rule = ex.progressionRule || ex.progression || '';
      if (rule) return { type: 'up', msg: `Move up next session (+1 step max): ${rule}` };
    }
    if (recentTwo.length >= 2) {
      const missed2 = recentTwo.every(s => s.reps.some(r => r < repMin) || s.rirs.some(r => r > targetRirMax + 1));
      if (missed2) return { type: 'back', msg: `Missed low end (${repMin} reps) 2 sessions in a row — step back 1 plate step.` };
    }
    return null;
  }

  function getWeeklyHabitPct(endDateStr = localDateISO()) {
    const dt = parseLocalISO(endDateStr);
    let ok = 0, total = 0;
    for (let i = 0; i < 7; i++) {
      const d = localDateISO(new Date(dt.getFullYear(), dt.getMonth(), dt.getDate() - i));
      const h = state.dailyHabitsByDate?.[d] || {};
      const sleepOk = parseFloat(h.sleepHours || '0') >= 7.5;
      const flags = [!!h.eggs5, !!h.soya38g, !!h.milk, !!(h.proteinMet || (state.proteinByDate[d] || 0) >= 140), !!h.water3to4L, !!h.nightWalk, !!h.noFoodAfter9Pm, sleepOk];
      ok += flags.filter(Boolean).length;
      total += flags.length;
    }
    return total ? Math.round((ok / total) * 100) : 0;
  }

  function getGateRuleStatus() {
    const entries = (state.weighIns || []).filter(e => e.weightKg != null || e.waistCm != null).slice().sort((a, b) => a.date.localeCompare(b.date));
    const avg = arr => arr.length ? arr.reduce((a, b) => a + b, 0) / arr.length : null;
    const recentW = avg(entries.slice(-2).map(e => e.weightKg).filter(v => v != null));
    const recentWaist = avg(entries.slice(-2).map(e => e.waistCm).filter(v => v != null));
    if (entries.length < 2) {
      return {
        state: 'info', twoWkAvgW: recentW, twoWkAvgWaist: recentWaist,
        title: 'Weekly Monday Check-In',
        msg: 'Log body weight, waist at navel, and sleep each Monday AM toward 64–64.5 kg.'
      };
    }
    const recentPair = entries.slice(-2);
    const prevPair = entries.length >= 4 ? entries.slice(-4, -2) : [entries[0]];
    const d1 = parseLocalISO(entries[0].date), d2 = parseLocalISO(entries[entries.length - 1].date);
    const weeksSpan = Math.max(1, (d2 - d1) / (7 * 86400000));
    const curW = avg(recentPair.map(e => e.weightKg).filter(v => v != null));
    const oldW = avg(prevPair.map(e => e.weightKg).filter(v => v != null));
    const curWa = avg(recentPair.map(e => e.waistCm).filter(v => v != null));
    const oldWa = avg(prevPair.map(e => e.waistCm).filter(v => v != null));
    const wDelta = (curW != null && oldW != null) ? (curW - oldW) : 0;
    const waistDelta = (curWa != null && oldWa != null) ? (curWa - oldWa) : 0;
    const dropRate = (curW != null && oldW != null) ? (oldW - curW) / weeksSpan : 0;

    if (dropRate > 0.5) {
      return {
        state: 'fast', twoWkAvgW: recentW, twoWkAvgWaist: recentWaist,
        title: 'Weight Dropping > 0.5 kg/wk',
        msg: `Fast drop (${dropRate.toFixed(2)} kg/wk): Eat 1 extra roti at dinner for two weeks to protect muscle.`
      };
    }
    if (wDelta > -0.2 && (curWa == null || waistDelta > -0.5) && ((d2 - d1) / 86400000) >= 7) {
      return {
        state: 'gate', twoWkAvgW: recentW, twoWkAvgWaist: recentWaist,
        title: 'Section 6 Gate Rule Triggered',
        msg: `2-wk avg flat (Weight ${wDelta >= 0 ? '+' : ''}${wDelta.toFixed(2)} kg, Waist ${waistDelta >= 0 ? '+' : ''}${waistDelta.toFixed(1)} cm). Pick ONE option only: (A) cut 150 kcal (lunch roti 2→1.5 or milk), OR (B) add two 20-min incline walks Tue/Fri after lifting.`
      };
    }
    return {
      state: 'ok', twoWkAvgW: recentW, twoWkAvgWaist: recentWaist,
      title: 'Mini-Cut On Track (0.2–0.5 kg/wk)',
      msg: `2-wk avg ${recentW != null ? recentW.toFixed(1) + ' kg' : '—'}. Keep dinner 1 roti + night walk unchanged.`
    };
  }

  function buildDailyNotificationsForDate(dateStr = localDateISO()) {
    const cfg = state.settings;
    if (!cfg.notifEnabled) return [];
    const dk = dayKeyFromDate(dateStr);
    const workout = (DATA.days || []).find(d => d.id === dk);
    const deload = getDeloadState(dateStr);
    const sessionName = workout?.sessionName || workout?.title || dk;
    const morningTime = shiftTimeMinusMinutes(cfg.notifGymTime || '06:15', 35);
    const isSun = dk === 'sunday', isWed = dk === 'wednesday', isMon = dk === 'monday';
    const isCheckIn = dateStr === '2027-01-10' || dateStr === '2027-02-14';
    const list = [];

    if (cfg.notifPreWorkoutEnabled) {
      let body = `Pre-workout scoop now. 5 min mobility. Gym at ${cfg.notifGymTime || '06:15'}. Today: ${sessionName}.`;
      if (deload.isDeloadActive) body = 'Deload week. Weights −40%. No pre-workout.';
      else if (isSun) body = 'Rest day. 5 min mobility only.';
      else if (isWed) body = 'No pre-workout today. Couch stretch 60 s per side, then abs first.';
      else if (isMon) body += ' Weigh in and measure waist before food.';
      list.push({ id: 'n101', time: morningTime, title: 'Morning Brief', body });
    }
    if (cfg.notifPostWorkoutEnabled) list.push({ id: 'n102', time: cfg.notifPostWorkoutTime || '07:45', title: 'Post-Workout Meal', body: 'Post-workout meal. Protein 25–30 g within 90 min.' });
    if (isCheckIn && cfg.notifCheckInEnabled) list.push({ id: 'n107', time: cfg.notifCheckInTime || '10:00', title: 'Progress Check-In Day', body: 'Check-in day. Take relaxed front, side, back, stretched back and flexed biceps photos.' });
    if (cfg.notifLunchEnabled) list.push({ id: 'n103', time: cfg.notifLunchTime || '13:00', title: 'Lunch', body: 'Lunch. Protein first.' });
    if (isSun) {
      if (cfg.notifSundayReviewEnabled) list.push({ id: 'n108', time: cfg.notifSundayReviewTime || '20:00', title: 'Weekly Review', body: 'Weekly review: log weight, waist, sleep.' });
    } else {
      if (cfg.notifDinnerEnabled) list.push({ id: 'n104', time: cfg.notifDinnerTime || '19:45', title: 'Dinner', body: 'Dinner now. 1 roti, dal, soya, sabzi. Kitchen closes 9:00 PM.' });
      if (cfg.notifWalkEnabled) list.push({ id: 'n105', time: cfg.notifWalkTime || '20:30', title: 'Night Walk', body: 'Walk 25–30 min.' });
      if (cfg.notifSleepEnabled) list.push({ id: 'n106', time: cfg.notifSleepTime || '21:50', title: 'Wind Down', body: 'Wind down. Lights out around 22:15 for 7.5 h sleep.' });
    }
    return list
      .filter(n => !isInQuietHours(n.time, cfg.notifQuietStart || '22:30', cfg.notifQuietEnd || '05:00'))
      .sort((a, b) => toMinutesOfDay(a.time) - toMinutesOfDay(b.time))
      .slice(0, 6);
  }

  function effectiveDefaultWeight(dateStr, rawDefaultWeight) {
    const st = getDeloadState(dateStr);
    const s = String(rawDefaultWeight || '').trim();
    if (!st.isDeloadActive || !s || /^bw$/i.test(s) || s.toLowerCase().includes('body')) return s;
    const m = s.match(/(\d+(?:\.\d+)?)/);
    if (!m) return s;
    const val = parseFloat(m[1]);
    const reduced = Math.round((val * 0.6) * 2) / 2;
    const numStr = reduced % 1 === 0 ? String(Math.round(reduced)) : reduced.toFixed(1);
    return s.replace(m[1], numStr);
  }

  function parseProteinGrams(str) {
    const s = String(str || '');
    const rg = s.match(/(\d+)\s*[-–]\s*(\d+)/);
    if (rg) return Math.round((+rg[1] + +rg[2]) / 2);
    const single = s.match(/(\d+)/);
    return single ? +single[1] : 0;
  }

  function scheduleCloudSync() {
    if (window.SurajCloudSync) {
      window.SurajCloudSync.scheduleDebouncedPush(
        () => state,
        (next) => {
          state = Object.assign({}, defaultState, next);
          state.settings = Object.assign({}, defaultSettings, (next && next.settings) || {});
          saveState(false);
          renderHeader();
          renderActiveView();
        },
        30000
      );
    }
  }

  async function syncToCloudGist(silent = false) {
    const token = (state.settings.cloudGistToken || '').trim();
    if (!token) { if (!silent) showToast('Enter a Cloud Sync token first.'); return false; }
    try {
      const payload = JSON.stringify({ app: 'SurajRoutineV62', exportedAt: localDateISO(), syncedAt: Date.now(), state }, null, 2);
      const body = { description: 'Suraj Routine V6.2 Cloud Sync', public: false, files: { 'suraj-v62-sync.json': { content: payload } } };
      let gid = (state.settings.cloudGistId || '').trim();
      const headers = { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' };
      let res;
      if (gid) {
        res = await fetch(`https://api.github.com/gists/${gid}`, { method: 'PATCH', headers, body: JSON.stringify(body) });
      } else {
        // Check if an existing Suraj sync gist already exists before creating a new one
        const listRes = await fetch('https://api.github.com/gists?per_page=30', { headers });
        const list = listRes.ok ? await listRes.json() : [];
        const existing = Array.isArray(list) ? list.find(g => g.files && g.files['suraj-v62-sync.json']) : null;
        if (existing) {
          gid = existing.id;
          state.settings.cloudGistId = gid;
          res = await fetch(`https://api.github.com/gists/${gid}`, { method: 'PATCH', headers, body: JSON.stringify(body) });
        } else {
          res = await fetch('https://api.github.com/gists', { method: 'POST', headers, body: JSON.stringify(body) });
        }
      }
      if (!res.ok) throw new Error('HTTP ' + res.status);
      const data = await res.json();
      state.settings.cloudGistId = data.id;
      state.settings.cloudLastSync = `Synced ${localDateISO()} ${new Date().toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' })}`;
      saveState(false);
      if (!silent) { showToast('Synced to Cloud!'); if (ui.activeView === 'view-settings') renderSettingsView(); }
      return true;
    } catch (e) {
      if (!silent) showToast('Cloud sync failed. Check token.');
      return false;
    }
  }

  async function restoreFromCloudGist(silent = false) {
    const token = (state.settings.cloudGistToken || '').trim();
    if (!token) { if (!silent) showToast('Enter a Cloud Sync token first.'); return false; }
    try {
      const headers = { Authorization: `Bearer ${token}` };
      let gid = (state.settings.cloudGistId || '').trim();
      if (!gid) {
        const listRes = await fetch('https://api.github.com/gists?per_page=30', { headers });
        const list = listRes.ok ? await listRes.json() : [];
        const found = Array.isArray(list) ? list.find(g => g.files && g.files['suraj-v62-sync.json']) : null;
        if (!found) { if (!silent) showToast('No existing cloud backup found—creating first sync.'); return false; }
        gid = found.id;
      }
      const gRes = await fetch(`https://api.github.com/gists/${gid}`, { headers });
      if (!gRes.ok) throw new Error('HTTP ' + gRes.status);
      const gData = await gRes.json();
      const raw = gData.files?.['suraj-v62-sync.json']?.content;
      if (!raw) return false;
      const parsed = JSON.parse(raw);
      if (parsed && parsed.state) {
        const curToken = state.settings.cloudGistToken;
        state = Object.assign({}, defaultState, parsed.state);
        state.settings = Object.assign({}, defaultSettings, parsed.state.settings || {}, {
          cloudGistToken: curToken,
          cloudGistId: gid,
          cloudLastSync: `Restored ${localDateISO()} ${new Date().toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' })}`
        });
        applyAccentTheme();
        saveState();
        renderHeader();
        renderActiveView();
        if (!silent) showToast('Cloud data checked & auto-restored!');
        return true;
      }
      return false;
    } catch (e) {
      if (!silent) showToast('Could not restore from Cloud.');
      return false;
    }
  }

  function getDayVolumeKg(dateStr) {
    const dayObj = (DATA.days || []).find(d => d.id === dayKeyFromDate(dateStr));
    const checked = state.checkedSetsByDate[dateStr];
    if (!dayObj || !checked) return 0;
    const customMap = state.customSetsByDate[dateStr] || {};
    let vol = 0;
    dayObj.exercises.forEach(ex => {
      ex.workingSets.forEach(ws => {
        const k = `${dayObj.id}_${ex.id}_${ws.set}`;
        if (checked[k]) {
          const c = customMap[k] || {};
          vol += parseW(c.weight || effectiveDefaultWeight(dateStr, ws.defaultWeight)) * parseR(c.reps || ws.defaultReps || ws.target);
        }
      });
    });
    return vol;
  }

  function getDayStatus(dateStr) {
    const todayStr = localDateISO();
    const dayKey = dayKeyFromDate(dateStr);
    const dayObj = (DATA.days || []).find(d => d.id === dayKey);
    const totalSets = dayObj ? dayObj.exercises.reduce((a, e) => a + e.workingSets.length, 0) : 0;
    const checked = state.checkedSetsByDate[dateStr] || {};
    const doneSets = dayObj ? dayObj.exercises.reduce((a, e) => a + e.workingSets.filter(s => checked[`${dayObj.id}_${e.id}_${s.set}`]).length, 0) : 0;
    let status = 'future';
    if (dayKey === 'sunday') status = 'rest';
    else if (dateStr > todayStr) status = 'future';
    else if (dateStr === todayStr) status = doneSets === 0 ? 'today' : (doneSets >= totalSets && totalSets > 0 ? 'done' : 'partial');
    else status = doneSets === 0 ? 'missed' : (doneSets >= totalSets && totalSets > 0 ? 'done' : 'partial');
    return { dateStr, dayKey, status, doneSets, totalSets, title: dayObj ? (dayObj.sessionName || dayObj.title) : dayKey };
  }

  function getAggregateStats() {
    const todayStr = localDateISO();
    const baseDate = new Date(2026, 11, 13); // Dec 13, 2026 V6.3 Day 175 (50%) baseline
    const nowParts = todayStr.split('-').map(Number);
    const todayObj = new Date(nowParts[0], nowParts[1] - 1, nowParts[2]);
    const daysElapsed = Math.max(0, Math.round((todayObj - baseDate) / 86400000));

    const p = DATA.progress || {};
    const baseDay = p.dayNumber || 175;
    const basePct = p.overallPercent || 50;
    const totalGoal = p.totalDaysOriginal || 180;
    const tillDateDay = baseDay + daysElapsed;
    const tillDatePct = Math.min(99, Math.max(basePct, basePct + Math.round((daysElapsed / 7) * 1.5)));

    const ymPrefix = todayStr.slice(0, 7);
    let phoneWorkouts = 0, thisMonthWorkouts = 0, totalSets = 0, totalKg = 0, totalMin = 0;
    const recentRows = [];

    Object.keys(state.checkedSetsByDate || {}).sort().reverse().forEach(dStr => {
      const st = getDayStatus(dStr);
      if (st.doneSets > 0) {
        phoneWorkouts++;
        totalSets += st.doneSets;
        const v = getDayVolumeKg(dStr);
        totalKg += v;
        if (dStr.startsWith(ymPrefix)) thisMonthWorkouts++;
        const sess = state.gymSessions[dStr] || {};
        const mins = sess.durationMinutes || st.doneSets * 3;
        totalMin += mins;
        if (recentRows.length < 15) {
          recentRows.push({ ...st, volumeKg: v, mins });
        }
      }
    });

    // Latest BW from weighIns or W1..W24 (baseline ~66 kg)
    let displayBw = (state.weighIns && state.weighIns.length ? state.weighIns[state.weighIns.length - 1].weightKg : null) || parseW((DATA.athlete && DATA.athlete.weight) || '66') || 66;
    let hasCustomBw = false;
    for (let w = 24; w >= 1; w--) {
      const log = state.weeklyLogs[String(w)];
      const bw = parseW(log && log.bodyweight);
      if (bw > 25) { displayBw = bw; hasCustomBw = true; break; }
    }

    const estHistorical = Math.round((tillDateDay / 7) * 5.2);
    const likeness = totalKg <= 0 ? 'Log your first set today to start tracking total tonnage'
      : totalKg < 1000 ? 'About 1 grand piano'
      : totalKg < 5500 ? 'About 1 African elephant'
      : totalKg < 42000 ? 'About 1 humpback whale'
      : 'About 1 blue whale+';

    // Current month expected
    const [cy, cm] = ymPrefix.split('-').map(Number);
    const daysInM = new Date(cy, cm, 0).getDate();
    let expected = 0, comp = 0, missed = 0;
    for (let d = 1; d <= daysInM; d++) {
      const iso = `${ymPrefix}-${String(d).padStart(2, '0')}`;
      if (iso > todayStr) break;
      const st = getDayStatus(iso);
      if (st.status !== 'rest') {
        expected++;
        if (st.status === 'done') comp++;
        else if (st.status === 'missed') missed++;
      }
    }

    // Streak
    let streak = 0;
    for (let i = 0; i < 180; i++) {
      const d = new Date(todayObj.getFullYear(), todayObj.getMonth(), todayObj.getDate() - i);
      const st = getDayStatus(localDateISO(d));
      if (st.status === 'done') streak++;
      else if (st.status === 'rest' || (i === 0 && st.status === 'today')) continue;
      else break;
    }

    return {
      todayStr,
      tillDateDay,
      totalGoal,
      daysRemaining: Math.max(0, totalGoal - tillDateDay),
      tillDatePct,
      basePct,
      baseDateLabel: p.lastUpdated || 'November 15, 2026',
      phoneWorkouts,
      estProgramWorkouts: estHistorical + phoneWorkouts,
      thisMonthWorkouts,
      expectedMonthWorkouts: expected,
      monthComp: comp,
      monthMissed: missed,
      adherencePct: expected ? Math.round((comp / expected) * 100) : 100,
      streak,
      totalSets,
      totalKg,
      totalHours: totalMin / 60,
      displayBw,
      hasCustomBw,
      likeness,
      recentRows,
      daysElapsed
    };
  }

  // -------------------------------------------------------------
  // CHRISTMAS LAG-FREE SNOWFALL CANVAS (openGym snow-globe inspired)
  // -------------------------------------------------------------
  let snowFlakes = [];
  let snowRaf = null;
  let lastSnowTime = 0;

  function initSnowParticles() {
    snowFlakes = Array.from({ length: 38 }, () => {
      const d = 0.35 + Math.random() * 0.65;
      return {
        x: Math.random(),
        y: Math.random(),
        r: 1.2 + d * 2.2,
        speed: 0.04 + d * 0.055,
        phase: Math.random() * Math.PI * 2,
        alpha: 0.25 + d * 0.5
      };
    });
  }

  function stepSnow(now) {
    const canvas = document.getElementById('snow-canvas');
    if (!canvas) return;
    if (!lastSnowTime) lastSnowTime = now;
    const dt = Math.min(0.05, (now - lastSnowTime) / 1000);
    lastSnowTime = now;

    if (canvas.width !== canvas.clientWidth || canvas.height !== canvas.clientHeight) {
      canvas.width = canvas.clientWidth;
      canvas.height = canvas.clientHeight;
    }
    const ctx = canvas.getContext('2d');
    const w = canvas.width, h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    const t = now / 1000;
    for (let i = 0; i < snowFlakes.length; i++) {
      const f = snowFlakes[i];
      f.y += f.speed * dt;
      if (f.y > 1.02) f.y = -0.02;
      f.x = (f.x + Math.sin(t * 1.4 + f.phase) * 0.01 * dt + 1) % 1;
      ctx.beginPath();
      ctx.arc(f.x * w, f.y * h, f.r, 0, Math.PI * 2);
      ctx.fillStyle = `rgba(255,255,255,${f.alpha})`;
      ctx.fill();
    }
    snowRaf = requestAnimationFrame(stepSnow);
  }

  function updateSnowLoopState() {
    const canvas = document.getElementById('snow-canvas');
    const shouldRun = ui.activeView === 'view-home' && state.settings.christmasTheme && state.settings.snowAnimation;
    if (shouldRun) {
      if (!snowFlakes.length) initSnowParticles();
      if (canvas) canvas.style.display = 'block';
      if (!snowRaf) {
        lastSnowTime = 0;
        snowRaf = requestAnimationFrame(stepSnow);
      }
    } else {
      if (snowRaf) { cancelAnimationFrame(snowRaf); snowRaf = null; }
      if (canvas) canvas.style.display = 'none';
    }
  }

  // -------------------------------------------------------------
  // RENDERERS: HEADER & ALL 6 VIEWS
  // -------------------------------------------------------------
  function renderHeader() {
    const agg = getAggregateStats();
    const titles = {
      'view-home': 'Summary',
      'view-plan': 'Plan',
      'view-workout': 'Workout',
      'view-stats': 'Stats',
      'view-hub': ui.hubSubTab === 'diet' ? 'Diet' : (ui.hubSubTab === 'mobility' ? 'Mobility' : 'Guide'),
      'view-settings': 'Settings'
    };
    const tEl = document.getElementById('header-screen-title');
    const sEl = document.getElementById('header-screen-subtitle');
    if (tEl) tEl.textContent = titles[ui.activeView] || 'Suraj';
    if (sEl) sEl.textContent = `Suraj V6.4 • Day ${agg.tillDateDay} (~${agg.tillDatePct}% est.)`;
  }

  function renderActiveView() {
    if (ui.activeView === 'view-home') renderHomeView();
    else if (ui.activeView === 'view-plan') renderPlanView();
    else if (ui.activeView === 'view-workout') renderWorkoutView();
    else if (ui.activeView === 'view-stats') renderStatsView();
    else if (ui.activeView === 'view-hub') renderHubView();
    else if (ui.activeView === 'view-settings') renderSettingsView();
  }

  function renderHomeView() {
    const root = document.getElementById('view-home');
    const todayStr = localDateISO();
    const agg = getAggregateStats();
    const activeDate = state.selectedDate || todayStr;
    const activeDayKey = dayKeyFromDate(activeDate);
    const activeWorkout = (DATA.days || []).find(d => d.id === activeDayKey);
    const activeSt = getDayStatus(activeDate);

    // Build Week Strip Mon..Sun
    const now = new Date();
    const monOffset = (now.getDay() + 6) % 7;
    const monday = new Date(now.getFullYear(), now.getMonth(), now.getDate() - monOffset);
    let weekStripHtml = '';
    const dayNames = ['Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa', 'Su'];
    for (let i = 0; i < 7; i++) {
      const d = new Date(monday.getFullYear(), monday.getMonth(), monday.getDate() + i);
      const iso = localDateISO(d);
      const st = getDayStatus(iso);
      const isSel = iso === activeDate;
      const isToday = iso === todayStr;
      weekStripHtml += `
        <button class="week-day-pill ${isSel ? 'selected' : ''}" data-pick-date="${iso}">
          <span class="week-day-short ${isToday ? 'today' : ''}">${dayNames[i]}</span>
          <span class="week-day-circle ${st.status === 'done' ? 'done' : ''}">
            ${st.status === 'done' ? '<span class="material-symbols-rounded" style="font-size:15px;">check</span>' : d.getDate()}
          </span>
          <span class="week-dot ${st.status}"></span>
        </button>`;
    }

    // Christmas banner
    let xmasHtml = '';
    if (state.settings.christmasTheme) {
      const xmas = new Date(now.getFullYear(), 11, 25);
      const dLeft = Math.ceil((xmas - now) / 86400000);
      const xSub = dLeft > 1 ? `${dLeft} days to Christmas • Tap to swirl snow` : (dLeft === 0 ? 'Merry Christmas! Tap to swirl snow' : 'Holiday Gains Season • Tap to swirl snow');
      xmasHtml = `
        <div class="xmas-banner" id="home-xmas-banner">
          <div class="xmas-frost-bar"></div>
          <div class="xmas-inner">
            <span class="xmas-tree-box"><span class="material-symbols-rounded">park</span></span>
            <div>
              <div style="display:flex;align-items:center;gap:6px;">
                <strong style="font-size:14px;">Winter Strength Season</strong>
                <span class="xmas-dec-tag">DEC</span>
              </div>
              <p style="margin:2px 0 0;font-size:11px;color:var(--label-dim);">${xSub}</p>
            </div>
            <span class="xmas-flake-btn"><span class="material-symbols-rounded" style="font-size:16px;">ac_unit</span></span>
          </div>
        </div>`;
    }

    // Upcoming next 2 non-Sunday days
    const [ay, am, ad] = activeDate.split('-').map(Number);
    const activeDateObj = new Date(ay, am - 1, ad);
    const upcoming = [];
    for (let i = 1; i <= 4 && upcoming.length < 2; i++) {
      const nd = new Date(activeDateObj.getFullYear(), activeDateObj.getMonth(), activeDateObj.getDate() + i);
      const iso = localDateISO(nd);
      const st = getDayStatus(iso);
      if (st.dayKey !== 'sunday') {
        upcoming.push({ ...st, dayObj: (DATA.days || []).find(x => x.id === st.dayKey), shortDay: nd.toLocaleDateString('en-US', { weekday: 'short' }) });
      }
    }

    const activeLoad = loadOfDay(activeWorkout);
    const weekDoneLoad = loadOfCompletedWeek();
    const recoveryLoad = Object.keys(weekDoneLoad).length ? weekDoneLoad : activeLoad;
    const topRecovery = Object.entries(recoveryLoad).sort((a, b) => b[1] - a[1]).slice(0, 4);

    const pGrams = state.proteinByDate[activeDate] || 0;
    const pPct = Math.min(100, Math.round((pGrams / 140) * 100));
    const mobDone = !!state.mobilityByDate[activeDate];
    const deload = getDeloadState(activeDate);

    root.innerHTML = `
      ${xmasHtml}
      <div class="og-card">
        <div class="week-strip">${weekStripHtml}</div>
      </div>

      <div>
        <div class="section-header-row">
          <h2 class="section-title">${activeDate === todayStr ? "Today's Workout" : activeDateObj.toLocaleDateString('en-US', { weekday: 'long' })}</h2>
          <span style="font-size:11px;font-weight:700;color:${deload.isDeloadActive ? 'var(--orange)' : 'var(--acc)'};">${deload.isDeloadActive ? `DELOAD -40% • Day ${agg.tillDateDay}` : `Deload in ${deload.daysUntilNextDeload}d (${deload.nextDeloadRangeLabel})`}</span>
        </div>
        <div class="og-card">
          <div class="og-row" id="home-start-today">
            ${renderMiniBodyMap(activeLoad)}
            <div style="flex:1;min-width:0;">
              <div style="font-size:14px;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escHtml(activeWorkout ? (activeWorkout.sessionName || activeWorkout.title) : activeSt.title)}</div>
              <div style="font-size:12px;color:var(--label-dim);margin-top:2px;">
                ${activeDayKey === 'sunday' ? 'Active recovery • 5m mobility + walk' : `${activeWorkout.exercises.length} exercises • ${activeSt.doneSets}/${activeSt.totalSets} sets • ${activeWorkout.duration}`}
              </div>
            </div>
            <button class="btn-lime-pill ${activeSt.status === 'done' ? 'done' : ''}">
              <span class="material-symbols-rounded" style="font-size:16px;">${activeSt.status === 'done' ? 'check' : 'play_arrow'}</span>
              ${activeDayKey === 'sunday' ? 'Flow' : (activeSt.status === 'done' ? 'Done' : (activeSt.doneSets > 0 ? 'Resume' : 'Start'))}
            </button>
          </div>
          ${activeDayKey !== 'sunday' ? `
            <div class="og-divider"></div>
            <button class="og-row" id="home-warmup-row">
              <span style="display:flex;align-items:center;gap:8px;font-size:12px;color:var(--label-dim);font-weight:600;">
                <span class="material-symbols-rounded" style="font-size:16px;color:var(--orange);">local_fire_department</span>
                Pre-Lift Dynamic Warm-Up (${(activeWorkout?.warmupKey || 'push').toUpperCase()})
              </span>
              <span class="material-symbols-rounded" style="font-size:18px;color:var(--label-32);">chevron_right</span>
            </button>` : ''}
          ${upcoming.map(u => `
            <div class="og-divider"></div>
            <button class="og-row" data-jump-date="${u.dateStr}" data-jump-day="${u.dayKey}">
              ${renderMiniBodyMap(loadOfDay(u.dayObj))}
              <div style="flex:1;min-width:0;">
                <div style="font-size:13px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${u.shortDay} • ${escHtml(u.title)}</div>
                <div style="font-size:11px;color:var(--label-dim);">${u.dayObj ? u.dayObj.exercises.length : 0} exercises • ${u.dayObj ? u.dayObj.duration : '60m'}</div>
              </div>
              <span class="material-symbols-rounded" style="font-size:18px;color:var(--label-32);">chevron_right</span>
            </button>`).join('')}
          <div class="og-divider"></div>
          <button class="og-row" id="home-choose-plan">
            <span style="font-size:13px;font-weight:600;color:var(--acc);">Choose a different workout day</span>
            <span class="material-symbols-rounded" style="font-size:18px;color:var(--acc);">chevron_right</span>
          </button>
        </div>
      </div>

      <div>
        <div class="section-header-row">
          <h2 class="section-title">Muscle Load &amp; Recovery</h2>
          <button class="section-link" id="home-open-stats">Stats &gt;</button>
        </div>
        <div class="og-card og-pad" id="home-muscle-card" style="cursor:pointer;">
          <div style="display:grid;grid-template-columns:130px 1fr;gap:12px;align-items:center;">
            <div style="transform:scale(0.95);">${renderBodyMapPair(recoveryLoad, null, false)}</div>
            <div style="display:flex;flex-direction:column;gap:8px;">
              <span style="font-size:12px;font-weight:600;color:var(--label-dim);">${Object.keys(weekDoneLoad).length ? 'This Week Trained' : 'Next Session Focus'}</span>
              ${topRecovery.map(([slug, val]) => `
                <div style="display:flex;justify-content:space-between;font-size:12px;">
                  <span>${MUSCLE_NAMES[slug] || slug}</span>
                  <strong style="color:var(--acc);">${val.toFixed(1)} sets</strong>
                </div>`).join('')}
            </div>
          </div>
        </div>
      </div>

      <div>
        <div class="section-header-row"><h2 class="section-title">Daily Targets &amp; Progress</h2></div>
        <div class="og-card">
          <div class="og-pad">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
              <span style="display:flex;align-items:center;gap:8px;font-weight:600;">
                <span class="material-symbols-rounded" style="font-size:18px;color:${pGrams >= 130 ? 'var(--green)' : 'var(--acc)'};">restaurant</span>
                Daily Protein Target
              </span>
              <strong style="color:${pGrams >= 140 ? 'var(--green)' : 'var(--acc)'};">${pGrams} / 140g</strong>
            </div>
            <div class="og-track"><div class="og-fill" style="width:${pPct}%;background:${pGrams >= 130 ? 'var(--green)' : 'var(--acc)'};"></div></div>
            <div style="display:flex;align-items:center;gap:8px;margin-top:10px;">
              <button class="chip-pill" data-add-protein="25">+25g</button>
              <button class="chip-pill" data-add-protein="10">+10g</button>
              <button class="section-link" id="home-open-diet" style="margin-left:auto;">Meal Plan &gt;</button>
            </div>
          </div>
          <div class="og-divider"></div>
          <div class="og-row" id="home-mobility-row">
            <div style="display:flex;align-items:center;gap:10px;">
              <span class="material-symbols-rounded" style="font-size:18px;color:${mobDone ? 'var(--green)' : 'var(--blue)'};">accessibility_new</span>
              <div>
                <div style="font-size:14px;font-weight:600;">Daily Mobility Base 5</div>
                <div style="font-size:12px;color:${mobDone ? 'var(--green)' : 'var(--label-dim)'};">${mobDone ? 'Completed today' : '10 min spine, hips & posture'}</div>
              </div>
            </div>
            <button class="chip-pill" id="home-toggle-mobility" style="color:${mobDone ? 'var(--green)' : 'var(--label)'};">${mobDone ? 'Done ✓' : 'Mark'}</button>
          </div>
          <div class="og-divider"></div>
          <button class="og-row" id="home-open-guide">
            <div style="display:flex;align-items:center;gap:10px;">
              <span class="material-symbols-rounded" style="font-size:18px;color:var(--orange);">menu_book</span>
              <div>
                <div style="font-size:14px;font-weight:600;">V6.4 Guide (RIR, Tempo &amp; Deload)</div>
                <div style="font-size:12px;color:var(--label-dim);">Day ${agg.tillDateDay} (~${agg.tillDatePct}% est. • was 50% Dec 13)</div>
              </div>
            </div>
            <span class="material-symbols-rounded" style="font-size:18px;color:var(--label-32);">chevron_right</span>
          </button>
        </div>
      </div>

      ${(() => {
        const h = state.dailyHabitsByDate?.[activeDate] || {};
        const hPct = getWeeklyHabitPct(activeDate);
        const rows = [
          ['eggs5', '5 Whole Eggs'],
          ['soya38g', '38g Soya Chunks'],
          ['milk', 'Milk (250–500ml)'],
          ['proteinMet', `Protein Target Met (${pGrams}g / 140g)`],
          ['water3to4L', 'Water 3–4L'],
          ['nightWalk', 'Post-Dinner Walk (25–30 min)'],
          ['noFoodAfter9Pm', 'No Food After 9:00 PM (1 roti dinner)']
        ];
        return `
          <div>
            <div class="section-header-row">
              <h2 class="section-title">Daily Mini-Cut Habits</h2>
              <span class="chip-pill" style="color:var(--acc);">7-Day: ${hPct}%</span>
            </div>
            <div class="og-card og-pad" style="display:flex;flex-direction:column;gap:8px;">
              ${rows.map(([k, lbl]) => {
                const on = k === 'proteinMet' ? (!!h[k] || pGrams >= 140) : !!h[k];
                return `
                  <button class="og-row" style="padding:5px 0;" data-habit-toggle="${k}">
                    <span style="font-size:13px;color:${on ? 'var(--green)' : 'var(--label)'};font-weight:${on ? '600' : '400'};">${lbl}</span>
                    <span class="set-check-btn ${on ? 'done' : ''}" style="width:24px;height:24px;">
                      ${on ? '<span class="material-symbols-rounded" style="font-size:14px;">check</span>' : ''}
                    </span>
                  </button>`;
              }).join('')}
              <div class="og-divider"></div>
              <div style="display:flex;justify-content:space-between;align-items:center;">
                <span style="font-size:12px;color:var(--label-dim);">Sleep Target (≥ 7.5 h)</span>
                <div style="display:flex;gap:6px;">
                  ${['6.5', '7.5', '8.0'].map(hrs => `<button class="chip-pill" data-habit-sleep="${hrs}" style="background:${h.sleepHours === hrs ? 'var(--acc)' : 'var(--surface-2)'};color:${h.sleepHours === hrs ? '#000' : 'var(--label)'};">${hrs}h</button>`).join('')}
                </div>
              </div>
            </div>
          </div>`;
      })()}
    `;

    root.querySelectorAll('[data-pick-date]').forEach(btn => {
      btn.onclick = () => {
        state.selectedDate = btn.dataset.pickDate;
        state.selectedDayId = dayKeyFromDate(state.selectedDate);
        saveState();
        renderHomeView();
      };
    });
    const xBanner = document.getElementById('home-xmas-banner');
    if (xBanner) xBanner.onclick = () => { initSnowParticles(); showToast('Snow swirled!'); };
    document.getElementById('home-start-today').onclick = () => {
      state.selectedDayId = activeDayKey;
      ui.focusIndex = 0;
      saveState();
      switchView('view-workout');
    };
    const wRow = document.getElementById('home-warmup-row');
    if (wRow) wRow.onclick = () => openWarmupModal(activeWorkout?.warmupKey || 'push');
    root.querySelectorAll('[data-jump-date]').forEach(btn => {
      btn.onclick = () => {
        state.selectedDate = btn.dataset.jumpDate;
        state.selectedDayId = btn.dataset.jumpDay;
        ui.focusIndex = 0;
        saveState();
        switchView('view-workout');
      };
    });
    document.getElementById('home-choose-plan').onclick = () => switchView('view-plan');
    document.getElementById('home-open-stats').onclick = () => switchView('view-stats');
    document.getElementById('home-muscle-card').onclick = () => { ui.statsTab = 'muscles'; switchView('view-stats'); };
    root.querySelectorAll('[data-add-protein]').forEach(btn => {
      btn.onclick = (e) => {
        e.stopPropagation();
        state.proteinByDate[activeDate] = (state.proteinByDate[activeDate] || 0) + Number(btn.dataset.addProtein);
        saveState();
        renderHomeView();
      };
    });
    document.getElementById('home-open-diet').onclick = () => { ui.hubSubTab = 'diet'; switchView('view-hub'); };
    document.getElementById('home-toggle-mobility').onclick = (e) => {
      e.stopPropagation();
      state.mobilityByDate[activeDate] = !state.mobilityByDate[activeDate];
      saveState();
      renderHomeView();
    };
    document.getElementById('home-mobility-row').onclick = () => { ui.hubSubTab = 'mobility'; switchView('view-hub'); };
    document.getElementById('home-open-guide').onclick = () => { ui.hubSubTab = 'guide'; switchView('view-hub'); };
    root.querySelectorAll('[data-habit-toggle]').forEach(b => {
      b.onclick = () => {
        const k = b.dataset.habitToggle;
        state.dailyHabitsByDate = state.dailyHabitsByDate || {};
        const cur = state.dailyHabitsByDate[activeDate] || {};
        cur[k] = !cur[k];
        state.dailyHabitsByDate[activeDate] = cur;
        saveState();
        renderHomeView();
      };
    });
    root.querySelectorAll('[data-habit-sleep]').forEach(b => {
      b.onclick = () => {
        state.dailyHabitsByDate = state.dailyHabitsByDate || {};
        const cur = state.dailyHabitsByDate[activeDate] || {};
        cur.sleepHours = b.dataset.habitSleep;
        state.dailyHabitsByDate[activeDate] = cur;
        saveState();
        renderHomeView();
      };
    });
  }

  function renderPlanView() {
    const root = document.getElementById('view-plan');
    const days = DATA.days || [];
    const plannedVol = days.reduce((acc, d) => acc + (d.exercises || []).reduce((eAcc, ex) => eAcc + ex.workingSets.reduce((sAcc, ws) => sAcc + parseW(ws.defaultWeight) * parseR(ws.defaultReps || ws.target), 0), 0), 0);
    const colors = ['var(--acc)', 'var(--blue)', 'var(--orange)', 'var(--green)', 'var(--purple)', 'var(--acc)', 'var(--label-dim)'];
    const badges = ['Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa', 'Su'];

    root.innerHTML = `
      <div class="og-card og-pad">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <span style="font-size:11px;font-weight:700;color:var(--acc);">6-DAY SPLIT • V6.4</span>
          <span style="font-size:11px;font-weight:600;color:var(--label-dim);">Planned: ${(plannedVol / 1000).toFixed(1)}t / wk</span>
        </div>
        <h2 style="margin:6px 0 4px;font-size:20px;">Weekly Training Plan</h2>
        <p style="margin:0;font-size:12px;color:var(--label-dim);">Men's Physique: V-taper width, shoulder caps, rear delts, upper/lower chest sweep &amp; carved waist.</p>
      </div>

      <div class="og-card">
        ${days.map((d, idx) => `
          ${idx > 0 ? '<div class="og-divider"></div>' : ''}
          <button class="og-row" data-plan-day="${d.id}">
            <span style="width:38px;height:38px;border-radius:11px;display:grid;place-items:center;font-weight:800;font-size:13px;background:${d.id === 'sunday' ? 'var(--surface-2)' : 'color-mix(in srgb,' + colors[idx] + ' 16%, transparent)'};color:${colors[idx]};flex-shrink:0;">
              ${badges[idx]}
            </span>
            <div style="flex:1;min-width:0;">
              <div style="font-size:14px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escHtml(d.title)}</div>
              <div style="display:flex;align-items:center;gap:6px;margin-top:2px;font-size:12px;color:var(--label-dim);">
                <span>${d.id === 'sunday' ? 'Rest & 5m mobility' : `${d.exercises.length} ex • ${d.duration}`}</span>
                ${d.preWorkout ? '<span class="meta-tag">PRE-W</span>' : ''}
                ${d.cardio ? '<span class="meta-tag orange">CARDIO</span>' : ''}
              </div>
            </div>
            ${renderMiniBodyMap(loadOfDay(d))}
            <span class="material-symbols-rounded" style="font-size:18px;color:var(--label-32);">chevron_right</span>
          </button>`).join('')}
      </div>

      <div class="og-card og-pad">
        <div style="display:flex;align-items:center;gap:8px;margin-bottom:8px;">
          <span class="material-symbols-rounded" style="font-size:18px;color:var(--acc);">bolt</span>
          <strong>Pre-Workout Timing &amp; Tolerance</strong>
        </div>
        ${(DATA.preWorkout?.rules || []).map(r => `<p style="margin:4px 0;font-size:12px;color:var(--label-dim);">• ${escHtml(r)}</p>`).join('')}
      </div>

      <div class="og-card og-pad">
        <div style="display:flex;align-items:center;gap:8px;margin-bottom:8px;">
          <span class="material-symbols-rounded" style="font-size:18px;color:var(--green);">battery_charging_full</span>
          <strong>Deload Protocol (Every 6th Week)</strong>
        </div>
        <p style="margin:0 0 6px;font-size:12px;color:var(--label-dim);">${escHtml(DATA.deload?.description || '')}</p>
        ${(DATA.deload?.earlyWarningSigns || []).map(s => `<p style="margin:3px 0;font-size:12px;color:var(--orange);">⚠ ${escHtml(s)}</p>`).join('')}
      </div>
    `;

    root.querySelectorAll('[data-plan-day]').forEach(btn => {
      btn.onclick = () => {
        state.selectedDayId = btn.dataset.planDay;
        ui.focusIndex = 0;
        saveState();
        switchView('view-workout');
      };
    });
  }

  function renderWorkoutView() {
    const root = document.getElementById('view-workout');
    const dateStr = state.selectedDate || localDateISO();
    const todayStr = localDateISO();
    const dayKey = state.selectedDayId || dayKeyFromDate(dateStr);
    const workout = (DATA.days || []).find(d => d.id === dayKey);
    const checkedMap = state.checkedSetsByDate[dateStr] || {};
    const customMap = state.customSetsByDate[dateStr] || {};
    const sess = state.gymSessions[dateStr] || {};

    const daysOrder = [['monday', 'Mo'], ['tuesday', 'Tu'], ['wednesday', 'Wed'], ['thursday', 'Th'], ['friday', 'Fr'], ['saturday', 'Sa'], ['sunday', 'Sun']];
    const totalSets = workout ? workout.exercises.reduce((a, e) => a + e.workingSets.length, 0) : 0;
    const doneSets = workout ? workout.exercises.reduce((a, e) => a + e.workingSets.filter(s => checkedMap[`${dayKey}_${e.id}_${s.set}`]).length, 0) : 0;
    const progPct = totalSets ? Math.round((doneSets / totalSets) * 100) : 0;
    const volKg = getDayVolumeKg(dateStr);

    const exercises = workout?.exercises || [];
    const safeIdx = Math.min(Math.max(0, ui.focusIndex), Math.max(0, exercises.length - 1));
    const activeEx = exercises[safeIdx];

    const renderExCard = (ex, numIndex) => {
      const exDoneCount = ex.workingSets.filter(s => checkedMap[`${dayKey}_${ex.id}_${s.set}`]).length;
      const exAllDone = ex.workingSets.length > 0 && exDoneCount === ex.workingSets.length;
      const sug = getProgressionSuggestion(dateStr, dayKey, ex);
      const sugColor = sug?.type === 'up' ? 'var(--acc)' : (sug?.type === 'back' ? 'var(--orange)' : 'var(--blue)');
      return `
        <div class="og-card" style="border-color:${exAllDone ? 'rgba(48,209,88,0.45)' : 'var(--line)'};">
          <div class="og-pad">
            <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
              <div style="flex:1;min-width:0;">
                <div style="font-size:10px;font-weight:700;color:${exAllDone ? 'var(--green)' : 'var(--acc)'};">EXERCISE ${numIndex} • ${escHtml((ex.muscleGroup || '').toUpperCase())}</div>
                <div style="font-size:16px;font-weight:700;margin-top:2px;">${escHtml(ex.name)}</div>
              </div>
              ${ex.youtubeUrl ? `<a href="${escHtml(ex.youtubeUrl)}" target="_blank" rel="noopener" class="chip-pill" style="text-decoration:none;display:inline-flex;align-items:center;gap:4px;">Form <span class="material-symbols-rounded" style="font-size:13px;">open_in_new</span></a>` : ''}
            </div>
            <div class="tag-row">
              <span class="meta-tag">${escHtml(ex.setsReps)}</span>
              <span class="meta-tag blue">Rest ${escHtml(ex.rest)}</span>
              ${ex.rir ? `<span class="meta-tag orange">RIR ${escHtml(ex.rir)}</span>` : ''}
              ${ex.dropSetNote ? `<span class="meta-tag orange">DROP SET</span>` : ''}
              ${ex.restPauseNote ? `<span class="meta-tag orange">REST-PAUSE</span>` : ''}
              ${ex.tempo ? `<button type="button" class="meta-tag" style="border:1px solid color-mix(in srgb,var(--acc) 35%,transparent);cursor:pointer;" data-open-tempo="${escHtml(ex.id)}">Tempo ${escHtml(ex.tempo)} ⓘ</button>` : ''}
            </div>
            ${(ex.dropSetNote || ex.restPauseNote) ? `<div style="font-size:11px;font-weight:600;color:var(--orange);margin-top:6px;">${escHtml(ex.dropSetNote || ex.restPauseNote)}</div>` : ''}
            ${sug ? `<div style="margin-top:6px;padding:5px 8px;border-radius:8px;font-size:10px;font-weight:700;color:${sugColor};background:var(--surface-2);">${escHtml(sug.msg)}</div>` : ''}
            ${ex.warmupTimers && ex.warmupTimers.length ? `
              <div style="margin-top:8px;">
                <div style="font-size:9px;font-weight:800;color:var(--label-dim);margin-bottom:4px;">WARM-UP SETS (TAP FOR WARM-UP REST TIMER)</div>
                <div style="display:flex;flex-wrap:wrap;gap:6px;">
                  ${ex.warmupTimers.map(wu => `<button class="chip-pill" data-quick-timer="${wu.restSeconds}" data-exname="${escHtml(ex.name + ' • ' + wu.label)}" style="font-size:10px;display:inline-flex;align-items:center;gap:4px;"><span class="material-symbols-rounded" style="font-size:12px;color:var(--blue);">timer</span>${escHtml(wu.label)} (${wu.restSeconds}s)</button>`).join('')}
                </div>
              </div>` : (ex.warmupSets && ex.warmupSets.length ? `<div style="font-size:11px;color:var(--label-dim);margin-top:8px;">Warm-up: ${ex.warmupSets.map(escHtml).join(' | ')}</div>` : '')}
          </div>

          <div class="set-table-head" style="grid-template-columns:28px 1.2fr 0.7fr 38px 40px;">
            <span>Set</span><span style="text-align:center;">Weight (kg)</span><span style="text-align:center;">Reps</span><span style="text-align:center;">RIR</span><span style="text-align:right;">Done</span>
          </div>

          ${ex.workingSets.map(ws => {
            const k = `${dayKey}_${ex.id}_${ws.set}`;
            const isDone = !!checkedMap[k];
            const c = customMap[k] || {};
            const baseDef = resolveDefaultWeight(dateStr, dayKey, ex, ws.set, ws.defaultWeight);
            const effDef = effectiveDefaultWeight(dateStr, baseDef);
            const wVal = c.weight || effDef || '';
            const rVal = c.reps || ws.defaultReps || ws.target || '';
            const rirVal = c.rir !== undefined ? String(c.rir) : '';
            return `
              <div class="set-row ${isDone ? 'done' : ''}" style="grid-template-columns:28px 1.2fr 0.7fr 38px 40px;">
                <span class="set-idx">${ws.set}</span>
                <div class="stepper-box">
                  <button class="stepper-btn" data-step-w="${k}" data-delta="-1" data-defw="${escHtml(effDef)}">-</button>
                  <input class="stepper-input" data-edit-w="${k}" value="${escHtml(wVal)}">
                  <button class="stepper-btn plus" data-step-w="${k}" data-delta="1" data-defw="${escHtml(effDef)}">+</button>
                </div>
                <div class="reps-box">
                  <input class="reps-input" data-edit-r="${k}" value="${escHtml(rVal)}">
                </div>
                <button class="chip-pill" data-cycle-rir="${k}" style="padding:7px 0;text-align:center;font-size:11px;font-weight:700;color:${rirVal !== '' ? 'var(--orange)' : 'var(--label-dim)'};">${rirVal !== '' ? rirVal : '—'}</button>
                <button class="set-check-btn ${isDone ? 'done' : ''}" data-toggle-set="${k}" data-rest="${ex.restSeconds}" data-exname="${escHtml(ex.name)}" data-exid="${ex.id}">
                  <span class="material-symbols-rounded" style="font-size:18px;">check</span>
                </button>
              </div>`;
          }).join('')}

          <div class="og-divider"></div>
          <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;padding:10px 14px;">
            <span style="font-size:11px;color:var(--acc);flex:1;">${ex.progression ? 'Next: ' + escHtml(ex.progression) : ''}</span>
            <button class="chip-pill" data-quick-timer="${ex.restSeconds}" data-exname="${escHtml(ex.name)}" style="display:inline-flex;align-items:center;gap:4px;">
              <span class="material-symbols-rounded" style="font-size:14px;">timer</span>${ex.restSeconds}s
            </button>
          </div>

          ${(ex.doThis?.length || ex.neverDo?.length) ? `
            <div class="og-divider"></div>
            <details ${state.settings.expandCuesDefault ? 'open' : ''}>
              <summary style="padding:10px 14px;font-size:12px;font-weight:600;color:var(--label-dim);cursor:pointer;list-style:none;">Technique Cues &amp; Mistakes to Avoid ▾</summary>
              <div style="padding:0 14px 14px;display:flex;flex-direction:column;gap:5px;font-size:12px;">
                ${(ex.doThis || []).map(c => `<div style="color:var(--green);">✓ ${escHtml(c)}</div>`).join('')}
                ${(ex.neverDo || []).map(b => `<div style="color:var(--red);">✕ ${escHtml(b)}</div>`).join('')}
              </div>
            </details>` : ''}
        </div>`;
    };

    const deload = getDeloadState(dateStr);
    const deloadBannerHtml = (deload.isDeloadActive && dayKey !== 'sunday') ? `
      <div class="og-card og-pad" style="background:rgba(255,159,10,0.12);border-color:rgba(255,159,10,0.5);">
        <div style="font-size:11px;font-weight:800;color:var(--orange);">DELOAD WEEK (${deload.activeRangeLabel}) • -40% WEIGHTS APPLIED</div>
        <div style="font-size:11px;color:var(--label-dim);margin-top:2px;">Working weights auto-reduced 40% to recover joints &amp; CNS. Same sets &amp; reps. Skip pre-workout.</div>
      </div>` : '';

    root.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
        <div style="display:flex;align-items:center;gap:6px;">
          <span class="material-symbols-rounded" style="font-size:16px;color:${dateStr === todayStr ? 'var(--acc)' : 'var(--orange)'};">event</span>
          <strong style="font-size:13px;">${dateStr === todayStr ? 'Today' : dateStr}</strong>
          ${dateStr !== todayStr ? '<button class="chip-pill" id="wk-jump-today">Today</button>' : ''}
        </div>
        ${dayKey !== 'sunday' ? `
          <div style="display:flex;align-items:center;gap:6px;">
            <button class="chip-pill" id="wk-open-warmup" style="color:var(--label);">Prep</button>
            <button class="chip-pill" id="wk-open-step">+kg</button>
            <button class="btn-lime-pill" id="wk-finish-top" style="padding:6px 12px;">Finish</button>
          </div>` : ''}
      </div>

      <div class="day-pills-row">
        ${daysOrder.map(([dk, lbl]) => `<button class="day-pill ${dk === dayKey ? 'active' : ''} ${dk === 'sunday' ? 'sunday' : ''}" data-wk-day="${dk}">${lbl}</button>`).join('')}
      </div>

      <div class="og-card">
        <div style="display:flex;justify-content:space-between;align-items:center;padding:10px 14px;">
          <div>
            <div style="font-size:10px;font-weight:700;color:${sess.inTime ? 'var(--acc)' : 'var(--label-dim)'};">${sess.inTime ? 'IN ' + sess.inTime : 'READY'}</div>
            <div style="font-size:12px;font-weight:600;">${sess.done && sess.durationMinutes ? sess.durationMinutes + 'm spent' : (sess.done ? 'Saved (5–10 AM window)' : (sess.inTime ? 'Session active' : 'Clock-in: 5–10 AM only'))}</div>
          </div>
          <div style="display:flex;gap:14px;">
            <div style="text-align:right;"><div style="font-size:9px;color:var(--label-dim);font-weight:700;">VOLUME</div><strong>${Math.round(volKg)} kg</strong></div>
            <div style="text-align:right;"><div style="font-size:9px;color:var(--label-dim);font-weight:700;">SETS</div><strong style="color:${doneSets >= totalSets && totalSets > 0 ? 'var(--green)' : 'var(--acc)'};">${doneSets}/${totalSets}</strong></div>
          </div>
        </div>
        <div class="og-track" style="height:3px;border-radius:0;"><div class="og-fill" style="width:${progPct}%;background:${progPct >= 100 ? 'var(--green)' : 'var(--acc)'};"></div></div>
      </div>
      ${deloadBannerHtml}
      ${(() => {
        if (dayKey === 'sunday' || !workout) return '';
        const pre = getPreWorkoutStatus(dateStr, workout);
        const pCol = pre.shouldTake ? 'var(--acc)' : 'var(--blue)';
        return `
          <div class="og-card og-pad" style="border-color:color-mix(in srgb,${pCol} 35%,transparent);padding:10px 14px;">
            <div style="font-size:10px;font-weight:800;color:${pCol};">PRE-WORKOUT: ${escHtml(pre.label)}</div>
            <div style="font-size:11px;color:var(--label-dim);margin-top:2px;">${escHtml(pre.note)}</div>
          </div>`;
      })()}

      ${dayKey === 'sunday' || !workout || !exercises.length ? `
        <div class="og-card og-pad" style="text-align:center;padding:28px 18px;">
          <span class="material-symbols-rounded" style="font-size:38px;color:var(--green);">weekend</span>
          <h3 style="margin:8px 0 6px;">Sunday — Complete Rest</h3>
          <p style="margin:0;font-size:13px;color:var(--label-dim);">Fibers rebuild today. Do 5-min morning hip flexor &amp; shoulder mobility, hit 130g+ protein, walk outdoors, and get 8h sleep.</p>
        </div>` : `
        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
          <div style="min-width:0;">
            <div style="font-size:16px;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escHtml(workout.sessionName || workout.title)}</div>
            <div style="font-size:12px;color:var(--label-dim);">${escHtml(workout.primaryFocus)} • ${escHtml(workout.duration)}</div>
          </div>
          <button class="chip-pill" id="wk-toggle-mode" style="color:var(--label);">${ui.showAllExercises ? 'Focus' : 'All (' + exercises.length + ')'}</button>
        </div>

        <div class="og-card" style="padding:10px 12px;display:flex;align-items:center;gap:10px;">
          <div class="ex-circles-row">
            ${exercises.map((ex, idx) => {
              const allD = ex.workingSets.length > 0 && ex.workingSets.every(s => checkedMap[`${dayKey}_${ex.id}_${s.set}`]);
              const isC = !ui.showAllExercises && idx === safeIdx;
              return `<button class="ex-circle-btn ${allD ? 'done' : ''} ${isC ? 'current' : ''}" data-focus-idx="${idx}">${allD && !isC ? '<span class="material-symbols-rounded" style="font-size:17px;">check</span>' : idx + 1}</button>`;
            }).join('')}
          </div>
          ${renderMiniBodyMap(ui.showAllExercises || !activeEx ? loadOfDay(workout) : loadOfDay(workout, null, activeEx.id))}
        </div>

        ${ui.showAllExercises ? exercises.map((ex, i) => renderExCard(ex, i + 1)).join('') : renderExCard(activeEx, safeIdx + 1)}

        ${!ui.showAllExercises ? `
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">
            <button class="btn-modal-step" id="wk-prev-ex" ${safeIdx === 0 ? 'disabled style="opacity:0.4;"' : ''}>← Previous</button>
            <button class="btn-modal-step" id="wk-next-ex" style="color:var(--acc);" ${safeIdx >= exercises.length - 1 ? 'disabled style="opacity:0.4;"' : ''}>${safeIdx >= exercises.length - 1 ? 'Last Exercise' : 'Next Exercise →'}</button>
          </div>` : ''}

        ${workout.finisher ? `
          <div class="og-card og-pad">
            <div style="display:flex;justify-content:space-between;align-items:center;">
              <span style="font-size:10px;font-weight:700;color:var(--acc);">⚡ FINISHER</span>
              <button class="chip-pill" data-quick-timer="${workout.finisher.restSeconds || 45}" data-exname="${escHtml(workout.finisher.name)}">Timer</button>
            </div>
            <strong style="display:block;margin-top:4px;font-size:15px;">${escHtml(workout.finisher.name)}</strong>
            <div style="font-size:12px;color:var(--acc);margin:2px 0;">${escHtml(workout.finisher.setsReps)} • ${escHtml(workout.finisher.weight)} • Rest ${escHtml(workout.finisher.rest)}</div>
            <div style="font-size:12px;color:var(--label-dim);">${escHtml(workout.finisher.note)}</div>
          </div>` : ''}

        ${workout.cardio ? (() => {
          const cDone = !!(state.cardioDoneByDate && state.cardioDoneByDate[dateStr]);
          return `
            <div class="og-card og-pad" id="wk-cardio-check" style="cursor:pointer;display:flex;align-items:center;gap:12px;border-color:${cDone ? 'rgba(48,209,88,0.5)' : 'var(--line)'};">
              <div style="flex:1;">
                <span style="font-size:10px;font-weight:800;color:${cDone ? 'var(--green)' : 'var(--blue)'};">🏃 CARDIO CHECKLIST • ${escHtml((workout.cardio.duration || '').toUpperCase())}</span>
                <strong style="display:block;margin-top:3px;font-size:15px;">${escHtml(workout.cardio.name)}</strong>
                <div style="font-size:12px;color:var(--label-dim);margin-top:2px;">${escHtml(workout.cardio.timing || 'After lifting')} • ${escHtml(workout.cardio.intensity)}</div>
                ${workout.cardio.note ? `<div style="font-size:11px;color:var(--label-dim);margin-top:2px;">${escHtml(workout.cardio.note)}</div>` : ''}
              </div>
              <span class="set-check-btn ${cDone ? 'done' : ''}"><span class="material-symbols-rounded" style="font-size:18px;">check</span></span>
            </div>`;
        })() : ''}

        <div class="og-card og-pad" style="border-color:${sess.done ? 'rgba(48,209,88,0.45)' : 'var(--line)'};">
          <strong style="font-size:14px;">${sess.done ? 'Session Clocked Out' : "Wrap Up Today's Session"}</strong>
          <p style="margin:4px 0 10px;font-size:12px;color:${sess.done ? 'var(--green)' : 'var(--label-dim)'};">
            ${sess.done ? (sess.inTime && sess.outTime ? `In ${sess.inTime} -> Out ${sess.outTime} (${sess.durationMinutes}m total)` : (sess.inTime ? `Clocked in at ${sess.inTime} • Workout saved` : 'Workout saved (in/out times only captured 5–10 AM)')) : (sess.inTime ? `Clocked in at ${sess.inTime} • Tap below to save Out-Time` : 'Saves all weights & ticked sets (in/out times: 5–10 AM only)')}
          </p>
          <button class="btn-lime-full" id="wk-exit-bottom">${sess.done ? 'Update Out-Time' : 'Exit Gym & Save Out-Time'}</button>
        </div>`
      }
    `;

    // Bind Workout events
    const jt = document.getElementById('wk-jump-today');
    if (jt) jt.onclick = () => { state.selectedDate = todayStr; state.selectedDayId = dayKeyFromDate(todayStr); saveState(); renderWorkoutView(); };
    const ow = document.getElementById('wk-open-warmup');
    if (ow) ow.onclick = () => openWarmupModal(workout?.warmupKey || 'push');
    const os = document.getElementById('wk-open-step');
    if (os) os.onclick = () => openWeightStepModal();
    const finishAction = () => {
      const nowObj = new Date();
      const nowMin = nowObj.getHours() * 60 + nowObj.getMinutes();
      const isMorning = nowMin >= 5 * 60 && nowMin <= 10 * 60;
      const s = state.gymSessions[dateStr] || {};
      if (!isMorning) {
        state.gymSessions[dateStr] = { ...s, done: true };
        saveState();
        showToast('Workout saved! (In/out times only captured 5:00 AM–10:00 AM)');
        renderWorkoutView();
        return;
      }
      const nowTime = nowObj.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' });
      const nowMs = Date.now();
      const inMs = s.inMs || nowMs;
      const mins = Math.max(1, Math.round((nowMs - inMs) / 60000));
      state.gymSessions[dateStr] = { inTime: s.inTime || nowTime, outTime: nowTime, inMs, durationMinutes: mins, done: true };
      saveState();
      showToast(`Workout saved! ${mins} min • ${Math.round(volKg)} kg lifted`);
      renderWorkoutView();
    };
    const ft = document.getElementById('wk-finish-top');
    if (ft) ft.onclick = finishAction;
    const eb = document.getElementById('wk-exit-bottom');
    if (eb) eb.onclick = finishAction;

    root.querySelectorAll('[data-wk-day]').forEach(b => {
      b.onclick = () => { state.selectedDayId = b.dataset.wkDay; ui.focusIndex = 0; saveState(); renderWorkoutView(); };
    });
    const tm = document.getElementById('wk-toggle-mode');
    if (tm) tm.onclick = () => { ui.showAllExercises = !ui.showAllExercises; renderWorkoutView(); };
    root.querySelectorAll('[data-focus-idx]').forEach(b => {
      b.onclick = () => { ui.focusIndex = Number(b.dataset.focusIdx); ui.showAllExercises = false; renderWorkoutView(); };
    });
    const pBtn = document.getElementById('wk-prev-ex');
    if (pBtn) pBtn.onclick = () => { if (ui.focusIndex > 0) { ui.focusIndex--; renderWorkoutView(); } };
    const nBtn = document.getElementById('wk-next-ex');
    if (nBtn) nBtn.onclick = () => { if (ui.focusIndex < exercises.length - 1) { ui.focusIndex++; renderWorkoutView(); } };

    root.querySelectorAll('[data-step-w]').forEach(b => {
      b.onclick = () => {
        const k = b.dataset.stepW;
        const delta = Number(b.dataset.delta) * (state.settings.defaultWeightStep || 2.5);
        state.customSetsByDate[dateStr] = state.customSetsByDate[dateStr] || {};
        const cur = state.customSetsByDate[dateStr][k] || {};
        const base = parseW(cur.weight || b.dataset.defw);
        const nxt = Math.max(0, Math.round((base + delta) * 100) / 100);
        state.customSetsByDate[dateStr][k] = { ...cur, weight: String(nxt), reps: cur.reps || '' };
        saveState();
        renderWorkoutView();
      };
    });
    root.querySelectorAll('[data-edit-w]').forEach(inp => {
      inp.onchange = () => {
        const k = inp.dataset.editW;
        state.customSetsByDate[dateStr] = state.customSetsByDate[dateStr] || {};
        const cur = state.customSetsByDate[dateStr][k] || {};
        state.customSetsByDate[dateStr][k] = { ...cur, weight: inp.value, reps: cur.reps || '' };
        saveState();
      };
    });
    root.querySelectorAll('[data-edit-r]').forEach(inp => {
      inp.onchange = () => {
        const k = inp.dataset.editR;
        state.customSetsByDate[dateStr] = state.customSetsByDate[dateStr] || {};
        const cur = state.customSetsByDate[dateStr][k] || {};
        state.customSetsByDate[dateStr][k] = { ...cur, weight: cur.weight || '', reps: inp.value };
        saveState();
      };
    });
    root.querySelectorAll('[data-cycle-rir]').forEach(btn => {
      btn.onclick = () => {
        const k = btn.dataset.cycleRir;
        state.customSetsByDate[dateStr] = state.customSetsByDate[dateStr] || {};
        const cur = state.customSetsByDate[dateStr][k] || {};
        const nextMap = { '': '2', '2': '1', '1': '0', '0': '3', '3': '' };
        cur.rir = nextMap[String(cur.rir || '')] || '';
        state.customSetsByDate[dateStr][k] = cur;
        saveState();
        renderWorkoutView();
      };
    });
    const wkCardio = document.getElementById('wk-cardio-check');
    if (wkCardio) wkCardio.onclick = () => {
      state.cardioDoneByDate = state.cardioDoneByDate || {};
      state.cardioDoneByDate[dateStr] = !state.cardioDoneByDate[dateStr];
      saveState();
      renderWorkoutView();
    };
    root.querySelectorAll('[data-toggle-set]').forEach(btn => {
      btn.onclick = () => {
        const k = btn.dataset.toggleSet;
        state.checkedSetsByDate[dateStr] = state.checkedSetsByDate[dateStr] || {};
        const wasDone = !!state.checkedSetsByDate[dateStr][k];
        if (wasDone) {
          delete state.checkedSetsByDate[dateStr][k];
        } else {
          state.checkedSetsByDate[dateStr][k] = true;
          const nowObj = new Date();
          const nowMin = nowObj.getHours() * 60 + nowObj.getMinutes();
          const isMorning = nowMin >= 5 * 60 && nowMin <= 10 * 60;
          if (isMorning && !state.gymSessions[dateStr]?.inTime) {
            state.gymSessions[dateStr] = {
              inTime: nowObj.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' }),
              inMs: Date.now(),
              done: false
            };
          }
          if (state.settings.autoStartRest) {
            startRestTimer(Number(btn.dataset.rest) || 90, btn.dataset.exname);
          }
          if (state.settings.autoAdvanceExercise && !ui.showAllExercises && activeEx && activeEx.id === btn.dataset.exid) {
            const nowAll = activeEx.workingSets.every(s => state.checkedSetsByDate[dateStr][`${dayKey}_${activeEx.id}_${s.set}`]);
            if (nowAll && safeIdx < exercises.length - 1) {
              setTimeout(() => {
                ui.focusIndex = Math.min(exercises.length - 1, safeIdx + 1);
                renderWorkoutView();
                window.scrollTo({ top: 0, behavior: 'smooth' });
              }, 280);
            }
          }
        }
        saveState();
        renderWorkoutView();
      };
    });
    root.querySelectorAll('[data-open-tempo]').forEach(b => {
      b.onclick = () => {
        const exObj = exercises.find(e => e.id === b.dataset.openTempo);
        if (exObj) openTempoModal(exObj);
      };
    });
    root.querySelectorAll('[data-quick-timer]').forEach(b => {
      b.onclick = () => startRestTimer(Number(b.dataset.quickTimer) || 90, b.dataset.exname);
    });
  }

  function renderStatsView() {
    const root = document.getElementById('view-stats');
    const agg = getAggregateStats();
    const plannedLoad = loadOfWeeklyPlan();
    const doneLoad = loadOfCompletedWeek();
    const auditLoad = auditLoadMap();

    let tabBody = '';
    if (ui.statsTab === 'overview') {
      // 12-week heatmap
      const todayParts = agg.todayStr.split('-').map(Number);
      const tObj = new Date(todayParts[0], todayParts[1] - 1, todayParts[2]);
      const monOffset = (tObj.getDay() + 6) % 7;
      const curMon = new Date(tObj.getFullYear(), tObj.getMonth(), tObj.getDate() - monOffset);
      const startMon = new Date(curMon.getFullYear(), curMon.getMonth(), curMon.getDate() - 11 * 7);
      let hmHtml = '';
      for (let w = 0; w < 12; w++) {
        let col = '';
        for (let d = 0; d < 7; d++) {
          const dt = new Date(startMon.getFullYear(), startMon.getMonth(), startMon.getDate() + w * 7 + d);
          const iso = localDateISO(dt);
          const st = getDayStatus(iso);
          col += `<div class="hm-cell ${st.status}" data-cal-pick="${iso}"></div>`;
        }
        hmHtml += `<div class="heatmap-col">${col}</div>`;
      }

      // Month Calendar
      const [cy, cm] = ui.calendarYM.split('-').map(Number);
      const daysInM = new Date(cy, cm, 0).getDate();
      const firstDow = (new Date(cy, cm - 1, 1).getDay() + 6) % 7;
      let calCells = '';
      for (let i = 0; i < firstDow; i++) calCells += '<div></div>';
      for (let d = 1; d <= daysInM; d++) {
        const iso = `${ui.calendarYM}-${String(d).padStart(2, '0')}`;
        const st = getDayStatus(iso);
        const bgMap = {
          done: 'rgba(48,209,88,0.24);color:var(--green)',
          partial: 'rgba(255,159,10,0.24);color:var(--orange)',
          missed: 'rgba(255,69,58,0.22);color:var(--red)',
          today: 'var(--acc-soft);color:var(--acc)',
          rest: 'rgba(10,132,255,0.14);color:var(--blue)',
          future: 'var(--surface-2);color:var(--label-32)'
        };
        calCells += `<button class="cal-day ${iso === ui.selectedCalendarDate ? 'selected' : ''}" style="background:${bgMap[st.status]};" data-cal-pick="${iso}">${d}</button>`;
      }
      const selSt = getDayStatus(ui.selectedCalendarDate);

      tabBody = `
        <div class="og-card og-pad">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
            <div>
              <strong style="font-size:16px;">${escHtml(DATA.athlete?.name || 'Suraj Kumar')}</strong>
              <div style="font-size:12px;color:var(--acc);font-weight:600;">V6.4 • Day ${agg.tillDateDay} of ${agg.totalGoal} (${new Date().toLocaleDateString('en-US', { month: 'short', day: 'numeric' })})</div>
            </div>
            <div style="text-align:right;">
              <div style="font-size:22px;font-weight:800;color:var(--acc);">~${agg.tillDatePct}% est.</div>
              <div style="font-size:10px;color:var(--label-dim);">was ${agg.basePct}% on Dec 13</div>
            </div>
          </div>
          <div class="og-track"><div class="og-fill" style="width:${agg.tillDatePct}%;"></div></div>
          <div style="font-size:11px;color:var(--label-dim);margin-top:8px;">Extended target: ${escHtml(DATA.progress?.extendedDeadline || 'April–May 2027')} • ${agg.daysRemaining}d to original 180-day mark.</div>
        </div>

        <div class="og-card og-pad">
          <div class="kpi-grid-3">
            <div><div style="font-size:11px;color:var(--label-dim);">Workouts</div><div class="kpi-val">${agg.estProgramWorkouts}</div><div style="font-size:11px;color:var(--label-dim);">${agg.phoneWorkouts} logged</div></div>
            <div><div style="font-size:11px;color:var(--label-dim);">This Month</div><div class="kpi-val" style="color:var(--acc);">${agg.thisMonthWorkouts}/${agg.expectedMonthWorkouts}</div><div style="font-size:11px;color:var(--label-dim);">${agg.adherencePct}% adher.</div></div>
            <div><div style="font-size:11px;color:var(--label-dim);">Weight</div><div class="kpi-val" style="color:var(--blue);">${agg.displayBw}kg</div><div style="font-size:11px;color:var(--label-dim);">${agg.hasCustomBw ? 'Latest log' : 'Baseline'}</div></div>
          </div>
          <div class="og-divider" style="margin:12px 0;"></div>
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <div>
              <div class="section-cap">LIFTED IN TOTAL</div>
              <strong style="font-size:20px;">${agg.totalKg >= 1000 ? (agg.totalKg / 1000).toFixed(1) + ' tonnes' : Math.round(agg.totalKg) + ' kg'}</strong>
              <div style="font-size:12px;color:var(--acc);">${escHtml(agg.likeness)}</div>
            </div>
            <span class="material-symbols-rounded" style="font-size:30px;color:var(--acc);opacity:0.7;">fitness_center</span>
          </div>
        </div>

        <div class="og-card og-pad" style="display:flex;align-items:center;gap:12px;">
          <span style="width:40px;height:40px;border-radius:99px;background:rgba(255,159,10,0.16);color:var(--orange);display:grid;place-items:center;"><span class="material-symbols-rounded">local_fire_department</span></span>
          <div>
            <strong style="font-size:15px;">${agg.streak} Day Streak</strong>
            <div style="font-size:12px;color:var(--label-dim);">${agg.totalSets} sets logged • ${agg.totalHours.toFixed(1)}h gym time</div>
          </div>
        </div>

        <div class="og-card og-pad">
          <div style="display:flex;justify-content:space-between;margin-bottom:10px;">
            <strong style="font-size:14px;">12-Week Activity</strong>
            <span style="font-size:11px;color:var(--label-dim);">Mon -> Sun</span>
          </div>
          <div class="heatmap-grid">${hmHtml}</div>
        </div>

        <div class="og-card og-pad">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
            <button class="icon-clean-btn" id="cal-prev"><span class="material-symbols-rounded">arrow_back</span></button>
            <div style="text-align:center;">
              <strong>${new Date(cy, cm - 1, 1).toLocaleDateString('en-US', { month: 'long', year: 'numeric' })}</strong>
              <div style="font-size:11px;color:var(--acc);">${agg.monthComp} Done • ${agg.monthMissed} Missed • ${agg.adherencePct}%</div>
            </div>
            <button class="icon-clean-btn" id="cal-next"><span class="material-symbols-rounded">arrow_forward</span></button>
          </div>
          <div class="cal-grid" style="margin-bottom:6px;text-align:center;font-size:11px;font-weight:700;color:var(--label-32);">
            <span>M</span><span>T</span><span>W</span><span>T</span><span>F</span><span>S</span><span>S</span>
          </div>
          <div class="cal-grid">${calCells}</div>
          <div style="margin-top:12px;background:var(--surface-2);border-radius:12px;padding:12px;display:flex;justify-content:space-between;align-items:center;gap:8px;">
            <div>
              <div style="font-size:13px;font-weight:600;">${selSt.dateStr} • ${escHtml(selSt.title)}</div>
              <div style="font-size:11px;color:var(--acc);">${selSt.status.toUpperCase()} (${selSt.doneSets}/${selSt.totalSets} sets)</div>
            </div>
            ${selSt.status !== 'future' ? `<button class="btn-lime-pill" id="cal-open-day" data-open-date="${selSt.dateStr}" data-open-day="${selSt.dayKey}">Open</button>` : ''}
          </div>
        </div>
      `;
    } else if (ui.statsTab === 'muscles') {
      const actLoad = ui.muscleMode === 'done' ? doneLoad : (ui.muscleMode === 'audit' ? auditLoad : plannedLoad);
      const selSlug = ui.selectedMuscle || 'chest';
      const matches = [];
      (DATA.days || []).forEach(day => {
        (day.exercises || []).forEach(ex => {
          const w = musclesForExercise(ex)[selSlug];
          if (w) matches.push({ dayKey: day.id, dayName: day.day, ex, isPrimary: w >= 0.7 });
        });
      });
      matches.sort((a, b) => Number(b.isPrimary) - Number(a.isPrimary));

      const ranked = MUSCLE_ORDER.map(s => [s, plannedLoad[s] || 0]).filter(x => x[1] > 0).sort((a, b) => b[1] - a[1]);

      tabBody = `
        <div class="og-card og-pad">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
            <div>
              <strong style="font-size:16px;">Anatomical Muscle Map</strong>
              <div style="font-size:11px;color:var(--label-dim);">Tap any muscle to view Suraj's V6.4 exercises</div>
            </div>
          </div>
          <div class="seg-control mb-3">
            <button class="seg-btn ${ui.muscleMode === 'planned' ? 'active' : ''}" data-mmode="planned">Weekly Plan</button>
            <button class="seg-btn ${ui.muscleMode === 'done' ? 'active' : ''}" data-mmode="done">Done This Wk</button>
            <button class="seg-btn ${ui.muscleMode === 'audit' ? 'active' : ''}" data-mmode="audit">Physique Audit</button>
          </div>
          <div id="interactive-bodymap">${renderBodyMapPair(actLoad, selSlug, true)}</div>
        </div>

        <div class="og-card og-pad" style="border-color:var(--acc);">
          <strong style="font-size:16px;color:var(--acc);">${MUSCLE_NAMES[selSlug] || selSlug}</strong>
          <div style="font-size:11px;color:var(--label-dim);margin:2px 0 10px;">Target: ${WEEKLY_TARGETS[selSlug] || '6–14'} • Planned: ${(plannedLoad[selSlug] || 0).toFixed(1)} eff. sets • Done this wk: ${(doneLoad[selSlug] || 0).toFixed(1)}</div>
          <div style="display:flex;flex-direction:column;gap:8px;">
            ${matches.length ? matches.map(m => `
              <button class="og-row" style="background:var(--surface-2);border-radius:10px;padding:9px 12px;" data-jump-m="${m.dayKey}">
                <div>
                  <div style="font-size:13px;font-weight:600;">${escHtml(m.ex.name)}</div>
                  <div style="font-size:11px;color:var(--label-dim);">${escHtml(m.dayName)} • ${escHtml(m.ex.setsReps)}</div>
                </div>
                <span class="chip-pill" style="color:${m.isPrimary ? 'var(--acc)' : 'var(--label-dim)'};">${m.isPrimary ? 'Primary' : 'Secondary'}</span>
              </button>`).join('') : '<div style="font-size:12px;color:var(--label-dim);">Secondary stabilizer region.</div>'}
          </div>
        </div>

        <div class="og-card og-pad">
          <strong style="font-size:14px;display:block;margin-bottom:10px;">Weekly Set Distribution</strong>
          <div style="display:flex;flex-direction:column;gap:8px;">
            ${ranked.map(([slug, val]) => `
              <div data-pick-m="${slug}" style="padding:6px;border-radius:8px;cursor:pointer;background:${selSlug === slug ? 'var(--surface-2)' : 'transparent'};">
                <div style="display:flex;justify-content:space-between;font-size:12px;margin-bottom:4px;">
                  <span>${MUSCLE_NAMES[slug] || slug}</span>
                  <span style="color:${selSlug === slug ? 'var(--acc)' : 'var(--label-dim)'};">${(doneLoad[slug] || 0).toFixed(1)} / ${val.toFixed(1)} sets (rec ${WEEKLY_TARGETS[slug] || '6–14'})</span>
                </div>
                <div class="og-track" style="height:5px;"><div class="og-fill" style="width:${Math.min(100, (val / 20) * 100)}%;"></div></div>
              </div>`).join('')}
          </div>
        </div>
      `;
    } else if (ui.statsTab === 'lifts') {
      const wk = state.selectedWeek || 1;
      const log = state.weeklyLogs[String(wk)] || { bodyweight: '', belly: '', sleep: '', notes: '', lifts: {} };
      tabBody = `
        <div class="og-card og-pad">
          <strong style="font-size:15px;">Recent Gym Sessions</strong>
          <div style="margin-top:8px;">
            ${agg.recentRows.length ? agg.recentRows.map((r, i) => `
              ${i > 0 ? '<div class="og-divider"></div>' : ''}
              <button class="og-row" style="padding:8px 0;" data-open-date="${r.dateStr}" data-open-day="${r.dayKey}">
                <div><div style="font-weight:600;">${escHtml(r.title)}</div><div style="font-size:11px;color:var(--label-dim);">${r.dateStr} • ${r.doneSets}/${r.totalSets} sets • ${r.mins}m</div></div>
                <strong style="color:var(--acc);">${Math.round(r.volumeKg)} kg</strong>
              </button>`).join('') : '<p style="margin:6px 0 0;font-size:12px;color:var(--label-dim);">Log sets in Workout to record your gym history here.</p>'}
          </div>
        </div>

        <div class="og-card og-pad">
          <strong style="font-size:15px;">Weekly Check-In &amp; Key Lifts (W1–W24)</strong>
          <div class="day-pills-row" style="margin:10px 0;">
            ${Array.from({ length: 24 }, (_, i) => i + 1).map(w => `<button class="day-pill ${w === wk ? 'active' : ''}" data-pick-wk="${w}">W${w}</button>`).join('')}
          </div>
          <div class="kpi-grid-3" style="margin-bottom:10px;">
            <input class="og-input" id="wl-bw" placeholder="BW (kg)" value="${escHtml(log.bodyweight || '')}">
            <input class="og-input" id="wl-belly" placeholder="Belly (in)" value="${escHtml(log.belly || '')}">
            <input class="og-input" id="wl-sleep" placeholder="Sleep (hr)" value="${escHtml(log.sleep || '')}">
          </div>
          ${(DATA.trackingLifts || []).map(l => {
            const arr = (log.lifts && log.lifts[l.name]) || ['', '', '', ''];
            return `
              <div style="margin-bottom:10px;">
                <div style="display:flex;justify-content:space-between;font-size:12px;margin-bottom:4px;"><strong>${escHtml(l.name)}</strong><span style="color:var(--acc);">Target: ${escHtml(l.target)}</span></div>
                <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:6px;">
                  ${[0, 1, 2, 3].map(s => `<input class="og-input" data-wl-lift="${escHtml(l.name)}" data-wl-s="${s}" placeholder="S${s + 1}" value="${escHtml(arr[s] || '')}">`).join('')}
                </div>
              </div>`;
          }).join('')}
          <button class="btn-lime-full" id="wl-save">Save Week ${wk} Log</button>
        </div>
      `;
    } else {
      const p = DATA.progress || {};
      const wks = agg.daysElapsed / 7;
      const gate = getGateRuleStatus();
      const gateCol = gate.state === 'ok' ? 'var(--green)' : (gate.state === 'gate' ? 'var(--orange)' : (gate.state === 'fast' ? 'var(--red)' : 'var(--blue)'));
      const basePts = p.overallHistory || [];
      const ptMap = new Map();
      basePts.forEach(x => ptMap.set(x.date, x.percent));
      (state.photoCheckIns || []).forEach(c => ptMap.set(c.date, c.overallPercent));
      const chartPts = Array.from(ptMap.entries()).sort((a, b) => a[0].localeCompare(b[0])).map(([date, percent]) => ({ date, percent }));
      const svgW = 300, svgH = 110;
      const polyPts = chartPts.map((pt, idx) => {
        const x = chartPts.length <= 1 ? svgW / 2 : 12 + (idx / (chartPts.length - 1)) * (svgW - 24);
        const y = svgH - 12 - (Math.min(75, Math.max(0, pt.percent)) / 75) * (svgH - 24);
        return `${x.toFixed(1)},${y.toFixed(1)}`;
      }).join(' ');
      const targetY = (svgH - 12 - (64.5 / 75) * (svgH - 24)).toFixed(1);

      tabBody = `
        <div class="og-card og-pad">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
            <div>
              <strong style="font-size:15px;">Overall Progress Trajectory</strong>
              <div style="font-size:11px;color:var(--label-dim);">Jun 22 (14%) → Dec 13 (50%) • Feb 14 Est: 63–66%</div>
            </div>
            <button class="btn-lime-pill" id="aud-toggle-chk" style="padding:5px 10px;font-size:11px;">+ Check-In</button>
          </div>
          <div style="background:var(--surface-2);border-radius:12px;padding:8px;">
            <svg viewBox="0 0 ${svgW} ${svgH}" style="width:100%;height:120px;display:block;">
              <line x1="12" y1="${targetY}" x2="${svgW - 12}" y2="${targetY}" stroke="rgba(48,209,88,0.5)" stroke-width="1.5" stroke-dasharray="5 4"></line>
              ${chartPts.length > 1 ? `<polyline fill="none" stroke="var(--acc)" stroke-width="2.8" stroke-linecap="round" stroke-linejoin="round" points="${polyPts}"></polyline>` : ''}
              ${chartPts.map((pt, idx) => {
                const x = chartPts.length <= 1 ? svgW / 2 : 12 + (idx / (chartPts.length - 1)) * (svgW - 24);
                const y = svgH - 12 - (Math.min(75, Math.max(0, pt.percent)) / 75) * (svgH - 24);
                return `<circle cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="4" fill="var(--acc)"></circle>`;
              }).join('')}
            </svg>
            <div style="display:flex;justify-content:space-between;font-size:9px;color:var(--label-dim);margin-top:4px;">
              ${chartPts.map(pt => `<div style="text-align:center;"><strong style="color:var(--acc);">${pt.percent}%</strong><div>${pt.date.slice(5)}</div></div>`).join('')}
            </div>
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:10px;">
            <div style="background:rgba(10,132,255,0.12);border-radius:10px;padding:8px 10px;"><div style="font-size:10px;font-weight:700;color:var(--blue);">Next Check-In #1</div><strong style="font-size:12px;">Sun Jan 10, 2027</strong></div>
            <div style="background:rgba(48,209,88,0.12);border-radius:10px;padding:8px 10px;"><div style="font-size:10px;font-weight:700;color:var(--green);">Mini-Cut Target #2</div><strong style="font-size:12px;">Sun Feb 14 (63–66%)</strong></div>
          </div>

          <div id="aud-chk-form" style="display:none;margin-top:12px;background:var(--surface-2);border-radius:12px;padding:12px;flex-direction:column;gap:8px;">
            <strong style="font-size:13px;">Add Photo Check-In (±4 pts accuracy)</strong>
            <div style="display:grid;grid-template-columns:1.2fr 1fr;gap:6px;">
              <input type="date" class="og-input" id="chk-date" value="${localDateISO()}">
              <input type="number" class="og-input" id="chk-pct" placeholder="Overall %" value="${agg.tillDatePct}">
            </div>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;">
              <input type="number" step="0.1" class="og-input" id="chk-bw" placeholder="Weight (kg)">
              <input type="number" step="0.1" class="og-input" id="chk-waist" placeholder="Waist (cm)">
            </div>
            <input class="og-input" id="chk-notes" placeholder="Notes (front, side, back, stretched, biceps)">
            <label class="chip-pill" style="text-align:center;cursor:pointer;padding:8px;">Attach Check-In Photos (Multiple)<input type="file" id="chk-photos" accept="image/*" multiple hidden></label>
            <button class="btn-lime-full" id="chk-save">Save Check-In</button>
          </div>

          ${(state.photoCheckIns || []).slice().reverse().slice(0, 4).map(c => `
            <div style="background:var(--surface-2);border-radius:10px;padding:9px 10px;margin-top:8px;">
              <div style="display:flex;justify-content:space-between;font-size:12px;">
                <strong style="color:var(--acc);">${escHtml(c.date)} • ${c.overallPercent}%</strong>
                <span style="color:var(--blue);font-size:11px;">${[c.weightKg ? c.weightKg + 'kg' : '', c.waistCm ? c.waistCm + 'cm' : '', c.photos?.length ? c.photos.length + ' photo(s)' : ''].filter(Boolean).join(' • ')}</span>
              </div>
              ${c.notes ? `<div style="font-size:11px;color:var(--label-dim);margin-top:2px;">${escHtml(c.notes)}</div>` : ''}
              ${c.photos?.length ? `<div style="display:flex;gap:6px;margin-top:6px;overflow-x:auto;">${c.photos.map(src => `<img src="${src}" style="width:44px;height:44px;border-radius:6px;object-fit:cover;">`).join('')}</div>` : ''}
            </div>`).join('')}
        </div>

        <div class="og-card og-pad">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
            <div>
              <strong style="font-size:15px;">Monday Weigh-In &amp; Waist Trend</strong>
              <div style="font-size:11px;color:var(--label-dim);">Target: 64–64.5 kg by Feb 14 • Baseline ~66 kg</div>
            </div>
            <button class="btn-lime-pill" id="aud-toggle-wi" style="padding:5px 10px;font-size:11px;">+ Log</button>
          </div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-bottom:8px;">
            <div style="background:var(--surface-2);border-radius:10px;padding:9px;"><div style="font-size:9px;font-weight:700;color:var(--label-dim);">2-WK AVG WEIGHT</div><strong style="font-size:16px;color:var(--acc);">${gate.twoWkAvgW != null ? gate.twoWkAvgW.toFixed(1) + ' kg' : '—'}</strong></div>
            <div style="background:var(--surface-2);border-radius:10px;padding:9;"><div style="font-size:9px;font-weight:700;color:var(--label-dim);">2-WK AVG WAIST</div><strong style="font-size:16px;color:var(--blue);">${gate.twoWkAvgWaist != null ? gate.twoWkAvgWaist.toFixed(1) + ' cm' : '—'}</strong></div>
          </div>
          <div style="border-radius:10px;padding:10px;border:1px solid ${gateCol};margin-bottom:8px;">
            <strong style="font-size:12px;color:${gateCol};">${escHtml(gate.title)}</strong>
            <div style="font-size:11px;color:var(--label);margin-top:3px;">${escHtml(gate.msg)}</div>
          </div>
          <div id="aud-wi-form" style="display:none;background:var(--surface-2);border-radius:10px;padding:10px;margin-bottom:8px;flex-direction:column;gap:6px;">
            <input type="date" class="og-input" id="wi-date" value="${localDateISO()}">
            <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:6px;">
              <input type="number" step="0.1" class="og-input" id="wi-w" placeholder="Weight kg" value="66.0">
              <input type="number" step="0.1" class="og-input" id="wi-waist" placeholder="Waist cm" value="81.0">
              <input type="number" step="0.1" class="og-input" id="wi-sleep" placeholder="Sleep h" value="7.5">
            </div>
            <button class="btn-lime-full" id="wi-save">Save Weigh-In</button>
          </div>
          ${(state.weighIns || []).slice().reverse().slice(0, 5).map(w => `
            <div style="display:flex;justify-content:space-between;align-items:center;background:var(--surface-2);border-radius:8px;padding:7px 10px;margin-top:4px;font-size:11px;">
              <span>${escHtml(w.date)}: ${w.weightKg != null ? w.weightKg + ' kg' : '—'} • Waist ${w.waistCm != null ? w.waistCm + ' cm' : '—'} • Sleep ${w.sleepHours != null ? w.sleepHours + 'h' : '—'}</span>
              ${w.date !== '2026-12-13' ? `<button class="chip-pill" data-del-wi="${escHtml(w.date)}" style="color:var(--red);padding:2px 7px;">×</button>` : ''}
            </div>`).join('')}
        </div>

        ${(p.muscleHistory || []).length ? `
          <div class="og-card og-pad">
            <strong style="font-size:15px;display:block;margin-bottom:8px;">Muscle Audit Table (Oct 27 → Dec 13)</strong>
            <div style="display:grid;grid-template-columns:1.8fr 0.6fr 0.6fr 0.6fr;font-size:10px;font-weight:700;color:var(--label-dim);padding-bottom:4px;border-bottom:1px solid var(--line);">
              <span>MUSCLE</span><span style="text-align:right;">OCT 27</span><span style="text-align:right;">NOV 15</span><span style="text-align:right;color:var(--acc);">DEC 13</span>
            </div>
            ${p.muscleHistory.map(r => `
              <div style="display:grid;grid-template-columns:1.8fr 0.6fr 0.6fr 0.6fr;font-size:12px;padding:5px 0;border-bottom:1px solid rgba(255,255,255,0.04);">
                <span>${escHtml(r.muscle)}</span>
                <span style="text-align:right;color:var(--label-dim);">${r.oct27 != null ? r.oct27 + '%' : '—'}</span>
                <span style="text-align:right;color:var(--label-dim);">${r.nov15 != null ? r.nov15 + '%' : '—'}</span>
                <strong style="text-align:right;color:var(--acc);">${r.dec13}%</strong>
              </div>`).join('')}
          </div>` : ''}

        <div class="og-card og-pad">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;">
            <strong style="font-size:15px;">Till-Date Muscle Readiness</strong>
            <strong style="color:var(--acc);">Day ${agg.tillDateDay}</strong>
          </div>
          <p style="margin:0 0 12px;font-size:12px;color:var(--label-dim);">${escHtml(p.assessment || '')}</p>
          ${(p.muscles || []).map(m => {
            const rate = m.percent < 45 ? 1.8 : 1.4;
            const nowPct = Math.min(96, Math.round(m.percent + wks * rate));
            const delta = nowPct - m.percent;
            const col = nowPct >= 60 ? 'var(--green)' : (nowPct >= 45 ? 'var(--acc)' : 'var(--orange)');
            return `
              <div style="margin-bottom:10px;">
                <div style="display:flex;justify-content:space-between;font-size:12px;margin-bottom:3px;">
                  <strong>${escHtml(m.muscle)}</strong>
                  <strong style="color:${col};">${nowPct}% (+${delta}% since Dec 13)</strong>
                </div>
                <div class="og-track"><div class="og-fill" style="width:${nowPct}%;background:${col};"></div></div>
                <div style="font-size:11px;color:var(--label-dim);margin-top:3px;">${escHtml(m.note)}</div>
              </div>`;
          }).join('')}
        </div>

        ${p.absSummary ? `
          <div class="og-card og-pad">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;">
              <strong>V6.4 Ab &amp; Waist Priority</strong>
              <span class="chip-pill">${p.absSummary.totalSetsPerWeek} sets/wk</span>
            </div>
            <p style="margin:0 0 8px;font-size:12px;color:var(--label-dim);">${escHtml(p.absSummary.sessionsWithAbsFirst)}</p>
            ${(p.absSummary.structure || []).map(s => `
              <div style="background:var(--surface-2);border-radius:8px;padding:8px 10px;margin-bottom:6px;display:flex;justify-content:space-between;">
                <div><strong style="font-size:12px;color:var(--acc);">${escHtml(s.day)}</strong><div style="font-size:11px;color:var(--label-dim);">${escHtml(s.exercises)}</div></div>
                <strong style="font-size:12px;">${escHtml(s.sets)}</strong>
              </div>`).join('')}
          </div>` : ''}

        ${(p.timeline || []).length ? `
          <div class="og-card og-pad">
            <strong style="font-size:15px;display:block;margin-bottom:8px;">Milestones &amp; Realistic Dates</strong>
            ${p.timeline.map(t => `
              <div style="background:var(--surface-2);border-radius:8px;padding:10px;margin-bottom:6px;">
                <div style="font-size:13px;font-weight:600;">${escHtml(t.goal)}</div>
                <div style="font-size:11px;color:var(--label-dim);">Target: ${escHtml(t.realistic)} (orig ${escHtml(t.original)})</div>
                <div style="font-size:11px;font-weight:700;color:var(--acc);">${escHtml(t.status)}</div>
              </div>`).join('')}
          </div>` : ''}

        ${(DATA.archivedExercises || []).length ? `
          <details class="og-card og-pad">
            <summary style="font-size:13px;font-weight:700;color:var(--orange);cursor:pointer;">V6.4 Change Log &amp; Archived Exercises (${DATA.archivedExercises.length}) ▾</summary>
            <div style="margin-top:8px;display:flex;flex-direction:column;gap:6px;">
              ${DATA.archivedExercises.map(a => `<div style="background:var(--surface-2);border-radius:8px;padding:8px;font-size:11px;"><strong style="color:var(--label);">${escHtml(a.name)} (${escHtml(a.day)})</strong><div style="color:var(--label-dim);">${escHtml(a.reason)}</div></div>`).join('')}
            </div>
          </details>` : ''}
      `;
    }

    root.innerHTML = `
      <div class="seg-control">
        <button class="seg-btn ${ui.statsTab === 'overview' ? 'active' : ''}" data-stab="overview">Overview</button>
        <button class="seg-btn ${ui.statsTab === 'muscles' ? 'active' : ''}" data-stab="muscles">Muscles</button>
        <button class="seg-btn ${ui.statsTab === 'lifts' ? 'active' : ''}" data-stab="lifts">Lifts</button>
        <button class="seg-btn ${ui.statsTab === 'audit' ? 'active' : ''}" data-stab="audit">Audit</button>
      </div>
      ${tabBody}
    `;

    root.querySelectorAll('[data-stab]').forEach(b => { b.onclick = () => { ui.statsTab = b.dataset.stab; renderStatsView(); }; });
    root.querySelectorAll('[data-mmode]').forEach(b => { b.onclick = () => { ui.muscleMode = b.dataset.mmode; renderStatsView(); }; });
    root.querySelectorAll('#interactive-bodymap [data-muscle], [data-pick-m]').forEach(el => {
      el.onclick = () => { ui.selectedMuscle = el.dataset.muscle || el.dataset.pickM; renderStatsView(); };
    });
    root.querySelectorAll('[data-jump-m]').forEach(b => {
      b.onclick = () => { state.selectedDayId = b.dataset.jumpM; ui.focusIndex = 0; saveState(); switchView('view-workout'); };
    });
    root.querySelectorAll('[data-cal-pick]').forEach(el => {
      el.onclick = () => { ui.selectedCalendarDate = el.dataset.calPick; ui.calendarYM = el.dataset.calPick.slice(0, 7); renderStatsView(); };
    });
    root.querySelectorAll('[data-open-date]').forEach(el => {
      el.onclick = () => { state.selectedDate = el.dataset.openDate; state.selectedDayId = el.dataset.openDay; ui.focusIndex = 0; saveState(); switchView('view-workout'); };
    });
    const prevCal = document.getElementById('cal-prev');
    if (prevCal) prevCal.onclick = () => {
      const [y, m] = ui.calendarYM.split('-').map(Number);
      ui.calendarYM = localDateISO(new Date(y, m - 2, 1)).slice(0, 7); renderStatsView();
    };
    const nextCal = document.getElementById('cal-next');
    if (nextCal) nextCal.onclick = () => {
      const [y, m] = ui.calendarYM.split('-').map(Number);
      ui.calendarYM = localDateISO(new Date(y, m, 1)).slice(0, 7); renderStatsView();
    };
    root.querySelectorAll('[data-pick-wk]').forEach(b => {
      b.onclick = () => { state.selectedWeek = Number(b.dataset.pickWk); saveState(); renderStatsView(); };
    });
    const saveWl = document.getElementById('wl-save');
    if (saveWl) saveWl.onclick = () => {
      const wkKey = String(state.selectedWeek || 1);
      const lifts = {};
      root.querySelectorAll('[data-wl-lift]').forEach(inp => {
        const nm = inp.dataset.wlLift, si = Number(inp.dataset.wlS);
        lifts[nm] = lifts[nm] || ['', '', '', ''];
        lifts[nm][si] = inp.value;
      });
      state.weeklyLogs[wkKey] = {
        bodyweight: document.getElementById('wl-bw').value,
        belly: document.getElementById('wl-belly').value,
        sleep: document.getElementById('wl-sleep').value,
        notes: '',
        lifts
      };
      saveState();
      showToast(`Week ${wkKey} log saved!`);
      renderStatsView();
    };

    const tChk = document.getElementById('aud-toggle-chk');
    if (tChk) tChk.onclick = () => {
      const f = document.getElementById('aud-chk-form');
      if (f) f.style.display = f.style.display === 'none' ? 'flex' : 'none';
    };
    const sChk = document.getElementById('chk-save');
    if (sChk) sChk.onclick = async () => {
      const dt = document.getElementById('chk-date').value || localDateISO();
      const pct = parseInt(document.getElementById('chk-pct').value, 10) || agg.tillDatePct;
      const bw = parseFloat(document.getElementById('chk-bw').value);
      const waist = parseFloat(document.getElementById('chk-waist').value);
      const notes = (document.getElementById('chk-notes').value || '').trim();
      const files = Array.from(document.getElementById('chk-photos')?.files || []).slice(0, 5);
      const photos = await Promise.all(files.map(file => new Promise(res => {
        const rd = new FileReader();
        rd.onload = () => res(String(rd.result || ''));
        rd.onerror = () => res('');
        rd.readAsDataURL(file);
      })));
      state.photoCheckIns = state.photoCheckIns || [];
      state.photoCheckIns.push({
        id: 'chk_' + Date.now(), date: dt, overallPercent: pct,
        weightKg: isNaN(bw) ? null : bw, waistCm: isNaN(waist) ? null : waist,
        notes, photos: photos.filter(Boolean)
      });
      saveState();
      showToast('Check-in saved!');
      renderStatsView();
    };
    const tWi = document.getElementById('aud-toggle-wi');
    if (tWi) tWi.onclick = () => {
      const f = document.getElementById('aud-wi-form');
      if (f) f.style.display = f.style.display === 'none' ? 'flex' : 'none';
    };
    const sWi = document.getElementById('wi-save');
    if (sWi) sWi.onclick = () => {
      const dt = document.getElementById('wi-date').value || localDateISO();
      const w = parseFloat(document.getElementById('wi-w').value);
      const waist = parseFloat(document.getElementById('wi-waist').value);
      const sl = parseFloat(document.getElementById('wi-sleep').value);
      state.weighIns = (state.weighIns || []).filter(x => x.date !== dt);
      state.weighIns.push({
        date: dt, weightKg: isNaN(w) ? null : w,
        waistCm: isNaN(waist) ? null : waist, sleepHours: isNaN(sl) ? null : sl
      });
      state.weighIns.sort((a, b) => a.date.localeCompare(b.date));
      saveState();
      showToast('Monday weigh-in saved!');
      renderStatsView();
    };
    root.querySelectorAll('[data-del-wi]').forEach(b => {
      b.onclick = () => {
        state.weighIns = (state.weighIns || []).filter(x => x.date !== b.dataset.delWi);
        saveState();
        renderStatsView();
      };
    });
  }

  function renderHubView() {
    const root = document.getElementById('view-hub');
    const dateStr = state.selectedDate || localDateISO();
    let content = '';

    if (ui.hubSubTab === 'diet') {
      const n = DATA.nutrition || {};
      const p = state.proteinByDate[dateStr] || 0;
      content = `
        <div class="og-card og-pad">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
            <div><span style="font-size:10px;font-weight:700;color:var(--acc);">DAILY TARGET</span><h3 style="margin:2px 0;">${p} / 140g Protein</h3></div>
            <div style="display:flex;gap:6px;">
              <button class="chip-pill" data-hub-p="25">+25g</button>
              <button class="chip-pill" data-hub-p="10">+10g</button>
              <button class="chip-pill" id="hub-p-reset" style="color:var(--red);">Reset</button>
            </div>
          </div>
          <div class="og-track"><div class="og-fill" style="width:${Math.min(100, (p / 140) * 100)}%;background:${p >= 140 ? 'var(--green)' : 'var(--acc)'};"></div></div>
          <p style="margin:10px 0 0;font-size:12px;color:var(--label-dim);">${escHtml(n.bellyFatPhilosophy || '')}</p>
        </div>

        <div class="og-card og-pad">
          <strong style="font-size:15px;display:block;margin-bottom:8px;">Daily Meal Plan (${escHtml(n.mealPlanTotal || '130g+')})</strong>
          ${(n.mealPlan || []).map((m, i) => `
            ${i > 0 ? '<div class="og-divider"></div>' : ''}
            <div style="padding:9px 0;display:flex;justify-content:space-between;gap:10px;">
              <div><strong style="font-size:13px;color:var(--acc);">${escHtml(m.meal)}</strong><div style="font-size:12px;color:var(--label-dim);">${escHtml(m.foods)}</div></div>
              <strong style="font-size:13px;white-space:nowrap;">${escHtml(m.protein)}</strong>
            </div>`).join('')}
        </div>

        <div class="og-card og-pad">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
            <div>
              <strong style="font-size:15px;">Protein Sources (Tap to Add)</strong>
              <div style="font-size:11px;color:var(--label-dim);">Click any food below to add protein directly to today</div>
            </div>
            <button class="chip-pill" id="hub-add-custom-food" style="display:inline-flex;align-items:center;gap:4px;">
              <span class="material-symbols-rounded" style="font-size:14px;">add</span>Custom
            </button>
          </div>
          ${(state.customProteinSources || []).map(cf => `
            <div style="background:var(--surface-2);border:1px solid color-mix(in srgb,var(--acc) 35%,transparent);border-radius:10px;padding:9px 11px;margin-bottom:6px;display:flex;align-items:center;gap:8px;">
              <button data-tap-protein="${cf.grams}" data-tap-food="${escHtml(cf.food)}" style="flex:1;background:none;border:none;color:inherit;text-align:left;cursor:pointer;padding:0;display:flex;justify-content:space-between;align-items:center;">
                <div><strong style="font-size:13px;">${escHtml(cf.food)} (Custom)</strong><div style="font-size:11px;color:var(--label-dim);">${escHtml(cf.serving)}</div></div>
                <span class="chip-pill">+${cf.grams}g</span>
              </button>
              <button class="icon-clean-btn" data-del-food="${escHtml(cf.id)}" style="color:var(--red);width:30px;height:30px;"><span class="material-symbols-rounded" style="font-size:16px;">delete</span></button>
            </div>`).join('')}
          ${(n.proteinSources || []).map(s => {
            const g = parseProteinGrams(s.protein);
            return `
              <button data-tap-protein="${g}" data-tap-food="${escHtml(s.food)}" style="width:100%;background:var(--surface-2);border:1px solid var(--line);border-radius:10px;padding:9px 11px;margin-bottom:6px;display:flex;justify-content:space-between;align-items:center;color:inherit;text-align:left;cursor:pointer;">
                <div><strong style="font-size:13px;">${escHtml(s.food)}</strong><div style="font-size:11px;color:var(--label-dim);">${escHtml(s.serving)} • ${escHtml(s.cost)}</div></div>
                <span class="chip-pill">+${g}g</span>
              </button>`;
          }).join('')}
        </div>

        <div class="og-card og-pad">
          <strong style="font-size:15px;display:block;margin-bottom:8px;">Belly Fat Non-Negotiables</strong>
          ${(n.bellyFatRules || []).map(r => `<p style="margin:5px 0;font-size:12px;"><strong>✓ ${escHtml(r.rule)}</strong> <span style="color:var(--label-dim);">— ${escHtml(r.reason)}</span></p>`).join('')}
        </div>
      `;
    } else if (ui.hubSubTab === 'mobility') {
      const m = DATA.mobility || {};
      const todayKey = dayKeyFromDate(dateStr);
      const spec = (m.daySpecific && m.daySpecific[todayKey]) || null;
      const done = !!state.mobilityByDate[dateStr];
      content = `
        <div class="og-card og-pad" style="border-color:${done ? 'rgba(48,209,88,0.5)' : 'var(--line)'};display:flex;justify-content:space-between;align-items:center;">
          <div>
            <strong style="font-size:15px;">${escHtml(m.title || 'Mobility & Posture Protocol')}</strong>
            <div style="font-size:12px;color:var(--label-dim);">${escHtml(m.duration || '10 min')} • ${escHtml(m.howToUse || '')}</div>
          </div>
          <button class="btn-lime-pill ${done ? 'done' : ''}" id="hub-mob-toggle">${done ? 'Done ✓' : 'Complete'}</button>
        </div>

        <div class="og-card og-pad">
          <strong style="font-size:15px;display:block;margin-bottom:8px;">${escHtml(m.baseBlock?.title || 'Daily Base 5')}</strong>
          ${(m.baseBlock?.exercises || []).map((ex, i) => `
            <div style="background:var(--surface-2);border-radius:10px;padding:10px;margin-bottom:8px;">
              <div style="display:flex;justify-content:space-between;align-items:center;">
                <strong style="font-size:13px;">${i + 1}. ${escHtml(ex.name)}</strong>
                ${ex.youtubeUrl ? `<a href="${escHtml(ex.youtubeUrl)}" target="_blank" rel="noopener" class="chip-pill" style="text-decoration:none;">Demo</a>` : ''}
              </div>
              <div style="font-size:11px;color:var(--acc);margin:2px 0;">${escHtml(ex.reps)}</div>
              <div style="font-size:12px;color:var(--label-dim);">${escHtml(ex.cue)}</div>
            </div>`).join('')}
        </div>

        ${spec ? `
          <div class="og-card og-pad">
            <strong style="font-size:15px;display:block;margin-bottom:8px;">${escHtml(spec.title)}</strong>
            ${(spec.exercises || []).map(ex => `
              <div style="background:var(--surface-2);border-radius:10px;padding:10px;margin-bottom:6px;">
                <div style="display:flex;justify-content:space-between;"><strong>${escHtml(ex.name)}</strong><span style="color:var(--acc);font-size:12px;">${escHtml(ex.reps)}</span></div>
                <div style="font-size:12px;color:var(--label-dim);">${escHtml(ex.cue)}</div>
              </div>`).join('')}
          </div>` : ''}
      `;
    } else {
      content = `
        <div class="og-card og-pad">
          <strong style="font-size:16px;">Master Guide: RIR, Tempo &amp; Rules</strong>
          <p style="margin:4px 0 12px;font-size:12px;color:var(--label-dim);">Everything from the Suraj V6.2 Blueprint in one clean reference.</p>
          ${(DATA.terminology || []).map(t => `
            <div style="background:var(--surface-2);border-radius:10px;padding:10px;margin-bottom:8px;">
              <strong style="font-size:13px;color:var(--acc);">${escHtml(t.term)}</strong>
              <div style="font-size:12px;color:var(--label-dim);margin-top:2px;">${escHtml(t.meaning)}</div>
            </div>`).join('')}
        </div>

        <div class="og-card og-pad">
          <strong style="font-size:15px;display:block;margin-bottom:8px;">6-Month Progression Roadmap</strong>
          ${(DATA.monthlyProgression || []).map(m => `
            <div style="background:var(--surface-2);border-radius:10px;padding:10px;margin-bottom:6px;">
              <strong style="font-size:13px;color:var(--acc);">${escHtml(m.month)} — ${escHtml(m.focus)}</strong>
              <div style="font-size:12px;color:var(--label-dim);margin-top:2px;">${escHtml(m.result)}</div>
            </div>`).join('')}
        </div>
      `;
    }

    root.innerHTML = `
      <div class="seg-control">
        <button class="seg-btn ${ui.hubSubTab === 'guide' ? 'active' : ''}" data-hsub="guide">Guide &amp; RIR</button>
        <button class="seg-btn ${ui.hubSubTab === 'diet' ? 'active' : ''}" data-hsub="diet">Diet 140g</button>
        <button class="seg-btn ${ui.hubSubTab === 'mobility' ? 'active' : ''}" data-hsub="mobility">Mobility</button>
      </div>
      ${content}
    `;

    root.querySelectorAll('[data-hsub]').forEach(b => { b.onclick = () => { ui.hubSubTab = b.dataset.hsub; renderHeader(); renderHubView(); }; });
    root.querySelectorAll('[data-hub-p]').forEach(b => { b.onclick = () => { state.proteinByDate[dateStr] = (state.proteinByDate[dateStr] || 0) + Number(b.dataset.hubP); saveState(); renderHubView(); }; });
    root.querySelectorAll('[data-tap-protein]').forEach(b => {
      b.onclick = () => {
        const g = Number(b.dataset.tapProtein) || 0;
        if (g > 0) {
          state.proteinByDate[dateStr] = (state.proteinByDate[dateStr] || 0) + g;
          saveState();
          showToast(`Added +${g}g (${b.dataset.tapFood})!`);
          renderHubView();
        }
      };
    });
    root.querySelectorAll('[data-del-food]').forEach(b => {
      b.onclick = () => {
        state.customProteinSources = (state.customProteinSources || []).filter(x => x.id !== b.dataset.delFood);
        saveState();
        renderHubView();
      };
    });
    const addCfBtn = document.getElementById('hub-add-custom-food');
    if (addCfBtn) addCfBtn.onclick = openCustomFoodModal;
    const pr = document.getElementById('hub-p-reset');
    if (pr) pr.onclick = () => { state.proteinByDate[dateStr] = 0; saveState(); renderHubView(); };
    const mt = document.getElementById('hub-mob-toggle');
    if (mt) mt.onclick = () => { state.mobilityByDate[dateStr] = !state.mobilityByDate[dateStr]; saveState(); renderHubView(); };
  }

  function renderSettingsView() {
    const root = document.getElementById('view-settings');
    const st = state.settings;
    const sw = (id, checked) => `<button class="og-switch ${checked ? 'on' : ''}" id="${id}" role="switch" aria-checked="${checked}"></button>`;
    const swatches = [
      ['lime', 'Lime', '#a3e635'], ['orange', 'Flame', '#ff9f0a'], ['blue', 'Azure', '#0a84ff'], ['green', 'Emerald', '#30d158'], ['red', 'Crimson', '#ff453a']
    ];

    root.innerHTML = `
      <div style="display:flex;align-items:center;gap:8px;">
        <button class="icon-clean-btn" id="set-back-btn" style="color:var(--acc);"><span class="material-symbols-rounded">arrow_back</span></button>
        <div><strong style="font-size:18px;">Settings</strong><div style="font-size:11px;color:var(--label-dim);">Sounds, reminders, backups &amp; V6.4 controls (plan locked)</div></div>
      </div>

      <p class="section-cap">REST TIMER &amp; SOUNDS</p>
      <div class="og-card">
        <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:var(--acc-soft);color:var(--acc);"><span class="material-symbols-rounded">volume_up</span></span><div><strong>Rest End Sound</strong><div style="font-size:11px;color:var(--label-dim);">Play chime when rest finishes</div></div></span>${sw('st-sound', st.soundEnabled)}</div>
        <div class="og-divider"></div>
        <button class="og-row" id="st-open-sounds">
          <span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(255,69,58,0.16);color:var(--red);"><span class="material-symbols-rounded">music_note</span></span><div><strong>End-of-Rest Tone</strong><div style="font-size:11px;color:var(--label-dim);">Default Suraj Original • ${(state.customSoundsMeta || []).length} custom</div></div></span>
          <span style="display:flex;align-items:center;gap:4px;font-size:12px;color:var(--acc);font-weight:600;">${escHtml(getSoundLabel(st.restSoundId))} <span class="material-symbols-rounded" style="font-size:18px;">chevron_right</span></span>
        </button>
        <div class="og-divider"></div>
        <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(255,159,10,0.16);color:var(--orange);"><span class="material-symbols-rounded">notifications_active</span></span><div><strong>3-4s Warning Countdown</strong><div style="font-size:11px;color:var(--label-dim);">Pre-finish countdown beep</div></div></span>${sw('st-warn', st.warningCountdownEnabled)}</div>
        <div class="og-divider"></div>
        <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(191,90,242,0.16);color:var(--purple);"><span class="material-symbols-rounded">vibration</span></span><div><strong>Vibrate on Rest Complete</strong><div style="font-size:11px;color:var(--label-dim);">Tactile buzz when rest finishes</div></div></span>${sw('st-vib', st.vibrationEnabled)}</div>
        <div class="og-divider"></div>
        <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(10,132,255,0.16);color:var(--blue);"><span class="material-symbols-rounded">timer</span></span><div><strong>Auto-Start Rest Timer</strong><div style="font-size:11px;color:var(--label-dim);">Starts timer automatically when ticking a set</div></div></span>${sw('st-autorest', st.autoStartRest)}</div>
      </div>

      <p class="section-cap">WORKOUT DISPLAY &amp; CONTROLS</p>
      <div class="og-card">
        <div class="og-pad">
          <strong style="font-size:13px;display:block;margin-bottom:8px;">Default Weight Stepper</strong>
          <div class="seg-control">
            ${[1.25, 2.5, 5].map(v => `<button class="seg-btn ${st.defaultWeightStep === v ? 'active' : ''}" data-set-wstep="${v}">${v} kg</button>`).join('')}
          </div>
        </div>
        <div class="og-divider"></div>
        <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(10,132,255,0.16);color:var(--blue);"><span class="material-symbols-rounded">view_list</span></span><div><strong>Start in Full List View</strong><div style="font-size:11px;color:var(--label-dim);">Off = openGym Focus View</div></div></span>${sw('st-listview', st.defaultListView)}</div>
        <div class="og-divider"></div>
        <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(48,209,88,0.16);color:var(--green);"><span class="material-symbols-rounded">skip_next</span></span><div><strong>Auto-Advance Next Exercise</strong><div style="font-size:11px;color:var(--label-dim);">Moves to next exercise when final set completes</div></div></span>${sw('st-autoadv', st.autoAdvanceExercise)}</div>
        <div class="og-divider"></div>
        <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(191,90,242,0.16);color:var(--purple);"><span class="material-symbols-rounded">check</span></span><div><strong>Show Form Cues Expanded</strong><div style="font-size:11px;color:var(--label-dim);">Expands Do This / Never Do automatically</div></div></span>${sw('st-cues', st.expandCuesDefault)}</div>
      </div>

      <p class="section-cap">APPEARANCE &amp; CHRISTMAS THEME</p>
      <div class="og-card">
        <div class="og-pad">
          <strong style="font-size:13px;display:block;margin-bottom:10px;">Accent Color</strong>
          <div style="display:grid;grid-template-columns:repeat(5,1fr);gap:8px;text-align:center;">
            ${swatches.map(([id, nm, hex]) => `
              <button data-set-acc="${id}" style="background:none;border:none;color:var(--label);cursor:pointer;">
                <span style="width:28px;height:28px;border-radius:99px;background:${hex};display:inline-grid;place-items:center;border:${st.accentChoice === id ? '2px solid #fff' : 'none'};">${st.accentChoice === id ? '✓' : ''}</span>
                <div style="font-size:10px;margin-top:3px;color:var(--label-dim);">${nm}</div>
              </button>`).join('')}
          </div>
        </div>
        <div class="og-divider"></div>
        <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(48,209,88,0.16);color:var(--green);"><span class="material-symbols-rounded">park</span></span><div><strong>Christmas Home Theme</strong><div style="font-size:11px;color:var(--label-dim);">Festive December card &amp; frost trim</div></div></span>${sw('st-xmas', st.christmasTheme)}</div>
        <div class="og-divider"></div>
        <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(147,197,253,0.16);color:#93c5fd;"><span class="material-symbols-rounded">ac_unit</span></span><div><strong>Home Snowfall Animation</strong><div style="font-size:11px;color:var(--label-dim);">Lag-free 60fps snow particles on Home</div></div></span>${sw('st-snow', st.snowAnimation)}</div>
      </div>

      <p class="section-cap">DELOAD PROTOCOL (-40% EVERY 6TH WEEK)</p>
      <div class="og-card">
        <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(48,209,88,0.16);color:var(--green);"><span class="material-symbols-rounded">battery_charging_full</span></span><div><strong>${getDeloadState().isScheduled ? 'Scheduled Deload Active (-40%)' : 'Force / Preview Deload Week (-40%)'}</strong><div style="font-size:11px;color:var(--label-dim);">Next auto deload: ${getDeloadState().nextDeloadRangeLabel} (${getDeloadState().daysUntilNextDeload}d away)</div></div></span>${sw('st-deload', getDeloadState().isDeloadActive)}</div>
      </div>

      ${(() => {
        const shiftedPre = shiftTimeMinusMinutes(st.notifGymTime || '06:15', 35);
        const todayQueue = buildDailyNotificationsForDate(localDateISO());
        const permState = (typeof Notification !== 'undefined') ? Notification.permission : 'unsupported';
        return `
          <p class="section-cap">DAILY REMINDERS (MAX 6/DAY • WEB + IN-APP FALLBACK)</p>
          <div class="og-card">
            <div class="og-row"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:var(--acc-soft);color:var(--acc);"><span class="material-symbols-rounded">notifications_active</span></span><div><strong>Enable Daily Schedule Alerts</strong><div style="font-size:11px;color:var(--label-dim);">Quiet hours ${escHtml(st.notifQuietStart || '22:30')}–${escHtml(st.notifQuietEnd || '05:00')} • Morning shifts −35m (${shiftedPre})</div></div></span>${sw('st-notif-all', st.notifEnabled)}</div>
            ${st.notifEnabled ? `
              <div class="og-divider"></div>
              <div class="og-row"><span><strong>Usual Gym Time</strong><div style="font-size:11px;color:var(--label-dim);">Morning/Pre-workout fires at ${shiftedPre}</div></span><input type="time" id="st-gym-time" class="og-input" style="width:110px;" value="${escHtml(st.notifGymTime || '06:15')}"></div>
              <div class="og-divider"></div>
              <div class="og-row"><span><strong>Quiet Hours</strong><div style="font-size:11px;color:var(--label-dim);">No notifications in window</div></span><div style="display:flex;gap:4px;"><input type="time" id="st-qstart" class="og-input" style="width:94px;" value="${escHtml(st.notifQuietStart || '22:30')}"><input type="time" id="st-qend" class="og-input" style="width:94px;" value="${escHtml(st.notifQuietEnd || '05:00')}"></div></div>
              <div class="og-divider"></div>
              <div class="og-row"><span>Morning / Pre-Workout (${shiftedPre})</span>${sw('st-n-pre', st.notifPreWorkoutEnabled)}</div>
              <div class="og-divider"></div>
              <div class="og-row"><span>Post-Workout (${escHtml(st.notifPostWorkoutTime || '07:45')})</span>${sw('st-n-post', st.notifPostWorkoutEnabled)}</div>
              <div class="og-divider"></div>
              <div class="og-row"><span>Lunch (${escHtml(st.notifLunchTime || '13:00')})</span>${sw('st-n-lunch', st.notifLunchEnabled)}</div>
              <div class="og-divider"></div>
              <div class="og-row"><span>Dinner (${escHtml(st.notifDinnerTime || '19:45')})</span>${sw('st-n-dinner', st.notifDinnerEnabled)}</div>
              <div class="og-divider"></div>
              <div class="og-row"><span>Night Walk (${escHtml(st.notifWalkTime || '20:30')})</span>${sw('st-n-walk', st.notifWalkEnabled)}</div>
              <div class="og-divider"></div>
              <div class="og-row"><span>Wind Down (${escHtml(st.notifSleepTime || '21:50')})</span>${sw('st-n-sleep', st.notifSleepEnabled)}</div>
              <div class="og-divider"></div>
              <div class="og-pad" style="display:flex;flex-direction:column;gap:8px;">
                <div style="display:flex;gap:8px;">
                  <button class="btn-lime-pill" id="st-notif-perm" style="flex:1;justify-content:center;">${permState === 'granted' ? 'Browser Alerts Active ✓' : 'Allow Web Notifications'}</button>
                  <button class="chip-pill" id="st-notif-test">Test Queue (${todayQueue.length}/6)</button>
                </div>
                <div style="font-size:11px;color:var(--label-dim);line-height:1.4;">
                  ${todayQueue.map(q => `<div><strong>${q.time}</strong> • ${escHtml(q.body)}</div>`).join('')}
                </div>
              </div>` : ''}
          </div>`;
      })()}

      <p class="section-cap">ANDROID NATIVE APP (BROWSER ONLY)</p>
      <div class="og-card">
        <a href="https://suraj-routine-apk-6792eecb.s3.ap-south-1.amazonaws.com/apk/SurajRoutine-latest.apk" download="SurajRoutine-latest.apk" class="og-row" style="text-decoration:none;"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:var(--acc-soft);color:var(--acc);"><span class="material-symbols-rounded">android</span></span><div><strong>Download Latest Release APK (v6.4.104+)</strong><div style="font-size:11px;color:var(--label-dim);">Signed release build with AWS Cloud Sync &amp; auto-updater</div></div></span><span style="color:var(--acc);font-weight:700;font-size:12px;">Download</span></a>
        <div class="og-divider"></div>
        <a href="https://suraj-routine-apk-6792eecb.s3.ap-south-1.amazonaws.com/apk/SurajRoutine-v6.4-bridge-debug.apk" download="SurajRoutine-v6.4-bridge-debug.apk" class="og-row" style="text-decoration:none;"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(255,159,10,0.16);color:#ff9f0a;"><span class="material-symbols-rounded">cloud_upload</span></span><div><strong>Bridge Update (Existing Debug Install)</strong><div style="font-size:11px;color:var(--label-dim);">Install over old app first to back up existing data to AWS before switching to Release APK</div></div></span><span style="color:#ff9f0a;font-weight:700;font-size:12px;">Bridge</span></a>
      </div>

      ${(() => {
        const cs = window.SurajCloudSync ? window.SurajCloudSync.getStatus() : { initialized: false, signedIn: false, conflicts: [], updateInfo: {} };
        const lastSyncTxt = cs.lastSyncedAt ? `Synced ${new Date(cs.lastSyncedAt).toLocaleString('en-US', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })}` : 'Not synced yet';
        const counts = window.SurajSyncCore ? window.SurajSyncCore.computeDigest(window.SurajSyncCore.exportStateToSyncRecords(state, cs.deviceId || 'pwa')).countsByType : {};
        const upd = cs.updateInfo || {};
        return `
          <p class="section-cap">CLOUD SYNC &amp; BACKUP (AWS)</p>
          <div class="og-card">
            ${cs.expired ? `<div class="og-pad" style="background:rgba(255,159,10,0.12);color:#ff9f0a;font-size:12px;font-weight:600;">Sign in again to resume cloud backup. Your local data is safe.</div>` : ''}
            ${cs.signedIn ? `
              <div class="og-pad" style="display:flex;flex-direction:column;gap:8px;">
                <div style="display:flex;justify-content:space-between;align-items:center;">
                  <div><strong>${escHtml(cs.username || 'Signed in')}</strong><div style="font-size:11px;color:var(--label-dim);">${cs.syncing ? 'Syncing…' : lastSyncTxt} • ${cs.pendingCount || 0} pending</div></div>
                  <button class="chip-pill" id="st-aws-signout">Sign out</button>
                </div>
                ${cs.lastError ? `<div style="font-size:11px;color:#ff9f0a;">${escHtml(cs.lastError)}</div>` : ''}
                ${cs.lastIntegrityMsg ? `<div style="font-size:11px;color:var(--green);">${escHtml(cs.lastIntegrityMsg)}</div>` : ''}
                <div style="display:flex;gap:8px;flex-wrap:wrap;">
                  <button id="st-aws-sync-now" class="btn-lime-pill" style="flex:1;justify-content:center;" ${cs.syncing ? 'disabled' : ''}>Sync now</button>
                  <button id="st-aws-restore" class="btn-modal-step" style="height:36px;">Restore from cloud</button>
                </div>
                ${!cs.migrated ? `
                  <div style="border:1px solid var(--line);border-radius:12px;padding:10px;background:rgba(163,230,53,0.06);">
                    <div style="font-size:12px;font-weight:700;">Upload your existing data to the cloud</div>
                    <div style="font-size:11px;color:var(--label-dim);margin:3px 0 8px;">${counts.session || 0} sessions • ${counts.set || 0} sets • ${counts.weight || 0} weights • ${counts.photoMeta || 0} photos. Auto-downloads a local backup first.</div>
                    <button id="st-aws-migrate" class="btn-lime-pill" style="width:100%;justify-content:center;">Upload &amp; Verify Existing Data</button>
                  </div>` : `<div style="font-size:11px;color:var(--green);font-weight:600;">✓ Verified: existing data is in the cloud</div>`}
              </div>
              <div class="og-divider"></div>
              <div class="og-row"><span><strong>Wi-Fi Only</strong><div style="font-size:11px;color:var(--label-dim);">Skip cloud sync on metered connections</div></span>${sw('st-aws-wifi', cs.wifiOnly)}</div>
              <div class="og-divider"></div>
              <div class="og-row"><span><strong>Pause Sync</strong><div style="font-size:11px;color:var(--label-dim);">Keep logging offline without uploading</div></span>${sw('st-aws-pause', cs.paused)}</div>
              ${cs.conflicts && cs.conflicts.length ? `
                <div class="og-divider"></div>
                <details class="og-pad"><summary style="font-size:12px;font-weight:600;cursor:pointer;">Diagnostics: conflicts.log (${cs.conflicts.length})</summary>
                  <div style="font-size:10px;color:var(--label-dim);margin-top:6px;max-height:140px;overflow:auto;">
                    ${cs.conflicts.slice(0, 20).map(c => `<div>${escHtml(c.at)} • ${escHtml(c.type)} • winner=${escHtml(c.winner)} (${escHtml(c.reason)})</div>`).join('')}
                  </div>
                </details>` : ''}
            ` : `
              <div class="og-pad" style="display:flex;flex-direction:column;gap:8px;">
                <div style="font-size:12px;color:var(--label-dim);">Private single-user backup (offline-first — signing in is optional). Forgot password = reset from AWS CLI.</div>
                <input type="text" id="st-aws-user" class="og-input" placeholder="Username" autocomplete="username">
                <input type="password" id="st-aws-pass" class="og-input" placeholder="Password" autocomplete="current-password">
                <input type="text" id="st-aws-totp" class="og-input" placeholder="TOTP code (only if MFA enabled)" style="display:none;" inputmode="numeric">
                <button id="st-aws-signin" class="btn-lime-pill" style="width:100%;justify-content:center;">Sign in to Cloud Sync</button>
              </div>
            `}
          </div>

          <p class="section-cap">ABOUT &amp; UPDATES</p>
          <div class="og-card">
            <div class="og-row">
              <span><strong>Suraj Routine PWA</strong><div style="font-size:11px;color:var(--label-dim);">v${escHtml(upd.currentVersion || '6.4')}${upd.updateReady ? ` • New version v${escHtml(upd.latestVersion)} ready!` : ' • Up to date'}</div></span>
              <button class="chip-pill" id="st-check-update">${upd.updateReady ? 'Reload now' : 'Check for updates'}</button>
            </div>
          </div>`;
      })()}

      <p class="section-cap">ADVANCED — EMERGENCY LOCAL BACKUP</p>
      <div class="og-card">
        <button class="og-row" id="st-export"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(10,132,255,0.16);color:var(--blue);"><span class="material-symbols-rounded">upload</span></span><div><strong>Export a file (.json)</strong><div style="font-size:11px;color:var(--label-dim);">Offline fallback backup of sets, weights, history &amp; settings</div></div></span><span style="color:var(--acc);font-weight:700;font-size:12px;">Export</span></button>
        <div class="og-divider"></div>
        <label class="og-row" style="cursor:pointer;"><span style="display:flex;align-items:center;gap:10px;"><span class="setting-icon-tile" style="background:rgba(48,209,88,0.16);color:var(--green);"><span class="material-symbols-rounded">download</span></span><div><strong>Restore from file (.json)</strong><div style="font-size:11px;color:var(--label-dim);">Import previously saved JSON backup</div></div></span><span style="color:var(--acc);font-weight:700;font-size:12px;">Import</span><input type="file" id="st-import-file" accept=".json,application/json" hidden></label>
      </div>
    `;

    document.getElementById('set-back-btn').onclick = () => switchView(ui.lastRootView || 'view-home');
    document.getElementById('st-open-sounds').onclick = openSoundPickerModal;
    const bindToggle = (id, key, extra) => {
      const el = document.getElementById(id);
      if (el) el.onclick = () => {
        state.settings[key] = !state.settings[key];
        saveState();
        if (extra) extra(state.settings[key]);
        renderSettingsView();
        renderTimerUI();
      };
    };
    bindToggle('st-sound', 'soundEnabled');
    bindToggle('st-warn', 'warningCountdownEnabled');
    bindToggle('st-vib', 'vibrationEnabled');
    bindToggle('st-autorest', 'autoStartRest');
    bindToggle('st-listview', 'defaultListView', v => { ui.showAllExercises = v; });
    bindToggle('st-autoadv', 'autoAdvanceExercise');
    bindToggle('st-cues', 'expandCuesDefault');
    bindToggle('st-xmas', 'christmasTheme', updateSnowLoopState);
    bindToggle('st-snow', 'snowAnimation', updateSnowLoopState);
    bindToggle('st-deload', 'forceDeloadMode');
    bindToggle('st-cloud-auto', 'cloudAutoSync');
    bindToggle('st-notif-all', 'notifEnabled');
    bindToggle('st-n-pre', 'notifPreWorkoutEnabled');
    bindToggle('st-n-post', 'notifPostWorkoutEnabled');
    bindToggle('st-n-lunch', 'notifLunchEnabled');
    bindToggle('st-n-dinner', 'notifDinnerEnabled');
    bindToggle('st-n-walk', 'notifWalkEnabled');
    bindToggle('st-n-sleep', 'notifSleepEnabled');

    const gtInp = document.getElementById('st-gym-time');
    if (gtInp) gtInp.onchange = () => { state.settings.notifGymTime = gtInp.value || '06:15'; saveState(); renderSettingsView(); };
    const qsInp = document.getElementById('st-qstart');
    if (qsInp) qsInp.onchange = () => { state.settings.notifQuietStart = qsInp.value || '22:30'; saveState(); renderSettingsView(); };
    const qeInp = document.getElementById('st-qend');
    if (qeInp) qeInp.onchange = () => { state.settings.notifQuietEnd = qeInp.value || '05:00'; saveState(); renderSettingsView(); };
    const nPerm = document.getElementById('st-notif-perm');
    if (nPerm) nPerm.onclick = async () => {
      if (typeof Notification === 'undefined') { showToast('Browser notifications unsupported; using in-app alerts.'); return; }
      const p = await Notification.requestPermission();
      showToast(p === 'granted' ? 'Browser notifications enabled!' : 'Permission denied; using in-app reminder banner.');
      renderSettingsView();
    };
    const nTest = document.getElementById('st-notif-test');
    if (nTest) nTest.onclick = () => {
      const q = buildDailyNotificationsForDate(localDateISO());
      if (q.length) dispatchWebNotification(q[0].title, q[0].body);
      else showToast('No active notifications (check quiet hours).');
    };

    const awsSignInBtn = document.getElementById('st-aws-signin');
    if (awsSignInBtn && window.SurajCloudSync) {
      awsSignInBtn.onclick = async () => {
        const u = document.getElementById('st-aws-user')?.value.trim();
        const p = document.getElementById('st-aws-pass')?.value;
        const totpEl = document.getElementById('st-aws-totp');
        try {
          if (totpEl && totpEl.style.display !== 'none' && totpEl.value.trim()) {
            const r = await window.SurajCloudSync.confirmTotp(totpEl.value.trim());
            showToast(r.ok ? 'Signed in to Cloud Sync!' : 'Invalid TOTP code.');
          } else {
            if (!u || !p) { showToast('Enter username and password.'); return; }
            const r = await window.SurajCloudSync.signIn(u, p);
            if (r.needsTotp && totpEl) {
              totpEl.style.display = 'block';
              showToast('Enter your 6-digit authenticator code.');
              return;
            }
            showToast(r.ok ? 'Signed in to Cloud Sync!' : 'Sign-in needs an additional step.');
          }
          renderSettingsView();
        } catch (err) {
          showToast(String(err?.message || 'Sign-in failed. Check credentials.'));
        }
      };
    }
    const awsSignOutBtn = document.getElementById('st-aws-signout');
    if (awsSignOutBtn && window.SurajCloudSync) {
      awsSignOutBtn.onclick = async () => {
        await window.SurajCloudSync.signOut();
        showToast('Signed out. Local data is untouched.');
        renderSettingsView();
      };
    }
    const awsSyncBtn = document.getElementById('st-aws-sync-now');
    if (awsSyncBtn && window.SurajCloudSync) {
      awsSyncBtn.onclick = async () => {
        const r = await window.SurajCloudSync.syncNow(() => state, (next) => {
          state = Object.assign({}, defaultState, next);
          state.settings = Object.assign({}, defaultSettings, (next && next.settings) || {});
          saveState(false); renderHeader();
        });
        showToast(r?.ok ? `Synced (${r.pushed || 0} up, ${r.pulled || 0} down)!` : (r?.error || 'Sync paused.'));
        renderSettingsView();
      };
    }
    const awsRestoreBtn = document.getElementById('st-aws-restore');
    if (awsRestoreBtn && window.SurajCloudSync) {
      awsRestoreBtn.onclick = async () => {
        try {
          const r = await window.SurajCloudSync.restoreFromCloud(() => state, (next) => {
            state = Object.assign({}, defaultState, next);
            state.settings = Object.assign({}, defaultSettings, (next && next.settings) || {});
            applyAccentTheme(); saveState(false); renderHeader();
          }, (msg) => showToast(msg));
          showToast(`Restored ${r.restoredCount} records from cloud!`);
          renderSettingsView();
        } catch (e) { showToast('Restore failed: ' + (e?.message || 'offline')); }
      };
    }
    const awsMigrateBtn = document.getElementById('st-aws-migrate');
    if (awsMigrateBtn && window.SurajCloudSync) {
      awsMigrateBtn.onclick = async () => {
        try {
          const r = await window.SurajCloudSync.migrateAndVerify(
            () => state,
            () => document.getElementById('st-export')?.click(),
            (msg) => showToast(msg)
          );
          showToast(r.verified ? 'Verified: everything is in the cloud!' : `Check differences: ${r.diffs.join(', ')}`);
          renderSettingsView();
        } catch (e) { showToast('Migration paused: ' + (e?.message || 'offline')); }
      };
    }
    const awsWifi = document.getElementById('st-aws-wifi');
    if (awsWifi && window.SurajCloudSync) {
      awsWifi.onclick = () => { window.SurajCloudSync.setWifiOnly(!window.SurajCloudSync.getStatus().wifiOnly); renderSettingsView(); };
    }
    const awsPause = document.getElementById('st-aws-pause');
    if (awsPause && window.SurajCloudSync) {
      awsPause.onclick = () => { window.SurajCloudSync.setPaused(!window.SurajCloudSync.getStatus().paused); renderSettingsView(); };
    }
    const checkUpdBtn = document.getElementById('st-check-update');
    if (checkUpdBtn && window.SurajCloudSync) {
      checkUpdBtn.onclick = async () => {
        if (window.__surajIsWorkoutActive?.()) {
          showToast('Finish your active workout before reloading.');
          return;
        }
        const info = await window.SurajCloudSync.checkForPwaUpdate(true, () => Boolean(window.__surajIsWorkoutActive?.()));
        showToast(info?.updateReady ? `Update v${info.latestVersion} ready!` : 'You are on the latest version.');
        renderSettingsView();
      };
    }

    root.querySelectorAll('[data-set-wstep]').forEach(b => {
      b.onclick = () => { state.settings.defaultWeightStep = Number(b.dataset.setWstep); saveState(); renderSettingsView(); };
    });
    root.querySelectorAll('[data-set-acc]').forEach(b => {
      b.onclick = () => { state.settings.accentChoice = b.dataset.setAcc; applyAccentTheme(); saveState(); renderSettingsView(); };
    });

    document.getElementById('st-export').onclick = () => {
      const blob = new Blob([JSON.stringify({ app: 'SurajRoutineV63', exportedAt: localDateISO(), state }, null, 2)], { type: 'application/json' });
      const a = document.createElement('a');
      a.href = URL.createObjectURL(blob);
      a.download = `suraj-v63-backup-${localDateISO()}.json`;
      a.click();
      showToast('Backup JSON downloaded!');
    };
    document.getElementById('st-import-file').onchange = (e) => {
      const f = e.target.files[0];
      if (!f) return;
      const reader = new FileReader();
      reader.onload = () => {
        try {
          const obj = JSON.parse(reader.result);
          if (obj && obj.state) {
            state = Object.assign({}, defaultState, obj.state);
            state.settings = Object.assign({}, defaultSettings, (obj.state && obj.state.settings) || {});
            applyAccentTheme();
            saveState();
            showToast('Backup restored!');
            renderSettingsView();
          }
        } catch { showToast('Invalid backup JSON file.'); }
      };
      reader.readAsText(f);
    };
  }

  // -------------------------------------------------------------
  // MODALS: WARMUP, WEIGHT STEP, SOUND PICKER (Built-ins + Custom Upload)
  // -------------------------------------------------------------
  function openWarmupModal(initialKey = 'push') {
    const modal = document.getElementById('warmup-modal');
    if (!modal) return;
    modal.style.display = 'flex';
    const renderKey = (k) => {
      modal.querySelectorAll('[data-warmup]').forEach(b => b.classList.toggle('active', b.dataset.warmup === k));
      const r = DATA.warmup && DATA.warmup[k];
      document.getElementById('warmup-modal-title').textContent = r ? r.title : 'Dynamic Warm-Up';
      document.getElementById('warmup-modal-steps').innerHTML = (r?.steps || []).map((s, idx) => `
        <a href="${escHtml(s.youtubeUrl || '#')}" target="_blank" rel="noopener" style="text-decoration:none;color:inherit;background:var(--surface-2);border-radius:12px;padding:10px 12px;display:flex;align-items:center;gap:10px;">
          <span style="width:22px;height:22px;border-radius:99px;background:var(--acc-soft);color:var(--acc);display:grid;place-items:center;font-size:11px;font-weight:700;flex-shrink:0;">${idx + 1}</span>
          <span style="font-size:12px;flex:1;">${escHtml(s.text)}</span>
          ${s.youtubeUrl ? '<span class="material-symbols-rounded" style="font-size:16px;color:var(--acc);">open_in_new</span>' : ''}
        </a>`).join('');
    };
    modal.querySelectorAll('[data-warmup]').forEach(b => { b.onclick = () => renderKey(b.dataset.warmup); });
    renderKey(initialKey);
  }

  function openWeightStepModal() {
    const modal = document.getElementById('weight-step-modal');
    modal.style.display = 'flex';
    const syncStep = () => {
      modal.querySelectorAll('[data-step]').forEach(b => b.classList.toggle('active', Number(b.dataset.step) === Number(state.settings.defaultWeightStep)));
    };
    syncStep();
    modal.querySelectorAll('[data-step]').forEach(b => {
      b.onclick = () => { state.settings.defaultWeightStep = Number(b.dataset.step); saveState(); syncStep(); renderWorkoutView(); };
    });
    const bumpAll = (delta) => {
      const dateStr = state.selectedDate || localDateISO();
      const dayKey = state.selectedDayId || dayKeyFromDate(dateStr);
      const dayObj = (DATA.days || []).find(d => d.id === dayKey);
      if (!dayObj) return;
      state.customSetsByDate[dateStr] = state.customSetsByDate[dateStr] || {};
      dayObj.exercises.forEach(ex => ex.workingSets.forEach(ws => {
        const k = `${dayKey}_${ex.id}_${ws.set}`;
        const cur = state.customSetsByDate[dateStr][k] || {};
        const nxt = Math.max(0, Math.round((parseW(cur.weight || effectiveDefaultWeight(dateStr, ws.defaultWeight)) + delta) * 100) / 100);
        state.customSetsByDate[dateStr][k] = { ...cur, weight: String(nxt), reps: cur.reps || '' };
      }));
      saveState();
      modal.style.display = 'none';
      showToast(`Adjusted all sets by ${delta > 0 ? '+' : ''}${delta} kg`);
      renderWorkoutView();
    };
    modal.querySelectorAll('[data-bump]').forEach(b => { b.onclick = () => bumpAll(Number(b.dataset.bump)); });
    document.getElementById('btn-apply-custom-bump').onclick = () => {
      const val = parseFloat(document.getElementById('custom-bump-input').value);
      if (!isNaN(val)) bumpAll(val);
    };
  }

  function openSoundPickerModal() {
    const modal = document.getElementById('sound-picker-modal');
    modal.style.display = 'flex';
    const renderList = () => {
      const curId = state.settings.restSoundId;
      const custom = state.customSoundsMeta || [];
      document.getElementById('sound-picker-list').innerHTML = `
        <div class="og-card" style="background:var(--surface-2);">
          ${BUILTIN_SOUNDS.map((s, i) => `
            ${i > 0 ? '<div class="og-divider"></div>' : ''}
            <button class="og-row" data-pick-snd="${s.id}">
              <span class="material-symbols-rounded" style="font-size:18px;color:${curId === s.id ? 'var(--acc)' : 'var(--label-dim)'};">${curId === s.id ? 'volume_up' : 'play_arrow'}</span>
              <div style="flex:1;"><strong style="color:${curId === s.id ? 'var(--acc)' : 'var(--label)'};">${s.title}</strong><div style="font-size:11px;color:var(--label-dim);">${s.sub}</div></div>
              ${curId === s.id ? '<span class="material-symbols-rounded" style="font-size:18px;color:var(--acc);">check</span>' : ''}
            </button>`).join('')}
        </div>
        <p class="section-cap" style="margin-top:8px;">YOUR OWN SOUNDS</p>
        <div class="og-card" style="background:var(--surface-2);">
          ${custom.map(c => `
            <div class="og-row" style="padding-right:8px;">
              <button style="display:flex;align-items:center;gap:10px;background:none;border:none;color:inherit;flex:1;text-align:left;cursor:pointer;" data-pick-snd="${c.id}">
                <span class="material-symbols-rounded" style="font-size:18px;color:${curId === c.id ? 'var(--acc)' : 'var(--label-dim)'};">music_note</span>
                <strong style="color:${curId === c.id ? 'var(--acc)' : 'var(--label)'};">${escHtml(c.name)}</strong>
              </button>
              <button class="icon-clean-btn" data-del-snd="${c.id}" style="color:var(--red);"><span class="material-symbols-rounded" style="font-size:17px;">delete</span></button>
            </div>
            <div class="og-divider"></div>`).join('')}
          <button class="og-row" id="btn-add-custom-sound" style="color:var(--acc);font-weight:700;">
            <span style="display:flex;align-items:center;gap:8px;"><span class="material-symbols-rounded">add</span>Add a custom sound (MP3, WAV, M4A, OGG)</span>
          </button>
        </div>`;

      const listEl = document.getElementById('sound-picker-list');
      listEl.querySelectorAll('[data-pick-snd]').forEach(b => {
        b.onclick = () => {
          state.settings.restSoundId = b.dataset.pickSnd;
          saveState();
          playEndRestSound(b.dataset.pickSnd, b.dataset.pickSnd === 'suraj_default');
          renderList();
          if (ui.activeView === 'view-settings') renderSettingsView();
        };
      });
      listEl.querySelectorAll('[data-del-snd]').forEach(b => {
        b.onclick = async () => {
          const id = b.dataset.delSnd;
          await deleteCustomAudioBlob(id);
          state.customSoundsMeta = (state.customSoundsMeta || []).filter(x => x.id !== id);
          if (state.settings.restSoundId === id) state.settings.restSoundId = 'suraj_default';
          saveState();
          renderList();
          if (ui.activeView === 'view-settings') renderSettingsView();
        };
      });
      document.getElementById('btn-add-custom-sound').onclick = () => document.getElementById('custom-sound-file-input').click();
    };
    renderList();

    document.getElementById('custom-sound-file-input').onchange = async (e) => {
      const file = e.target.files[0];
      e.target.value = '';
      if (!file) return;
      if (file.size > 8 * 1024 * 1024) { showToast('Max sound file size is 8 MB.'); return; }
      const id = 'u_' + Date.now();
      const name = file.name.replace(/\.[^.]+$/, '').slice(0, 32) || 'Custom Tone';
      await saveCustomAudioBlob(id, name, file);
      state.customSoundsMeta = [...(state.customSoundsMeta || []), { id, name }];
      state.settings.restSoundId = id;
      saveState();
      playEndRestSound(id, false);
      showToast(`Added & selected: ${name}`);
      renderList();
      if (ui.activeView === 'view-settings') renderSettingsView();
    };
  }

  function buildExerciseTempoPhases(ex) {
    const raw = (ex.tempo || '').trim();
    const n = (ex.name || '').toLowerCase();
    const secW = v => v === 1 ? '1 second' : `${v} seconds`;

    if (/^hold$/i.test(raw) || n.includes('plank')) {
      return [
        { sec: 'Hold', col: 'var(--green)', title: 'Isometric Tension Hold', detail: 'Lock ribs down, tuck pelvis slightly, squeeze glutes & brace hard for the full duration without sagging your lower back.' },
        { sec: 'Breath', col: 'var(--blue)', title: 'Steady Nasal Breathing', detail: 'Maintain tight core tension while taking shallow controlled breaths.' }
      ];
    }

    const m = raw.match(/(\d)\s*-\s*(\d)\s*-\s*(\d)\s*-\s*(\d)/);
    if (!m) {
      return [{ sec: 'Slow', col: 'var(--orange)', title: 'Controlled Tempo', detail: `Perform "${raw}" cleanly on ${ex.name} with controlled stretch and strong contraction squeeze.` }];
    }

    const [, d1, d2, d3, d4] = m.map(Number);
    const rl = raw.toLowerCase();
    const startsConcentric = rl.includes('raise fast') || rl.includes('hold at top') || rl.includes('pause top') || rl.includes('slow return') || (n.includes('lateral raise') && d1 <= 1 && d3 >= 2) || (n.includes('calf') && d1 <= 1);

    if (startsConcentric) {
      return [
        { sec: `${d1}s`, col: 'var(--green)', title: '1. Lift / Drive Up (Concentric)', detail: `Lift smoothly for ${secW(d1)} to reach full peak contraction without swinging.` },
        { sec: `${d2}s`, col: 'var(--orange)', title: '2. Peak Contraction Hold', detail: d2 > 0 ? `Hold & squeeze hard for ${secW(d2)} at the top position.` : 'Reach peak cleanly and smoothly start lowering.' },
        { sec: `${d3}s`, col: 'var(--blue)', title: '3. Slow Lower / Return (Eccentric)', detail: `Take a full ${secW(d3)} fighting gravity back down on ${ex.name} for maximum stretch tension.` },
        { sec: `${d4}s`, col: 'var(--purple)', title: '4. Bottom Stretch Pause', detail: d4 > 0 ? `Pause ${secW(d4)} in the full stretch at bottom before next rep.` : 'Start the next rep right before momentum dies.' }
      ];
    }

    let ecc = `Lower smoothly under full control for ${secW(d1)}, deeply stretching the muscle.`;
    let bot = d2 > 0 ? `Pause motionless for ${secW(d2)} at the bottom stretch (zero bounce).` : 'Touch full depth cleanly without bouncing.';
    let con = `Drive/pull powerfully for ${secW(d3)} without jerking.`;
    let top = d4 > 0 ? `Squeeze target muscle hard for ${secW(d4)} at top contraction.` : 'Reverse smoothly right back into slow lowering.';

    if (n.includes('squat') || n.includes('leg press')) {
      ecc = `Lower slowly for ${secW(d1)} sitting between your hips with knees tracking toes.`;
      bot = d2 > 0 ? `Hold ${secW(d2)} in the bottom hole with tight core brace.` : 'Hit full depth cleanly and drive straight up.';
      con = `Push evenly through mid-foot & heels for ${secW(d3)}.`;
    } else if (n.includes('romanian deadlift')) {
      ecc = `Hinge hips back slowly for ${secW(d1)} keeping bar close to shins until deep hamstring stretch.`;
      con = `Drive hips forward cleanly for ${secW(d3)} squeezing glutes at lockout.`;
    } else if (n.includes('pull') || n.includes('row') || n.includes('chin') || n.includes('reverse fly') || n.includes('pec deck') || n.includes('face pull')) {
      ecc = `Let the resistance stretch your back/rear delts slowly for ${secW(d1)}.`;
      con = `Pull elbows toward ribs/side cleanly for ${secW(d3)} without shrugging traps.`;
    } else if (n.includes('curl')) {
      ecc = `Lower the weight down slowly for ${secW(d1)} to near full arm extension.`;
      con = `Curl up strongly for ${secW(d3)} keeping elbows pinned by your sides.`;
    }

    return [
      { sec: `${d1}s`, col: 'var(--blue)', title: '1. Lower / Stretch (Eccentric)', detail: ecc },
      { sec: `${d2}s`, col: 'var(--purple)', title: '2. Bottom / Stretch Pause', detail: bot },
      { sec: `${d3}s`, col: 'var(--green)', title: '3. Lift / Drive (Concentric)', detail: con },
      { sec: `${d4}s`, col: 'var(--orange)', title: '4. Top / Peak Contraction', detail: top }
    ];
  }

  function openTempoModal(ex) {
    const modal = document.getElementById('tempo-modal');
    if (!modal) return;
    document.getElementById('tempo-modal-title').textContent = `Tempo Guide • ${ex.tempo}`;
    document.getElementById('tempo-modal-sub').textContent = ex.name;
    const phases = buildExerciseTempoPhases(ex);
    document.getElementById('tempo-modal-phases').innerHTML = phases.map(p => `
      <div style="background:var(--surface-2);border-radius:12px;padding:10px 12px;display:flex;gap:10px;align-items:flex-start;">
        <span style="width:36px;height:36px;border-radius:99px;background:color-mix(in srgb,${p.col} 18%,transparent);color:${p.col};display:grid;place-items:center;font-size:12px;font-weight:800;flex-shrink:0;">${escHtml(p.sec)}</span>
        <div>
          <strong style="font-size:13px;display:block;margin-bottom:2px;">${escHtml(p.title)}</strong>
          <span style="font-size:12px;color:var(--label-dim);">${escHtml(p.detail)}</span>
        </div>
      </div>`).join('');
    modal.style.display = 'flex';
  }

  function openCustomFoodModal() {
    const modal = document.getElementById('custom-food-modal');
    if (!modal) return;
    document.getElementById('cf-name').value = '';
    document.getElementById('cf-serving').value = '';
    document.getElementById('cf-grams').value = '';
    modal.style.display = 'flex';
  }

  function escHtml(s) {
    return String(s || '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  }

  // -------------------------------------------------------------
  // INIT & GLOBAL WIRING
  // -------------------------------------------------------------
  function init() {
    applyAccentTheme();
    installBackGuard();

    document.querySelectorAll('.nav-tab').forEach(btn => {
      btn.onclick = () => switchView(btn.dataset.view);
    });
    document.getElementById('brand-logo-btn').onclick = () => switchView('view-home');
    document.getElementById('btn-quick-today').onclick = () => {
      state.selectedDate = localDateISO();
      state.selectedDayId = dayKeyFromDate(state.selectedDate);
      ui.focusIndex = 0;
      saveState();
      switchView('view-workout');
    };
    document.getElementById('btn-open-warmup').onclick = () => {
      const dayObj = (DATA.days || []).find(d => d.id === (state.selectedDayId || dayKeyFromDate(state.selectedDate)));
      openWarmupModal(dayObj?.warmupKey || 'push');
    };
    document.getElementById('btn-open-settings').onclick = () => switchView('view-settings');

    // Timer Dock & Modal bindings
    document.getElementById('btn-timer-dock-expand').onclick = () => { document.getElementById('rest-timer-modal').style.display = 'flex'; renderTimerUI(); };
    document.getElementById('btn-dock-sub15').onclick = () => adjustRestTimer(-15);
    document.getElementById('btn-dock-add15').onclick = () => adjustRestTimer(15);
    document.getElementById('btn-dock-toggle').onclick = toggleRestTimer;
    document.getElementById('btn-dock-skip').onclick = stopRestTimer;

    document.getElementById('timer-modal-backdrop').onclick = () => { document.getElementById('rest-timer-modal').style.display = 'none'; };
    document.getElementById('btn-close-timer-modal').onclick = () => { document.getElementById('rest-timer-modal').style.display = 'none'; };
    document.getElementById('btn-timer-sub15').onclick = () => adjustRestTimer(-15);
    document.getElementById('btn-timer-add15').onclick = () => adjustRestTimer(15);
    document.getElementById('btn-timer-toggle-play').onclick = toggleRestTimer;
    document.getElementById('btn-timer-reset').onclick = stopRestTimer;
    document.getElementById('btn-timer-mute').onclick = () => { state.settings.soundEnabled = !state.settings.soundEnabled; saveState(); renderTimerUI(); };
    document.getElementById('btn-timer-test-sound').onclick = () => playEndRestSound(state.settings.restSoundId, state.settings.restSoundId === 'suraj_default');
    document.querySelectorAll('.btn-preset').forEach(b => {
      b.onclick = () => {
        document.querySelectorAll('.btn-preset').forEach(x => x.classList.remove('active'));
        b.classList.add('active');
        startRestTimer(Number(b.dataset.seconds), timer.exerciseName);
      };
    });

    // Modals Close
    document.getElementById('warmup-modal-backdrop').onclick = () => { document.getElementById('warmup-modal').style.display = 'none'; };
    document.getElementById('btn-close-warmup').onclick = () => { document.getElementById('warmup-modal').style.display = 'none'; };
    document.getElementById('btn-warmup-done').onclick = () => { document.getElementById('warmup-modal').style.display = 'none'; };
    document.getElementById('weight-step-backdrop').onclick = () => { document.getElementById('weight-step-modal').style.display = 'none'; };
    document.getElementById('btn-close-weight-step').onclick = () => { document.getElementById('weight-step-modal').style.display = 'none'; };
    document.getElementById('sound-picker-backdrop').onclick = () => { document.getElementById('sound-picker-modal').style.display = 'none'; };
    document.getElementById('btn-close-sound-picker').onclick = () => { document.getElementById('sound-picker-modal').style.display = 'none'; };
    const tModal = document.getElementById('tempo-modal');
    if (tModal) {
      document.getElementById('tempo-modal-backdrop').onclick = () => { tModal.style.display = 'none'; };
      document.getElementById('btn-close-tempo-modal').onclick = () => { tModal.style.display = 'none'; };
      document.getElementById('btn-tempo-done').onclick = () => { tModal.style.display = 'none'; };
    }
    const cfModal = document.getElementById('custom-food-modal');
    if (cfModal) {
      document.getElementById('custom-food-backdrop').onclick = () => { cfModal.style.display = 'none'; };
      document.getElementById('btn-close-custom-food').onclick = () => { cfModal.style.display = 'none'; };
      const saveCustomFood = (logNow) => {
        const food = (document.getElementById('cf-name').value || '').trim();
        const serving = (document.getElementById('cf-serving').value || '').trim() || '1 serving';
        const grams = parseInt(document.getElementById('cf-grams').value, 10) || 0;
        if (!food || grams <= 0) { showToast('Enter food name and protein grams.'); return; }
        state.customProteinSources = [...(state.customProteinSources || []), { id: 'cp_' + Date.now(), food, serving, grams }];
        const dStr = state.selectedDate || localDateISO();
        if (logNow) state.proteinByDate[dStr] = (state.proteinByDate[dStr] || 0) + grams;
        saveState();
        cfModal.style.display = 'none';
        showToast(logNow ? `Saved & logged +${grams}g (${food})!` : `Saved custom food: ${food}`);
        renderHubView();
      };
      document.getElementById('cf-save-only').onclick = () => saveCustomFood(false);
      document.getElementById('cf-save-log').onclick = () => saveCustomFood(true);
    }

    renderHeader();
    renderHomeView();
    renderTimerUI();
    updateSnowLoopState();
    setTimeout(checkDueWebNotifications, 1500);
    setInterval(checkDueWebNotifications, 30000);
  }

  function dispatchWebNotification(title, body) {
    showToast(`${title}: ${body}`);
    if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
      if (navigator.serviceWorker?.ready) {
        navigator.serviceWorker.ready.then(reg => reg.showNotification(title, { body, tag: title })).catch(() => {});
      } else {
        try { new Notification(title, { body }); } catch (_) {}
      }
    }
  }

  function checkDueWebNotifications() {
    if (!state.settings.notifEnabled) return;
    const todayStr = localDateISO();
    const key = 'suraj_notif_fired_' + todayStr;
    let fired = {};
    try { fired = JSON.parse(localStorage.getItem(key) || '{}'); } catch (_) {}
    const nowMin = new Date().getHours() * 60 + new Date().getMinutes();
    const due = buildDailyNotificationsForDate(todayStr).filter(n => {
      const m = toMinutesOfDay(n.time);
      return !fired[n.id] && nowMin >= m && nowMin <= m + 15;
    });
    if (due.length) {
      due.forEach(n => {
        fired[n.id] = true;
        dispatchWebNotification(n.title, n.body);
      });
      try { localStorage.setItem(key, JSON.stringify(fired)); } catch (_) {}
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    init();
    window.__surajGetState = () => state;
    window.__surajApplyState = (next) => {
      state = Object.assign({}, defaultState, next);
      state.settings = Object.assign({}, defaultSettings, (next && next.settings) || {});
      applyAccentTheme();
      saveState(false);
      renderHeader();
      renderActiveView();
    };
    window.__surajIsWorkoutActive = () => {
      const s = state.gymSessions?.[localDateISO()];
      return Boolean(s && s.inTime && !s.done);
    };
    if (window.SurajCloudSync) {
      window.SurajCloudSync.init(() => {
        if (ui.activeView === 'view-settings') renderSettingsView();
      });
      window.SurajCloudSync.checkForPwaUpdate(false, window.__surajIsWorkoutActive);
    }
  });
})();
