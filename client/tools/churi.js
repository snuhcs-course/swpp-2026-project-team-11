// Churi's motion, shared by churi-tuner.html and churi-result-sim.html.
// It mirrors ui/common/Churi.kt: the same tweens, easings and transforms in the
// 1024-unit viewBox of the Illustrator export. Values live in localStorage so every
// open page uses what the tuner last set.
(function () {
  const EASINGS = {
    FastOutSlowInEasing: [0.4, 0, 0.2, 1], LinearOutSlowInEasing: [0, 0, 0.2, 1], FastOutLinearInEasing: [0.4, 0, 1, 1],
    LinearEasing: null, EaseInOutSine: [0.37, 0, 0.63, 1], EaseOutCubic: [0.33, 1, 0.68, 1],
    EaseOutBack: [0.34, 1.56, 0.64, 1], EaseInOutBack: [0.68, -0.6, 0.32, 1.6],
  };
  function bezier([x1, y1, x2, y2]) {
    const f = (t, a, b) => 3 * a * t * (1 - t) ** 2 + 3 * b * t * t * (1 - t) + t ** 3;
    return x => {
      if (x <= 0) return 0; if (x >= 1) return 1;
      let lo = 0, hi = 1, t = x;
      for (let i = 0; i < 30; i++) { const v = f(t, x1, x2); if (Math.abs(v - x) < 1e-5) break; v < x ? lo = t : hi = t; t = (lo + hi) / 2; }
      return f(t, y1, y2);
    };
  }
  const ease = name => EASINGS[name] ? bezier(EASINGS[name]) : x => x;

  const GROUPS = [
    ['숨쉬기', [
      ['BREATH_MS', '한 방향 시간 ms', 300, 4000, 50, 1200, 'int'],
      ['BREATH_RISE', '위로 뜨는 양', 0, 30, 0.5, 8, 'float'],
      ['BREATH_STRETCH', '세로 늘어남', 0, 0.08, 0.001, 0.025, 'float'],
      ['BREATH_SQUEEZE', '가로 줄어듦', 0, 0.05, 0.001, 0.008, 'float'],
      ['SHADOW_SHRINK', '그림자 줄어듦', 0, 0.1, 0.002, 0.03, 'float'],
      ['BREATH_EASING', '이징', 0, 0, 0, 'FastOutSlowInEasing', 'easing'],
    ]],
    ['눈 깜빡임', [
      ['BLINK_MIN_GAP_MS', '최소 간격 ms', 500, 10000, 100, 2500, 'long'],
      ['BLINK_MAX_GAP_MS', '최대 간격 ms', 500, 10000, 100, 5000, 'long'],
      ['BLINK_CLOSE_MS', '감는 시간 ms', 20, 400, 5, 60, 'int'],
      ['BLINK_OPEN_MS', '뜨는 시간 ms', 20, 400, 5, 90, 'int'],
      ['LID_CLOSED', '감았을 때 높이', 0, 1, 0.02, 0.1, 'float'],
      ['DOUBLE_BLINK', '두 번 깜빡 확률', 0, 1, 0.05, 0.2, 'float'],
      ['BLINK_EASING', '이징', 0, 0, 0, 'FastOutSlowInEasing', 'easing'],
    ]],
    ['고개 기울이기', [
      ['TILT_MIN_GAP_MS', '최소 간격 ms', 1000, 20000, 250, 6000, 'long'],
      ['TILT_MAX_GAP_MS', '최대 간격 ms', 1000, 20000, 250, 10000, 'long'],
      ['TILT_DEGREES', '각도 (+면 부리 위로)', -20, 20, 0.5, 6, 'float'],
      ['TILT_MOVE_MS', '움직이는 시간 ms', 80, 1500, 10, 450, 'int'],
      ['TILT_HOLD_MS', '멈춤 ms', 0, 3000, 50, 700, 'long'],
      ['TILT_EASING', '이징', 0, 0, 0, 'FastOutSlowInEasing', 'easing'],
    ]],
    ['끄덕임', [
      ['NOD_DEGREES', '각도 (-면 부리 아래로)', -25, 25, 0.5, -8, 'float'],
      ['NOD_DOWN_MS', '숙이는 시간 ms', 30, 600, 10, 140, 'int'],
      ['NOD_UP_MS', '드는 시간 ms', 30, 600, 10, 160, 'int'],
      ['NOD_TIMES', '횟수', 1, 4, 1, 2, 'int'],
      ['NOD_EASING', '이징', 0, 0, 0, 'FastOutSlowInEasing', 'easing'],
    ]],
    ['째릿 (결과 찾았을 때, 고개 기울이기 멈춤)', [
      ['GLARE_DROP', '눈꺼풀 시작 높이', 0, 200, 1, 70, 'float'],
      ['GLARE_IN_MS', '내려오는 시간 ms', 30, 800, 10, 180, 'int'],
      ['GLARE_OUT_MS', '올라가는 시간 ms', 30, 800, 10, 250, 'int'],
      ['GLARE_EASING', '이징', 0, 0, 0, 'FastOutSlowInEasing', 'easing'],
    ]],
    ['깜짝 (느낌표와 함께 뜀, 최고점부터 착지까지 째릿)', [
      ['HOP_HEIGHT', '뛰는 높이', 0, 300, 2, 22, 'float'],
      ['HOP_SQUASH', '찌그러짐', 0, 0.3, 0.005, 0.1, 'float'],
      ['HOP_CROUCH_MS', '웅크리는 시간 ms', 0, 300, 5, 70, 'int'],
      ['HOP_UP_MS', '올라가는 시간 ms', 40, 600, 10, 150, 'int'],
      ['HOP_DOWN_MS', '내려오는 시간 ms', 40, 600, 10, 180, 'int'],
      ['HOP_SETTLE_MS', '자리 잡는 시간 ms', 40, 600, 10, 160, 'int'],
      ['BANG_IN_MS', '느낌표 나오는 시간 ms', 40, 600, 10, 180, 'int'],
      ['BANG_HOLD_MS', '느낌표 머무는 시간 ms', 0, 3000, 50, 800, 'long'],
      ['BANG_OUT_MS', '느낌표 사라지는 시간 ms', 40, 800, 10, 100, 'int'],
      ['BANG_EASING', '느낌표 나올 때 이징', 0, 0, 0, 'EaseOutBack', 'easing'],
    ]],
    ['결과 연출 순서', [
      ['REVEAL_BANG_DELAY_MS', '질문 사라짐 → 느낌표 ms', 0, 1500, 10, 250, 'long'],
      ['REVEAL_TALK_DELAY_MS', '느낌표 → 말풍선 ms', 0, 3000, 50, 1400, 'long'],
    ]],
    ['결과 화면 등장', [
      ['MAP_FADE_MS', '지도 나타나는 시간 ms', 0, 1500, 10, 350, 'int'],
      ['SHEET_DELAY_MS', '지도 시작 → 시트 ms', 0, 1500, 10, 150, 'long'],
      ['SHEET_UP_MS', '시트 올라오는 시간 ms', 50, 1500, 10, 450, 'int'],
      ['SHEET_EASING', '시트 이징', 0, 0, 0, 'EaseOutCubic', 'easing'],
    ]],
    ['결과 화면 나가기 (뒤로가기, 메뉴 더 찾기)', [
      ['SHEET_DOWN_MS', '시트 내려가는 시간 ms', 50, 1500, 10, 280, 'int'],
      ['SHEET_DOWN_EASING', '시트 이징', 0, 0, 0, 'FastOutLinearInEasing', 'easing'],
      ['MAP_OUT_MS', '지도 사라지는 시간 ms', 0, 1500, 10, 300, 'int'],
      ['MAP_OUT_BLUR', '사라질 때 블러 px', 0, 30, 1, 8, 'float'],
    ]],
    ['버튼', [
      ['BUTTON_FADE_MS', '색 바뀌는 시간 ms', 0, 600, 10, 150, 'int'],
    ]],
    ['말풍선 글자', [
      ['TYPE_CHAR_MS', '글자 하나 ms', 5, 120, 1, 20, 'long'],
    ]],
    ['회전 중심 (viewBox 1024)', [
      ['PIVOT_X', 'x', 0, 1024, 1, 560, 'float'],
      ['PIVOT_Y', 'y', 0, 1024, 1, 740, 'float'],
    ]],
  ];
  const TYPE = Object.fromEntries(GROUPS.flatMap(([, ps]) => ps.map(p => [p[0], p[6]])));
  const DEFAULTS = Object.fromEntries(GROUPS.flatMap(([, ps]) => ps.map(p => [p[0], p[5]])));
  const KEY = 'churi-tuner-v2';
  const P = { ...DEFAULTS };
  const load = () => { try { Object.assign(P, JSON.parse(localStorage.getItem(KEY) || '{}')); } catch (e) {} };
  const save = () => { try { localStorage.setItem(KEY, JSON.stringify(P)); } catch (e) {} };
  load();
  addEventListener('storage', e => { if (e.key === KEY) load(); });

  function kotlin() {
    const fmt = (k, v) => TYPE[k] === 'long' ? `${Math.round(v)}L` : TYPE[k] === 'int' ? `${Math.round(v)}` : `${+(+v).toFixed(4)}f`;
    const lines = [];
    for (const [, params] of GROUPS) {
      for (const [k] of params) {
        if (k.startsWith('PIVOT')) continue;
        lines.push(TYPE[k] === 'easing' ? `    val ${k}: Easing = ${P[k]}` : `    const val ${k} = ${fmt(k, P[k])}`);
      }
      lines.push('');
    }
    lines.pop(); lines.pop();
    lines.push('', '    /** The body sways and breathes around where it sits on its feet. */', `    val pivot = Offset(${fmt('PIVOT_X', P.PIVOT_X)}, ${fmt('PIVOT_Y', P.PIVOT_Y)})`);
    return lines.join('\n');
  }

  // The "!" from Figma (13×43 px beside a 161 px Churi), in viewBox units.
  const BANG = { x: 470.7, y: -381.7, s: 1024 / 161 };
  BANG.ox = BANG.x + 6.144 * BANG.s; BANG.oy = BANG.y + 42.688 * BANG.s;
  const SVG = `
    <g class="shadow"><ellipse fill="#E3E3E3" cx="539.51" cy="754.26" rx="434.49" ry="202.32"/></g>
    <g class="figure">
      <g fill="#FFC242">
        <polygon points="251.18 826.44 228.47 787.59 325.15 731.09 502.08 553.75 533.94 585.53 352.89 767 251.18 826.44"/>
        <polygon points="356.14 834.15 331.12 756.2 258.8 736.22 270.78 692.85 366.53 719.3 398.99 820.4 356.14 834.15"/>
        <polygon points="609.5 921.87 581.28 886.81 670.86 814.72 779.42 586.65 820.05 605.99 707.08 843.33 609.5 921.87"/>
        <polygon points="729.03 907.17 677.07 849.43 592.58 830.73 602.31 786.79 700.87 808.61 762.48 877.07 729.03 907.17"/>
      </g>
      <g class="torso">
        <path fill="#FFD945" d="M974,403.69c0,185.71-170.41,336.26-380.63,336.26-116.35,0-220.5-46.11-290.33-118.8-48.14-13.44-90.81-38.9-124.1-72.7-22.27-22.62-40.35-48.98-53.05-77.96-13.44-30.69-20.86-64.33-20.86-99.6,0-102.59,60.58-196.34,154.03-233.99,23.66-9.53,54.92-24.81,70.26-32.46,4.43-2.21,9.87-.88,12.64,3.23,1.65,2.45,3.94,4.27,6.9,3.24,26.02-9.12,45.69-16.13,55.24-19.56,3.63-1.3,7.7-.42,10.41,2.32,3.07,3.09,7.34,6.35,10.69,4.88,51.14-22.59,107.09-31.13,168.17-31.13C803.59,67.42,974,217.97,974,403.69Z"/>
        <path fill="#FFD945" d="M178.94,548.45l-103.77,20.26c-8.94,1.74-15.37-8.4-9.97-15.74l60.69-82.48C138.59,499.47,156.67,525.83,178.94,548.45Z"/>
        <g class="eye"><ellipse fill="#141400" cx="346.02" cy="500.64" rx="48.31" ry="32.63"/></g>
        <g class="cover"><polygon fill="#FFD945" points="261.47 521.63 512 444.7 381.21 413.87 261.47 521.63"/></g>
      </g>
    </g>
    <g class="bang"><path fill="#FFC242" transform="translate(${BANG.x} ${BANG.y}) scale(${BANG.s})" d="M1.984 27.52L0.704 0H11.584L10.304 27.52H1.984ZM6.144 42.688C2.624 42.688 0 40.064 0 36.544C0 33.024 2.624 30.4 6.144 30.4C9.664 30.4 12.288 33.024 12.288 36.544C12.288 40.064 9.664 42.688 6.144 42.688Z"/></g>
    <circle class="pivot" r="12" fill="#E5484D"/>`;
  const GROUND = { x: 540, y: 900 };

  // A clock the speed setting can slow down, with Animatable-like channels.
  let clock = 0, last = performance.now();
  const timers = [];
  const sleep = ms => new Promise(r => timers.push({ at: clock + ms, r }));
  const ch = Object.fromEntries(['lid', 'tilt', 'nod', 'cover', 'hop', 'squash', 'bang', 'bangFade'].map(k => [k, { v: 0 }]));
  ch.lid.v = 1;
  function animateTo(c, target, ms, easing = 'FastOutSlowInEasing') {
    if (c.anim) c.anim.done(false);
    return new Promise(done => { c.anim = { from: c.v, target, start: clock, ms, f: ease(easing), done }; });
  }
  const between = (a, b) => Math.min(a, b) + Math.random() * Math.abs(b - a);

  const state = { speed: 1, breath: true, blink: true, tilt: true, showPivot: false, glaring: false };
  async function blink() {
    const n = Math.random() < P.DOUBLE_BLINK ? 2 : 1;
    for (let i = 0; i < n; i++) {
      if (!await animateTo(ch.lid, P.LID_CLOSED, P.BLINK_CLOSE_MS, P.BLINK_EASING)) return;
      if (!await animateTo(ch.lid, 1, P.BLINK_OPEN_MS, P.BLINK_EASING)) return;
    }
  }
  async function tilt() {
    if (state.glaring) return;
    if (!await animateTo(ch.tilt, P.TILT_DEGREES, P.TILT_MOVE_MS, P.TILT_EASING)) return;
    await sleep(P.TILT_HOLD_MS);
    await animateTo(ch.tilt, 0, P.TILT_MOVE_MS, P.TILT_EASING);
  }
  async function nod() {
    for (let i = 0; i < P.NOD_TIMES; i++) {
      if (!await animateTo(ch.nod, P.NOD_DEGREES, P.NOD_DOWN_MS, P.NOD_EASING)) return false;
      if (!await animateTo(ch.nod, 0, P.NOD_UP_MS, P.NOD_EASING)) return false;
    }
    return true;
  }
  function glare(on, ms = on ? P.GLARE_IN_MS : P.GLARE_OUT_MS) {
    state.glaring = on;
    if (on) animateTo(ch.tilt, 0, P.TILT_MOVE_MS, P.TILT_EASING);
    return animateTo(ch.cover, on ? 1 : 0, ms, P.GLARE_EASING);
  }
  // The eye narrows on the way down: from the top of the hop until it lands.
  async function hop() {
    if (!await animateTo(ch.squash, -1, P.HOP_CROUCH_MS)) return;
    await Promise.all([animateTo(ch.hop, 1, P.HOP_UP_MS, 'EaseOutCubic'), animateTo(ch.squash, 1, P.HOP_UP_MS)]);
    glare(true, P.HOP_DOWN_MS);
    await Promise.all([animateTo(ch.hop, 0, P.HOP_DOWN_MS, 'FastOutLinearInEasing'), animateTo(ch.squash, -0.6, P.HOP_DOWN_MS, 'FastOutLinearInEasing')]);
    await animateTo(ch.squash, 0, P.HOP_SETTLE_MS);
  }
  async function bang() {
    ch.bangFade.v = 1;
    if (!await animateTo(ch.bang, 1, P.BANG_IN_MS, P.BANG_EASING)) return;
    await sleep(P.BANG_HOLD_MS);
    await animateTo(ch.bangFade, 0, P.BANG_OUT_MS);
    ch.bang.v = 0;
  }
  const surprise = () => Promise.all([hop(), bang()]);
  function reset() {
    for (const c of Object.values(ch)) { if (c.anim) c.anim.done(false); c.anim = null; c.v = 0; }
    ch.lid.v = 1; state.glaring = false;
  }

  (async () => { for (;;) { await sleep(between(P.BLINK_MIN_GAP_MS, P.BLINK_MAX_GAP_MS)); if (state.blink) await blink(); } })();
  (async () => { for (;;) { await sleep(between(P.TILT_MIN_GAP_MS, P.TILT_MAX_GAP_MS)); if (state.tilt) await tilt(); } })();

  const views = [], hooks = [];
  function mount(svg) {
    svg.setAttribute('viewBox', '0 0 1024 1024'); svg.style.overflow = 'visible'; svg.innerHTML = SVG;
    const q = s => svg.querySelector(s);
    views.push({ shadow: q('.shadow'), figure: q('.figure'), torso: q('.torso'), eye: q('.eye'), cover: q('.cover'), bang: q('.bang'), pivot: q('.pivot') });
  }
  function frame(now) {
    const dt = (now - last) * state.speed; last = now; clock += dt;
    for (let i = timers.length - 1; i >= 0; i--) if (timers[i].at <= clock) { timers[i].r(); timers.splice(i, 1); }
    for (const c of Object.values(ch)) {
      const a = c.anim; if (!a) continue;
      const p = a.ms > 0 ? Math.min(1, (clock - a.start) / a.ms) : 1;
      c.v = a.from + (a.target - a.from) * a.f(p);
      if (p >= 1) { c.anim = null; a.done(true); }
    }
    hooks.forEach(h => h(clock));
    let b = 0;
    if (state.breath) { const ph = (clock % (2 * P.BREATH_MS)) / P.BREATH_MS; b = ease(P.BREATH_EASING)(ph <= 1 ? ph : 2 - ph); }
    const px = P.PIVOT_X, py = P.PIVOT_Y, sq = P.HOP_SQUASH * ch.squash.v;
    for (const v of views) {
      v.shadow.setAttribute('transform', `translate(539.51 754.26) scale(${(1 - P.SHADOW_SHRINK * b) * (1 - 0.3 * ch.hop.v)} ${1 - 0.3 * ch.hop.v}) translate(-539.51 -754.26)`);
      v.figure.setAttribute('transform', `translate(0 ${-P.HOP_HEIGHT * ch.hop.v}) translate(${GROUND.x} ${GROUND.y}) scale(${1 - 0.6 * sq} ${1 + sq}) translate(${-GROUND.x} ${-GROUND.y})`);
      v.torso.setAttribute('transform', `rotate(${ch.tilt.v + ch.nod.v} ${px} ${py}) translate(0 ${-P.BREATH_RISE * b}) translate(${px} ${py}) scale(${1 - P.BREATH_SQUEEZE * b} ${1 + P.BREATH_STRETCH * b}) translate(${-px} ${-py})`);
      v.eye.setAttribute('transform', `rotate(-11.08 346.02 500.64) translate(346.02 500.64) scale(1 ${ch.lid.v}) translate(-346.02 -500.64)`);
      v.cover.setAttribute('transform', `translate(0 ${-P.GLARE_DROP * (1 - ch.cover.v)})`);
      v.cover.style.display = ch.cover.v > 0 ? '' : 'none';
      v.bang.setAttribute('transform', `translate(${BANG.ox} ${BANG.oy}) scale(${Math.max(0, ch.bang.v)}) translate(${-BANG.ox} ${-BANG.oy})`);
      v.bang.style.opacity = ch.bang.v > 0 ? ch.bangFade.v : 0;
      v.pivot.setAttribute('cx', px); v.pivot.setAttribute('cy', py);
      v.pivot.style.display = state.showPivot ? '' : 'none';
    }
    requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);

  window.Churi = { GROUPS, DEFAULTS, EASINGS, P, save, kotlin, state, sleep, mount, onFrame: h => hooks.push(h), blink, tilt, nod, glare, hop, bang, surprise, reset };
})();
