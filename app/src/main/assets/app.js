'use strict';
/* Smart Scanner interface. Native side: window.Android (see MainActivity.Bridge). */
const NA = window.Android || null;
const $ = s => document.querySelector(s);
const esc = s => String(s == null ? '' : s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

/* ------------------------------------------------------------------ language */
const T = {
  en: {
    app: 'Smart Scanner', scan: 'Scan', import: 'Import file', docs: 'My documents',
    empty: 'No documents yet.\nTap “Scan” to photograph a paper, or “Import file” to open a PDF, image or text file.',
    pages: 'pages', page: 'Page', ocr: 'Extract text', text: 'Text', translate: 'Translate', tashkeel: 'Tashkeel',
    summary: 'Summary', read: 'Read aloud', export: 'Share / Save', rename: 'Rename', del: 'Delete',
    original: 'Original', translation: 'Translation', copy: 'Copy', copied: 'Copied', save: 'Save', cancel: 'Cancel',
    ocrLang: 'What language is the document in?', arabic: 'Arabic', latin: 'English and other Latin languages',
    reading: 'Reading the text…', ocrPage: 'Reading page {a} of {b}…', noText: 'No text was found. Try a clearer photo.',
    needText: 'Extract the text first.', onlyAr: 'Tashkeel works on Arabic text only.',
    tkRun: 'Adding tashkeel… {p}%', tkDone: 'Tashkeel added ✓', trTo: 'Translate to', trDl: 'Downloading the language (first time only)…',
    trRun: 'Translating… {p}%', trDone: 'Translation ready ✓', trErr: 'Translation failed. Connect to the internet once to download the language.',
    sumDone: 'Summary ready ✓', sumNote: 'The summary picks the most important sentences of the text.',
    exTitle: 'Share or save', exPdf: 'PDF (pages)', exImg: 'Images (JPG)', exDocx: 'Word (.docx)', exTxt: 'Text (.txt)',
    which: 'Which text?', share: 'Share', saveDev: 'Save to phone', saved: 'Saved ✓', failed: 'Something went wrong',
    delQ: 'Delete this document?', yes: 'Yes, delete', rot: 'Rotate', left: 'Move earlier', right: 'Move later', delPage: 'Delete page',
    limit: 'Today’s free limit for this feature is used up.', limitT: 'Daily limit reached',
    left2: 'Free today: {n}', prem: 'Premium', premT: 'Smart Scanner Premium',
    pf1: 'Unlimited scans and imports', pf2: 'Unlimited translation, tashkeel and summaries', pf3: 'Read any text aloud 🔊', pf4: 'No ads',
    monthly: 'Monthly', yearly: 'Yearly', subscribe: 'Subscribe', soon: 'Subscriptions open when the app is published on Google Play.',
    premOn: 'Premium is active ✓ Thank you!', readPrem: 'Reading aloud is a Premium feature.',
    stop: 'Stop', speed: 'Speed', noTts: 'No text-to-speech voice on this phone.',
    rateT: 'Do you like Smart Scanner?', rateP: 'Rate us on Google Play if you like the app ⭐', rateNow: 'Rate now', later: 'Later',
    settings: 'Settings', support: 'Contact support', rateUs: 'Rate the app', scanErr: 'The scanner could not start. Update Google Play services and try again.',
    impErr: 'This file could not be opened.', name: 'Document name', more: 'More',
  },
  ar: {
    app: 'ماسح ذكي', scan: 'سكان', import: 'استيراد ملف', docs: 'مستنداتي',
    empty: 'لا توجد مستندات بعد.\nاضغط «سكان» لتصوير ورقة، أو «استيراد ملف» لفتح ملف PDF أو صورة أو ملف نصي.',
    pages: 'صفحات', page: 'صفحة', ocr: 'استخراج النص', text: 'النص', translate: 'ترجمة', tashkeel: 'تشكيل',
    summary: 'تلخيص', read: 'قراءة بصوت', export: 'مشاركة / حفظ', rename: 'إعادة تسمية', del: 'حذف',
    original: 'الأصل', translation: 'الترجمة', copy: 'نسخ', copied: 'تم النسخ', save: 'حفظ', cancel: 'إلغاء',
    ocrLang: 'ما لغة المستند؟', arabic: 'العربية', latin: 'الإنجليزية واللغات اللاتينية الأخرى',
    reading: 'جارٍ قراءة النص…', ocrPage: 'جارٍ قراءة الصفحة {a} من {b}…', noText: 'لم يُعثر على نص. جرّب صورة أوضح.',
    needText: 'استخرج النص أولًا.', onlyAr: 'التشكيل يعمل مع النص العربي فقط.',
    tkRun: 'جارٍ التشكيل… {p}٪', tkDone: 'تم التشكيل ✓', trTo: 'الترجمة إلى', trDl: 'جارٍ تنزيل اللغة (أول مرة فقط)…',
    trRun: 'جارٍ الترجمة… {p}٪', trDone: 'الترجمة جاهزة ✓', trErr: 'تعذّرت الترجمة. اتصل بالإنترنت مرة واحدة لتنزيل اللغة.',
    sumDone: 'التلخيص جاهز ✓', sumNote: 'التلخيص يختار أهم الجمل في النص.',
    exTitle: 'مشاركة أو حفظ', exPdf: 'PDF (الصفحات)', exImg: 'صور (JPG)', exDocx: 'وورد (docx.)', exTxt: 'نص (txt.)',
    which: 'أي نص؟', share: 'مشاركة', saveDev: 'حفظ على الموبايل', saved: 'تم الحفظ ✓', failed: 'حدث خطأ',
    delQ: 'حذف هذا المستند؟', yes: 'نعم، احذف', rot: 'تدوير', left: 'تحريك للأمام', right: 'تحريك للخلف', delPage: 'حذف الصفحة',
    limit: 'انتهى الحد المجاني لهذه الميزة اليوم.', limitT: 'وصلت للحد اليومي',
    left2: 'المتبقي مجانًا اليوم: {n}', prem: 'بريميوم', premT: 'ماسح ذكي بريميوم',
    pf1: 'سكان واستيراد بلا حدود', pf2: 'ترجمة وتشكيل وتلخيص بلا حدود', pf3: 'قراءة أي نص بصوت عالٍ 🔊', pf4: 'بدون إعلانات',
    monthly: 'شهري', yearly: 'سنوي', subscribe: 'اشترك', soon: 'الاشتراك يفتح عند نشر التطبيق على جوجل بلاي.',
    premOn: 'بريميوم مفعّل ✓ شكرًا لك!', readPrem: 'القراءة بصوت عالٍ ميزة للمشتركين.',
    stop: 'إيقاف', speed: 'السرعة', noTts: 'لا يوجد صوت قراءة على هذا الموبايل.',
    rateT: 'هل أعجبك ماسح ذكي؟', rateP: 'قيّمنا في جوجل إذا أعجبك التطبيق ⭐', rateNow: 'قيّم الآن', later: 'لاحقًا',
    settings: 'الإعدادات', support: 'تواصل مع الدعم', rateUs: 'قيّم التطبيق', scanErr: 'تعذّر تشغيل الماسح. حدّث خدمات Google Play وحاول مرة أخرى.',
    impErr: 'تعذّر فتح هذا الملف.', name: 'اسم المستند', more: 'المزيد',
  }
};
const LANG = (((NA && NA.lang && NA.lang()) || navigator.language || 'en').toLowerCase().startsWith('ar')) ? 'ar' : 'en';
const t = (k, v) => { let s = (T[LANG][k] || T.en[k] || k); if (v) for (const x in v) s = s.replace('{' + x + '}', v[x]); return s; };
document.documentElement.lang = LANG;
document.documentElement.dir = LANG === 'ar' ? 'rtl' : 'ltr';

/* languages offered for translation (ML Kit codes), shown by their own names */
const TR_LANGS = [['ar', 'العربية'], ['en', 'English'], ['fr', 'Français'], ['es', 'Español'], ['de', 'Deutsch'], ['it', 'Italiano'],
  ['pt', 'Português'], ['tr', 'Türkçe'], ['ru', 'Русский'], ['zh', '中文'], ['ja', '日本語'], ['ko', '한국어'], ['hi', 'हिन्दी'],
  ['ur', 'اردو'], ['fa', 'فارسی'], ['id', 'Bahasa Indonesia'], ['ms', 'Bahasa Melayu'], ['nl', 'Nederlands'], ['sv', 'Svenska'],
  ['pl', 'Polski'], ['uk', 'Українська'], ['el', 'Ελληνικά'], ['he', 'עברית'], ['bn', 'বাংলা'], ['th', 'ไทย'], ['vi', 'Tiếng Việt'], ['ro', 'Română']];

/* ------------------------------------------------------------------ storage, premium, daily limits */
const store = {
  get(k, d) { try { const v = localStorage.getItem(k); return v == null ? d : JSON.parse(v); } catch (e) { return d; } },
  set(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) { } }
};
let PREM = !!(NA && NA.isPremium && NA.isPremium());
const FREE = { scan: 3, tr: 2, tk: 2, sum: 3 };
function today() { const d = new Date(); return d.getFullYear() + '-' + (d.getMonth() + 1) + '-' + d.getDate(); }
function usage() { const u = store.get('use', {}); if (u.d !== today()) return { d: today() }; return u; }
function leftOf(k) { return PREM ? Infinity : Math.max(0, FREE[k] - (usage()[k] || 0)); }
function useOne(k) { if (PREM) return; const u = usage(); u[k] = (u[k] || 0) + 1; store.set('use', u); }
function canUse(k) { if (leftOf(k) > 0) return true; openPremium(t('limit')); return false; }

