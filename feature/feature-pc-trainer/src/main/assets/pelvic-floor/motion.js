(() => {
"use strict";
(() => {
  const root = document.getElementById('pelvic-floor-motion');
  const message = root.querySelector('.pelvic-message');

  Promise.resolve(window.THREE)
    .then(mount)
    .catch((error) => {
      console.error(error);
      message.textContent = '此预览暂时无法载入 WebGL 场景。';
    });

  function mount(THREE) {
    const stage = root.querySelector('.pelvic-stage');
    const canvas = stage.querySelector('canvas');
    const leaders = stage.querySelector('svg');
    const labels = stage.querySelector('.pelvic-labels');
    const phaseLabel = stage.querySelector('.pelvic-phase');
    const phaseText = phaseLabel.querySelector('b');
    const angle = root.querySelector('input[type=range]');
    const modelButtons = [...root.querySelectorAll('[data-model]')];
    const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)');
    const renderer = new THREE.WebGLRenderer({ canvas, alpha: true, antialias: true });
    renderer.setClearAlpha(0);
    renderer.setPixelRatio(Math.min(devicePixelRatio, 2));
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.AgXToneMapping;
    renderer.toneMappingExposure = 1.27;
    renderer.shadowMap.enabled = true;
    renderer.shadowMap.type = THREE.PCFShadowMap;

    const scene = new THREE.Scene();
    const camera = new THREE.OrthographicCamera(-4, 4, 3, -3, .1, 50);
    camera.position.set(0, -.04, 12);
    camera.lookAt(0, -.04, 0);
    const pivot = new THREE.Group();
    scene.add(pivot);

    const ambient = new THREE.HemisphereLight(0xfff4e9, 0xc7a7a4, .77);
    const key = new THREE.DirectionalLight(0xffe9d4, 3.0);
    const fill = new THREE.DirectionalLight(0xdce9ff, .88);
    const rim = new THREE.DirectionalLight(0xffecd2, 1.2);
    key.position.set(-3.9, 5.4, 7.1);
    fill.position.set(3.7, -1.4, 4);
    rim.position.set(4.3, 3.0, -4.6);
    key.castShadow = true;
    key.shadow.mapSize.set(1024, 1024);
    Object.assign(key.shadow.camera, { left: -4.8, right: 4.8, top: 4.7, bottom: -4.7, near: .1, far: 18 });
    key.shadow.camera.updateProjectionMatrix();
    key.shadow.normalBias = .021;
    key.shadow.radius = 3.4;
    scene.add(ambient, key, fill, rim);

    const colorProbe = document.createElement('span');
    colorProbe.hidden = true;
    root.append(colorProbe);
    const swatch = document.createElement('canvas');
    swatch.width = swatch.height = 1;
    const ink = swatch.getContext('2d', { willReadFrequently: true });
    const materials = [];

    function cssColor(token, fallback) {
      colorProbe.style.color = `var(${token}, ${fallback})`;
      ink.clearRect(0, 0, 1, 1);
      ink.fillStyle = getComputedStyle(colorProbe).color;
      ink.fillRect(0, 0, 1, 1);
      const [r, g, b] = ink.getImageData(0, 0, 1, 1).data;
      return new THREE.Color().setRGB(r / 255, g / 255, b / 255, THREE.SRGBColorSpace);
    }

    const tissuePigment = {
      fascia: 0xc9a390, fasciaEdge: 0x977368, fat: 0xd4ae72, fatDepth: 0xac8057,
      bone: 0xc9a384, cortex: 0xe2c8a9, marrow: 0xa77458, cartilage: 0xc2ab9e,
      bladder: 0xc78676, bladderWall: 0xa7655d, bladderInside: 0x985451, bladderFold: 0xaf665e,
      rectum: 0x9c615c, rectumInside: 0x743f40, rectumFold: 0x92504c,
      external: 0xaf8279, externalInside: 0xc9a69d, outerSkin: 0xb2917f,
      prostate: 0xb9856d, prostateLine: 0x9d6e62,
      uterus: 0xa96762, uterineWall: 0x955c52, uterusInside: 0x683438, uterusFold: 0xa36963,
      ovary: 0xbe917e, urethra: 0x90635c, lumen: 0x633d3b,
      vessel: 0x99524d, vesselCool: 0x815c65, floor: 0x963f36, tendon: 0xbd9077
    };
    const tissueType = {
      fascia: 'fascia', fasciaEdge: 'fascia', fat: 'fat', fatDepth: 'fat',
      bone: 'bone', cortex: 'bone', marrow: 'bone', cartilage: 'fascia',
      bladder: 'viscera', bladderWall: 'viscera', bladderInside: 'mucosa', bladderFold: 'mucosa',
      rectum: 'viscera', rectumInside: 'mucosa', rectumFold: 'mucosa',
      external: 'fascia', externalInside: 'viscera', outerSkin: 'fascia',
      prostate: 'viscera', prostateLine: 'mucosa',
      uterus: 'viscera', uterineWall: 'viscera', uterusInside: 'mucosa', uterusFold: 'mucosa',
      ovary: 'viscera', urethra: 'mucosa', floor: 'muscle', tendon: 'fascia'
    };
    // Each profile controls mottling, surface relief and fiber density in model space.
    const textureProfiles = {
      fascia: [.29, .008, 0, 0], fat: [.33, .015, 0, 1], bone: [.39, .016, 0, 2],
      viscera: [.31, .010, 0, 0], mucosa: [.35, .013, 0, 0], muscle: [.38, .012, 1, 0]
    };

    function tissueShader(shader, appearance) {
      shader.uniforms.tissueStyle = { value: new THREE.Vector4(...appearance) };
      shader.vertexShader = shader.vertexShader
        .replace('#include <common>', '#include <common>\nvarying vec3 tissuePoint; varying vec2 tissueUV;')
        .replace('#include <begin_vertex>', '#include <begin_vertex>\ntissuePoint = position; tissueUV = uv;');
      shader.fragmentShader = shader.fragmentShader.replace('#include <common>', `
        #include <common>
        varying vec3 tissuePoint;
        varying vec2 tissueUV;
        uniform vec4 tissueStyle;

        float grainHash(vec3 p) {
          p = fract(p * 0.3183099 + vec3(.17, .37, .11));
          p *= 19.0;
          return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
        }

        float tissueNoise(vec3 p) {
          vec3 cell = floor(p);
          vec3 f = fract(p);
          f = f * f * (3.0 - 2.0 * f);
          vec3 x = vec3(1, 0, 0), y = vec3(0, 1, 0), z = vec3(0, 0, 1);
          return mix(mix(mix(grainHash(cell), grainHash(cell + x), f.x),
                         mix(grainHash(cell + y), grainHash(cell + x + y), f.x), f.y),
                     mix(mix(grainHash(cell + z), grainHash(cell + x + z), f.x),
                         mix(grainHash(cell + y + z), grainHash(cell + x + y + z), f.x), f.y), f.z);
        }
      `).replace('#include <color_fragment>', `
        #include <color_fragment>
        vec3 p = tissuePoint + vec3(2.4, 1.7, 3.6);
        float broad = tissueNoise(p * 6.0);
        float grit = tissueNoise(p * 46.0);
        float grain = tissueNoise(p * 112.0);
        float mottle = 0.62 * broad + 0.27 * grit + 0.11 * grain - 0.47;
        float fiber = 0.0;
        if (tissueStyle.z > .5) {
          float variation = tissueNoise(vec3(tissueUV.x * 7.0, tissueUV.y * 36.0, .4));
          fiber = sin(6.2831853 * (tissueUV.y * 50.0 + .34 * variation + .13 * sin(tissueUV.x * 13.0))) * .19;
          fiber += .30 * (variation - .5);
        } else if (tissueStyle.w > .5) {
          float cells = tissueNoise(p * (tissueStyle.w > 1.5 ? 32.0 : 16.0));
          fiber = (smoothstep(.21, .56, cells) - .64) * .45;
        }
        float tissueRelief = mottle + fiber;
        diffuseColor.rgb *= 1.0 + tissueStyle.x * tissueRelief * 2.45;
      `).replace('#include <roughnessmap_fragment>', `
        #include <roughnessmap_fragment>
        roughnessFactor = clamp(roughnessFactor + (grit - .5) * .26, .24, 1.0);
      `).replace('#include <normal_fragment_maps>', `
        #include <normal_fragment_maps>
        vec3 du = dFdx(-vViewPosition), dv = dFdy(-vViewPosition);
        vec3 cu = cross(dv, normal), cv = cross(normal, du);
        float orientation = dot(du, cu);
        float bump = tissueRelief * tissueStyle.y;
        normal = normalize(abs(orientation) * normal - sign(orientation) * (dFdx(bump) * cu + dFdy(bump) * cv));
      `);
    }

    function material(role, options = {}, unlit = false) {
      const kind = tissueType[role];
      const damp = kind === 'mucosa' || kind === 'viscera';
      const Surface = unlit ? THREE.MeshBasicMaterial : damp ? THREE.MeshPhysicalMaterial : THREE.MeshStandardMaterial;
      const color = role === 'arrow' ? cssColor('--green', 'AccentColor') : tissuePigment[role];
      const finish = damp ? { clearcoat: kind === 'mucosa' ? .24 : .13, clearcoatRoughness: .34 } : {};
      const mat = new Surface({ color, ...finish, ...options });
      const appearance = textureProfiles[kind];
      if (appearance && !unlit) {
        mat.onBeforeCompile = (shader) => tissueShader(shader, appearance);
      }
      if (role === 'arrow') materials.push(mat);
      return mat;
    }

    const vertex = (x, y, z = 0) => new THREE.Vector3(x, y, z);

    function profile(path) {
      const tokens = path.match(/[MLCQZ]|-?(?:\d*\.)?\d+/g);
      const shape = new THREE.Shape();
      const commands = { M: ['moveTo', 2], L: ['lineTo', 2], C: ['bezierCurveTo', 6], Q: ['quadraticCurveTo', 4], Z: ['closePath', 0] };
      for (let i = 0; i < tokens.length;) {
        const [method, count] = commands[tokens[i++]];
        shape[method](...tokens.slice(i, i + count).map(Number));
        i += count;
      }
      return shape;
    }

    function contour(path, resolution = 76) {
      return profile(path).getSpacedPoints(resolution).slice(0, -1);
    }

    function distanceToEdge(point, ring) {
      let nearest = Infinity;
      for (let index = 0; index < ring.length; index++) {
        const a = ring[index];
        const b = ring[(index + 1) % ring.length];
        const dx = b.x - a.x;
        const dy = b.y - a.y;
        const step = THREE.MathUtils.clamp(((point.x - a.x) * dx + (point.y - a.y) * dy) / (dx * dx + dy * dy || 1), 0, 1);
        const x = point.x - a.x - dx * step;
        const y = point.y - a.y - dy * step;
        nearest = Math.min(nearest, x * x + y * y);
      }
      return Math.sqrt(nearest);
    }

    function indexedSurface(positions, indices, uvs, tones) {
      const geometry = new THREE.BufferGeometry();
      geometry.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
      geometry.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2));
      if (tones) geometry.setAttribute('color', new THREE.Float32BufferAttribute(tones, 3));
      geometry.setIndex(indices);
      geometry.computeVertexNormals();
      return geometry;
    }

    function capGeometry(outer, inner, sampleSurface) {
      let triangles = THREE.ShapeUtils.triangulateShape(outer, inner ? [inner] : []);
      const points = inner ? [...outer, ...inner] : outer.slice();
      for (let refinement = 0; refinement < 2; refinement++) {
        const edges = new Map();
        const midpoint = (a, b) => {
          const key = a < b ? `${a},${b}` : `${b},${a}`;
          if (!edges.has(key)) {
            edges.set(key, points.length);
            points.push(points[a].clone().lerp(points[b], .5));
          }
          return edges.get(key);
        };
        triangles = triangles.flatMap(([a, b, c]) => {
          const ab = midpoint(a, b), bc = midpoint(b, c), ca = midpoint(c, a);
          return [[a, ab, ca], [ab, b, bc], [ca, bc, c], [ab, bc, ca]];
        });
      }
      const positions = [], uvs = [], tones = [];
      for (const point of points) {
        const [z, tone] = sampleSurface(point);
        positions.push(point.x, point.y, z);
        uvs.push(point.x, point.y);
        tones.push(tone, tone, tone);
      }
      return indexedSurface(positions, triangles.flat(), uvs, tones);
    }

    function tissueMesh(group, geometry, role, options = {}, castsShadow = true) {
      const mesh = new THREE.Mesh(geometry, material(role, { side: THREE.DoubleSide, ...options }));
      mesh.castShadow = castsShadow;
      mesh.receiveShadow = true;
      group.add(mesh);
      return mesh;
    }

    function walls(group, ring, layers, role, roughness, castsShadow) {
      const center = ring.reduce((sum, point) => sum.add(point), new THREE.Vector2()).divideScalar(ring.length);
      const positions = [], indices = [], uvs = [];
      for (let layer = 0; layer < layers.length; layer++) {
        const [z, scale] = layers[layer];
        ring.forEach((point, index) => {
          positions.push(center.x + (point.x - center.x) * scale, center.y + (point.y - center.y) * scale, z);
          uvs.push(index / ring.length, layer / (layers.length - 1));
          if (layer < layers.length - 1) {
            const a = layer * ring.length + index;
            const b = layer * ring.length + (index + 1) % ring.length;
            indices.push(a, b, a + ring.length, b, b + ring.length, a + ring.length);
          }
        });
      }
      tissueMesh(group, indexedSurface(positions, indices, uvs), role, { roughness }, castsShadow);
    }

    function cut(group, path, style) {
      const { face, side = face, z = 0, depth = .28, bulge = .10, rollWidth = .31, roughness = .62,
        cavity, lining, cavityDepth = .19, ridge = 0, castsShadow = true } = style;
      const outer = contour(path);
      const inner = cavity ? contour(cavity, 68) : null;
      const gentleRipple = ({ x, y }) => Math.sin(x * 12 + y * 9) * Math.cos(y * 14 - x * 6);
      const cap = capGeometry(outer, inner, (point) => {
        const edgeDistance = distanceToEdge(point, outer);
        const roll = THREE.MathUtils.smoothstep(edgeDistance, 0, rollWidth);
        const innerRoll = inner ? THREE.MathUtils.smoothstep(distanceToEdge(point, inner), 0, .12) : 1;
        const surface = z + bulge * roll * innerRoll + .014 * gentleRipple(point) * roll * innerRoll;
        const tone = ridge ? 1 + ridge * Math.exp(-edgeDistance * 19) : .94 + .07 * roll;
        return [surface, tone];
      });
      tissueMesh(group, cap, face, { roughness, vertexColors: true }, castsShadow);
      walls(group, outer, [[z, 1], [z - depth * .30, 1.025], [z - depth * .72, .96], [z - depth, .87]], side, roughness, castsShadow);
      if (!inner) return;

      const end = z - cavityDepth;
      walls(group, inner, [[z, 1], [z - .055, .987], [end, 1]], lining, .57, false);
      const bowl = capGeometry(inner, null, (point) => {
        const distance = distanceToEdge(point, inner);
        const curve = THREE.MathUtils.smoothstep(distance, 0, .31);
        const ridges = Math.sin(point.y * 27 + Math.sin(point.x * 5.5) * 1.8) * .022;
        return [end + curve * (-.064 + ridges), .96 - curve * .16 + .07 * gentleRipple(point)];
      });
      tissueMesh(group, bowl, lining, { roughness: .48, vertexColors: true }, false);
    }

    function cord(group, points, radius, color, options = {}) {
      const path = new THREE.CatmullRomCurve3(points.map((point) => vertex(...point)));
      const geometry = new THREE.TubeGeometry(path, 42, radius, 9, false);
      return tissueMesh(group, geometry, color, { roughness: .66, ...options }, false);
    }

    function anatomyFrame(group, name) {
      const pelvicWall = 'M -2.48 1.88 C -2.17 1.83 -2.23 1.13 -1.94 .95 C -1.50 .69 -.90 .94 -.60 1.23 C -.15 1.61 .27 1.52 .76 1.65 C 1.22 1.76 1.39 2.22 1.87 2.25 C 2.23 2.27 2.55 1.98 2.63 1.62 C 2.79 .90 2.68 -.17 2.34 -.65 C 2.15 -.92 1.89 -1.17 1.39 -1.39 C .88 -1.65 .15 -1.68 -.44 -1.62 C -.90 -1.56 -1.39 -1.32 -1.85 -1.21 C -2.16 -1.14 -2.63 -.86 -2.69 -.48 C -2.74 -.09 -2.60 .02 -2.51 .28 C -2.41 .56 -2.56 .99 -2.58 1.32 C -2.60 1.61 -2.62 1.80 -2.48 1.88 Z';
      cut(group, pelvicWall, { face: 'fascia', side: 'fasciaEdge', z: -.72, depth: .55, bulge: .25, rollWidth: .85, castsShadow: false });
      const fatPad = 'M 2.15 1.96 C 2.49 1.91 2.64 1.51 2.62 1.02 C 2.61 .48 2.56 -.02 2.27 -.48 C 2.06 -.84 1.81 -1.10 1.39 -1.26 C 1.12 -1.43 .96 -1.31 .99 -1.11 C 1.00 -.96 1.25 -.83 1.40 -.54 C 1.72 -.19 1.80 .12 1.84 .54 C 1.92 .97 1.86 1.42 1.93 1.70 C 1.97 1.87 2.02 1.95 2.15 1.96 Z';
      cut(group, fatPad, { face: 'fat', side: 'fatDepth', z: -.43, depth: .47, bulge: .16, castsShadow: false });
      const anteriorFat = name === 'male'
        ? 'M -2.54 1.56 C -2.38 1.59 -2.30 1.31 -2.32 1.02 C -2.17 .75 -2.12 .47 -2.31 .16 C -2.39 -.07 -2.55 -.18 -2.69 -.23 C -2.84 -.24 -2.83 -.05 -2.71 .15 C -2.60 .43 -2.64 .70 -2.67 .98 C -2.68 1.24 -2.70 1.47 -2.54 1.56 Z'
        : 'M -2.52 .91 C -2.39 .95 -2.30 .71 -2.27 .48 C -2.20 .29 -2.44 .20 -2.54 -.08 C -2.68 -.45 -2.52 -.67 -2.35 -.86 C -2.16 -1.07 -2.23 -1.22 -2.42 -1.17 C -2.78 -1.07 -3.00 -.71 -3.02 -.39 C -3.06 .07 -2.80 .28 -2.73 .62 C -2.67 .80 -2.64 .90 -2.52 .91 Z';
      cut(group, anteriorFat, { face: 'fat', side: 'fatDepth', z: -.30, depth: .45, bulge: .15 });

      const sacrum = 'M 1.62 2.05 C 1.64 2.20 1.87 2.30 2.05 2.24 L 2.18 2.14 C 2.21 2.03 2.20 1.91 2.29 1.80 C 2.36 1.69 2.28 1.61 2.34 1.50 C 2.41 1.40 2.32 1.31 2.37 1.22 C 2.40 1.10 2.34 1.01 2.35 .91 C 2.34 .61 2.23 .35 2.08 .23 C 1.96 .17 1.95 .31 2.01 .43 C 2.11 .66 2.06 .78 2.10 .94 C 2.10 1.18 2.01 1.35 2.04 1.53 C 1.96 1.71 1.91 1.85 1.77 1.91 C 1.67 1.91 1.62 1.97 1.62 2.05 Z';
      cut(group, sacrum, { face: 'marrow', side: 'cortex', z: .075, depth: .54, bulge: .088, ridge: .67, roughness: .82 });
      cut(group, 'M 1.51 2.38 C 1.64 2.42 1.94 2.51 2.14 2.43 C 2.20 2.40 2.20 2.35 2.13 2.30 C 1.93 2.23 1.72 2.23 1.55 2.21 C 1.48 2.23 1.45 2.32 1.51 2.38 Z',
        { face: 'marrow', side: 'cortex', z: .069, depth: .53, bulge: .072, ridge: .55, roughness: .8 });
      cord(group, [[1.53,2.21,.105],[1.77,2.25,.13],[1.96,2.27,.132],[2.12,2.29,.096]], .023, 'cartilage');
      cut(group, 'M 2.02 .39 C 2.08 .38 2.13 .28 2.09 .18 C 2.04 .06 1.99 -.02 1.85 -.11 C 1.75 -.14 1.72 -.07 1.79 -.01 C 1.92 .11 1.90 .25 2.02 .39 Z',
        { face: 'bone', side: 'cortex', z: .047, depth: .27, bulge: .024, ridge: .38 });

      const pubis = name === 'male'
        ? 'M -2.46 .96 C -2.52 1.12 -2.31 1.13 -2.22 1.05 C -2.10 .97 -2.01 .82 -1.89 .69 C -1.77 .57 -1.72 .43 -1.74 .32 C -1.80 .18 -1.94 .28 -2.03 .34 C -2.22 .47 -2.28 .63 -2.37 .75 C -2.42 .82 -2.45 .91 -2.46 .96 Z'
        : 'M -2.62 .31 C -2.46 .43 -2.25 .25 -2.12 .15 C -1.97 .05 -1.93 -.03 -1.81 -.18 C -1.72 -.29 -1.71 -.44 -1.82 -.49 C -1.93 -.55 -2.09 -.49 -2.26 -.41 C -2.40 -.33 -2.55 -.19 -2.61 -.03 C -2.65 .12 -2.72 .23 -2.62 .31 Z';
      cut(group, pubis, { face: 'marrow', side: 'cortex', z: .14, depth: .55, bulge: .125, ridge: .71, roughness: .79 });

      cord(group, [[1.77,1.86,-.18],[1.62,1.59,-.11],[1.72,1.25,-.05],[1.78,.91,-.05],[1.65,.47,-.05],[1.44,.12,-.11],[1.21,-.19,-.14]], .028, 'vessel');
      cord(group, [[1.63,1.64,-.21],[1.48,1.45,-.15],[1.42,1.12,-.12],[1.24,.84,-.09],[1.03,.58,-.10]], .019, 'vesselCool');
      cord(group, [[1.75,1.04,-.06],[1.56,.94,-.012],[1.46,.74,-.036],[1.31,.62,-.04]], .016, 'vessel');
    }

    function bladder(group, name) {
      const pocket = new THREE.Group();
      cut(pocket, 'M -1.78 1.25 C -1.86 1.49 -1.76 1.68 -1.57 1.79 C -1.38 1.91 -1.15 1.93 -.94 1.89 C -.67 1.87 -.38 1.83 -.17 1.70 C .04 1.59 .20 1.38 .11 1.13 C .02 .89 -.24 .91 -.44 .80 C -.62 .73 -.57 .54 -.71 .51 C -.86 .49 -.81 .73 -1.07 .80 C -1.37 .84 -1.70 1.01 -1.78 1.25 Z',
        { face: 'bladder', side: 'bladderWall', z: .29, depth: .81, bulge: .07, roughness: .46, cavityDepth: .255,
          cavity: 'M -1.60 1.33 C -1.61 1.48 -1.54 1.60 -1.39 1.66 C -1.20 1.77 -.98 1.73 -.79 1.69 C -.56 1.67 -.31 1.61 -.14 1.47 C -.02 1.37 -.03 1.24 -.12 1.15 C -.24 1.04 -.53 1.04 -.64 .89 Q -.72 .83 -.75 .87 C -.80 .97 -.98 .94 -1.14 1.01 C -1.38 1.08 -1.56 1.17 -1.60 1.33 Z',
          lining: 'bladderInside' });
      for (let i = 0; i < 10; i++) {
        const x = -1.45 + i * .139;
        const y = 1.32 + .13 * Math.sin(i * .36);
        const shift = Math.sin(i * 2.4) * .08;
        cord(pocket, [[x - .037,y + .11,.052],[x + shift,y + .036,.012],[x + .033,y - .041,-.004],[x + .097 + shift,y - .157,.034]],
          .013 + .004 * Math.sin(i * 1.8), 'bladderFold');
      }
      if (name === 'female') {
        pocket.scale.set(.89, .83, 1);
        pocket.rotation.z = -.12;
        pocket.position.set(-.49, -.67, -.02);
      }
      group.add(pocket);
    }

    function rectum(group) {
      cut(group, 'M .96 2.05 C 1.05 2.19 1.27 2.25 1.42 2.12 C 1.64 1.96 1.65 1.72 1.62 1.47 C 1.65 1.28 1.75 1.09 1.65 .87 C 1.61 .73 1.49 .65 1.48 .48 C 1.43 .23 1.25 .09 1.17 -.11 C 1.09 -.29 1.08 -.46 1.19 -.66 C 1.30 -.84 1.26 -1.02 1.12 -1.01 C .96 -.99 .88 -.80 .82 -.57 C .75 -.35 .79 -.09 .90 .14 C 1.01 .35 1.05 .47 1.01 .65 C .94 .85 .91 1.09 .98 1.30 C 1.01 1.46 .96 1.63 .93 1.73 C .88 1.86 .91 1.98 .96 2.05 Z',
        { face: 'rectum', side: 'rectumFold', z: .21, depth: .65, bulge: .086, roughness: .49, cavityDepth: .15,
          cavity: 'M 1.04 2.01 C 1.12 2.14 1.31 2.11 1.43 1.99 C 1.58 1.79 1.50 1.58 1.51 1.44 C 1.55 1.24 1.63 1.07 1.55 .91 C 1.46 .76 1.34 .67 1.37 .51 C 1.31 .26 1.19 .18 1.06 -.09 C .96 -.29 .98 -.48 1.07 -.68 C 1.14 -.83 1.14 -.93 1.08 -.91 C .98 -.83 .93 -.70 .88 -.50 C .86 -.30 .89 -.08 .97 .09 C 1.09 .35 1.19 .51 1.12 .70 C 1.01 .93 1.02 1.09 1.08 1.29 C 1.15 1.49 1.02 1.66 1.01 1.79 C .99 1.87 1.00 1.95 1.04 2.01 Z', lining: 'rectumInside' });
      const folds = [[[1.09,1.70],[1.20,1.64],[1.34,1.66],[1.47,1.72]],[[1.12,1.24],[1.23,1.20],[1.35,1.26],[1.50,1.31]],[[1.05,1.02],[1.21,.96],[1.38,1.02],[1.53,1.06]],[[1.14,.70],[1.24,.65],[1.38,.71],[1.49,.80]],[[1.07,.39],[1.16,.34],[1.26,.41],[1.36,.46]]];
      folds.forEach((fold) => cord(group, fold.map(([x, y], index) => [x, y, index === 0 ? .10 : .062]), .027, 'rectumFold'));
    }

    function maleOrgans(group) {
      const outer = 'M -1.00 -.35 C -1.59 -.20 -2.12 -.24 -2.54 -.62 C -2.81 -.87 -2.92 -1.20 -2.92 -1.55 C -2.91 -1.83 -3.09 -1.98 -2.94 -2.10 C -2.78 -2.22 -2.54 -2.06 -2.47 -1.91 C -2.35 -1.68 -2.52 -1.40 -2.34 -1.14 C -2.22 -.99 -2.01 -.94 -1.93 -.99 C -1.80 -1.09 -2.01 -1.51 -2.05 -1.82 C -2.09 -2.22 -1.84 -2.43 -1.53 -2.38 C -1.21 -2.34 -1.03 -2.07 -1.09 -1.70 C -1.15 -1.36 -1.34 -1.17 -1.15 -.92 C -.99 -.73 -.78 -.62 -1.00 -.35 Z';
      cut(group, outer, { face: 'external', side: 'outerSkin', z: -.16, depth: .47, bulge: .115, roughness: .70 });
      const prostate = 'M -1.09 .52 C -.91 .68 -.82 .56 -.63 .58 C -.44 .61 -.20 .58 -.17 .42 C -.14 .29 -.24 .22 -.34 .14 C -.46 .02 -.53 -.09 -.70 -.078 C -.88 -.07 -.95 .02 -1.02 .13 C -1.13 .28 -1.22 .41 -1.09 .52 Z';
      cut(group, prostate, { face: 'prostate', side: 'prostateLine', z: .31, depth: .59, bulge: .144, roughness: .56, ridge: .13 });
      for (let i = 0; i < 6; i++) {
        const x = -.97 + i * .115;
        const y = .27 + .09 * Math.sin(i * 2.33);
        cord(group, [[x -.05,y+.055,.393],[x + .023,y,.424],[x - .012,y-.083,.402]], .011, 'prostateLine');
      }
      const urethra = [[-.72,.71,.103],[-.72,.52,.338],[-.70,.23,.462],[-.72,-.06,.35],[-.88,-.27,.19],[-1.58,-.37,.10],[-2.10,-.53,.07],[-2.46,-.83,.001],[-2.62,-1.26,-.024],[-2.66,-1.66,-.045],[-2.86,-2.00,-.065]];
      cord(group, urethra, .037, 'urethra');
      cord(group, urethra.map(([x, y, z]) => [x, y, z + .028]), .018, 'lumen');
    }

    function femaleOrgans(group) {
      const uterus = 'M -1.04 1.40 C -1.15 1.69 -.78 2.00 -.34 1.95 C .09 1.92 .46 1.76 .66 1.48 C .87 1.18 .70 .90 .54 .68 C .46 .52 .44 .43 .33 .42 C .15 .41 .10 .68 -.03 .79 C -.27 .98 -.48 .88 -.72 .98 C -.87 1.04 -.97 1.16 -1.04 1.40 Z';
      const vagina = 'M .35 .65 C .53 .73 .66 .60 .63 .43 C .58 .22 .39 -.05 .22 -.25 C .03 -.52 -.06 -.78 -.22 -1.08 C -.31 -1.26 -.48 -1.32 -.52 -1.18 C -.52 -1.01 -.37 -.73 -.25 -.51 C -.13 -.30 -.08 -.06 .03 .14 C .17 .40 .20 .57 .35 .65 Z';
      cut(group, vagina, { face: 'uterineWall', side: 'uterusFold', z: .192, depth: .45, bulge: .062, roughness: .51, cavityDepth: .11,
        cavity: 'M .40 .49 C .46 .54 .52 .48 .47 .38 C .38 .18 .21 -.07 .05 -.30 C -.12 -.53 -.20 -.83 -.35 -1.09 Q -.44 -1.20 -.38 -1.00 C -.29 -.73 -.21 -.54 -.08 -.29 C .08 -.03 .23 .31 .40 .49 Z', lining: 'uterusInside' });
      for (let index = 0; index < 7; index++) {
        const step = index / 6;
        const x = .34 - step * .62;
        const y = .34 - step * 1.20;
        cord(group, [[x - .036,y + .035,.132],[x,y + .02,.111],[x + .042,y,.123]], .011, 'uterusFold');
      }
      cut(group, uterus, { face: 'uterus', side: 'uterineWall', z: .30, depth: .84, bulge: .14, roughness: .54, cavityDepth: .108,
        cavity: 'M -.87 1.45 C -.70 1.56 -.43 1.55 -.21 1.48 C .106 1.38 .43 1.14 .45 .90 C .44 .78 .35 .70 .35 .61 C .27 .77 .19 .96 .05 1.10 C -.12 1.26 -.30 1.35 -.53 1.36 C -.73 1.38 -.87 1.39 -.87 1.45 Z', lining: 'uterusInside' });
      cord(group, [[-.80,1.435,.237],[-.47,1.457,.234],[-.17,1.375,.233],[.12,1.177,.237],[.31,.918,.235],[.353,.715,.232]], .019, 'uterusFold');
      cord(group, [[-.76,1.70,-.06],[-.90,1.80,-.11],[-1.09,2.09,-.14],[-1.01,2.28,-.17],[-.79,2.33,-.19],[-.57,2.32,-.22],[-.39,2.21,-.23],[-.26,2.16,-.24]], .046, 'uterineWall');
      const ovary = 'M -.21 2.19 C -.03 2.25 .17 2.20 .19 2.06 C .21 1.95 .04 1.90 -.08 1.92 C -.24 1.93 -.34 2.00 -.32 2.09 C -.31 2.13 -.26 2.18 -.21 2.19 Z';
      cut(group, ovary, { face: 'ovary', side: 'uterusFold', z: -.135, depth: .36, bulge: .073, roughness: .62 });
      const urethra = [[-1.11,.02,.167],[-1.10,-.15,.194],[-1.16,-.34,.24],[-1.24,-.55,.239],[-1.34,-.76,.215]];
      cord(group, urethra, .039, 'urethra');
      cord(group, urethra.map(([x, y, z]) => [x, y, z + .032]), .014, 'lumen');
    }

    function muscleBand(group, controls, broad, liftWeight) {
      const curve = new THREE.CatmullRomCurve3(controls.map((point) => vertex(...point)));
      const longitudinal = 68;
      const radial = 28;
      const positions = [];
      const indices = [];
      const uvs = [];
      const pointOnBand = (t, rotation) => {
        const center = curve.getPoint(t);
        const tangent = curve.getTangent(t);
        const taper = .22 + .78 * Math.pow(Math.sin(Math.PI * t), .84);
        const variation = 1 + .065 * Math.cos(rotation * 3 + t * 8) + .037 * Math.sin(t * 26 + rotation * 5);
        const normalOffset = .142 * taper * variation * Math.sin(rotation);
        return vertex(center.x - tangent.y * normalOffset, center.y + tangent.x * normalOffset,
          center.z + broad * taper * variation * Math.cos(rotation));
      };

      for (let step = 0; step <= longitudinal; step++) {
        for (let segment = 0; segment <= radial; segment++) {
          const point = pointOnBand(step / longitudinal, 2 * Math.PI * segment / radial);
          positions.push(point.x, point.y, point.z);
          uvs.push(step / longitudinal, segment / radial);
          if (step === longitudinal || segment === radial) continue;
          const a = step * (radial + 1) + segment;
          const b = a + 1;
          indices.push(a, a + radial + 1, b, b, a + radial + 1, b + radial + 1);
        }
      }
      const geometry = indexedSurface(positions, indices, uvs);
      geometry.attributes.position.setUsage(THREE.DynamicDrawUsage);
      tissueMesh(group, geometry, 'floor', { roughness: .59 });
      return { geometry, liftWeight, rest: geometry.attributes.position.array.slice() };
    }

    const sagittalLabels = {
      male: [
        ['膀胱', -1.13, 1.39, .049, 'left', .247],
        ['前列腺', -.88, .28, .405, 'left', .444],
        ['尿道', -2.49, -.89, .046, 'left', .650],
        ['直肠', 1.33, 1.24, .089, 'right', .321],
        ['肛门', 1.12, -.96, .135, 'right', .638],
        ['盆底肌', -.37, -.75, .58, 'right', .802, true]
      ],
      female: [
        ['子宫', -.53, 1.58, .43, 'left', .244],
        ['膀胱', -1.50, .65, .104, 'left', .420],
        ['尿道', -1.31, -.71, .258, 'left', .631],
        ['直肠', 1.32, 1.25, .095, 'right', .314],
        ['阴道', .14, -.16, .19, 'right', .550],
        ['盆底肌', .50, -.755, .57, 'right', .782, true]
      ]
    };

    function model(name) {
      const group = new THREE.Group();
      anatomyFrame(group, name);
      const deep = muscleBand(group, [[-1.94,.21,-.29],[-1.46,-.37,-.43],[-.84,-.68,-.58],[-.08,-.86,-.64],[.80,-.72,-.64],[1.44,-.42,-.48],[1.83,-.03,-.31]], .30, .85);
      rectum(group);
      bladder(group, name);
      if (name === 'male') maleOrgans(group);
      else femaleOrgans(group);

      const front = name === 'male'
        ? [muscleBand(group, [[-1.99,.32,-.07],[-1.61,-.26,.13],[-1.02,-.57,.24],[-.37,-.75,.25],[.29,-.81,.20],[.63,-.77,.09],[.88,-.57,.035]], .35, 1)]
        : [muscleBand(group, [[-2.09,-.27,-.19],[-1.65,-.44,.08],[-1.21,-.55,.14],[-.76,-.62,.09],[-.50,-.69,-.08]], .27, .8),
           muscleBand(group, [[-.17,-.52,-.15],[.16,-.66,.12],[.49,-.755,.235],[.72,-.71,.12],[.88,-.54,-.025]], .34, 1)];
      const posterior = muscleBand(group, [[1.14,-.72,-.01],[1.35,-.52,.19],[1.57,-.29,.23],[1.74,.04,.185],[1.91,.31,.022],[2.025,.46,-.12]], .295, .62);
      cord(group, [[1.92,.31,.05],[2.00,.38,.012],[2.01,.48,-.025]], .029, 'tendon');

      const arrows = [name === 'male' ? -.45 : .43].map((x) => {
        const arrow = new THREE.Group();
        const mat = material('arrow', { transparent: true, opacity: 0, depthWrite: false, toneMapped: false }, true);
        const shaft = new THREE.Mesh(new THREE.CylinderGeometry(.011, .011, .213, 10), mat);
        const head = new THREE.Mesh(new THREE.ConeGeometry(.054, .10, 16), mat);
        shaft.position.y = .106;
        head.position.y = .241;
        arrow.add(shaft, head);
        arrow.position.set(x, -1.44, .69);
        group.add(arrow);
        return { arrow, mat, initialY: arrow.position.y };
      });

      pivot.add(group);
      return { group, muscles: [deep, ...front, posterior], arrows, lastLift: -1 };
    }

    const models = { male: model('male'), female: model('female') };
    const saved = window.PelvicAssets.readPreference('motion');
    let selected = saved.model === 'female' ? 'female' : 'male';
    let yaw = Number.isFinite(saved.yaw) ? THREE.MathUtils.clamp(saved.yaw, -44, 44) : 18;
    let pitch = .072;
    let elapsed = reducedMotion.matches ? 2.65 : 0;
    let running = !reducedMotion.matches;
    let width = 0;
    let height = 0;
    let frame = 0;
    let lastTime = null;
    let annotations = [];
    const projected = new THREE.Vector3();
    const svgNS = 'http://www.w3.org/2000/svg';

    function setModel(name) {
      if (selected === name && annotations.length) return;
      selected = name;
      Object.entries(models).forEach(([key, view]) => { view.group.visible = key === name; });
      for (const button of modelButtons) {
        const active = button.dataset.model === name;
        button.classList.toggle('btn-primary', active);
        button.setAttribute('aria-pressed', String(active));
      }
      canvas.setAttribute('aria-label', `${name === 'male' ? '男性' : '女性'}骨盆立体剖面，标示${sagittalLabels[name].map(([label]) => label).join('、')}。可观察盆底肌提拉与放松。`);
      labels.replaceChildren();
      leaders.replaceChildren();
      annotations = sagittalLabels[name].map(([text, x, y, z, side, row, isFloor = false]) => {
        const label = document.createElement('span');
        const line = document.createElementNS(svgNS, 'polyline');
        const point = document.createElementNS(svgNS, 'circle');
        label.textContent = text;
        label.style.top = `${100 * row}%`;
        label.style[side] = '1%';
        point.setAttribute('r', isFloor ? 3.3 : 2.45);
        if (isFloor) [label, line, point].forEach((element) => element.setAttribute('data-floor', ''));
        labels.append(label);
        leaders.append(line, point);
        return { label, line, point, x, y, z, side, row, isFloor };
      });
      requestFrame();
    }

    function contractionAt(time) {
      if (time < .8) return [0, '放松'];
      if (time < 2.55) return [THREE.MathUtils.smootherstep(time, .8, 2.55), '向上提拉'];
      if (time < 3.35) return [1, '提拉位置'];
      if (time < 5.65) return [1 - THREE.MathUtils.smootherstep(time, 3.35, 5.65), '缓慢回落'];
      return [0, '放松'];
    }

    function floorWeight(x) {
      return Math.pow(Math.max(0, 1 - ((x - .03) / (x > .03 ? 1.94 : 1.98)) ** 2), 1.15);
    }

    const floorHeight = .342;
    const floorShortening = .091;

    function deform(view, contraction, liftPhase) {
      if (contraction !== view.lastLift) {
        view.lastLift = contraction;
        for (const { rest, geometry, liftWeight } of view.muscles) {
          const positions = geometry.attributes.position;
          for (let i = 0; i < rest.length; i += 3) {
            const x = rest[i];
            const lift = contraction * liftWeight * floorWeight(x);
            positions.setXYZ(i / 3, x - floorShortening * lift, rest[i + 1] + floorHeight * lift, rest[i + 2] * (1 - .093 * lift));
          }
          positions.needsUpdate = true;
          geometry.computeVertexNormals();
        }
      }
      for (const { arrow, mat, initialY } of view.arrows) {
        arrow.visible = liftPhase > 0;
        arrow.position.y = initialY + .252 * contraction;
        mat.opacity = liftPhase;
      }
    }

    function draw(now) {
      frame = 0;
      if (!width || !height) return;
      if (running && lastTime !== null) elapsed = (elapsed + Math.min((now - lastTime) / 1000, .1)) % 6.4;
      lastTime = running ? now : null;
      const [lift, phaseName] = contractionAt(elapsed);
      if (phaseText.textContent !== phaseName) phaseText.textContent = phaseName;
      phaseLabel.toggleAttribute('data-active', lift > .02);
      const rise = elapsed > .8 && elapsed < 3.35
        ? Math.min(THREE.MathUtils.smoothstep(elapsed, .8, 1.32), 1 - THREE.MathUtils.smoothstep(elapsed, 2.77, 3.35)) * .91
        : 0;

      const current = models[selected];
      deform(current, lift, rise);
      pivot.rotation.set(pitch, THREE.MathUtils.degToRad(yaw), 0, 'YXZ');
      pivot.updateMatrixWorld(true);
      renderer.render(scene, camera);

      for (const { label, line, point, x, y, z, side, row, isFloor } of annotations) {
        const delta = isFloor ? lift * floorWeight(x) : 0;
        projected.set(x - floorShortening * delta, y + floorHeight * delta, z * (1 - .093 * delta)).applyMatrix4(pivot.matrixWorld).project(camera);
        const px = (projected.x + 1) * width / 2;
        const py = (1 - projected.y) * height / 2;
        const direction = side === 'left' ? 1 : -1;
        const start = side === 'left' ? width * .01 + label.offsetWidth + 3 : width * .99 - label.offsetWidth - 3;
        const end = start + direction * Math.min(36, width * .052);
        const labelY = row * height;
        line.setAttribute('points', `${start},${labelY} ${end},${labelY} ${px},${py}`);
        point.setAttribute('cx', px);
        point.setAttribute('cy', py);
      }
      if (running) requestFrame();
    }

    function requestFrame() {
      if (!frame) frame = requestAnimationFrame(draw);
    }

    function resize() {
      const bounds = stage.getBoundingClientRect();
      width = Math.round(bounds.width);
      height = Math.round(bounds.height);
      if (!width || !height) return;
      const aspect = width / height;
      const halfHeight = Math.max(5.62, 7.38 / aspect) / 2;
      camera.left = -halfHeight * aspect;
      camera.right = halfHeight * aspect;
      camera.top = halfHeight;
      camera.bottom = -halfHeight;
      camera.updateProjectionMatrix();
      renderer.setSize(width, height, false);
      leaders.setAttribute('viewBox', `0 0 ${width} ${height}`);
      requestFrame();
    }

    function remember() {
      window.PelvicAssets.savePreference('motion', { model: selected, yaw });
    }

    function updateTheme() {
      const annotationColor = cssColor('--green', 'AccentColor');
      for (const mat of materials) mat.color.copy(annotationColor);
      requestFrame();
    }

    for (const button of modelButtons) button.addEventListener('click', () => {
      setModel(button.dataset.model);
      remember();
    });
    angle.addEventListener('input', () => {
      yaw = Number(angle.value);
      requestFrame();
    });
    angle.addEventListener('change', remember);

    let gesture;
    canvas.addEventListener('pointerdown', (event) => {
      if (!event.isPrimary || event.button !== 0) return;
      gesture = { id: event.pointerId, x: event.clientX, y: event.clientY };
      canvas.setPointerCapture(event.pointerId);
      canvas.toggleAttribute('data-dragging', true);
    });
    canvas.addEventListener('pointermove', (event) => {
      if (event.pointerId !== gesture?.id) return;
      yaw = THREE.MathUtils.clamp(yaw + (event.clientX - gesture.x) * .34, -44, 44);
      pitch = THREE.MathUtils.clamp(pitch + (event.clientY - gesture.y) * .0044, -.23, .27);
      gesture.x = event.clientX;
      gesture.y = event.clientY;
      angle.value = Math.round(yaw);
      requestFrame();
    });
    canvas.addEventListener('lostpointercapture', () => {
      gesture = null;
      canvas.removeAttribute('data-dragging');
      remember();
    });

    matchMedia('(prefers-color-scheme: dark)').addEventListener('change', updateTheme);
    new MutationObserver(updateTheme).observe(document.documentElement, { attributes: true, attributeFilter: ['class', 'style', 'data-theme'] });
    reducedMotion.addEventListener('change', event => {
      if (renderer.getContext().isContextLost()) return;
      running = !event.matches;
      elapsed = event.matches ? 2.65 : 0;
      lastTime = null;
      requestFrame();
    });
    document.addEventListener('visibilitychange', () => { lastTime = null; });
    new ResizeObserver(resize).observe(stage);
    canvas.addEventListener('webglcontextlost', () => {
      running = false;
      cancelAnimationFrame(frame);
      frame = 0;
      angle.disabled = true;
      root.removeAttribute('data-ready');
      message.textContent = '立体剖面预览已中断。';
    });

    angle.value = Math.round(yaw);
    setModel(selected);
    resize();
    angle.disabled = false;
    root.toggleAttribute('data-ready', true);
  }
})();
})();
