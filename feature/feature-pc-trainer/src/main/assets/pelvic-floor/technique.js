(() => {
  'use strict';

  const params = new URLSearchParams(location.search);
  if (params.get('embed') === '1') document.documentElement.classList.add('app-embed');
  const requestedBody = params.get('body') === 'female' ? 'female' : 'male';

  const lesson = document.querySelector('.lesson[data-scene]');
  const status = lesson.querySelector('.lesson-status');

  try {
    const datasets = window.PelvicAssets.decode(window.PELVIC_TECHNIQUE_DATA);
    mount(window.THREE, datasets[lesson.dataset.scene]);
  } catch (error) {
    console.error(error);
    status.textContent = '三维模型无法打开。请检查系统 WebView 是否支持硬件加速与 WebGL 2。';
  }

  function mount(THREE, datasets) {
    const isBreathing = lesson.dataset.scene === 'breathing';
    const stage = lesson.querySelector('.lesson-stage');
    const canvas = stage.querySelector('canvas');
    const phaseBadge = stage.querySelector('.lesson-phase');
    const phaseText = stage.querySelector('[data-phase]');
    const cue = lesson.querySelector('[data-cue]');
    const switches = [...lesson.querySelectorAll('[data-mode]')];
    const bodySwitches = [...lesson.querySelectorAll('[data-body]')];
    const controls = [...switches, ...bodySwitches];
    const canvasDescription = canvas.getAttribute('aria-label');
    const labelLayer = stage.querySelector('.scene-labels div');
    const leaders = stage.querySelector('.scene-labels svg');
    const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)');
    const V = (x = 0, y = 0, z = 0) => new THREE.Vector3(x, y, z);
    const smooth = THREE.MathUtils.smootherstep;
    const restSeconds = 2;
    const inhaleEnd = 1.15, exhaleEnd = 2.50, breathRestAt = 2.85;
    const liftEnd = .37, holdEnd = 1.02, liftRestAt = 1.48;
    const cycleDuration = (isBreathing ? breathRestAt : liftRestAt) + restSeconds;

    const correctCue = '坐稳，让双膝自然分开。轻轻把盆底向内、向上提，臀部和大腿保持放松，继续自然呼吸。';
    const modes = {
      lift: { yaw: 1.02, pitch: -.16, tone: 'focus', cue: correctCue },
      glute: { yaw: 2.77, pitch: .06, tone: 'warning',
        cue: '把手轻放在臀部。若收提时摸到臀肌明显夹紧，先松开臀部，下次用更轻的力收提盆底。' },
      thigh: { yaw: .13, pitch: .04, tone: 'warning',
        cue: '观察膝盖是否向中间夹。脚底放稳，让双膝自然分开，再轻轻收提盆底。' },
      natural: { yaw: 1.12, pitch: .01 },
      coordinated: { yaw: 1.12, pitch: .01 }
    };

    const renderer = new THREE.WebGLRenderer({ canvas, alpha: true, antialias: true, powerPreference: 'high-performance' });
    renderer.setPixelRatio(Math.min(devicePixelRatio, 1.65));
    renderer.setClearColor(0x000000, 0);
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.07;

    const scene = new THREE.Scene();
    const camera = new THREE.OrthographicCamera(-4, 4, 4, -4, .03, 80);
    const key = new THREE.DirectionalLight(0xdaf7ff, 2.45);
    key.position.set(3, 5, 6);
    const fill = new THREE.DirectionalLight(0xffa5e9, 1.1);
    fill.position.set(-4, 1.5, -6);
    const rim = new THREE.DirectionalLight(0x7da9ff, .95);
    rim.position.set(-5, 2, 4);
    scene.add(new THREE.HemisphereLight(0xc9e9ff, 0x644a99, .91), key, fill, rim);

    const style = {
      pelvis: { base: 0x7089bb, alpha: .22, order: 0 },
      femur: { base: 0x7f94c7, alpha: .42, order: 0 },
      rib: { base: 0x83a0d8, alpha: .38, order: 0 },
      spine: { base: 0x7284ad, alpha: .37, order: 0 },
      glute: { base: 0x51578f, active: 0xe87837, alpha: .14, order: 2 },
      adductor: { base: 0x5966aa, active: 0xef8f42, alpha: .19, order: 2 },
      bladder: { base: 0x627ac3, alpha: .36, order: 3 },
      rectum: { base: 0x7658a1, alpha: .38, order: 3 },
      coccygeus: { base: 0x575aab, alpha: .55, order: 4 },
      prostate: { base: 0xc385fa, alpha: .86, order: 5 },
      penis: { base: 0xae73e6, alpha: .86, order: 6 },
      uterus: { base: 0xf06ab6, alpha: .86, order: 5 },
      vagina: { base: 0xd455a0, alpha: .75, order: 5 },
      urethra: { base: 0x95a9e4, alpha: .66, order: 7 },
      diaphragm: { base: 0xb680fe, active: 0xeaaeff, alpha: .95, order: 8 },
      levator: { base: 0x2d9999, active: 0x5efdd5, alpha: .95, order: 8 },
      puborectalis: { base: 0x398cae, active: 0x66f5c8, alpha: .95, order: 9 }
    };
    const landmarks = {
      bladder: ['膀胱', 'left', '#acbde3', true],
      rectum: ['直肠', 'right', '#acbde3', true],
      urethra: ['尿道', 'left', '#acbde3', true],
      coccygeus: ['尾骨肌', 'right', '#acbde3', true],
      prostate: ['前列腺', 'left', '#d9b8ff'],
      penis: ['阴茎', 'left', '#d9b8ff'],
      uterus: ['子宫', 'left', '#ffacd8'],
      vagina: ['阴道', 'left', '#ffacd8'],
      floor: ['肛提肌', 'right', '#7af5d6'],
      puborectalis: ['耻骨直肠肌', 'right', '#7af5d6'],
      glute: ['臀大肌', 'left', '#ffd099'],
      adductor: ['大腿内收肌', 'right', '#ffd099'],
      diaphragm: ['膈肌', 'left', '#e2baff'],
    };

    function base64(text) {
      return Uint8Array.from(atob(text), character => character.charCodeAt(0)).buffer;
    }

    function partFrom(spec) {
      const position = Float32Array.from(new Int16Array(base64(spec.v)), n => n * .001);
      const geometry = new THREE.BufferGeometry();
      const positions = new THREE.BufferAttribute(position, 3);
      geometry.setAttribute('position', positions);
      geometry.setIndex(new THREE.BufferAttribute(new Uint16Array(base64(spec.i)), 1));
      geometry.computeVertexNormals();
      geometry.computeBoundingBox();
      const { base, active, alpha, order } = style[spec.role];
      const material = new THREE.MeshStandardMaterial({
        color: base, emissive: active ?? base, emissiveIntensity: 0,
        opacity: alpha, transparent: true, depthWrite: false,
        roughness: .65, metalness: .04, side: THREE.FrontSide
      });
      const mesh = new THREE.Mesh(geometry, material);
      mesh.renderOrder = order;
      mesh.frustumCulled = false;
      return { role: spec.role, side: spec.side, mesh, geometry, positions, material,
        rest: position.slice(), base: new THREE.Color(base), active: new THREE.Color(active ?? base), alpha, lastDisplacement: NaN };
    }

    const bodies = new Map();
    let body;
    const screenPoint = V();
    const cameraOrbit = V();
    const right = V();
    const up = V();
    const svgNamespace = 'http://www.w3.org/2000/svg';
    let model = isBreathing ? 'natural' : 'lift';
    let heading = modes[model].yaw;
    let tilt = modes[model].pitch;
    let targetHeading = heading;
    let targetTilt = tilt;
    let width = 0, height = 0;
    let elapsed = 0, lastFrame = 0, animation = 0;
    let running = !reducedMotion.matches;
    let drag;
    let labels = [];
    let lastPhase = '';

    const floorRole = role => role === 'levator' || role === 'puborectalis';

    function selectBody(sex) {
      if (body?.sex === sex) return;
      if (!bodies.has(sex)) {
        const { parts: specs, marks, hips } = datasets[sex];
        const parts = specs.map(partFrom);
        const group = new THREE.Group();
        const bounds = new THREE.Box3();
        for (const part of parts) {
          group.add(part.mesh);
          bounds.union(part.geometry.boundingBox);
        }
        bodies.set(sex, { sex, group, parts, marks, hips, target: bounds.getCenter(V()), size: bounds.getSize(V()) });
      }
      if (body) scene.remove(body.group);
      body = bodies.get(sex);
      scene.add(body.group);
      const caption = sex === 'female' ? '女性' : '男性';
      const anatomy = sex === 'female' ? '子宫与阴道' : '前列腺与阴茎';
      stage.dataset.anatomy = sex;
      canvas.setAttribute('aria-label', `${caption}${canvasDescription}，标出${anatomy}及邻近器官。`);
      for (const button of bodySwitches) {
        const selected = button.dataset.body === sex;
        button.setAttribute('aria-pressed', String(selected));
        button.classList.toggle('btn-primary', selected);
      }
      buildLabels();
      schedule();
    }

    function liftWeight(x, y, z) {
      const medial = Math.exp(-Math.pow(x / 1.14, 2));
      const attachment = 1 - smooth(Math.abs(z - .52), .30, 1.09);
      const spread = isBreathing ? 1 - smooth(y, -4.0, -3.55) : 1 - smooth(y, .74, 1.14);
      return medial * attachment * (.50 + .50 * spread);
    }

    function diaphragmWeight(x, y) {
      return smooth(y, 1.9, 4.80) * (1 - smooth(Math.abs(x), 1.42, 2.83));
    }

    function shape(part, amount) {
      if (amount === part.lastDisplacement || (amount !== 0 && Math.abs(amount - part.lastDisplacement) < .002)) return;
      part.lastDisplacement = amount;
      const { positions, rest, role, side } = part;
      const rotation = -side * .110 * amount;
      const cos = Math.cos(rotation), sin = Math.sin(rotation);
      const [hipX, hipY] = body.hips?.[side] ?? [side * 2.04, .88];
      for (let i = 0; i < rest.length; i += 3) {
        let x = rest[i], y = rest[i + 1], z = rest[i + 2];
        if (floorRole(role)) {
          const weight = liftWeight(x, y, z);
          x *= 1 - amount * .21 * weight;
          y += amount * weight;
          z += amount * .30 * weight;
        } else if (role === 'diaphragm') {
          y -= amount * diaphragmWeight(x, y);
        } else if (role === 'rib') {
          x *= 1 + amount * .025;
          z += amount * .077;
        } else if (role === 'glute') {
          const weight = smooth(Math.abs(x), .09, .58) * (1 - smooth(y, 2.3, 3.82));
          x -= Math.sign(x) * amount * .23 * weight;
          z -= amount * .125 * weight;
          y += amount * .095 * weight;
        } else if (role === 'adductor' || role === 'femur') {
          const horizontal = x - hipX, vertical = y - hipY;
          const rotatedX = hipX + horizontal * cos - vertical * sin;
          const rotatedY = hipY + horizontal * sin + vertical * cos;
          const weight = role === 'femur' ? 1 : smooth(hipY - y, -.21, 2.85);
          x += (rotatedX - x) * weight;
          y += (rotatedY - y) * weight;
        }
        positions.setXYZ(i / 3, x, y, z);
      }
      positions.needsUpdate = true;
      part.geometry.computeVertexNormals();
    }

    function stateAt(t) {
      if (isBreathing) {
        const inward = t < inhaleEnd;
        const release = t >= exhaleEnd;
        const resting = t >= breathRestAt;
        const breath = inward ? smooth(t, 0, inhaleEnd) : 1 - smooth(t, inhaleEnd, exhaleEnd);
        const coordinated = model === 'coordinated';
        const rebound = smooth(t, inhaleEnd, exhaleEnd) * (1 - smooth(t, exhaleEnd, breathRestAt));
        const squeeze = coordinated ? rebound : 0;
        const text = inward ? '吸气时下肋自然展开，膈肌下降，盆底轻柔放松。'
          : coordinated ? '慢慢呼气，轻轻向内、向上收提盆底。'
          : '缓缓呼气，观察膈肌回升，盆底随呼气回弹。';
        return { breath, squeeze, direction: release ? '' : inward ? '↓' : '↑',
          floor: squeeze * .21 + rebound * .035 - .112 * breath,
          phase: resting ? '放松间歇' : release ? '松开' : inward ? '吸气 · 放松' : coordinated ? '呼气 · 轻提' : '呼气 · 回弹',
          tone: inward || release ? 'rest' : 'focus',
          text: resting ? '盆底保持放松，继续自然呼吸。'
            : release ? '让盆底完全松开。' : text };
      }
      const resting = t >= liftRestAt;
      const release = t >= holdEnd;
      const strength = smooth(t, 0, liftEnd) * (1 - smooth(t, holdEnd, liftRestAt));
      const phase = resting ? '放松间歇' : release ? '松开' : model === 'lift' ? '轻收上提' : '观察代偿';
      return { strength, floor: model === 'lift' ? .27 * strength : 0,
        tone: resting ? 'rest' : modes[model].tone, phase,
        text: resting ? '臀部、大腿和盆底都放松，继续自然呼吸。' : modes[model].cue };
    }

    function applyShape(frame) {
      for (const part of body.parts) {
        const { role, material, base, active, alpha } = part;
        let change = 0;
        let highlight = 0;
        let opacity = alpha;
        if (floorRole(role)) {
          change = frame.floor;
          highlight = isBreathing ? .18 + .70 * frame.squeeze : model === 'lift' ? .18 + .70 * frame.strength : 0;
          if (!isBreathing && model !== 'lift') opacity = .34;
        } else if (role === 'glute' || role === 'adductor') {
          const selected = (role === 'glute' && model === 'glute') || (role === 'adductor' && model === 'thigh');
          change = selected ? frame.strength : 0;
          highlight = selected ? .15 + .77 * frame.strength : 0;
          opacity = selected ? .49 + .40 * frame.strength : alpha;
        } else if (!isBreathing && model !== 'lift' && (role === 'bladder' || role === 'rectum' || role === 'coccygeus')) {
          opacity *= .65;
        } else if (role === 'femur') {
          change = model === 'thigh' ? frame.strength : 0;
        } else if (role === 'diaphragm') {
          change = .51 * frame.breath;
          highlight = .28 + .34 * frame.breath;
        } else if (role === 'rib') {
          change = frame.breath;
        }
        material.opacity = opacity;
        material.color.copy(base).lerp(active, highlight);
        material.emissiveIntensity = highlight * .34;
        shape(part, change);
      }
    }

    function addLabel(mark) {
      const [caption, side, color, context] = landmarks[mark];
      const label = document.createElement('span');
      const leader = document.createElementNS(svgNamespace, 'polyline');
      const dot = document.createElementNS(svgNamespace, 'circle');
      label.textContent = caption;
      label.style[side] = '2%';
      for (const element of [label, leader, dot]) {
        element.style.setProperty('--label-color', color);
        element.dataset.landmark = mark;
        element.toggleAttribute('data-context', Boolean(context));
      }
      dot.setAttribute('r', context ? '1.9' : '2.55');
      labelLayer.append(label);
      leaders.append(leader, dot);
      labels.push({ mark, label, leader, dot, side });
    }

    function buildLabels() {
      labelLayer.replaceChildren();
      leaders.replaceChildren();
      labels = [];
      const marks = ['floor', 'puborectalis', 'coccygeus', 'bladder', 'rectum', 'urethra'];
      if (body.sex === 'female') marks.push('uterus', 'vagina');
      else marks.push('prostate', 'penis');
      if (isBreathing) marks.push('diaphragm');
      if (model === 'glute') marks.push('glute');
      if (model === 'thigh') marks.push('adductor');
      for (const mark of marks) addLabel(mark);
    }

    function drawLabels(frame) {
      const columns = { left: [], right: [] };
      for (const entry of labels) {
        const { mark, label, side } = entry;
        const [x, y, z] = body.marks[mark];
        screenPoint.set(x, y, z);
        const isMovingFloor = mark === 'floor' || mark === 'puborectalis';
        if (isBreathing && (mark === 'diaphragm' || mark === 'floor')) {
          if (frame.direction) {
            if (label.dataset.direction !== frame.direction) label.dataset.direction = frame.direction;
          } else if (label.hasAttribute('data-direction')) {
            label.removeAttribute('data-direction');
          }
        }
        if (mark === 'diaphragm') screenPoint.y -= .51 * frame.breath * diaphragmWeight(x, y);
        if (isMovingFloor) {
          const displacement = frame.floor * liftWeight(x, y, z);
          screenPoint.x *= 1 - displacement * .21;
          screenPoint.y += displacement;
          screenPoint.z += displacement * .30;
        }
        if (mark === 'glute') screenPoint.x -= Math.sign(x) * frame.strength * .15;
        if (mark === 'adductor') screenPoint.x -= Math.sign(x) * frame.strength * .25;
        screenPoint.project(camera);
        columns[side].push({ ...entry, endX: (screenPoint.x + 1) * width / 2, endY: (1 - screenPoint.y) * height / 2 });
      }
      const gap = width < 430 ? 21 : 25;
      for (const [side, entries] of Object.entries(columns)) {
        entries.sort((a, b) => a.endY - b.endY);
        let next = height - (isBreathing ? 38 : 19);
        const left = side === 'left';
        for (let index = entries.length - 1; index >= 0; index--) {
          const { label, leader, dot, endX, endY } = entries[index];
          const row = Math.min(next, Math.max((left ? 53 : 22) + index * gap, endY));
          next = row - gap;
          label.style.top = row + 'px';
          const startX = left ? width * .02 + label.offsetWidth + 3 : width * .98 - label.offsetWidth - 3;
          const elbow = startX + (left ? 1 : -1) * Math.min(21, width * .049);
          leader.setAttribute('points', `${startX},${row} ${elbow},${row} ${endX},${endY}`);
          dot.setAttribute('cx', endX);
          dot.setAttribute('cy', endY);
        }
      }
    }

    function frameCamera() {
      const { target, size } = body;
      const flat = 17 * Math.cos(tilt);
      cameraOrbit.set(flat * Math.sin(heading), 17 * Math.sin(tilt), flat * Math.cos(heading));
      camera.up.set(0, Math.cos(tilt) >= 0 ? 1 : -1, 0);
      camera.position.copy(target).add(cameraOrbit);
      camera.lookAt(target);
      right.set(1, 0, 0).applyQuaternion(camera.quaternion);
      up.set(0, 1, 0).applyQuaternion(camera.quaternion);
      const span = direction => Math.abs(direction.x) * size.x + Math.abs(direction.y) * size.y + Math.abs(direction.z) * size.z;
      const aspect = width / height;
      const half = Math.max(span(up) / .85, span(right) / (aspect * .74)) / 2;
      camera.left = -half * aspect;
      camera.right = half * aspect;
      camera.top = half;
      camera.bottom = -half;
      camera.updateProjectionMatrix();
      camera.updateMatrixWorld();
    }

    function schedule() {
      if (!animation) animation = requestAnimationFrame(draw);
    }

    function draw(now) {
      animation = 0;
      if (!width || !height) return;
      const dt = lastFrame > 0 ? (now - lastFrame) / 1000 : 0;
      lastFrame = now;
      if (running) elapsed = (elapsed + dt) % cycleDuration;
      const frame = stateAt(elapsed);
      if (frame.phase !== lastPhase) {
        phaseText.textContent = frame.phase;
        cue.textContent = frame.text;
        stage.dataset.tone = frame.tone;
        lastPhase = frame.phase;
      }
      heading = reducedMotion.matches ? targetHeading : THREE.MathUtils.damp(heading, targetHeading, 10, dt);
      tilt = reducedMotion.matches ? targetTilt : THREE.MathUtils.damp(tilt, targetTilt, 10, dt);
      frameCamera();
      applyShape(frame);
      renderer.render(scene, camera);
      drawLabels(frame);
      if (running || Math.abs(heading - targetHeading) > .001 || Math.abs(tilt - targetTilt) > .001) schedule();
      else lastFrame = 0;
    }

    function resize() {
      width = stage.clientWidth;
      height = stage.clientHeight;
      if (!width || !height) return;
      renderer.setSize(width, height, false);
      leaders.setAttribute('viewBox', '0 0 ' + width + ' ' + height);
      schedule();
    }

    for (const button of switches) {
      button.disabled = false;
      button.addEventListener('click', () => {
        if (model === button.dataset.mode) return;
        model = button.dataset.mode;
        for (const item of switches) {
          const selected = item.dataset.mode === model;
          item.setAttribute('aria-pressed', String(selected));
          item.classList.toggle('btn-primary', selected);
        }
        targetHeading = modes[model].yaw;
        targetTilt = modes[model].pitch;
        elapsed = 0;
        lastFrame = 0;
        lastPhase = '';
        buildLabels();
        schedule();
      });
    }
    for (const button of bodySwitches) {
      button.disabled = false;
      button.addEventListener('click', () => selectBody(button.dataset.body));
    }

    canvas.addEventListener('pointerdown', event => {
      if (!event.isPrimary || event.button !== 0) return;
      drag = { id: event.pointerId, x: event.clientX, y: event.clientY };
      canvas.setPointerCapture(event.pointerId);
    });
    canvas.addEventListener('pointermove', event => {
      if (!drag || event.pointerId !== drag.id) return;
      // Crossing a pole reverses the horizontal orbit in screen space.
      const headingDirection = Math.cos(tilt) >= 0 ? -1 : 1;
      heading += (event.clientX - drag.x) * .009 * headingDirection;
      tilt += (event.clientY - drag.y) * .009;
      targetHeading = heading;
      targetTilt = tilt;
      drag.x = event.clientX;
      drag.y = event.clientY;
      schedule();
    });
    canvas.addEventListener('lostpointercapture', () => { drag = undefined; });
    canvas.addEventListener('webglcontextlost', () => {
      running = false;
      cancelAnimationFrame(animation);
      animation = 0;
      for (const button of controls) button.disabled = true;
      phaseBadge.hidden = true;
      status.textContent = '三维预览已中断。重新打开此页即可恢复。';
      status.hidden = false;
    });
    reducedMotion.addEventListener('change', event => {
      if (renderer.getContext().isContextLost()) return;
      running = !event.matches;
      elapsed = 0;
      lastFrame = 0;
      schedule();
    });
    document.addEventListener('visibilitychange', () => { lastFrame = 0; });
    new ResizeObserver(resize).observe(stage);

    window.pelvicApp = {
      setBody(nextBody) {
        if (nextBody !== 'male' && nextBody !== 'female') return;
        selectBody(nextBody);
      },
      resetCamera() {
        targetHeading = modes[model].yaw;
        targetTilt = modes[model].pitch;
        schedule();
      }
    };

    phaseBadge.hidden = false;
    status.hidden = true;
    selectBody(requestedBody);
    resize();
  }
})();