/* ------------------------------------------------------------------ small UI helpers */
let toastTimer = null;
function toast(s) { const el = $('#toast'); el.textContent = s; el.classList.remove('hidden'); clearTimeout(toastTimer); toastTimer = setTimeout(() => el.classList.add('hidden'), 2600); }
function busy(on, txt) { $('#busy').classList.toggle('hidden', !on); $('#busyTxt').textContent = txt || ''; }
function sheet(html) { $('#sheetBox').innerHTML = html; $('#sheet').classList.remove('hidden'); }
function closeSheet() { $('#sheet').classList.add('hidden'); $('#sheetBox').innerHTML = ''; }
$('#sheet').addEventListener('click', e => { if (e.target.id === 'sheet') closeSheet(); });
const isArabic = s => { const a = (s.match(/[\u0600-\u06FF]/g) || []).length, l = (s.match(/[A-Za-z]/g) || []).length; return a > 20 && a > l; };

/* ------------------------------------------------------------------ navigation */
let stack = [{ v: 'home' }];
let DOC = null;          // current document (from Android.getDoc)
function go(view) { stack.push(view); render(); }
function back() {
  if (!$('#sheet').classList.contains('hidden')) { closeSheet(); return; }
  if (reading) { stopRead(); return; }
  if (stack.length > 1) { saveEdits(); stack.pop(); render(); return; }
  NA && NA.exitApp();
}
window.__back = back;
function loadDoc(id) { try { DOC = JSON.parse(NA.getDoc(id)); } catch (e) { DOC = null; } return DOC; }

