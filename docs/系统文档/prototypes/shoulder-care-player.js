const shoulderPlayer = (() => {
  let context;
  let channel;
  const sources = new Map();
  const decoded = new Map();

  async function openAudio() {
    if (!context) {
      context = new AudioContext();
      channel = context.createGain();
      channel.connect(context.destination);
    }
    if (context.state !== 'running') await context.resume();
  }

  function stop(owner='shoulder') {
    for (const [source, sourceOwner] of sources) {
      if (owner!==sourceOwner) continue;
      source.onended = null;
      try { source.stop(); } catch { /* A cue may already have ended. */ }
      source.disconnect();
      sources.delete(source);
    }
  }

  function clip(key, profile) {
    const id = (profile ?? 'tone') + '/' + key;
    if (!decoded.has(id)) {
      const b64 = profile ? (shoulderPlanAudio[profile]?.[key] ?? shoulderAudioAssets.voice[profile]?.[key]) : shoulderAudioAssets.tone[key];
      if (!b64) return Promise.reject(new Error('语音资源缺失'));
      decoded.set(id,context.decodeAudioData(Uint8Array.from(atob(b64), char => char.charCodeAt(0)).buffer)
        .catch(error => { decoded.delete(id); throw error; }));
    }
    return decoded.get(id);
  }

  function cue(buffer, at, owner='shoulder') {
    const source = context.createBufferSource();
    source.buffer = buffer;
    source.connect(channel);
    sources.set(source,owner);
    source.onended = () => { sources.delete(source); source.disconnect(); };
    source.start(at);
  }

  async function preload(items) {
    await openAudio();
    return Promise.all(items.map(([key,profile]) => clip(key,profile)));
  }

  async function sequence(items, isCurrent, owner) {
    if (!items?.length) return;
    const buffers = await preload(items);
    if (!isCurrent()) return;
    let time = context.currentTime + .025;
    items.forEach(([,profile], index) => {
      const buffer = buffers[index];
      cue(buffer,time,owner);
      time += buffer.duration + (profile ? .18 : .012);
    });
    return Math.ceil(1000 * (time-context.currentTime));
  }

  return {sequence,stop,preload};
})();
