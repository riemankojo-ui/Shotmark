(() => {
  const $ = s => document.querySelector(s);
  const view = $('#view');
  const ctx = view.getContext('2d');

  const COLORS = ['#ff3b30', '#ffcc00', '#34c759', '#4c8dff', '#ffffff', '#000000'];
  let tool = 'arrow', color = COLORS[0], size = 5;
  let undoStack = [];
  let before = null, start = null, last = null;
  let cropBase = null, cropRect = null;
  let hasImage = false;

  const shot = () => window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.Shot;
  const lw = () => size * view.width / 540;

  function toast(msg) {
    const t = $('#toast');
    t.textContent = msg; t.classList.add('show');
    setTimeout(() => t.classList.remove('show'), 1800);
  }

  function copyView() {
    const c = document.createElement('canvas');
    c.width = view.width; c.height = view.height;
    c.getContext('2d').drawImage(view, 0, 0);
    return c;
  }
  function putCanvas(c) {
    view.width = c.width; view.height = c.height;
    ctx.drawImage(c, 0, 0);
  }
  function pushUndo(c) {
    undoStack.push(c);
    if (undoStack.length > 20) undoStack.shift();
  }

  // ---------- loading ----------
  function loadImage(src) {
    return new Promise(res => {
      const img = new Image();
      img.onload = () => {
        view.width = img.naturalWidth; view.height = img.naturalHeight;
        ctx.drawImage(img, 0, 0);
        undoStack = []; cancelCrop(); hasImage = true;
        $('#empty').hidden = true; $('#editor').hidden = false;
        res();
      };
      img.src = src;
    });
  }

  async function loadPending() {
    const s = shot();
    if (!s) return;
    try {
      const r = await s.getPending();
      if (r && r.data) await loadImage('data:image/png;base64,' + r.data);
    } catch (e) { toast('Could not load screenshot'); }
  }

  // ---------- drawing ----------
  function style() {
    ctx.strokeStyle = color; ctx.fillStyle = color;
    ctx.lineWidth = lw(); ctx.lineCap = 'round'; ctx.lineJoin = 'round';
  }
  function drawArrow(a, b) {
    style();
    const ang = Math.atan2(b.y - a.y, b.x - a.x);
    const head = lw() * 4.5;
    ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.stroke();
    ctx.beginPath();
    ctx.moveTo(b.x, b.y);
    ctx.lineTo(b.x - head * Math.cos(ang - Math.PI / 6), b.y - head * Math.sin(ang - Math.PI / 6));
    ctx.lineTo(b.x - head * Math.cos(ang + Math.PI / 6), b.y - head * Math.sin(ang + Math.PI / 6));
    ctx.closePath(); ctx.fill();
  }
  function drawCircle(a, b) {
    style();
    const rx = Math.abs(b.x - a.x) / 2, ry = Math.abs(b.y - a.y) / 2;
    ctx.beginPath();
    ctx.ellipse((a.x + b.x) / 2, (a.y + b.y) / 2, Math.max(rx, 1), Math.max(ry, 1), 0, 0, Math.PI * 2);
    ctx.stroke();
  }
  function drawCropOverlay(a, b) {
    const x = Math.min(a.x, b.x), y = Math.min(a.y, b.y);
    const w = Math.abs(b.x - a.x), h = Math.abs(b.y - a.y);
    ctx.fillStyle = 'rgba(0,0,0,.6)';
    ctx.fillRect(0, 0, view.width, y);
    ctx.fillRect(0, y + h, view.width, view.height - y - h);
    ctx.fillRect(0, y, x, h);
    ctx.fillRect(x + w, y, view.width - x - w, h);
    ctx.strokeStyle = '#fff'; ctx.lineWidth = Math.max(2, view.width / 300);
    ctx.setLineDash([view.width / 50, view.width / 70]);
    ctx.strokeRect(x, y, w, h); ctx.setLineDash([]);
    cropRect = { x, y, w, h };
  }

  function pos(e) {
    const r = view.getBoundingClientRect();
    return { x: (e.clientX - r.left) * view.width / r.width,
             y: (e.clientY - r.top) * view.height / r.height };
  }

  view.addEventListener('pointerdown', e => {
    if (!hasImage) return;
    view.setPointerCapture(e.pointerId);
    start = last = pos(e);
    if (tool === 'crop') {
      before = cropBase || copyView();
    } else {
      before = copyView();
      if (tool === 'pen') { style(); ctx.beginPath(); ctx.arc(start.x, start.y, lw() / 2, 0, 7); ctx.fill(); }
    }
  });

  view.addEventListener('pointermove', e => {
    if (!start) return;
    const p = pos(e);
    if (tool === 'pen') {
      style(); ctx.beginPath(); ctx.moveTo(last.x, last.y); ctx.lineTo(p.x, p.y); ctx.stroke();
      last = p; return;
    }
    ctx.drawImage(before, 0, 0);
    if (tool === 'arrow') drawArrow(start, p);
    else if (tool === 'circle') drawCircle(start, p);
    else if (tool === 'crop') drawCropOverlay(start, p);
    last = p;
  });

  const finish = e => {
    if (!start) return;
    const p = last;
    const moved = Math.hypot(p.x - start.x, p.y - start.y) > 6;
    if (tool === 'pen') {
      pushUndo(before);
    } else if (tool === 'crop') {
      if (moved && cropRect && cropRect.w > 20 && cropRect.h > 20) {
        cropBase = before; $('#cropBar').hidden = false;
      } else { cancelCrop(); }
    } else if (moved) {
      pushUndo(before);
    } else {
      putCanvas(before); // tap without dragging: ignore
    }
    start = null; before = null;
  };
  view.addEventListener('pointerup', finish);
  view.addEventListener('pointercancel', finish);

  // ---------- crop ----------
  function cancelCrop() {
    if (cropBase) putCanvas(cropBase);
    cropBase = null; cropRect = null; $('#cropBar').hidden = true;
  }
  function applyCrop() {
    if (!cropBase || !cropRect) return;
    const { x, y, w, h } = cropRect;
    const full = cropBase;
    pushUndo(full);
    const out = document.createElement('canvas');
    out.width = Math.round(w); out.height = Math.round(h);
    out.getContext('2d').drawImage(full, x, y, w, h, 0, 0, out.width, out.height);
    cropBase = null; cropRect = null; $('#cropBar').hidden = true;
    putCanvas(out);
  }
  $('#cropApply').onclick = applyCrop;
  $('#cropCancel').onclick = cancelCrop;

  // ---------- UI ----------
  const colorsEl = $('#colors');
  COLORS.forEach((c, i) => {
    const b = document.createElement('button');
    b.style.background = c; if (i === 0) b.className = 'on';
    b.onclick = () => { color = c; [...colorsEl.children].forEach(x => x.classList.remove('on')); b.classList.add('on'); };
    colorsEl.appendChild(b);
  });
  $('#size').oninput = e => size = +e.target.value;

  document.querySelectorAll('#tools button').forEach(b => {
    b.onclick = () => {
      if (tool === 'crop' && b.dataset.tool !== 'crop') cancelCrop();
      tool = b.dataset.tool;
      document.querySelectorAll('#tools button').forEach(x => x.classList.toggle('on', x === b));
    };
  });

  $('#btnUndo').onclick = () => {
    if (cropBase) { cancelCrop(); return; }
    const c = undoStack.pop();
    if (c) putCanvas(c); else toast('Nothing to undo');
  };

  $('#btnClose').onclick = () => {
    hasImage = false; $('#editor').hidden = true; $('#empty').hidden = false;
    const s = shot(); if (s) s.done();
  };

  $('#btnSave').onclick = async () => {
    if (cropBase) applyCrop();
    const data = view.toDataURL('image/png').split(',')[1];
    const s = shot();
    if (s) {
      try {
        await s.save({ data });
        toast('Saved to Pictures/ShotMark ✓');
        setTimeout(() => { hasImage = false; $('#editor').hidden = true; $('#empty').hidden = false; s.done(); }, 900);
      } catch (e) { toast('Save failed'); }
    } else {
      const a = document.createElement('a');
      a.href = 'data:image/png;base64,' + data; a.download = 'shotmark.png'; a.click();
    }
  };

  $('#btnSettings').onclick = () => {
    const s = shot();
    if (s) s.openSettings(); else toast('Only works inside the Android app');
  };

  $('#file').onchange = e => {
    const f = e.target.files[0]; if (!f) return;
    const r = new FileReader();
    r.onload = () => loadImage(r.result);
    r.readAsDataURL(f);
  };

  window.addEventListener('shotarrived', loadPending);
  document.addEventListener('visibilitychange', () => { if (!document.hidden) loadPending(); });
  window.addEventListener('focus', loadPending);
  loadPending();
})();