function render() {
  const cur = stack[stack.length - 1];
  if (cur.v === 'home') renderHome();
  else if (cur.v === 'doc') renderDoc(cur.id);
  else if (cur.v === 'text') renderText(cur.id, cur.tab);
  window.scrollTo(0, 0);
}

/* ------------------------------------------------------------------ home */
function fmtDate(ms) { try { return new Date(ms).toLocaleDateString(LANG === 'ar' ? 'ar-EG' : undefined, { day: 'numeric', month: 'short', year: 'numeric' }); } catch (e) { return ''; } }
function renderHome() {
  let docs = [];
  try { docs = JSON.parse(NA ? NA.listDocs() : '[]'); } catch (e) { }
  const sc = leftOf('scan');
  $('#app').innerHTML = `
    <div class="top"><h1>📄 ${esc(t('app'))}</h1>
      ${PREM ? '' : `<button class="ic" id="bPrem" aria-label="premium">💎</button>`}
      <button class="ic" id="bSet" aria-label="settings">⚙️</button></div>
    <div class="big">
      <button class="tool" id="bScan"><span class="e">📷</span>${esc(t('scan'))}</button>
      <button class="tool" id="bImp"><span class="e">📂</span>${esc(t('import'))}</button>
    </div>
    ${PREM ? '' : `<div class="quota">${esc(t('left2', { n: sc }))}</div>`}
    <div class="sec">${esc(t('docs'))}</div>
    <div class="list">${docs.length ? docs.map(d => {
      const p = d.pages || [];
      const th = p.length ? `<img loading="lazy" src="/docs/${esc(d.id)}/${esc(p[0])}">` : `<div class="ph">📝</div>`;
      return `<div class="doc" data-id="${esc(d.id)}">${th}<div><div class="t">${esc(d.title)}</div>
        <div class="s">${fmtDate(d.created)} · ${p.length} ${esc(t('pages'))}${d.hasText ? ' · 🔤' : ''}</div></div></div>`;
    }).join('') : `<div class="empty">${esc(t('empty')).replace(/\n/g, '<br>')}</div>`}</div>`;
  $('#bScan').onclick = () => { if (!canUse('scan')) return; withAd('scan', () => NA && NA.scan()); };
  $('#bImp').onclick = () => { if (!canUse('scan')) return; withAd('import', () => NA && NA.importFile()); };
  $('#bSet').onclick = openSettings;
  if ($('#bPrem')) $('#bPrem').onclick = () => openPremium('');
  document.querySelectorAll('.doc').forEach(el => el.onclick = () => go({ v: 'doc', id: el.dataset.id }));
}

window.__docAdded = id => { busy(false); useOne('scan'); stack = [{ v: 'home' }, { v: 'doc', id }]; render(); };
window.__busy = on => busy(on, on ? '…' : '');
window.__err = k => {
  busy(false);
  toast(k === 'scanner' || k === 'scan' ? t('scanErr') : k === 'import' ? t('impErr') : t('failed'));
};

