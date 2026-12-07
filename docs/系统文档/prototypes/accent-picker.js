  function setAccentColor(el, color, dark, glow, soft, name) {
    document.querySelectorAll('.color-dot').forEach(d => d.classList.remove('active'));
    el.classList.add('active');
    const root = document.documentElement;
    root.style.setProperty('--accent', color);
    root.style.setProperty('--accent-dark', dark);
    root.style.setProperty('--accent-glow', glow);
    root.style.setProperty('--accent-soft', soft);
    remember('accent', {id: el.id, color, dark, glow, soft, name});
    logAction(`已应用主题色 ${name} ${color}`);
  }
  const accentHues = [0, 28, 54, 79, 108, 145, 173, 200, 225, 250, 281, 320];
  const accentSwatches = [
    ...[255, 234, 212, 189, 166, 143, 120, 96, 72, 48, 24, 0].map(value => toAccentHex([value, value, value])),
    ...[[0.19, 1], [0.39, 0.99], [0.58, 0.96], [0.78, 0.88],
      [0.93, 0.84], [0.96, 0.64], [0.98, 0.43], [1, 0.23]
    ].flatMap(([brightness, saturation]) => accentHues.map(hue => toAccentHex(accentRgbFromHsv(hue, saturation, brightness)))),
  ];
  const accentPickerModes = ['palette', 'wheel', 'rgb'];
  const accentPicker = {color: [16, 185, 129], hue: 0, saturation: 0, brightness: 1, saved: null};

  function toAccentHex(rgb) {
    return rgb.map(value => value.toString(16).padStart(2, '0')).join('').toUpperCase();
  }
  function fromAccentHex(hex) {
    const value = hex.replace(/^#/, '');
    return [0, 2, 4].map(index => parseInt(value.slice(index, index + 2), 16));
  }
  function accentRgbText(rgb) { return `rgb(${rgb.join(',')})`; }

  function openCustomAccent() {
    const palette = document.getElementById('accent-palette-colors');
    if (!palette.hasChildNodes()) {
      accentSwatches.forEach(hex => {
        const button = document.createElement('button');
        button.type = 'button';
        button.style.background = `#${hex}`;
        button.dataset.hex = hex;
        button.setAttribute('aria-label', `#${hex}`);
        button.addEventListener('click', () => setAccentPickerRgb(fromAccentHex(hex)));
        palette.append(button);
      });
    }
    const accent = getComputedStyle(document.documentElement).getPropertyValue('--accent').trim();
    setAccentPickerRgb(fromAccentHex(accentPicker.saved || accent));
    setAccentPickerMode('palette');
    showOverlay('modal-custom-accent');
    document.getElementById('accent-tab-palette').focus();
  }
  function closeCustomAccent() {
    hideOverlay('modal-custom-accent');
    document.getElementById('custom-accent-dot').focus();
  }
  function setAccentPickerMode(mode) {
    accentPickerModes.forEach(item => {
      document.getElementById(`accent-tab-${item}`).setAttribute('aria-selected', String(item === mode));
      document.getElementById(`accent-pane-${item}`).hidden = item !== mode;
    });
  }
  function setAccentPickerRgb(rgb, editedField = null) {
    accentPicker.color = rgb;
    const [r, g, b] = rgb.map(value => value / 255);
    const maximum = Math.max(r, g, b);
    const delta = maximum - Math.min(r, g, b);
    if (delta > 0) {
      let hue;
      if (maximum === r) hue = (g - b) / delta;
      else if (maximum === g) hue = 2 + (b - r) / delta;
      else hue = 4 + (r - g) / delta;
      accentPicker.hue = (hue * 60 + 360) % 360;
    }
    if (maximum > 0) accentPicker.saturation = delta / maximum;
    accentPicker.brightness = maximum;
    renderAccentPicker(editedField);
  }
  function accentRgbFromHsv(hue, saturation, brightness) {
    return [5, 3, 1].map(offset => {
      const step = (offset + hue / 60) % 6;
      return Math.round(255 * (brightness - brightness * saturation * Math.max(0, Math.min(step, 4 - step, 1))));
    });
  }
  function updateAccentFromWheel() {
    accentPicker.color = accentRgbFromHsv(accentPicker.hue, accentPicker.saturation, accentPicker.brightness);
    renderAccentPicker();
  }
  function selectAccentWheel(event) {
    if (event.type === 'pointerdown') event.currentTarget.setPointerCapture(event.pointerId);
    else if (!event.currentTarget.hasPointerCapture(event.pointerId)) return;
    const bounds = event.currentTarget.getBoundingClientRect();
    const x = (event.clientX - bounds.left) / bounds.width * 2 - 1;
    const y = (event.clientY - bounds.top) / bounds.height * 2 - 1;
    accentPicker.hue = (Math.atan2(y, x) * 180 / Math.PI + 360) % 360;
    accentPicker.saturation = Math.min(1, Math.hypot(x, y));
    updateAccentFromWheel();
  }
  function adjustAccentWheel(event) {
    if (event.key === 'ArrowLeft') accentPicker.hue = (accentPicker.hue + 355) % 360;
    else if (event.key === 'ArrowRight') accentPicker.hue = (accentPicker.hue + 5) % 360;
    else if (event.key === 'ArrowUp') accentPicker.saturation = Math.min(1, accentPicker.saturation + 0.05);
    else if (event.key === 'ArrowDown') accentPicker.saturation = Math.max(0, accentPicker.saturation - 0.05);
    else return;
    event.preventDefault();
    updateAccentFromWheel();
  }
  function setAccentBrightness(value) {
    accentPicker.brightness = Number(value) / 100;
    updateAccentFromWheel();
  }
  function setAccentChannel(index, input) {
    if (!/^\d{1,3}$/.test(input.value) || Number(input.value) > 255) return;
    const rgb = accentPicker.color.slice();
    rgb[index] = Number(input.value);
    setAccentPickerRgb(rgb, input);
  }
  function setAccentHex(input) {
    if (/^#?[0-9a-f]{6}$/i.test(input.value)) setAccentPickerRgb(fromAccentHex(input.value), input);
  }
  function renderAccentPicker(editedField) {
    const rgb = accentPicker.color;
    const color = accentRgbText(rgb);
    const hex = toAccentHex(rgb);
    document.getElementById('accent-preview-swatch').style.background = color;
    document.getElementById('accent-hue-wheel').style.setProperty('--wheel-dim', 1 - accentPicker.brightness);
    const angle = accentPicker.hue * Math.PI / 180;
    const marker = document.getElementById('accent-wheel-marker');
    marker.style.left = `${50 + Math.cos(angle) * accentPicker.saturation * 50}%`;
    marker.style.top = `${50 + Math.sin(angle) * accentPicker.saturation * 50}%`;
    marker.style.background = color;
    const brightness = document.getElementById('accent-brightness');
    brightness.value = accentPicker.brightness * 100;
    brightness.style.setProperty('--thumb', color);
    const brightest = accentRgbText(accentRgbFromHsv(accentPicker.hue, accentPicker.saturation, 1));
    brightness.style.setProperty('--track', `linear-gradient(to right, black, ${brightest})`);
    document.getElementById('accent-brightness-value').textContent = `${Math.round(accentPicker.brightness * 100)}%`;
    rgb.forEach((value, index) => {
      const slider = document.getElementById(`accent-channel-${index}`);
      const field = document.getElementById(`accent-number-${index}`);
      const start = rgb.slice();
      const end = rgb.slice();
      start[index] = 0;
      end[index] = 255;
      slider.value = value;
      slider.style.setProperty('--thumb', color);
      slider.style.setProperty('--track', `linear-gradient(to right, ${accentRgbText(start)}, ${accentRgbText(end)})`);
      if (field !== editedField) field.value = value;
    });
    const hexField = document.getElementById('custom-accent-input');
    if (hexField !== editedField) hexField.value = hex;
    document.querySelectorAll('#accent-palette-colors button').forEach(button => {
      button.setAttribute('aria-pressed', String(button.dataset.hex === hex));
    });
  }
  function applyCustomAccent() {
    const dot = document.getElementById('custom-accent-dot');
    const rgb = accentPicker.color;
    const color = `#${toAccentHex(rgb)}`;
    const dark = accentRgbText(rgb.map(channel => Math.round(channel * 0.8)));
    accentPicker.saved = color;
    remember('custom-accent', color);
    dot.style.background = color;
    setAccentColor(dot, color, dark, `rgba(${rgb.join(',')},0.28)`, `rgba(${rgb.join(',')},0.14)`, '自定义');
    closeCustomAccent();
  }

