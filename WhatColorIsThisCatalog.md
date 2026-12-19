Title: WhatColorIsThis catalogue
Category: Tools
Tags: WhatColorIsThis, Colors

# Color catalogue

<p id="wcit-empty">In Quick Notes, copy a complete <code>whatcoloristhis</code> block. Paste it in the source of this note above the renderer, then save.</p>

<!-- Add headings, photographs, notes and measurement blocks here. -->

<!-- WCIT renderer v2. Keep this section last. -->
<style>
.wcit-record { margin:0; padding:0; border-bottom:1px solid #8884; overflow-wrap:anywhere; font:inherit }
.wcit-record > summary { display:flex; align-items:center; gap:.7em; min-height:40px; padding:0 4px; cursor:pointer; list-style:none; line-height:1.25 }
.wcit-record > summary::-webkit-details-marker { display:none }
.wcit-record > summary:focus-visible { outline:2px solid currentColor; outline-offset:-2px }
.wcit-record > summary:active { background:#8882 }
.wcit-record > summary::after { content:""; flex:none; width:7px; height:7px; margin:0 6px 0 auto; border:solid currentColor; border-width:0 1.5px 1.5px 0; opacity:.65; transform:rotate(-45deg) }
.wcit-record[open] > summary::after { transform:rotate(45deg) }
.wcit-record .wcit-dot { flex:none; width:32px; height:22px; border-radius:3px; box-shadow:inset 0 0 0 1px #8887 }
.wcit-record .wcit-name { min-width:0; white-space:nowrap; overflow:hidden; text-overflow:ellipsis }
.wcit-record[open] .wcit-name { white-space:normal; font-weight:600; padding:.4em 0 }
.wcit-body { padding:0 4px 1em }
.wcit-record time { display:block; opacity:.8; font-size:.85em }
.wcit-strip { display:flex; gap:.4em; margin:.85em 0 }
.wcit-strip > div { flex:2; min-width:0; font-size:.9em }
.wcit-strip > div + div { flex:1 }
.wcit-strip span { display:block; line-height:1.4 }
.wcit-chip { height:5rem; border:1px solid #8888; margin-bottom:.25rem }
.wcit-record .wcit-data { font: .94em/1.65 monospace; white-space:pre-line }
.wcit-body .wcit-data + .wcit-data { font-size:.85em; margin-top:.65em; opacity:.85 }
.wcit-record .wcit-actions { display:flex; flex-wrap:wrap; gap:.45em; margin-top:.6em }
.wcit-record button { color:inherit; background:transparent; border:1px solid #888a; border-radius:.35em; min-height:44px; padding:.4em .6em; font:inherit; font-size:.9em; cursor:pointer }
.wcit-record button:active { background:#8883 }
.wcit-record [role=status] { align-self:center; font-size:.85em }
</style>

<script>
(() => {
  const blocks = document.querySelectorAll('pre > code.language-whatcoloristhis');
  if (blocks.length) document.getElementById('wcit-empty')?.remove();
  const refs = new Map([['paper','Printer paper'],['photo_white','Photo white'],['photo_grey_18','Photo grey (18%)']]);
  const hex = value => typeof value === 'string' && /^#[0-9a-f]{6}$/i.test(value);
  const channel = n => Number.isInteger(n) && n >= 0 && n <= 255;
  function valid(m) {
    if (!m || m.version !== 1 || !hex(m.hex) || typeof m.name !== 'string' || !m.name.trim()
        || !Number.isSafeInteger(m.timestamp) || m.timestamp < 0 || m.timestamp > 8640000000000000) return false;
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
  function hsl(rgb) {
    const [r,g,b] = rgb.map(n => n / 255);
    const hi = Math.max(r,g,b), lo = Math.min(r,g,b), delta = hi - lo, l = (hi + lo) / 2;
    const s = delta ? delta / (1 - Math.abs(2*l - 1)) : 0;
    const h = !delta ? 0 : hi === r ? (g-b)/delta : hi === g ? 2+(b-r)/delta : 4+(r-g)/delta;
    return 'HSL(' + Math.round(60*h+360)%360 + '°, ' + Math.round(100*s) + '%, ' + Math.round(100*l) + '%)';
  }
  function add(parent, tag, text, cls) {
    const element = document.createElement(tag);
    if (cls) element.className = cls;
    element.textContent = text;
    parent.appendChild(element);
    return element;
  }
  async function copy(text) {
    if (window.omnGoCopyText) return window.omnGoCopyText(text);
    if (navigator.clipboard) {
      try { await navigator.clipboard.writeText(text); return; } catch (_) {}
    }
    const field = add(document.body, 'textarea', text);
    field.style.position = 'fixed';
    field.style.top = '0';
    try {
      field.focus();
      field.select();
      if (!document.execCommand('copy')) throw Error();
    } finally { field.remove(); }
  }
  function render(m, source) {
    const row = document.createElement('details');
    row.className = 'wcit-record';
    const summary = add(row, 'summary', '');
    add(summary, 'span', '', 'wcit-dot').style.backgroundColor = m.hex;
    add(summary, 'span', m.name, 'wcit-name');
    // Build each measurement panel only when the reader first opens it.
    row.addEventListener('toggle', () => {
      if (row.open && row.childElementCount === 1) {
        fillDetails(add(row, 'div', '', 'wcit-body'), m, source);
      }
    });
    return row;
  }
  function fillDetails(card, m, source) {
    const date = new Date(m.timestamp);
    add(card, 'time', date.toLocaleString()).dateTime = date.toISOString();
    const strip = add(card, 'div', '', 'wcit-strip');
    function swatch(value, label) {
      const part = add(strip, 'div', '');
      add(part, 'div', '', 'wcit-chip').style.backgroundColor = value;
      add(part, 'span', label);
      add(part, 'span', value, 'wcit-data');
    }
    swatch(m.hex, m.wb ? 'Corrected' : 'Color');
    if (m.original) swatch(m.original, 'Original');
    const rgb = m.hex.slice(1).match(/../g).map(x => parseInt(x, 16));
    const rgbText = 'RGB(' + rgb.join(', ') + ')';
    add(card, 'div', rgbText + '\n' + hsl(rgb), 'wcit-data');
    const lines = [];
    if (m.wb) {
      const w = m.wb;
      if (w.measured) lines.push(refs.get(w.reference) + ' · RGB(' + w.measured.join(', ') + ')');
      lines.push('WB  ' + ['r','g','b'].map(k => k.toUpperCase() + ' × ' + w[k].toFixed(6)).join('  '));
    }
    if (m.device) {
      const d = m.device;
      lines.push(d.manufacturer + ' ' + d.model + ' · Camera ' + d.camera,
        'Torch ' + (m.flash ? 'on' : 'off') + ' · ' + m.sampleSize + ' × ' + m.sampleSize + ' px',
        'WhatColorIsThis ' + m.appVersion);
    }
    if (typeof m.id === 'string') lines.push('ID ' + m.id);
    if (lines.length) add(card, 'div', lines.join('\n'), 'wcit-data');
    const bar = add(card, 'div', '', 'wcit-actions');
    const status = document.createElement('span');
    status.setAttribute('role', 'status');
    for (const [label, value] of [['Copy HEX',m.hex],['Copy RGB',rgbText],
        ['Copy item','```whatcoloristhis\n' + source + '\n```']]) {
      const button = add(bar, 'button', label);
      button.type = 'button';
      button.onclick = async () => {
        try { await copy(value); status.textContent = 'Copied'; }
        catch (_) { status.textContent = 'Copy failed. Use the note source.'; }
      };
    }
    bar.appendChild(status);
  }
  for (const block of blocks) {
    try {
      const source = block.textContent.trim();
      const m = JSON.parse(source);
      if (!valid(m)) throw Error();
      block.parentElement.replaceWith(render(m, source));
    } catch (_) {
      block.parentElement.before(document.createTextNode('Invalid or unsupported measurement. Check the source below.'));
    }
  }
})();
</script>