/* ------------------------------------------------------------------ document screen */
function renderDoc(id) {
  const d = loadDoc(id);
  if (!d) { stack.pop(); render(); return; }
  const p = d.pages || [];
  const hasText = !!(d.text && d.text.trim());
  const ar = hasText && isArabic(d.text);
  const tools = [
    p.length ? ['ocr', '🔤', t('ocr')] : null,
    hasText ? ['text', '📝', t('text')] : null,
    ['translate', '🌐', t('translate')],
    ar ? ['tashkeel', '✨', t('tashkeel')] : null,
    ['summary', '🧾', t('summary')],
    ['read', '🔊', t('read')],
    ['export', '📤', t('export')],
    ['rename', '✏️', t('rename')],
    ['delete', '🗑️', t('del')],
  ].filter(Boolean);
  $('#app').innerHTML = `
    <div class="top"><button class="back" id="bBack">${LANG === 'ar' ? '→' : '←'}</button><h1>${esc(d.title)}</h1></div>
    <div class="grid">${tools.map(x => `<button class="tool${x[0] === 'read' && !PREM ? ' lock' : ''}" data-a="${x[0]}"><span class="e">${x[1]}</span>${esc(x[2])}</button>`).join('')}</div>
    ${p.length ? `<div class="sec">${p.length} ${esc(t('pages'))}</div>
    <div class="pages">${p.map((n, i) => `<div class="pg" data-i="${i}"><img loading="lazy" src="/docs/${esc(d.id)}/${esc(n)}"><span class="n">${i + 1}</span></div>`).join('')}</div>` : ''}
    ${hasText ? `<div class="sec">${esc(t('text'))}</div><div class="txtv" style="min-height:0;max-height:30vh" id="peek">${esc(d.text.slice(0, 1200))}${d.text.length > 1200 ? '…' : ''}</div>` : ''}`;
  $('#bBack').onclick = back;
  document.querySelectorAll('.tool').forEach(b => b.onclick = () => docAction(b.dataset.a));
  document.querySelectorAll('.pg').forEach(el => el.onclick = () => pageSheet(+el.dataset.i));
  if ($('#peek')) $('#peek').onclick = () => go({ v: 'text', id: d.id, tab: 'text' });
}

function docAction(a) {
  const d = DOC, hasText = !!(d.text && d.text.trim());
  if (a === 'ocr') return askOcr();
  if (a === 'text') return go({ v: 'text', id: d.id, tab: 'text' });
  if (a === 'export') return exportSheet();
  if (a === 'rename') return renameSheet();
  if (a === 'delete') return deleteSheet();
  if (!hasText) { toast(t('needText')); if ((d.pages || []).length) askOcr(); return; }
  if (a === 'translate') return translateSheet();
  if (a === 'tashkeel') return doTashkeel();
  if (a === 'summary') return doSummary();
  if (a === 'read') return go({ v: 'text', id: d.id, tab: 'text', autoRead: true });
}

function pageSheet(i) {
  const n = DOC.pages.length;
  sheet(`<h2>${esc(t('page'))} ${i + 1}</h2>
    <div class="opt" data-o="rotate"><span class="e">🔄</span>${esc(t('rot'))}</div>
    ${i > 0 ? `<div class="opt" data-o="up"><span class="e">⬅️</span>${esc(t('left'))}</div>` : ''}
    ${i < n - 1 ? `<div class="opt" data-o="down"><span class="e">➡️</span>${esc(t('right'))}</div>` : ''}
    <div class="opt" data-o="delete"><span class="e">🗑️</span>${esc(t('delPage'))}</div>
    <button class="btn ghost" id="sx">${esc(t('cancel'))}</button>`);
  $('#sx').onclick = closeSheet;
  document.querySelectorAll('.opt').forEach(o => o.onclick = () => {
    const op = o.dataset.o; closeSheet(); busy(true);
    if (op === 'rotate') NA.pageOp(DOC.id, 'rotate', i, 0);
    else if (op === 'up') NA.pageOp(DOC.id, 'move', i, i - 1);
    else if (op === 'down') NA.pageOp(DOC.id, 'move', i, i + 1);
    else NA.pageOp(DOC.id, 'delete', i, 0);
  });
}
window.__pagesChanged = () => { busy(false); render(); };

function renameSheet() {
  sheet(`<h2>${esc(t('rename'))}</h2><input class="name" id="nm" value="${esc(DOC.title)}" placeholder="${esc(t('name'))}">
    <div class="row"><button class="btn ghost" id="sx">${esc(t('cancel'))}</button><button class="btn" id="sv">${esc(t('save'))}</button></div>`);
  $('#sx').onclick = closeSheet;
  $('#sv').onclick = () => { const v = $('#nm').value.trim(); if (v) NA.renameDoc(DOC.id, v); closeSheet(); render(); };
}

function deleteSheet() {
  sheet(`<h2>${esc(t('delQ'))}</h2><p>${esc(DOC.title)}</p>
    <div class="row"><button class="btn ghost" id="sx">${esc(t('cancel'))}</button><button class="btn red" id="dl">${esc(t('yes'))}</button></div>`);
  $('#sx').onclick = closeSheet;
  $('#dl').onclick = () => { NA.deleteDoc(DOC.id); closeSheet(); stack = [{ v: 'home' }]; render(); };
}

