const shoulderIcons = {
  back: 'M19 12H5m6-6-6 6 6 6',
  next: 'M5 12h14m-6-6 6 6-6 6',
  chevron: 'm9 6 6 6-6 6',
  list: 'M9 6h11M9 12h11M9 18h11M4 6h.01M4 12h.01M4 18h.01',
  plans: 'M7.5,5.1 A2,2 0,0 1,9.3,4 H18.5 A2,2 0,0 1,20.5,6 V15.1 A2,2 0,0 1,19.4,16.9 M5.5,8 H14.5 A2,2 0,0 1,16.5,10 V18 A2,2 0,0 1,14.5,20 H5.5 A2,2 0,0 1,3.5,18 V10 A2,2 0,0 1,5.5,8 Z M7,12 H13 M7,16 H11.4',
  settings: 'M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8ZM20 12l2-1.5-1.5-3-2.5.4-1.6-1.6.4-2.5-3-1.5L12 4l-1.8-1.7-3 1.5.4 2.5L6 7.9l-2.5-.4-1.5 3L4 12l-2 1.5 1.5 3 2.5-.4 1.6 1.6-.4 2.5 3 1.5L12 20l1.8 1.7 3-1.5-.4-2.5 1.6-1.6 2.5.4 1.5-3Z',
  edit: 'm4 16-1 5 5-1L20 8l-4-4Zm10-10 4 4',
  checklist: 'M8 5H5v15h14V5h-3M9 3h6v4H9zm0 11 2 2 4-4',
  eye: 'M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6-10-6-10-6Z M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6Z',
  play: 'm9 5 11 7-11 7Z',
  pause: 'M9 5v14M15 5v14',
  stop: 'M7 7h10v10H7z',
  square: 'M5 5h14v14H5z',
  check: 'm5 12 4 4L19 6',
  cross: 'm6 6 12 12M18 6 6 18',
  question: 'M9 9a3 3 0 1 1 5 2c-1 .8-2 1.3-2 3m0 4h.01',
  select: 'M12 4a8 8 0 1 0 0 16 8 8 0 1 0 0-16Z',
  checked: 'M12 4a8 8 0 1 0 0 16 8 8 0 1 0 0-16Zm-4 8 2.5 2.5L16 9',
  choose: 'm7 12 3 3 7-7M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18',
  book: 'M12 6v15M3 4h4a5 5 0 0 1 5 4 5 5 0 0 1 5-4h4v15h-4c-2 0-4 .7-5 2-1-1.3-3-2-5-2H3Z',
  clock: 'M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18Zm0 4v5l3 2',
  plus: 'M12 5v14M5 12h14',
  trash: 'M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 10v6m4-6v6',
  unlock: 'M7 11V8a5 5 0 0 1 9-3m-11 6h14v10H5zm7 4v2',
  call: 'M5 3h3l2 5-2 2a13 13 0 0 0 6 6l2-2 5 2v3a2 2 0 0 1-2 2C10 20 4 14 3 5a2 2 0 0 1 2-2Z',
  mic: 'M9 5a3 3 0 0 1 6 0v6a3 3 0 0 1-6 0Zm-3 5v1a6 6 0 0 0 12 0v-1m-6 7v4m-3 0h6',
  headphones: 'M4 13v-1a8 8 0 1 1 16 0v1M4 13h3v6H4Zm13 0h3v6h-3Z',
  volume: 'M4 10v4h4l5 4V6l-5 4Zm12-1a4 4 0 0 1 0 6m3-8a7 7 0 0 1 0 10',
  captions: 'M3 5h18v14H3Zm8 5a2 2 0 1 0 0 4m7-4a2 2 0 1 0 0 4',
  reset: 'M4 11a8 8 0 1 1 2.7 6m-3-11v5h5',
  alert: 'M12 3 2 20h20Zm0 6v5m0 3h.01',
  rotate: 'M3 11a9 6 0 0 1 18 0c0 3.2-4 6-9 6H8m3-4-3 4 3 4',
  bed: 'M3 5v14m18 0v-7a2 2 0 0 0-2-2H9v6M3 16h18M4 11h4',
  focus: 'M3 8V3h5m8 0h5v5m0 8v5h-5m-8 0H3v-5m9-7v6m-3-3h6',
  devices: 'M3 5h18v12H3Zm5 16h8m-4-4v4',
  link: 'M7 17 17 7m-8 0h8v8',
};

function shoulderGlyph(kind) {
  const ns = 'http://www.w3.org/2000/svg';
  const svg = document.createElementNS(ns,'svg');
  const path = document.createElementNS(ns,'path');
  svg.setAttribute('viewBox','0 0 24 24');
  svg.setAttribute('aria-hidden','true');
  svg.setAttribute('focusable','false');
  path.setAttribute('d',shoulderIcons[kind] ?? shoulderIcons.next);
  svg.append(path);
  return svg;
}

function shoulderLabelControl(control, label) {
  control.setAttribute('aria-label',label);
  control.title=label;
}

function shoulderIcon(label, kind, activate) {
  const control = button('',activate,'sc-icon-button');
  shoulderLabelControl(control,label);
  control.append(shoulderGlyph(kind));
  return control;
}

function shoulderActionRow(label, kind, activate) {
  const row=node('div','','sc-action-row');
  const caption=node('span','','sc-action-label');
  caption.append(node('span',label));
  const control=shoulderIcon(label,kind,activate);
  row.append(caption,control);
  shoulderCell(row,control);
  return row;
}

function shoulderCell(cell, primary) {
  cell.classList.add('sc-clickable-cell');
  cell.addEventListener('click',event=>{
    if (event.defaultPrevented || event.target.closest('button, a, input, label')) return;
    primary.click();
  });
}
