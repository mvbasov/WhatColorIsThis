Title: WhatColorIsThis clipboard test
Category: Tools
Tags: WhatColorIsThis

# Clipboard test

In WhatColorIsThis, press and hold one history entry and choose **Export item**. Return to this note. Tap **+**. If automatic reading fails, long-press the field and select **Paste**.

<button type="button" id="test-add" style="font-size:24px;width:48px;height:48px" aria-label="Test clipboard">+</button>
<span id="test-chip" style="display:inline-block;width:64px;height:32px;vertical-align:middle"></span>
<p id="test-auto" role="status">Waiting for a tap</p>
<textarea rows="2" id="test-field" aria-label="Manual paste" placeholder="Paste one complete item" autocomplete="off" spellcheck="false"></textarea>
<p id="test-manual" role="status"></p>
<small id="test-context"></small>

<script>
(() => {
  const get = id => document.getElementById('test-' + id);
  const refs = new Map([['paper','Printer paper'],['photo_white','Photo white'],['photo_grey_18','Photo grey (18%)']]);
  const hex = value => typeof value === 'string' && /^#[0-9a-f]{6}$/i.test(value);
  const channel = n => Number.isInteger(n) && n >= 0 && n <= 255;
  function valid(m) {
    if (!m || m.version !== 1 || !hex(m.hex) || typeof m.name !== 'string' || !m.name.trim()
        || !Number.isSafeInteger(m.timestamp) || m.timestamp < 0 || m.timestamp > 8640000000000000) return false;
    if ('note' in m && typeof m.note !== 'string') return false;
    if ('id' in m && (typeof m.id !== 'string' ||
        !/^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i.test(m.id) || !/[1-9a-f]/i.test(m.id))) return false;
    if ('device' in m) {
      const d = m.device;
      if (!d || ![d.manufacturer,d.model,d.camera,m.appVersion].every(x => typeof x === 'string')
          || typeof m.flash !== 'boolean' || !Number.isInteger(m.sampleSize)
          || m.sampleSize < 1 || m.sampleSize > 41 || m.sampleSize % 2 === 0) return false;
    } else if ('flash' in m || 'appVersion' in m || 'sampleSize' in m) return false;
    if (!('wb' in m)) return !('original' in m);
    const w = m.wb;
    if (!w || ![w.r,w.g,w.b].every(n => Number.isFinite(n) && n > 0 && n <= 2)) return false;
    if (!('original' in m)) return !('reference' in w || 'measured' in w);
    return hex(m.original) && refs.has(w.reference) && Array.isArray(w.measured)
        && w.measured.length === 3 && w.measured.every(channel);
  }
  function parseRecord(value) {
    const block = /^\x60{3}whatcoloristhis\r?\n([\s\S]+)\r?\n\x60{3}$/.exec(value);
    try {
      const item = JSON.parse(block ? block[1] : value);
      return valid(item) ? item : null;
    } catch (_) { return null; }
  }
  const parseColor = text => parseRecord(text.trim());
  async function readColor() {
    if (!navigator.clipboard?.readText) return {status:'Clipboard API unavailable'};
    try {
      const text = await Promise.race([
        navigator.clipboard.readText(),
        new Promise((_, reject) => setTimeout(() => reject(new DOMException('Timeout', 'TimeoutError')), 3500))
      ]);
      const color = parseColor(text);
      return {color, status:color ? 'Clipboard color' : text.trim() ? 'Unrecognized color' : 'No text returned'};
    } catch (error) {
      return {status:'Clipboard read failed (' + error.name + ')'};
    }
  }
  get('context').textContent = 'Secure context ' + (window.isSecureContext ? 'yes' : 'no') +
    ' · readText ' + (navigator.clipboard?.readText ? 'available' : 'unavailable');
  get('add').onclick = async () => {
    get('add').disabled = true;
    get('auto').textContent = 'Reading…';
    const {color, status} = await readColor();
    show('auto', color, status);
    get('add').disabled = false;
  };
  function show(target, item, status) {
    get('chip').style.backgroundColor = item?.hex || '#808080';
    const mode = target === 'auto' ? 'Automatic' : 'Manual';
    get(target).textContent = mode + ' · ' + (item ?
      ['Valid record', item.name, item.hex, item.id || 'Legacy (no ID)',
       item.wb ? 'WB present' : 'No WB', item.device?.model || 'No device'].join(' · ') :
      status === 'Unrecognized color' ? 'Text received. Expected one valid WhatColorIsThis record.' : status);
  }
  get('field').oninput = e => {
    const item = parseColor(e.target.value);
    e.target.value = '';
    show('manual', item, 'Unrecognized color');
  };
})();
</script>