/* ------------------------------------------------------------------ OCR */
function askOcr() {
  const last = store.get('ocrLang', LANG === 'ar' ? 'ar' : 'latin');
  sheet(`<h2>${esc(t('ocrLang'))}</h2>
    <div class="opt${last === 'ar' ? ' on' : ''}" data-l="ar"><span class="e">🇸🇦</span>${esc(t('arabic'))}</div>
    <div class="opt${last !== 'ar' ? ' on' : ''}" data-l="latin"><span class="e">🌍</span>${esc(t('latin'))}</div>
    <button class="btn ghost" id="sx">${esc(t('cancel'))}</button>`);
  $('#sx').onclick = closeSheet;
  document.querySelectorAll('.opt').forEach(o => o.onclick = () => {
    const l = o.dataset.l; store.set('ocrLang', l); closeSheet();
    busy(true, t('reading')); NA.ocr(DOC.id, l);
  });
}
window.__ocrProg = (i, n) => busy(true, t('ocrPage', { a: i + 1, b: n }));
window.__ocrDone = (id, ok) => {
  busy(false);
  const d = loadDoc(id);
  if (!ok) { toast(t('failed')); return; }
  if (!d || !d.text.trim()) { toast(t('noText')); render(); return; }
  stack.push({ v: 'text', id, tab: 'text' }); render();
};

/* ------------------------------------------------------------------ tashkeel */
function doTashkeel() {
  if (!isArabic(DOC.text)) { toast(t('onlyAr')); return; }
  if (!canUse('tk')) return;
  busy(true, t('tkRun', { p: 0 }));
  NA.tashkeel(DOC.id, DOC.text);
}
window.__tkProg = p => busy(true, t('tkRun', { p }));
window.__tkDone = (id, ok) => {
  busy(false);
  if (!ok) { toast(t('failed')); return; }
  useOne('tk'); toast(t('tkDone')); loadDoc(id);
  const cur = stack[stack.length - 1];
  if (cur.v === 'text') { cur.tab = 'tash'; render(); } else go({ v: 'text', id, tab: 'tash' });
  doneTask();
};

/* ------------------------------------------------------------------ translation */
function translateSheet() {
  const def = store.get('trTo', LANG === 'ar' ? (isArabic(DOC.text) ? 'en' : 'ar') : (isArabic(DOC.text) ? 'en' : 'ar'));
  sheet(`<h2>${esc(t('trTo'))}</h2>
    <select class="sel" id="tl">${TR_LANGS.map(l => `<option value="${l[0]}"${l[0] === def ? ' selected' : ''}>${esc(l[1])}</option>`).join('')}</select>
    <div class="row"><button class="btn ghost" id="sx">${esc(t('cancel'))}</button><button class="btn" id="go">${esc(t('translate'))}</button></div>`);
  $('#sx').onclick = closeSheet;
  $('#go').onclick = () => {
    const dst = $('#tl').value; store.set('trTo', dst); closeSheet();
    if (!canUse('tr')) return;
    withAd('translate', () => {
      busy(true, t('reading'));
      pendingTr = dst;
      if (isArabic(DOC.text)) window.__lang('ar'); else NA.detectLang(DOC.text);
    });
  };
}
let pendingTr = null;
window.__lang = code => {
  if (!pendingTr) return;
  const dst = pendingTr; pendingTr = null;
  let src = (code && code !== 'und') ? code.split('-')[0] : (store.get('ocrLang', 'latin') === 'ar' ? 'ar' : 'en');
  if (src === dst) { busy(false); toast('✓'); return; }
  busy(true, t('trRun', { p: 0 }));
  NA.translate(DOC.id, DOC.text, src, dst);
};
window.__trProg = p => busy(true, p < 0 ? t('trDl') : t('trRun', { p }));
window.__trDone = (id, ok, dst) => {
  busy(false);
  if (!ok) { toast(t('trErr')); return; }
  useOne('tr'); store.set('trLang_' + id, dst); toast(t('trDone')); loadDoc(id);
  const cur = stack[stack.length - 1];
  if (cur.v === 'text') { cur.tab = 'trans'; render(); } else go({ v: 'text', id, tab: 'trans' });
  doneTask();
};

/* ------------------------------------------------------------------ summary (extractive: picks the key sentences) */
const STOP = new Set(('the a an and or of to in on for is are was were be been it this that with as at by from not but have has had ' +
  'you he she they we i his her their our its which who what will would can could should may might there here than then so if ' +
  'في من على إلى الى عن أن ان إن هذا هذه ذلك التي الذي الذين و أو ثم كان كانت يكون لا ما لم لن قد كل بعض مع عند هو هي هم نحن أنا ' +
  'كما لكن بل أي إذا اذا حتى بين فيه فيها به بها له لها منه منها عليه عليها').split(/\s+/));
