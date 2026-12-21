Title: WhatColorIsThis catalogue
Category: Tools
Tags: WhatColorIsThis, Colors

# Color catalogue

<p id="wcit-empty">Use + for one color or Import JSON for your Android history.</p>

<!-- Add headings, photographs, notes and measurement blocks here. -->

<!-- WCIT renderer v10. Keep this section last. -->
<style>
#wcit-tools { flex:none; margin:0; padding:3px 0; font:inherit; overflow-wrap:anywhere; border-bottom:1px solid #8885 }
#wcit-tools.wcit-sticky { position:sticky; top:0; z-index:2; background:var(--omn-bg-surface, Canvas) }
#wcit-tools [hidden] { display:none!important }
#wcit-tools > textarea { width:100%; box-sizing:border-box; height:4em }
#wcit-tools #wcit-import { max-height:38vh; overflow:auto; overscroll-behavior:contain }
#wcit-tools .wcit-buttons > span { font:14px system-ui; font-variant-numeric:tabular-nums }
#wcit-tools button { box-sizing:border-box }
#wcit-tools button:active { background:#8883 }
.wcit-record.wcit-selecting .wcit-body,.wcit-record.wcit-selecting > summary::after { display:none }
.wcit-record.wcit-selecting > summary { min-height:44px }
.wcit-record.wcit-selecting > summary::before { content:""; width:19px; height:19px; border:1px solid currentColor; border-radius:4px; flex:none; text-align:center; font: bold 16px/19px system-ui }
.wcit-record.wcit-checked > summary { background:#8883 }
.wcit-record.wcit-checked > summary::before { content:"✓"; color:white; background:#116653; border-color:#116653 }
#wcit-tools .wcit-buttons { display:flex; flex-wrap:wrap; align-items:center; gap:4px }
#wcit-tools button { font:inherit; font-size:14px; min-height:44px; border:1px solid #888a; color:inherit; background:transparent; border-radius:8px; padding:0 .48em; cursor:pointer }
#wcit-tools button:disabled { opacity:.55 }
#wcit-tools #wcit-add { width:44px; padding:0; font:24px system-ui }
#wcit-import { margin:.7em 0; font-size:.9em }
#wcit-import textarea,#wcit-import input { display:block; box-sizing:border-box; width:100%; margin:.5em 0; color:inherit; font-size:16px }
#wcit-import textarea { padding:.5em; background:transparent; border:1px solid #888a; border-radius:6px; user-select:text; -webkit-user-select:text }
#wcit-tools [role=status]:not(:empty) { font-size:.9em; margin-top:.6em }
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
.wcit-record .wcit-note { white-space:pre-wrap; overflow-wrap:anywhere; margin:.65em 0 }
.wcit-record input, .wcit-record textarea { box-sizing:border-box; width:100%; font:inherit; color:inherit; background:transparent; padding:.55em; border:1px solid #888a; border-radius:.35em }
.wcit-body { padding:0 4px 1em }
.wcit-record time { display:block; opacity:.8; font-size:.85em }
.wcit-strip { display:flex; gap:.4em; margin:.85em 0 }
.wcit-strip > div { flex:2; min-width:0; font-size:.9em }
.wcit-strip > div + div { flex:1 }
.wcit-strip span { display:block; line-height:1.4 }
.wcit-chip { height:5rem; border:1px solid #8888; margin-bottom:.25rem }
.wcit-record .wcit-data { font: .94em/1.65 monospace; white-space:pre-line }
.wcit-body .wcit-data + .wcit-data { font-size:.85em; margin-top:.65em; opacity:.85 }
.wcit-record .wcit-actions[hidden] { display:none }
.wcit-record .wcit-actions { display:flex; flex-wrap:wrap; gap:.45em; margin-top:.6em }
.wcit-record button { color:inherit; background:transparent; border:1px solid #888a; border-radius:.35em; min-height:44px; padding:.4em .6em; font:inherit; font-size:.9em; cursor:pointer }
.wcit-record button:active { background:#8883 }
.wcit-record [role=status] { align-self:center; font-size:.85em }
</style>

<script>
(() => {
  const blocks = document.querySelectorAll('pre > code.language-whatcoloristhis');
  const empty = document.getElementById('wcit-empty');
  if (empty) empty.hidden = blocks.length > 0;
  const sources = new WeakMap();
  const firstRow = () => document.querySelector('details.wcit-record');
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
    if ('cct' in m) {
      const t = m.cct;
      const kelvin = k => Number.isInteger(k) && k >= 1500 && k <= 25000;
      if (!t || !kelvin(t.estimated) || !Number.isFinite(t.duv) || Math.abs(t.duv) > 0.05
          || ('calibrated' in t && !kelvin(t.calibrated))) return false;
    }
    if (!('wb' in m)) return !('original' in m);
    const w = m.wb;
    if (!w || ![w.r,w.g,w.b].every(n => Number.isFinite(n) && n > 0 && n <= 2)) return false;
    if (!('original' in m)) return !('reference' in w || 'measured' in w);
    return hex(m.original) && refs.has(w.reference) && Array.isArray(w.measured)
        && w.measured.length === 3 && w.measured.every(channel);
  }
  function toHsl(rgb, fallback = 0) {
    const [r,g,b] = rgb.map(n => n / 255);
    const hi = Math.max(r,g,b), lo = Math.min(r,g,b), delta = hi - lo, l = (hi + lo) / 2;
    const s = delta ? delta / (1 - Math.abs(2*l - 1)) : 0;
    const h = !delta ? 0 : hi === r ? (g-b)/delta : hi === g ? 2+(b-r)/delta : 4+(r-g)/delta;
    return [delta ? (60*h + 360) % 360 : fallback, 100*s, 100*l];
  }
  function hsl(rgb) {
    const [h,s,l] = toHsl(rgb).map(Math.round);
    return 'HSL(' + h%360 + '°, ' + s + '%, ' + l + '%)';
  }
  function rgbOf(hex) {
    return hex.slice(1).match(/../g).map(x => parseInt(x, 16));
  }
  function add(parent, tag, text, cls) {
    const element = document.createElement(tag);
    if (cls) element.className = cls;
    element.textContent = text;
    parent.appendChild(element);
    return element;
  }
  async function copy(text, container = document.body) {
    if (container === document.body && window.omnGoCopyText) return window.omnGoCopyText(text);
    if (navigator.clipboard) {
      try { await navigator.clipboard.writeText(text); return; } catch (_) {}
    }
    const field = add(container, 'textarea', text);
    field.style.position = 'fixed';
    field.style.top = '0';
    try {
      field.focus();
      field.select();
      if (!document.execCommand('copy')) throw Error();
    } finally { field.remove(); }
  }
  function serialize(entry) {
    return JSON.stringify(entry, null, 2).replace(/[\x60\x27<>&/]/g,
      ch => '\\u' + ch.charCodeAt(0).toString(16).padStart(4,'0'));
  }
  const fence = json => '\x60\x60\x60whatcoloristhis\n' + json + '\n\x60\x60\x60';
  function uuid() {
    if (crypto.randomUUID) return crypto.randomUUID();
    const bytes = crypto.getRandomValues(new Uint8Array(16));
    bytes[6] = (bytes[6] & 15) | 64;
    bytes[8] = (bytes[8] & 63) | 128;
    return Array.from(bytes, (n,i) => ([4,6,8,10].includes(i) ? '-' : '') +
      n.toString(16).padStart(2,'0')).join('');
  }
  function hexOf(rgb) {
    return '#' + rgb.map(x => Math.round(x).toString(16).padStart(2, '0')).join('').toUpperCase();
  }
  function toRgb([h, s, l]) {
    l /= 100;
    const a = s / 100 * Math.min(l, 1 - l);
    return [0, 8, 4].map(n => {
      const k = (n + h / 30) % 12;
      return Math.round(255 * (l - a * Math.max(-1, Math.min(1, k - 3, 9 - k))));
    });
  }
  function parseColor(text) {
    const value = text.trim();
    if (/^#?[0-9a-f]{6}$/i.test(value)) return '#' + value.slice(-6).toUpperCase();
    if (/^#[0-9a-f]{3}$/i.test(value)) return value.toUpperCase().replace(/[0-9A-F]/g, '$&$&');
    const pair = /^(#[0-9a-f]{6})\s+(rgb\([\d,\s]+\))$/i.exec(value);
    if (pair) return parseColor(pair[2]) === pair[1].toUpperCase() ? pair[1].toUpperCase() : null;
    const rgb = /^rgb\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})\s*\)$/i.exec(value);
    if (rgb) {
      const channels = rgb.slice(1).map(Number);
      return channels.every(channel) ? hexOf(channels) : null;
    }
    const hsl = /^hsl\(\s*(\d{1,3})°?\s*,\s*(\d{1,3})%\s*,\s*(\d{1,3})%\s*\)$/i.exec(value);
    if (hsl && +hsl[1] <= 360 && +hsl[2] <= 100 && +hsl[3] <= 100) return hexOf(toRgb(hsl.slice(1).map(Number)));
    return parseRecord(value);
  }
  function parseRecord(value) {
    const block = /^\x60{3}whatcoloristhis\r?\n([\s\S]+)\r?\n\x60{3}$/.exec(value);
    try {
      const item = JSON.parse(block ? block[1] : value);
      return valid(item) ? item : null;
    } catch (_) { return null; }
  }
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
  // The renderer lives at the end of the note, even if the user moved the records.
  const anchor = document.currentScript;
  const tools = document.createElement('div');
  tools.id = 'wcit-tools';
  const preview = anchor.closest('#omn-preview');
  // OMN-Go scrolls only the preview. Keep the toolbar in its parent's flex flow.
  if (preview?.parentElement.classList.contains('omn-page-content')) preview.before(tools);
  else {
    tools.classList.add('wcit-sticky');
    if (preview) preview.prepend(tools);
    else (blocks[0]?.parentElement || empty || anchor).before(tools);
  }
  const toolbar = add(tools, 'div', '', 'wcit-buttons');
  function button(parent, title) {
    const b = add(parent, 'button', title);
    b.type = 'button';
    return b;
  }
  const plus = button(toolbar, '+');
  plus.id = 'wcit-add';
  plus.setAttribute('aria-label', 'Add color');
  const toggle = button(toolbar, 'Expand all');
  const bulk = button(toolbar, 'Import JSON');
  const rows = () => Array.from(document.querySelectorAll('details.wcit-record'));
  const select = button(toolbar, 'Select');
  const selection = add(tools, 'div', '', 'wcit-buttons');
  selection.hidden = true;
  const count = add(selection, 'span', '');
  count.setAttribute('aria-live', 'polite');
  const all = button(selection, 'All');
  const exportJSON = button(selection, 'Export JSON');
  const erase = button(selection, 'Delete');
  const done = button(selection, 'Done');
  const manual = add(tools, 'textarea', '');
  manual.readOnly = manual.hidden = true;
  manual.setAttribute('aria-label', 'Selected history JSON');
  const chosen = () => rows().filter(row => row.classList.contains('wcit-checked'));
  let locked = false;
  function mark(row, checked) {
    row.classList.toggle('wcit-checked', checked);
    row.firstElementChild.setAttribute('aria-checked', String(checked));
  }
  function refreshSelection() {
    const n = chosen().length, total = rows().length;
    count.textContent = n + '/' + total;
    all.textContent = n === total ? 'None' : 'All';
    all.disabled = done.disabled = locked;
    erase.disabled = exportJSON.disabled = locked || !n;
    manual.hidden = true;
    manual.value = report.textContent = '';
  }
  function selectMode(on) {
    toolbar.hidden = on;
    selection.hidden = !on;
    for (const row of rows()) {
      row.classList.toggle('wcit-selecting', on);
      const summary = row.firstElementChild;
      mark(row, false);
      if (on) summary.setAttribute('role','checkbox');
      else {
        summary.removeAttribute('role');
        summary.removeAttribute('aria-checked');
      }
    }
    refreshSelection();
    (on ? all : select).focus({preventScroll:true});
  }
  select.onclick = () => {
    if (writing || plus.disabled) return;
    if (document.querySelector('.wcit-record .wcit-actions[hidden]')) {
      report.textContent = 'Save or cancel the name or note edit before selecting.';
      return;
    }
    selectMode(true);
  };
  done.onclick = () => selectMode(false);
  all.onclick = () => {
    const list = rows();
    const check = chosen().length !== list.length;
    for (const row of list) mark(row, check);
    refreshSelection();
  };
  function appRecord(row) {
    const item = JSON.parse(sources.get(row));
    // Android history uses an array with RGB channels and no Markdown version.
    delete item.version;
    delete item.parentId;
    delete item.type;
    item.rgb = rgbOf(item.hex);
    return item;
  }
  exportJSON.onclick = async () => {
    const entries = chosen().map(appRecord);
    const json = JSON.stringify(entries, null, 2);
    locked = true;
    refreshSelection();
    let copied = false;
    try { await copy(json); copied = true; } catch (_) {}
    locked = false;
    refreshSelection();
    if (copied) {
      report.textContent = 'Copied ' + entries.length + '. Use History → Import in WhatColorIsThis.' +
        (entries.length > 50 ? ' Android history holds 50 colors.' : '');
    } else {
      report.textContent = 'Copy the selected JSON manually.';
      manual.hidden = false;
      manual.value = json;
      manual.focus();
      manual.select();
    }
  };
  erase.onclick = async () => {
    const list = chosen();
    const names = list.slice(0,4).map(row => row.querySelector('.wcit-name').textContent.slice(0,60));
    if (list.length > 4) names.push('…');
    if (!window.confirm('Delete ' + list.length + ' selected colors from this catalogue?\n\n' +
        names.join('\n') + '\n\nThis cannot be undone.')) return;
    locked = true;
    refreshSelection();
    report.textContent = 'Deleting…';
    let problem;
    try {
      problem = await updateNote(null, {removeMany:list.map(row => sources.get(row))});
    } catch (_) { problem = 'Deletion unconfirmed. Reload the note before retrying.'; }
    locked = false;
    if (problem) {
      refreshSelection();
      report.textContent = problem;
      return;
    }
    for (const row of list) row.remove();
    selectMode(false);
    syncToggle();
    if (empty && !firstRow()) empty.hidden = false;
    report.textContent = 'Deleted ' + list.length + ' from the catalogue.';
  };
  function syncToggle() {
    const list = rows();
    toggle.disabled = !list.length;
    select.disabled = !list.length || !panel.hidden;
    toggle.textContent = list.length && list.every(row => row.open) ? 'Collapse all' : 'Expand all';
  }
  // Each row emits a toggle event. Refresh the label once per frame.
  let toggleFrame;
  function scheduleToggle() {
    if (toggleFrame) return;
    toggleFrame = requestAnimationFrame(() => { toggleFrame = null; syncToggle(); });
  }
  toggle.onclick = () => {
    const list = rows();
    const expand = list.some(row => !row.open);
    for (const row of list) row.open = expand;
    syncToggle();
  };
  function insertRows(entries) {
    const fragment = document.createDocumentFragment();
    for (const entry of entries) fragment.append(render(entry, serialize(entry)));
    const first = fragment.firstElementChild;
    (firstRow() || anchor).before(fragment);
    if (empty) empty.hidden = true;
    syncToggle();
    return first;
  }
  const panel = add(tools, 'div', '');
  panel.id = 'wcit-import';
  panel.hidden = true;
  bulk.setAttribute('aria-controls', panel.id);
  bulk.setAttribute('aria-expanded', 'false');
  const label = add(panel, 'label', 'Paste the array from History → Export JSON or select a file.');
  const paste = add(panel, 'textarea', '');
  paste.id = label.htmlFor = 'wcit-json';
  paste.rows = 4;
  paste.spellcheck = false;
  paste.autocomplete = 'off';
  const file = add(panel, 'input', '');
  file.type = 'file';
  file.accept = '.json,.txt,application/json,text/plain';
  file.setAttribute('aria-label', 'History file');
  const actions = add(panel, 'div', '', 'wcit-buttons');
  const run = button(actions, 'Import new records');
  const cancel = button(actions, 'Cancel');
  const report = add(tools, 'div', '');
  report.setAttribute('role', 'status');
  function showImport(open) {
    panel.hidden = !open;
    select.disabled = open || !firstRow();
    bulk.setAttribute('aria-expanded', String(open));
    paste.value = file.value = report.textContent = '';
    if (!open && !bulk.disabled) bulk.focus();
  }
  bulk.onclick = () => showImport(panel.hidden);
  cancel.onclick = () => showImport(false);
  function lockImport(locked) {
    for (const control of [bulk, paste, file, run, cancel]) control.disabled = locked;
  }
  file.onchange = async () => {
    const selected = file.files[0];
    if (!selected) return;
    lockImport(true);
    paste.value = report.textContent = '';
    try { paste.value = await selected.text(); }
    catch (_) { report.textContent = 'Cannot read this file. Paste the JSON instead.'; }
    finally { file.value = ''; lockImport(false); }
  };
  run.onclick = async () => {
    let history;
    try { history = JSON.parse(paste.value.trim()); } catch (_) {}
    if (!Array.isArray(history)) {
      report.textContent = 'Expected a JSON array. In History, press Export JSON.';
      return;
    }
    const batch = {entries:[], duplicates:0, invalid:0};
    const seen = new Set();
    for (const raw of history) {
      // Android backups omit version. Individual catalogue blocks require it.
      const m = {version:1, ...raw};
      if (!m.id || !valid(m) || ('rgb' in m && (!Array.isArray(m.rgb) || m.rgb.length !== 3 ||
          !rgbOf(m.hex).every((n,i) => m.rgb[i] === n)))) {
        batch.invalid++;
        continue;
      }
      const id = m.id.toLowerCase();
      if (seen.has(id)) { batch.duplicates++; continue; }
      seen.add(id);
      batch.entries.push(m);
    }
    lockImport(true);
    report.textContent = 'Checking history…';
    try {
      if (batch.entries.length) {
        const problem = await updateNote(null, {batch});
        if (problem) { report.textContent = problem; return; }
        if (batch.entries.length) insertRows(batch.entries);
      }
      if (!batch.invalid) showImport(false);
      report.textContent = 'Imported ' + batch.entries.length + ' · Duplicates ' + batch.duplicates +
        ' · Invalid or missing ID ' + batch.invalid;
    } catch (_) {
      report.textContent = 'Import unconfirmed. Check the note and write access before retrying.';
    } finally { lockImport(false); }
  };
  plus.onclick = async () => {
    plus.disabled = true;
    try {
      const {color, status} = await readColor();
      openColor(color, status);
    } finally {
      plus.disabled = false;
    }
  };
  function openColor(color, status) {
    const seed = color && typeof color === 'object' ? color : {name:'New color', hex:color || '#808080'};
    editor(null, seed, null, status);
  }
  let writing = false;
  async function updateNote(source, change) {
    if (writing) return 'A save is in progress. Try again shortly.';
    writing = true;
    try {
      return await writeChange(source, change);
    } finally {
      writing = false;
    }
  }
  async function writeChange(source, change) {
    const name = window.omnGoCurrentNoteName?.() || window.PageName;
    if (!name || !/^https?:$/.test(location.protocol)) throw Error();
    const url = '/api/note?name=' + encodeURIComponent(name);
    async function readNote() {
      const response = await fetch(url, {cache:'no-store', redirect:'error'});
      if (!response.ok) throw Error();
      return (await response.text()).replace(/\r\n/g, '\n');
    }
    const note = await readNote();
    const marker = note.indexOf('\n<!-- WCIT renderer v10.');
    if (marker < 0) return 'Renderer changed. Reload the note.';
    let start = marker, end = marker;
    if (source !== null) {
      const block = '\n' + fence(source);
      start = note.indexOf(block + '\n');
      end = start + block.length;
      if (start < 0 || end >= marker || start !== note.lastIndexOf(block + '\n')) {
        return 'Source changed or repeated. Reload the note.';
      }
    } else if (change.remove) throw Error();
    let content;
    if (change.removeMany) {
      // Locate every selected block before writing anything. Work backwards
      // so removing a block cannot shift the offsets of earlier records.
      const ranges = [];
      for (const json of change.removeMany) {
        const block = '\n' + fence(json);
        const at = note.indexOf(block + '\n');
        if (at < 0 || at + block.length >= marker || at !== note.lastIndexOf(block + '\n')) {
          return 'A selected record changed or appears twice. Reload the note. Nothing deleted.';
        }
        ranges.push([at, at + block.length]);
      }
      content = note;
      for (const [from,to] of ranges.sort((a,b) => b[0] - a[0])) {
        content = content.slice(0,from) + content.slice(to);
      }
    } else if (change.replace) {
      content = note.slice(0,start) + '\n' + change.replace + note.slice(end);
    } else if (change.remove) {
      // Remove only the selected fence and one adjacent line break.
      content = note.slice(0,start) + note.slice(end);
    } else {
      let item = change.insert;
      if (change.id || change.batch) {
        const ids = new Set();
        const records = /^ {0,3}\x60{3}whatcoloristhis[ \t]*\n([\s\S]*?)\n {0,3}\x60{3}[ \t]*$/gm;
        for (const match of note.slice(0,marker).matchAll(records)) {
          let existing;
          try { existing = JSON.parse(match[1]); } catch (_) { continue; }
          if (typeof existing?.id === 'string') ids.add(existing.id.toLowerCase());
        }
        if (change.id && ids.has(change.id.toLowerCase())) return 'This ID is already in the catalogue.';
        if (change.batch) {
          const batch = change.batch;
          const fresh = batch.entries.filter(m => !ids.has(m.id.toLowerCase()));
          batch.duplicates += batch.entries.length - fresh.length;
          batch.entries = fresh;
          if (!fresh.length) return;
          item = fresh.map(m => fence(serialize(m))).join('\n\n');
        }
      }
      // A previous POST may have succeeded even if its reply was lost.
      if (note.includes('\n' + item + '\n')) return;
      const first = firstRow();
      const firstFence = note.indexOf('\n\x60\x60\x60whatcoloristhis\n');
      const top = first ? note.indexOf('\n' + fence(sources.get(first)) + '\n') : marker;
      if (top < 0 || top > start || (first ? top !== firstFence : firstFence !== -1)) {
        return 'The first entry changed. Reload the note or use Copy item.';
      }
      content = note.slice(0,top) + '\n' + item + '\n' + note.slice(top);
    }
    if (await readNote() !== note) return 'Note changed. Reload the note.';
    const response = await fetch('/api/save', {
      method:'POST', redirect:'error', body:new URLSearchParams({name, content})
    });
    if (!response.ok || (await response.text()).trim() !== 'Saved') throw Error();
  }
  // Drafts live only in this view. Keep them separate from the exported record.
  const sessions = new WeakMap();
  function editor(row, m, source, status) {
    const creating = row === null;
    const record = creating && m.version === 1;
    const key = row || m;
    const dialog = document.createElement('dialog');
    dialog.setAttribute('aria-label', creating ? m.name : 'Edit a copy of ' + m.name);
    dialog.style.cssText = 'padding:0;margin:0;border:0;background:transparent;overflow:hidden;width:100%;height:100%;max-width:none;max-height:none';
    const root = add(dialog, 'div', '').attachShadow({mode:'open'});
    root.innerHTML = `<style>
*{box-sizing:border-box}
:host{--text:#192c29;--sub:#586a66;--accent:#115e50;--line:#d8e0dc;--pale:#eff4f1;--paper:#fff;--ground:#e8efec}
:host{margin:0;color:var(--text);font:15px/1.35 system-ui,sans-serif}
button,input{font:inherit;color:inherit}button{background:var(--paper);border:1px solid var(--line);border-radius:9px;min-height:42px;font-size:14px;font-weight:550;cursor:pointer;padding:0 12px;touch-action:manipulation}
button:disabled{opacity:.44;cursor:default}button:hover:enabled{border-color:var(--accent)}button:active:enabled{filter:brightness(.93)}
:focus-visible{outline:3px solid #42a89a;outline-offset:2px}
[hidden]{display:none!important}
.title,.wb,.group,.numbers,footer,.opts,.track,.label,.toolbar{display:flex;align-items:center;gap:9px}
.title,.wb,.numbers,.label{justify-content:space-between}
h3,p{margin:0}h3{font-size:18px;line-height:1.35;overflow-wrap:anywhere;letter-spacing:-.3px}
.note{font-size:13px;color:var(--sub);padding:15px 0}
#shade{position:fixed;inset:0;justify-content:center;background:#0c211e57;display:flex;align-items:flex-end}
#sheet{background:var(--paper);border-radius:22px 22px 0 0;width:100%;max-width:480px;max-height:97%;overscroll-behavior:contain;overflow-y:auto;padding:10px 17px 16px;box-shadow:0 -4px 28px #10221c15}
.title{min-height:47px;margin-bottom:6px}
.icon{border:none;min-width:36px;min-height:36px;padding:0;background:transparent;font-size:23px;color:var(--sub);font-weight:400}
.pair{display:grid;grid-template-columns:1fr 1fr;gap:3px}
.paint{height:clamp(66px,11vh,104px);box-shadow:inset 0 0 0 1px #8883;border-radius:9px 0 0 9px}
#draft{border-radius:0 9px 9px 0}
.label{gap:2px;font-size:12px;color:var(--sub);padding:6px 0 4px;flex-wrap:wrap}
.pair>div:first-child .label{padding-right:7px}.pair>div+div .label{padding-left:7px}
code,output{font:14px/1.3 ui-monospace,monospace;letter-spacing:-.4px;color:var(--text);font-variant-numeric:tabular-nums}
.wb{margin:8px 0 12px;min-height:56px;padding:7px 10px;background:var(--pale);border-radius:10px;width:100%;border:0;text-align:left}
.wb small{display:block;font-size:12px;color:var(--sub);font-weight:400;margin-top:2px}
.switch{width:41px;height:24px;border-radius:18px;background:#77827d;flex-shrink:0;padding:3px}
.switch:before{content:'';display:block;width:18px;height:18px;background:white;border-radius:100%;transition:transform .12s}
[aria-checked=true] .switch{background:var(--accent)}[aria-checked=true] .switch:before{transform:translateX(17px)}
.group{background:var(--pale);padding:3px;gap:2px;border-radius:10px;margin:7px 0 4px}
.group button{background:none;min-height:36px;flex:1;border:0;color:var(--sub)}
.group [aria-pressed=true]{color:var(--accent);background:var(--paper);box-shadow:0 1px 4px #182d2526;border-radius:8px;font-weight:700}
.track{height:50px;gap:7px}
.track b{font-size:14px;width:13px}.track output{text-align:right;width:39px}
.track button{font-size:20px;font-weight:450;padding:0;min-height:37px;width:37px;flex:none}
input[type=range]{min-width:0;flex:1;appearance:none;-webkit-appearance:none;background:transparent;margin:0 3px;height:40px;cursor:pointer}
input[type=range]::-webkit-slider-runnable-track{height:11px;border-radius:7px;background:var(--gradient);box-shadow:inset 0 0 0 1px #8886}
input[type=range]::-webkit-slider-thumb{-webkit-appearance:none;width:21px;height:21px;background:white;box-shadow:0 1px 3px #0004;border:2px solid #233a32;border-radius:50%;margin-top:-5px}
input[type=range]::-moz-range-track{height:11px;border-radius:7px;background:var(--gradient)}
input[type=range]::-moz-range-thumb{width:18px;height:18px;background:white;border:2px solid #233a32;border-radius:50%}
.numbers{justify-content:center;color:var(--sub);font:13px monospace;margin:6px 0 12px}
.opts{gap:6px}.opts button{min-height:40px;padding:0 3px;flex:1;font-size:13px;background:var(--pale);border:0;color:var(--accent)}
footer{flex-wrap:wrap;margin-top:15px;border-top:1px solid var(--line);padding-top:13px;gap:6px}
.primary{margin-left:auto;background:var(--accent);color:white;border:0;padding:0 18px;min-height:44px}
#form input,#form #note,#paste{background:var(--paper);border:1px solid var(--line);border-radius:8px;padding:10px;width:100%;margin:6px 0;font-size:16px}
#form{padding:12px 0 5px}
#notice{font-size:13px;color:var(--accent);margin:8px 0}
@media(max-height:740px){.track{height:44px}.paint{height:65px}#sheet{padding-top:5px}.wb{margin:5px 0 8px}.title{margin-bottom:2px}.numbers{margin:3px 0 8px}footer{margin-top:10px;padding-top:10px}}
@media(max-width:365px){#sheet{padding-inline:12px}.track{gap:4px}.opts button{font-size:12px}.label code{font-size:12px}footer button{padding:0 9px}.label{font-size:11px}.wb small{font-size:11px}}
@media(prefers-color-scheme:dark){:host{--text:#edf6f3;--sub:#bbc9c4;--accent:#8cdcc9;--line:#485b53;--pale:#293934;--paper:#182420}.primary{color:#10221c}}
#manual{width:100%;height:7em}
</style>
<div id="shade"><section id="sheet">
<div class="title"><h3 id="heading"></h3><button class="icon" aria-label="Close editor">×</button></div>
<div class="pair"><div><div id="saved" class="paint"></div><div class="label">Saved <code id="a"></code></div></div><div><div id="draft" class="paint"></div><div class="label">Draft <code id="b"></code></div></div></div>
<div id="controls">
<div id="seed" hidden><button id="import" type="button" hidden>Import original</button> <small id="origin" role="status"></small>
<input id="paste" aria-label="Paste a color" placeholder="Long-press to paste a color" autocomplete="off" spellcheck="false"></div>
<button class="wb" role="switch" id="wb" aria-label="White balance correction"><span><span id="wbLabel"></span><small id="ref"></small></span><span class="switch"></span></button>
<div class="group"><button id="hsl">HSL</button><button id="rgb">RGB</button></div>
<div id="sliders"></div><div id="numbers" class="numbers"></div>
<div class="opts"><button>H next 30°</button><button>S 50 / 100%</button><button>L 50%</button></div>
<footer><button id="undo">Undo</button><button id="reset">Reset</button><button class="primary" id="save">Save copy</button></footer>
</div>
<form id="form" hidden><label for="name">Name the new variation</label><input id="name" required maxlength="100" autocomplete="off">
<label for="note">Note (optional)</label><textarea id="note" rows="3"></textarea>
<p id="notice" role="status"></p>
<textarea id="manual" aria-label="Variation block" readonly hidden></textarea><footer><button type="button" id="back">Back</button><button type="button" id="copy">Copy item</button><button class="primary">Save copy</button></footer></form>
</section></div>`;
    const $ = q => root.querySelector(q);
    const keys = 'HSLRGB',
      max = [359, 100, 100, 255, 255, 255],
      units = ['°', '%', '%', '', '', ''];
    if (!sessions.has(key)) {
      sessions.set(key, {active:!!m.original, on:makeDraft(m.hex), off:makeDraft(m.original || m.hex)});
    }
    const session = sessions.get(key);
    let tab = 0, values, drag = null;
    function current() {
      return session.active ? session.on : session.off;
    }
    // Preserve fractional HSL until the user changes that channel.
    // Each snapshot contains [H, S, L, R, G, B].
    function adjusted(i, n) {
      const v = values.slice();
      v[i] = i === 0 ? (n % 360 + 360) % 360 : Math.min(max[i], Math.max(0, n));
      return i < 3 ? [...v.slice(0, 3), ...toRgb(v)] : [...toHsl(v.slice(3), values[0]), ...v.slice(3)];
    }
    function read(i) {
      return Math.round(values[i]) % (max[i] + 1);
    }
    function preset(i) {
      const x = read(i);
      let next = 50;
      if (i === 0) next = 30 * (Math.floor(x / 30) + 1);
      if (i === 1 && x >= 50 && x < 100) next = 100;
      change(adjusted(i, next));
    }
    function makeDraft(hex) {
      const rgb = rgbOf(hex),
        base = [...toHsl(rgb), ...rgb];
      return {
        base,
        v: base,
        undo: []
      };
    }
    function toggleWB() {
      if (!m.original) return;
      session.active = !session.active;
      drag = null;
      update();
    }
    function change(next) {
      const c = current();
      if (next.some((v, i) => v !== c.v[i])) {
        c.undo.push(c.v);
        c.v = next;
      }
      update();
    }
    function undo() {
      const c = current();
      if (c.undo.length) c.v = c.undo.pop();
      update();
    }
    function mode(t) {
      tab = t;
      drag = null;
      $('#sliders').replaceChildren();
      for (let i = t; i < t + 3; i++) {
        const row = document.createElement('div');
        row.className = 'track';
        row.innerHTML = '<b>' + keys[i] + '</b><output></output><button aria-label="Decrease ' + keys[i] +
          '">−</button><input type="range" aria-label="' + keys[i] + '" min="0" max="' + max[i] +
          '"><button aria-label="Increase ' + keys[i] + '">+</button>';
        const [minus, plus] = row.querySelectorAll('button');
        minus.onclick = () => change(adjusted(i, read(i) - 1));
        plus.onclick = () => change(adjusted(i, read(i) + 1));
        const r = row.querySelector('input');
        r.oninput = () => {
          if (!drag) drag = values;
          current().v = adjusted(i, +r.value);
          update();
        };
        r.onchange = () => {
          if (drag) current().undo.push(drag);
          drag = null;
          update();
        };
        $('#sliders').append(row);
      }
      update();
    }
    function update() {
      const c = current();
      const active = session.active;
      values = c.v;
      const rgb = values.slice(3),
        hex = hexOf(rgb);
      $('#a').textContent = m.hex;
      $('#saved').style.background = m.hex;
      $('#draft').style.background = hex;
      $('#b').textContent = hex;
      $('#wb').hidden = !m.original;
      $('#wb').setAttribute('aria-checked', active);
      $('#wbLabel').textContent = 'WB correction · ' + (active ? 'On' : 'Off');
      $('#ref').textContent = active ? refs.get(m.wb.reference) + ' · Corrected base' : 'Before correction · ' + m.original;
      $('#rgb').setAttribute('aria-pressed', tab === 3);
      $('#hsl').setAttribute('aria-pressed', tab === 0);
      root.querySelectorAll('.track').forEach((row, k) => {
        const i = tab + k,
          n = read(i);
        row.querySelector('output').textContent = n + units[i];
        const r = row.querySelector('input');
        r.value = n;
        const stops = Array.from({length:13}, (_, j) => hexOf(adjusted(i, max[i] * j / 12).slice(3)));
        r.style.setProperty('--gradient', 'linear-gradient(90deg,' + stops.join(',') + ')');
        row.children[2].disabled = i > 0 && n === 0;
        row.children[4].disabled = i > 0 && n === max[i];
      });
      $('#numbers').textContent = tab ? 'HSL   ' + read(0) + '°  /  ' + read(1) + '%  /  ' + read(2) + '%' :
        'RGB   ' + rgb.join('  /  ');
      $('#undo').disabled = !c.undo.length;
      $('#reset').disabled = values.every((n, i) => n === c.base[i]);
      $('#import').disabled = hex !== m.hex.toUpperCase();
      $('#save').disabled = !creating && hex === m.hex.toUpperCase();
    }
    let pending, busy = false;
    const form = $('#form'), input = $('#name'), notice = $('#notice');
    function back() {
      form.hidden = true;
      $('#controls').hidden = false;
      $('#save').focus();
    }
    function close() {
      if (busy) return;
      dialog.close();
      dialog.remove();
    }
    dialog.oncancel = e => {
      e.preventDefault();
      if (!busy) form.hidden ? close() : back();
    };
    $('.icon').onclick = close;
    $('#shade').onclick = e => { if (e.target === $('#shade')) close(); };
    $('#wb').onclick = toggleWB;
    $('#hsl').onclick = () => mode(0);
    $('#rgb').onclick = () => mode(3);
    root.querySelectorAll('.opts button').forEach((button,i) => button.onclick = () => preset(i));
    $('#undo').onclick = undo;
    $('#reset').onclick = () => change(current().base);
    $('#back').onclick = back;
    $('#save').onclick = () => {
      $('#controls').hidden = true;
      form.hidden = false;
      notice.textContent = 'Save a new color at the top of the list or copy its Markdown block.';
      $('#manual').hidden = true;
      if (!input.value) input.value = creating && !record ? hexOf(values.slice(3)) : m.name.slice(0, 88) + ' · variation';
      input.focus();
      input.select();
    };
    $('#note').value = m.note || '';
    input.oninput = $('#note').oninput = () => { $('#manual').hidden = true; notice.textContent = ''; };
    async function submit(save) {
      if (busy) return;
      const name = input.value.trim(), hex = hexOf(values.slice(3));
      if (!name) { notice.textContent = 'Enter a name.'; input.focus(); return; }
      const note = $('#note').value.trim();
      if (pending?.name !== name || pending.hex !== hex || (pending.note || '') !== note) {
        pending = {version:1, id:uuid(), name, timestamp:Date.now(), hex};
        if (note) pending.note = note;
        if (!creating || record) pending.type = 'variation';
        if (typeof m.id === 'string' && m.id) pending.parentId = m.id;
      }
      await storeItem(pending, save, notice);
    }
    async function storeItem(entry, save, notice) {
      if (busy) return;
      const json = serialize(entry);
      const item = fence(json);
      busy = true;
      form.inert = true;
      $('#controls').inert = true;
      try {
        if (!save) {
          await copy(item, dialog);
          notice.textContent = 'Copied. Paste the block above the renderer in the note source.';
          return;
        }
        notice.textContent = 'Saving…';
        const problem = await updateNote(source, {insert:item, id:entry === m ? m.id : null});
        if (problem) { notice.textContent = problem; return; }
        const added = insertRows([entry]);
        busy = false;
        close();
        added.querySelector('summary').focus();
      } catch (_) {
        notice.textContent = save ? 'Save unconfirmed. Check the note before retrying or use Copy item.'
          : 'Select and copy the block below.';
        if (!save) {
          $('#manual').hidden = false;
          $('#manual').value = item;
        }
      } finally {
        busy = false;
        form.inert = false;
        $('#controls').inert = false;
      }
    }
    $('#copy').onclick = () => submit(false);
    form.onsubmit = e => { e.preventDefault(); submit(true); };
    if (creating) {
      $('#save').textContent = $('#form .primary').textContent = 'Save';
      $('#form label').textContent = 'Name the new color';
      $('#manual').setAttribute('aria-label', 'Color block');
      $('#a').parentElement.firstChild.textContent = 'Start ';
      $('#seed').hidden = false;
      $('#origin').textContent = status === 'Clipboard color' ? status : status + ' · using grey';
      if (record) {
        $('#origin').textContent = 'WhatColorIsThis · ' + (m.id ? 'ID ' + m.id.slice(0,8) : 'legacy record');
        $('#import').hidden = !m.id;
        $('#import').onclick = () => storeItem(m, true, $('#origin'));
      }
      function pasteColor(text) {
        const color = parseColor(text);
        $('#paste').value = '';
        if (!color) { $('#origin').textContent = 'Unrecognized color. Try pasting HEX or RGB.'; return; }
        if (record || typeof color === 'object') {
          close();
          openColor(color, 'Clipboard color');
          return;
        }
        $('#origin').textContent = 'Pasted ' + color;
        change(makeDraft(color).v);
      }
      // A single-line input strips the line breaks in a copied Markdown block.
      $('#paste').onpaste = e => {
        if (!e.clipboardData) return;
        e.preventDefault();
        pasteColor(e.clipboardData.getData('text/plain'));
      };
      $('#paste').oninput = e => pasteColor(e.target.value);
    }
    $('#heading').textContent = m.name;
    mode(0);
    document.body.append(dialog);
    dialog.showModal();
  }
  function render(m, source) {
    const row = document.createElement('details');
    row.className = 'wcit-record';
    sources.set(row, source);
    const summary = add(row, 'summary', '');
    add(summary, 'span', '', 'wcit-dot').style.backgroundColor = m.hex;
    add(summary, 'span', m.name, 'wcit-name');
    summary.addEventListener('click', event => {
      if (selection.hidden) return;
      event.preventDefault();
      if (locked) return;
      mark(row, !row.classList.contains('wcit-checked'));
      refreshSelection();
    });
    // Build each measurement panel only when the reader first opens it.
    row.addEventListener('toggle', () => {
      scheduleToggle();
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
    swatch(m.hex, m.type === 'variation' ? 'Variation' : m.wb ? 'Corrected' : 'Color');
    if (m.original) swatch(m.original, 'Original');
    const rgb = rgbOf(m.hex);
    const rgbText = 'RGB(' + rgb.join(', ') + ')';
    add(card, 'div', rgbText + '\n' + hsl(rgb), 'wcit-data');
    const lines = [];
    if (m.wb) {
      const w = m.wb;
      if (w.measured) lines.push(refs.get(w.reference) + ' · RGB(' + w.measured.join(', ') + ')');
      lines.push('WB  ' + ['r','g','b'].map(k => k.toUpperCase() + ' × ' + w[k].toFixed(6)).join('  '));
    }
    if (m.cct) {
      const t = m.cct;
      lines.push('Estimated CCT ' + t.estimated + ' K');
      if ('calibrated' in t) lines.push('Calibrated CCT ' + t.calibrated + ' K');
      lines.push('Duv ' + (t.duv >= 0 ? '+' : '') + t.duv.toFixed(6));
    }
    if (m.device) {
      const d = m.device;
      lines.push(d.manufacturer + ' ' + d.model + ' · Camera ' + d.camera,
        'Torch ' + (m.flash ? 'on' : 'off') + ' · ' + m.sampleSize + ' × ' + m.sampleSize + ' px',
        'WhatColorIsThis ' + m.appVersion);
    }
    if (typeof m.parentId === 'string') lines.push('Parent ' + m.parentId);
    if (typeof m.id === 'string') lines.push('ID ' + m.id);
    if (lines.length) add(card, 'div', lines.join('\n'), 'wcit-data');
    if (m.note) add(card, 'div', m.note, 'wcit-note');
    const bar = add(card, 'div', '', 'wcit-actions');
    const edit = add(bar, 'button', 'Edit copy');
    edit.type = 'button';
    edit.onclick = () => editor(card.parentElement, m, source);
    const rename = add(bar, 'button', 'Rename');
    const noteButton = add(bar, 'button', m.note ? 'Edit note' : 'Add note');
    rename.type = noteButton.type = 'button';
    rename.onclick = () => editField('name', rename);
    noteButton.onclick = () => editField('note', noteButton);
    function editField(key, trigger) {
      const naming = key === 'name';
      const row = card.parentElement;
      const panel = add(card, 'div', '');
      bar.hidden = true;
      const field = add(panel, naming ? 'input' : 'textarea', '');
      field.setAttribute('aria-label', naming ? 'Color name' : 'Color note');
      if (!naming) field.rows = 4;
      field.value = m[key] || '';
      const actions = add(panel, 'div', '', 'wcit-actions');
      const save = add(actions, 'button', naming ? 'Save name' : 'Save note');
      const cancel = add(actions, 'button', 'Cancel');
      save.type = cancel.type = 'button';
      const feedback = add(actions, 'span', '');
      feedback.setAttribute('role', 'status');
      cancel.onclick = () => {
        panel.remove();
        bar.hidden = false;
        trigger.focus();
      };
      save.onclick = async () => {
        const value = field.value.trim();
        if (naming && !value) {
          feedback.textContent = 'Enter a name.';
          field.focus();
          return;
        }
        if (value === (m[key] || '')) { cancel.click(); return; }
        const updated = {...m};
        if (value) updated[key] = value;
        else delete updated.note;
        const json = serialize(updated);
        save.disabled = cancel.disabled = field.disabled = true;
        feedback.textContent = 'Saving…';
        try {
          const problem = await updateNote(source, {replace:fence(json)});
          if (problem) { feedback.textContent = problem; return; }
          sources.set(row, json);
          if (naming) row.querySelector('.wcit-name').textContent = value;
          card.replaceChildren();
          fillDetails(card, updated, json);
        } catch (_) {
          feedback.textContent = 'Save unconfirmed. Check the catalogue before retrying.';
        } finally {
          save.disabled = cancel.disabled = field.disabled = false;
        }
      };
      field.onkeydown = event => {
        if (event.isComposing) return;
        if (event.key === 'Escape') cancel.click();
        if (naming && event.key === 'Enter') {
          event.preventDefault();
          save.click();
        }
      };
      field.focus();
      if (naming) field.select();
    }
    const status = document.createElement('span');
    status.setAttribute('role', 'status');
    for (const [label, value] of [['Copy HEX',m.hex],['Copy RGB',rgbText],
        ['Copy item',fence(source)]]) {
      const button = add(bar, 'button', label);
      button.type = 'button';
      button.onclick = async () => {
        try { await copy(value); status.textContent = 'Copied'; }
        catch (_) { status.textContent = 'Copy failed. Use the note source.'; }
      };
    }
    const remove = add(bar, 'button', 'Delete');
    remove.type = 'button';
    remove.onclick = async () => {
      if (!window.confirm('Delete “' + m.name + '” (' + m.hex + ') from this catalogue?\nOther colors will stay.')) return;
      const row = card.parentElement;
      remove.disabled = edit.disabled = rename.disabled = noteButton.disabled = true;
      status.textContent = 'Deleting…';
      try {
        const problem = await updateNote(source, {remove:true});
        if (problem) { status.textContent = problem; return; }
        const rows = Array.from(document.querySelectorAll('details.wcit-record'));
        const index = rows.indexOf(row);
        row.remove();
        syncToggle();
        const next = rows[index + 1] || rows[index - 1];
        if (next) next.querySelector('summary').focus({preventScroll:true});
        else if (empty) empty.hidden = false;
      } catch (_) {
        status.textContent = 'Deletion unconfirmed. Reload the note before retrying.';
      } finally {
        remove.disabled = edit.disabled = rename.disabled = noteButton.disabled = false;
      }
    };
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
  syncToggle();
})();
</script>
