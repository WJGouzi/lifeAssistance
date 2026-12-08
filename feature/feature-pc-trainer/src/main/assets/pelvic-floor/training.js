(() => {
"use strict";
const params = new URLSearchParams(location.search);
if (params.get('embed') === '1') document.documentElement.classList.add('app-embed');
if (params.get('mini') === '1') document.documentElement.classList.add('app-mini');
const requestedBody = params.get('body');
const root = document.getElementById('pelvic-floor-training');
  const errorMessage = root.querySelector('.anatomy-status');

  async function loadGeometry() {
    const encoded = document.getElementById('pelvic-training-meshes').textContent.trim();
    return window.PelvicAssets.decode(encoded);
  }

  Promise.all([
    Promise.resolve(window.THREE),
    loadGeometry()
  ]).then(([THREE, datasets]) => mount(THREE, datasets)).catch((error) => {
    console.error(error);
    errorMessage.textContent = '盆底解剖预览载入失败。';
  });

  function mount(THREE, datasets) {
    const stage = root.querySelector('.anatomy-stage');
    const canvas = stage.querySelector('canvas');
    const leaders = stage.querySelector('.anatomy-leaders');
    const labels = stage.querySelector('.anatomy-labels');
    const activity = stage.querySelector('[data-activity]');
    const bonesButton = root.querySelector('[data-bones]');
    const bodyButtons = [...root.querySelectorAll('[data-body]')];
    const viewButtons = [...root.querySelectorAll('[data-view]')];
    const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)');

    const renderer = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: true });
    renderer.setPixelRatio(Math.min(devicePixelRatio, 2));
    renderer.setClearAlpha(0);
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.04;

    const scene = new THREE.Scene();
    const camera = new THREE.OrthographicCamera(-4, 4, 3.5, -3.5, .05, 35);
    const keyLight = new THREE.DirectionalLight(0xe7faff, 2.45);
    const fillLight = new THREE.DirectionalLight(0xa8a2ff, .69);
    const edgeLight = new THREE.DirectionalLight(0xe091ff, 1.32);
    keyLight.position.set(-4, 2.8, 6);
    fillLight.position.set(4, -4, 4);
    edgeLight.position.set(2, 2, -6);
    scene.add(new THREE.HemisphereLight(0xd6ecff, 0x5953a0, .96), keyLight, fillLight, edgeLight);

    const rendering = {
      bone:      { color: 0x7c91c9, opacity: [.09, .12], order: 0,  roughness: .82 },
      bladder:   { color: 0x627ac3, opacity: [.36, .22], order: 5,  roughness: .54 },
      rectum:    { color: 0x7658a1, opacity: [.39, .29], order: 6,  roughness: .57 },
      prostate:  { color: 0xc385fa, opacity: [.94, .83], order: 9,  roughness: .48, glow: .22 },
      penis:     { color: 0xae73e6, opacity: [.84, .80], order: 10, roughness: .47, glow: .17 },
      uterus:    { color: 0xf06ab6, opacity: [.96, .77], order: 9,  roughness: .43, glow: .24 },
      vagina:    { color: 0xd455a0, opacity: [.84, .72], order: 10, roughness: .51, glow: .18 },
      urethra:   { color: 0x95a9e4, opacity: [.59, .49], order: 8,  roughness: .59 },
      sphincter: { color: 0x7259a9, opacity: [.38, .43], order: 7,  roughness: .66 },
      obturator: { color: 0x53558d, opacity: [.10, .13], order: 1,  roughness: .77 },
      coccygeus: { color: 0x575aab, opacity: [.83, .78], order: 8,  roughness: .63 },
      levator:   { color: 0x247c88, active: 0x45f8d2, opacity: [1, 1], order: 15, roughness: .51, glow: .11 },
      sling:     { color: 0x26a696, active: 0x87ffe8, opacity: [1, 1], order: 16, roughness: .49, glow: .12 }
    };
    const anatomyLabels = {
      pubis:     ['耻骨', 'left', 'bone', true],
      tail:      ['尾骨', 'right', 'bone', true],
      sacrum:    ['骶骨', 'right', 'bone', true],
      bladder:   ['膀胱', 'left', 'context', false],
      rectum:    ['直肠', 'right', 'context', false],
      prostate:  ['前列腺', 'left', 'sex', false],
      penis:     ['阴茎', 'left', 'sex', false],
      uterus:    ['子宫', 'left', 'sex', false],
      vagina:    ['阴道', 'left', 'sex', false],
      urethra:   ['尿道', 'left', 'context', true],
      coccygeus: ['尾骨肌', 'right', 'context', true],
      levator:   ['肛提肌', 'right', 'muscle', false],
      sling:     ['耻骨直肠肌', 'right', 'muscle', false]
    };

    const riseEnd = .37, holdEnd = 1.02, releaseEnd = 1.48;
    const cycleDuration = releaseEnd + 2;
    const initialDelay = .42;

    const saved = window.PelvicAssets.readPreference('training');
    let body = requestedBody === 'female' ? 'female' : (requestedBody === 'male' ? 'male' : (saved.body === 'female' ? 'female' : 'male'));
    let view = saved.view === 'inferior' ? 'inferior' : 'sagittal';
    let showBones = saved.bones === true;
    const models = {};
    let annotations = [];
    let lift = 0;
    let running = !reducedMotion.matches;
    let elapsed = -initialDelay;
    let lastFrame = 0;
    let frame = 0;
    let width = 0;
    let height = 0;
    let yaw = .18;
    let pitch = view === 'inferior' ? -1.04 : -.12;
    let targetYaw = yaw;
    let targetPitch = pitch;
    let pointer;
    const point = new THREE.Vector3();
    const orbit = new THREE.Vector3();
    const target = new THREE.Vector3();
    const dimensions = new THREE.Vector3();
    const rightDirection = new THREE.Vector3();
    const upDirection = new THREE.Vector3();
    const svgNS = 'http://www.w3.org/2000/svg';

    function bytes(base64) {
      return Uint8Array.from(atob(base64), (char) => char.charCodeAt(0));
    }

    function deformation(role, x, y, z) {
      const midline = Math.exp(-Math.pow(z / 1.14, 2));
      const frontAttachment = THREE.MathUtils.smoothstep(x, -2.1, -.72);
      const rearAttachment = 1 - THREE.MathUtils.smoothstep(x, 1.15, 2.75);
      const central = midline * frontAttachment * rearAttachment;
      if (role === 'levator' || role === 'sling') return [.155 * central, .245 * central, .15 * frontAttachment * rearAttachment * Math.exp(-Math.abs(z) / 1.7)];
      if (role === 'rectum' || role === 'sphincter') {
        const influence = Math.exp(-Math.pow((y + 1.04) / .85, 2)) * midline;
        return [.135 * influence, .137 * influence, 0];
      }
      if (role === 'bladder' || role === 'prostate' || role === 'urethra' || role === 'vagina') {
        const influence = Math.exp(-Math.pow((y + .67) / 1.00, 2)) * midline;
        return [.032 * influence, .103 * influence, 0];
      }
      return null;
    }

    function decodePart(part) {
      const origin = new Int16Array(bytes(part.v).buffer);
      const positions = new Float32Array(origin.length);
      for (let n = 0; n < origin.length; n++) positions[n] = origin[n] * .001;
      const role = part.role;
      const style = rendering[role];
      const opacity = style.opacity[view === 'inferior' ? 1 : 0];
      const geometry = new THREE.BufferGeometry();
      const positionAttribute = new THREE.BufferAttribute(positions, 3);
      geometry.setAttribute('position', positionAttribute);
      geometry.setIndex(new THREE.BufferAttribute(new Uint16Array(bytes(part.i).buffer), 1));
      geometry.computeVertexNormals();
      geometry.computeBoundingBox();
      const material = new THREE.MeshStandardMaterial({
        color: style.color,
        emissive: style.color,
        emissiveIntensity: style.glow ?? 0,
        roughness: style.roughness,
        side: THREE.FrontSide,
        transparent: opacity < 1,
        opacity,
        depthWrite: opacity === 1
      });
      const mesh = new THREE.Mesh(geometry, material);
      mesh.renderOrder = style.order;
      if (role === 'bone') {
        const edges = new THREE.EdgesGeometry(geometry, 31);
        const line = new THREE.LineSegments(edges, new THREE.LineBasicMaterial({
          color: 0x879ee1, transparent: true, opacity: .22, depthWrite: false
        }));
        line.renderOrder = 2;
        mesh.add(line);
      }
      const motion = new Float32Array(positions.length);
      let movable = false;
      for (let n = 0; n < positions.length; n += 3) {
        const result = deformation(role, positions[n], positions[n + 1], positions[n + 2]);
        if (!result) break;
        movable = true;
        motion[n] = -result[0];
        motion[n + 1] = result[1];
        motion[n + 2] = -positions[n + 2] * result[2];
      }
      if (movable) positionAttribute.setUsage(THREE.DynamicDrawUsage);
      return { mesh, geometry, role, positionAttribute, initial: movable ? positions.slice() : null, motion };
    }

    function getModel(name) {
      if (models[name]) return models[name];
      const data = datasets[name];
      const group = new THREE.Group();
      const parts = data.parts.map(decodePart);
      for (const { mesh } of parts) group.add(mesh);
      scene.add(group);
      const anatomy = new THREE.Box3();
      const withBones = new THREE.Box3();
      for (const { role, geometry } of parts) {
        withBones.union(geometry.boundingBox);
        if (role !== 'bone' && role !== 'obturator') anatomy.union(geometry.boundingBox);
      }
      const model = { group, parts, anatomy, withBones, anchors: data.anchors, renderedLift: -1 };
      models[name] = model;
      return model;
    }

    function setPressed(buttons, predicate) {
      for (const button of buttons) {
        const pressed = predicate(button);
        button.setAttribute('aria-pressed', String(pressed));
        button.classList.toggle('btn-primary', pressed);
      }
    }

    function saveState() {
      window.PelvicAssets.savePreference('training', { body, view, bones: showBones });
    }

    function setBody(name) {
      if (body === name && annotations.length) return;
      body = name;
      const model = getModel(name);
      for (const [key, stored] of Object.entries(models)) stored.group.visible = key === name;
      setPressed(bodyButtons, (button) => button.dataset.body === name);
      root.dataset.body = name;
      const landmarks = name === 'male' ? '男性，标有阴茎和前列腺。' : '女性，标有子宫和阴道。';
      canvas.setAttribute('aria-label', `${landmarks} 三维透视，高亮显示肛提肌与耻骨直肠肌。`);
      labels.replaceChildren();
      leaders.replaceChildren();
      annotations = Object.entries(model.anchors).filter(([key]) => key in anatomyLabels).map(([key, coordinates]) => {
        const [text, side, tint, secondary] = anatomyLabels[key];
        const label = document.createElement('span');
        const line = document.createElementNS(svgNS, 'polyline');
        const dot = document.createElementNS(svgNS, 'circle');
        label.textContent = text;
        label.style[side] = '1%';
        dot.setAttribute('r', tint === 'muscle' ? '3.1' : '2.25');
        [label, line, dot].forEach((element) => { element.dataset.tint = tint; });
        if (secondary) [label, line, dot].forEach((element) => element.setAttribute('data-secondary', ''));
        labels.append(label);
        leaders.append(line, dot);
        return { key, coordinates, side, secondary, bone: tint === 'bone', label, line, dot };
      });
      updatePresentation();
      redraw();
    }

    function updatePresentation() {
      const index = view === 'inferior' ? 1 : 0;
      for (const { mesh, role } of getModel(body).parts) {
        mesh.visible = showBones || (role !== 'bone' && role !== 'obturator');
        mesh.material.opacity = rendering[role].opacity[index];
      }
      for (const { bone, label, line, dot } of annotations) {
        [label, line, dot].forEach((element) => element.toggleAttribute('data-off', bone && !showBones));
      }
      bonesButton.setAttribute('aria-pressed', String(showBones));
      bonesButton.classList.toggle('btn-primary', showBones);
      root.toggleAttribute('data-show-bones', showBones);
    }

    function setView(name) {
      view = name;
      targetYaw = name === 'inferior' ? .08 : .18;
      targetPitch = name === 'inferior' ? -1.04 : -.12;
      setPressed(viewButtons, (button) => button.dataset.view === name);
      updatePresentation();
      redraw();
    }

    function phaseAt(time) {
      const smooth = THREE.MathUtils.smootherstep;
      if (time < 0) return ['肛提肌放松', 0];
      if (time < riseEnd) return ['肛提肌 · 收紧上提', smooth(time, 0, riseEnd)];
      if (time < holdEnd) return ['肛提肌 · 保持收缩', 1];
      if (time < releaseEnd) return ['肛提肌 · 放松回落', 1 - smooth(time, holdEnd, releaseEnd)];
      return ['放松间歇', 0];
    }

    function applyMotion(model) {
      if (Math.abs(lift - model.renderedLift) < .0015) return;
      model.renderedLift = lift;
      for (const { geometry, positionAttribute, initial, motion, role, mesh } of model.parts) {
        if (!initial) continue;
        const positions = positionAttribute.array;
        for (let n = 0; n < positions.length; n++) positions[n] = initial[n] + lift * motion[n];
        positionAttribute.needsUpdate = true;
        geometry.computeVertexNormals();
        const style = rendering[role];
        if (style.active) {
          activeMuscleColor.setHex(style.active);
          mesh.material.color.setHex(style.color).lerp(activeMuscleColor, lift * .74);
          mesh.material.emissive.copy(activeMuscleColor);
          mesh.material.emissiveIntensity = style.glow + lift * .61;
        }
      }
    }

    const activeMuscleColor = new THREE.Color();

    function draw(now) {
      frame = 0;
      if (!width || !height) return;
      const dt = lastFrame ? (now - lastFrame) / 1000 : 0;
      lastFrame = now;
      if (running) {
        elapsed += dt;
        if (elapsed >= cycleDuration) elapsed %= cycleDuration;
      }
      const [caption, strength] = phaseAt(elapsed);
      lift = strength;
      if (activity.textContent !== caption) activity.textContent = caption;

      yaw = reducedMotion.matches ? targetYaw : THREE.MathUtils.damp(yaw, targetYaw, 12, dt);
      pitch = reducedMotion.matches ? targetPitch : THREE.MathUtils.damp(pitch, targetPitch, 12, dt);
      stage.toggleAttribute('data-active', lift > .06);
      const model = getModel(body);
      frameCamera(showBones ? model.withBones : model.anatomy);
      camera.updateMatrixWorld();
      applyMotion(model);
      renderer.render(scene, camera);
      updateLeaders();

      if (running || Math.abs(yaw - targetYaw) > .001 || Math.abs(pitch - targetPitch) > .001) redraw();
      else lastFrame = 0;
    }

    function updateLeaders() {
      const columns = {left: [], right: []};
      for (const annotation of annotations) {
        const { key, coordinates, secondary, side, bone } = annotation;
        if ((bone && !showBones) || (secondary && width <= 410)) continue;
        const [x, y, z] = coordinates;
        const delta = deformation(key, x, y, z);
        point.set(x - (delta?.[0] ?? 0) * lift, y + (delta?.[1] ?? 0) * lift, z * (1 - lift * (delta?.[2] ?? 0))).project(camera);
        columns[side].push({ ...annotation, endX: (point.x + 1) * width / 2, endY: (1 - point.y) * height / 2 });
      }
      const gap = width < 410 ? 24 : 29;
      for (const [side, entries] of Object.entries(columns)) {
        entries.sort((a, b) => a.endY - b.endY);
        let next = height - 38;
        for (let i = entries.length - 1; i >= 0; i--) {
          const entry = entries[i];
          entry.labelY = Math.min(next, Math.max(20 + i * gap, entry.endY));
          next = entry.labelY - gap;
        }
        for (const { labelY, label, line, dot, endX, endY } of entries) {
          label.style.top = `${labelY}px`;
          const startX = side === 'left' ? width * .025 + label.offsetWidth + 3 : width * .975 - label.offsetWidth - 3;
          const elbow = startX + (side === 'left' ? 1 : -1) * Math.min(24, width * .047);
          line.setAttribute('points', `${startX},${labelY} ${elbow},${labelY} ${endX},${endY}`);
          dot.setAttribute('cx', endX);
          dot.setAttribute('cy', endY);
        }
      }
    }

    function redraw() {
      if (!frame) frame = requestAnimationFrame(draw);
    }

    function frameCamera(bounds) {
      bounds.getCenter(target);
      bounds.getSize(dimensions);
      const horizontal = 11 * Math.cos(pitch);
      orbit.set(horizontal * Math.sin(yaw), 11 * Math.sin(pitch), horizontal * Math.cos(yaw));
      camera.up.set(0, Math.cos(pitch) >= 0 ? 1 : -1, 0);
      camera.position.copy(target).add(orbit);
      camera.lookAt(target);
      rightDirection.set(1, 0, 0).applyQuaternion(camera.quaternion);
      upDirection.set(0, 1, 0).applyQuaternion(camera.quaternion);
      const span = (direction) => Math.abs(direction.x) * dimensions.x + Math.abs(direction.y) * dimensions.y + Math.abs(direction.z) * dimensions.z;
      const aspect = width / height;
      const widthShare = width < 410 ? .79 : .70;
      const half = Math.max(span(upDirection) / .86, span(rightDirection) / (aspect * widthShare), 3.2) / 2;
      camera.left = -half * aspect;
      camera.right = half * aspect;
      camera.bottom = -half;
      camera.top = half;
      camera.updateProjectionMatrix();
    }

    function resize() {
      width = Math.round(stage.clientWidth);
      height = Math.round(stage.clientHeight);
      if (!width || !height) return;
      renderer.setSize(width, height, false);
      leaders.setAttribute('viewBox', `0 0 ${width} ${height}`);
      redraw();
    }

    for (const button of bodyButtons) button.addEventListener('click', () => { setBody(button.dataset.body); saveState(); });
    for (const button of viewButtons) button.addEventListener('click', () => { setView(button.dataset.view); saveState(); });
    bonesButton.addEventListener('click', () => {
      showBones = !showBones;
      updatePresentation();
      redraw();
      saveState();
    });
    canvas.addEventListener('pointerdown', (event) => {
      if (!event.isPrimary || event.button !== 0) return;
      pointer = { id: event.pointerId, x: event.clientX, y: event.clientY };
      canvas.setPointerCapture(event.pointerId);
      canvas.toggleAttribute('data-dragging', true);
    });
    canvas.addEventListener('pointermove', (event) => {
      if (pointer?.id !== event.pointerId) return;
      // Crossing a pole reverses the horizontal orbit in screen space.
      const yawDirection = Math.cos(pitch) >= 0 ? -1 : 1;
      yaw += (event.clientX - pointer.x) * .009 * yawDirection;
      pitch += (event.clientY - pointer.y) * .009;
      targetYaw = yaw;
      targetPitch = pitch;
      pointer.x = event.clientX;
      pointer.y = event.clientY;
      redraw();
    });
    canvas.addEventListener('lostpointercapture', () => { pointer = null; canvas.removeAttribute('data-dragging'); });
    canvas.addEventListener('webglcontextlost', (event) => {
      event.preventDefault();
      running = false;
      cancelAnimationFrame(frame);
      frame = 0;
      root.removeAttribute('data-ready');
      errorMessage.textContent = '三维预览已中断。请重新打开此视图。';
      for (const control of root.querySelectorAll('button')) control.disabled = true;
    });
    reducedMotion.addEventListener('change', (event) => {
      if (renderer.getContext().isContextLost()) return;
      running = !event.matches;
      elapsed = -initialDelay;
      lastFrame = 0;
      redraw();
    });
    document.addEventListener('visibilitychange', () => { lastFrame = 0; });

    window.pelvicApp = {
      setBody(nextBody) {
        if (nextBody !== 'male' && nextBody !== 'female') return;
        setBody(nextBody);
        saveState();
      },
      resetCamera() {
        targetYaw = view === 'inferior' ? .08 : .18;
        targetPitch = view === 'inferior' ? -1.04 : -.12;
        redraw();
      }
    };

    setBody(body);
    setView(view);
    resize();
    new ResizeObserver(resize).observe(stage);
    for (const control of root.querySelectorAll('button')) control.disabled = false;
    root.setAttribute('data-ready', '');
  }
})();