function summarize(text) {
  const sents = text.replace(/\s+/g, ' ').match(/[^.!?؟।。\n]+[.!?؟।。]?/g) || [];
  const clean = sents.map(s => s.trim()).filter(s => s.split(' ').length >= 4);
  if (clean.length <= 3) return clean.join(' ');
  const freq = {};
  const words = s => s.toLowerCase().replace(/[^\p{L}\p{N}\s]/gu, ' ').split(/\s+/).filter(w => w.length > 2 && !STOP.has(w));
  clean.forEach(s => words(s).forEach(w => freq[w] = (freq[w] || 0) + 1));
  const scored = clean.map((s, i) => {
    const ws = words(s); let sc = 0; ws.forEach(w => sc += freq[w]);
    sc = ws.length ? sc / Math.pow(ws.length, 0.6) : 0;
    if (i === 0) sc *= 1.25;
    return { i, s, sc };
  });
  const n = Math.max(3, Math.min(10, Math.round(clean.length * 0.25)));
  return scored.sort((a, b) => b.sc - a.sc).slice(0, n).sort((a, b) => a.i - b.i).map(x => '• ' + x.s).join('\n\n');
}
function doSummary() {
  if (!canUse('sum')) return;
  const s = summarize(DOC.text);
  NA.saveText(DOC.id, 'sum', s);
  useOne('sum'); loadDoc(DOC.id); toast(t('sumDone'));
  const cur = stack[stack.length - 1];
  if (cur.v === 'text') { cur.tab = 'sum'; render(); } else go({ v: 'text', id: DOC.id, tab: 'sum' });
  doneTask();
}

/* ------------------------------------------------------------------ text screen */
function textOf(tab) { return (DOC && DOC[tab]) || ''; }
function renderText(id, tab) {
  const d = loadDoc(id);
  if (!d) { stack.pop(); render(); return; }
  const cur = stack[stack.length - 1];
  const tabs = [['text', t('original')], d.tash ? ['tash', t('tashkeel')] : null, d.trans ? ['trans', t('translation')] : null, d.sum ? ['sum', t('summary')] : null].filter(Boolean);
  if (!tabs.some(x => x[0] === tab)) tab = cur.tab = 'text';
  const txt = textOf(tab);
  const dir = isArabic(txt) ? 'rtl' : 'ltr';
  $('#app').innerHTML = `
    <div class="top"><button class="back" id="bBack">${LANG === 'ar' ? '→' : '←'}</button><h1>${esc(d.title)}</h1></div>
    <div class="tabs">${tabs.map(x => `<button class="tab${x[0] === tab ? ' on' : ''}" data-t="${x[0]}">${esc(x[1])}</button>`).join('')}</div>
    ${tab === 'text' ? `<textarea class="txt" id="ed" dir="${dir}">${esc(txt)}</textarea>` : `<div class="txtv" id="tv" dir="${dir}">${esc(txt)}</div>`}
    ${tab === 'sum' ? `<p style="color:var(--sub);font-size:12.5px;margin:0 16px">${esc(t('sumNote'))}</p>` : ''}
    <div class="grid">
      <button class="tool" data-a="copy"><span class="e">📋</span>${esc(t('copy'))}</button>
      <button class="tool${PREM ? '' : ' lock'}" data-a="read"><span class="e">🔊</span>${esc(t('read'))}</button>
      <button class="tool" data-a="translate"><span class="e">🌐</span>${esc(t('translate'))}</button>
      <button class="tool" data-a="export"><span class="e">📤</span>${esc(t('export'))}</button>
      ${isArabic(d.text) ? `<button class="tool" data-a="tashkeel"><span class="e">✨</span>${esc(t('tashkeel'))}</button>` : ''}
      <button class="tool" data-a="summary"><span class="e">🧾</span>${esc(t('summary'))}</button>
    </div>`;
  $('#bBack').onclick = back;
  document.querySelectorAll('.tab').forEach(b => b.onclick = () => { saveEdits(); cur.tab = b.dataset.t; render(); });
  document.querySelectorAll('.tool').forEach(b => b.onclick = () => {
    const a = b.dataset.a; saveEdits();
    if (a === 'copy') { NA.copyText(textOf(cur.tab)); toast(t('copied')); }
    else if (a === 'read') { const tx = textOf(cur.tab), tb = cur.tab; withAd('read', () => startRead(tx, tb)); }
    else docAction(a);
  });
  if (cur.autoRead) { cur.autoRead = false; withAd('read', () => startRead(txt, tab)); }
}
function saveEdits() {
  const ed = $('#ed');
  if (ed && DOC && ed.value !== DOC.text) { NA.saveText(DOC.id, 'text', ed.value); DOC.text = ed.value; }
}

/* ------------------------------------------------------------------ read aloud (Premium) */
let reading = null;
function sentencesOf(text) { return (text.match(/[^.!?؟।。\n]+[.!?؟।。]*|\n+/g) || []).map(s => s.trim()).filter(Boolean); }
function startRead(text, tab) {
  if (!PREM) { openPremium(t('readPrem')); return; }
  if (!NA.ttsReady()) { toast(t('noTts')); return; }
  if (!text.trim()) return;
  const lang = isArabic(text) ? 'ar' : (tab === 'trans' ? store.get('trLang_' + DOC.id, 'en') : null);
  const begin = l => {
    const ss = sentencesOf(text);
    reading = { ss, i: 0, lang: l, rate: store.get('rate', 1) };
    const box = $('#tv') || $('#ed');
    const v = document.createElement('div');
    v.className = 'txtv'; v.id = 'tv'; v.dir = isArabic(text) ? 'rtl' : 'ltr';
    v.innerHTML = ss.map((s, i) => `<span data-i="${i}">${esc(s)}</span> `).join('');
    box.replaceWith(v);
    sheetReader();
    NA.keepAwake(true);
    speakNext();
  };
  if (lang) begin(lang);
  else { pendingRead = begin; NA.detectLang(text); }
}
let pendingRead = null;
const _lang0 = window.__lang;
window.__lang = code => {
  if (pendingRead) { const f = pendingRead; pendingRead = null; f(code && code !== 'und' ? code : 'en'); return; }
  _lang0(code);
};
function speakNext() {
  if (!reading) return;
  if (reading.i >= reading.ss.length) { stopRead(); doneTask(); return; }
  document.querySelectorAll('#tv span').forEach(s => s.classList.toggle('hl', +s.dataset.i === reading.i));
  const el = document.querySelector(`#tv span[data-i="${reading.i}"]`);
  if (el) el.scrollIntoView({ block: 'center', behavior: 'smooth' });
  if (!NA.speak('s' + reading.i, reading.ss[reading.i], reading.rate, reading.lang)) { toast(t('noTts')); stopRead(); }
}
window.__tts = (kind, id) => {
  if (!reading || id !== 's' + reading.i) return;
  reading.i++;
  speakNext();
};
function sheetReader() {
  const r = store.get('rate', 1);
  sheet(`<h2>🔊 ${esc(t('read'))}</h2>
    <div class="row">${[0.75, 1, 1.25, 1.5].map(v => `<button class="btn${v === r ? '' : ' ghost'}" data-r="${v}">${v}×</button>`).join('')}</div>
    <button class="btn red" id="st">${esc(t('stop'))}</button>`);
  document.querySelectorAll('[data-r]').forEach(b => b.onclick = () => {
    store.set('rate', +b.dataset.r); if (reading) { reading.rate = +b.dataset.r; NA.stopSpeak(); speakNext(); } sheetReader();
  });
  $('#st').onclick = stopRead;
}
function stopRead() {
  NA.stopSpeak(); NA.keepAwake(false);
  reading = null; closeSheet();
  document.querySelectorAll('#tv span.hl').forEach(s => s.classList.remove('hl'));
}

/* ------------------------------------------------------------------ export */
function exportSheet() {
  const d = DOC, hasPages = (d.pages || []).length > 0;
  const parts = [['text', t('original')], d.tash ? ['tash', t('tashkeel')] : null, d.trans ? ['trans', t('translation')] : null, d.sum ? ['sum', t('summary')] : null]
    .filter(Boolean).filter(p => (d[p[0]] || '').trim());
  let fmt = hasPages ? 'pdf' : 'docx', part = 'text';
  const draw = () => {
    const textFmt = fmt === 'docx' || fmt === 'txt';
    sheet(`<h2>${esc(t('exTitle'))}</h2>
      ${hasPages ? `<div class="opt${fmt === 'pdf' ? ' on' : ''}" data-f="pdf"><span class="e">📕</span>${esc(t('exPdf'))}</div>
      <div class="opt${fmt === 'images' ? ' on' : ''}" data-f="images"><span class="e">🖼️</span>${esc(t('exImg'))}</div>` : ''}
      ${parts.length ? `<div class="opt${fmt === 'docx' ? ' on' : ''}" data-f="docx"><span class="e">📘</span>${esc(t('exDocx'))}</div>
      <div class="opt${fmt === 'txt' ? ' on' : ''}" data-f="txt"><span class="e">📄</span>${esc(t('exTxt'))}</div>` : ''}
      ${textFmt && parts.length > 1 ? `<p>${esc(t('which'))}</p><div class="tabs">${parts.map(p => `<button class="tab${p[0] === part ? ' on' : ''}" data-p="${p[0]}">${esc(p[1])}</button>`).join('')}</div>` : ''}
      <div class="row"><button class="btn" id="sh">${esc(t('share'))}</button><button class="btn ghost" id="sv">${esc(t('saveDev'))}</button></div>`);
    document.querySelectorAll('[data-f]').forEach(o => o.onclick = () => { fmt = o.dataset.f; draw(); });
    document.querySelectorAll('[data-p]').forEach(o => o.onclick = () => { part = o.dataset.p; draw(); });
    $('#sh').onclick = () => { closeSheet(); NA.export(d.id, fmt, part, 'share'); };
    $('#sv').onclick = () => { closeSheet(); NA.export(d.id, fmt, part, 'save'); };
  };
  draw();
}
window.__exported = ok => { if (!ok) toast(t('failed')); else setTimeout(doneTask, 1500); };

/* interstitial ad before an action (native decides: free users, max once a minute) */
const adQ = {};
function withAd(tag, fn) { if (!NA || !NA.showAd) return fn(); adQ[tag] = fn; NA.showAd(tag); }
window.__adDone = tag => { const f = adQ[tag]; delete adQ[tag]; if (f) f(); };
window.__saved = ok => { toast(ok ? t('saved') : t('failed')); if (ok) setTimeout(askRate, 1200); };

/* ------------------------------------------------------------------ rating request after a finished task (once) */
function doneTask() {
  const r = store.get('rate_s', { done: false, later: 0, tasks: 0 });
  r.tasks++;
  store.set('rate_s', r);
  if (r.done || r.later >= 2 || r.tasks < 2 || (r.tasks - 2) % 4 !== 0) return;
  askRate();
}
/* after the user saves a file: five-star rating request (until rated, at most 3 "later") */
function askRate() {
  const r = store.get('rate_s', { done: false, later: 0, tasks: 0 });
  if (r.done || r.later >= 3) return;
  setTimeout(() => {
    if (!$('#sheet').classList.contains('hidden') || reading) return;
    sheet(`<h2 style="text-align:center">${esc(t('rateT'))}</h2><div class="stars">★★★★★</div>
      <p style="text-align:center">${esc(t('rateP'))}</p>
      <button class="btn gold" id="rn">${esc(t('rateNow'))}</button><button class="btn ghost" id="rl">${esc(t('later'))}</button>`);
    $('#rn').onclick = () => { r.done = true; store.set('rate_s', r); closeSheet(); NA.rate(); };
    $('#rl').onclick = () => { r.later++; store.set('rate_s', r); closeSheet(); };
  }, 700);
}

/* ------------------------------------------------------------------ premium */
let prices = { m: '', y: '' };
window.__subInfo = (m, y) => { prices = { m, y }; const a = $('#pm'), b = $('#py'); if (a) a.textContent = m; if (b) b.textContent = y; };
window.__subRes = r => { if (r === 'unavailable') toast(t('soon')); };
window.__premium = p => { PREM = !!p; if (p) toast(t('premOn')); closeSheet(); render(); };
function openPremium(why) {
  if (PREM) { toast(t('premOn')); return; }
  NA && NA.subInfo();
  sheet(`<h2>💎 ${esc(t('premT'))}</h2>${why ? `<p>${esc(why)}</p>` : ''}
    <div class="feat">✅ ${esc(t('pf1'))}<br>✅ ${esc(t('pf2'))}<br>✅ ${esc(t('pf3'))}<br>✅ ${esc(t('pf4'))}</div>
    <div class="plan"><b>${esc(t('monthly'))}</b><span class="pr" id="pm">${esc(prices.m)}</span></div>
    <button class="btn" id="sm">${esc(t('subscribe'))} · ${esc(t('monthly'))}</button>
    <div class="plan best"><b>${esc(t('yearly'))}</b><span class="pr" id="py">${esc(prices.y)}</span></div>
    <button class="btn gold" id="sy">${esc(t('subscribe'))} · ${esc(t('yearly'))}</button>
    <button class="btn ghost" id="sx">${esc(t('cancel'))}</button>`);
  $('#sm').onclick = () => NA.subscribe('monthly');
  $('#sy').onclick = () => NA.subscribe('yearly');
  $('#sx').onclick = closeSheet;
}

/* ------------------------------------------------------------------ settings */
function openSettings() {
  const mail = NA ? NA.supportEmail() : '';
  sheet(`<h2>⚙️ ${esc(t('settings'))}</h2>
    ${PREM ? `<p>${esc(t('premOn'))}</p>` : `<div class="opt" id="o1"><span class="e">💎</span>${esc(t('prem'))}</div>`}
    <div class="opt" id="o2"><span class="e">⭐</span>${esc(t('rateUs'))}</div>
    <div class="opt" id="o3"><span class="e">✉️</span><div>${esc(t('support'))}<div style="color:var(--sub);font-size:13px">${esc(mail)}</div></div></div>
    <p style="text-align:center;font-size:12px">Nile Safe Studio</p>
    <button class="btn ghost" id="sx">${esc(t('cancel'))}</button>`);
  if ($('#o1')) $('#o1').onclick = () => openPremium('');
  $('#o2').onclick = () => { closeSheet(); NA.rate(); };
  $('#o3').onclick = () => { closeSheet(); NA.email(); };
  $('#sx').onclick = closeSheet;
}

render();
