'use strict';
// Toutes les requêtes passent par l'API Gateway (/api/...). En développement : index.html?api=http://localhost:8080
// Sécurité : le paramètre ?api= n'est accepté que s'il pointe vers la machine locale (localhost / 127.0.0.1 / ::1).
// Toute autre valeur est ignorée, pour éviter qu'un lien piégé redirige les requêtes vers un serveur tiers.
const API = (() => {
  const raw = new URLSearchParams(location.search).get('api');
  if (!raw) return '';
  try {
    const u = new URL(raw);
    if (['http:', 'https:'].includes(u.protocol) && ['localhost', '127.0.0.1', '[::1]'].includes(u.hostname)) return u.origin;
  } catch (_) { /* URL invalide */ }
  console.warn('Paramètre ?api= ignoré : seules les adresses locales sont autorisées.');
  return '';
})();
const $ = (s) => document.querySelector(s);
const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const state = {
  patients: [], seen: new Set(), accessToken: null, expiresAt: 0, user: null,
  refreshTimer: null, refreshPromise: null, streamController: null, streamActive: false
};

function decodeClaims(token) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    return JSON.parse(atob(payload.padEnd(Math.ceil(payload.length / 4) * 4, '=')));
  } catch (_) {
    return null;
  }
}

function acceptAccessToken(token, expiresAt) {
  const claims = decodeClaims(token);
  if (!claims || !Array.isArray(claims.roles)) throw new Error('Jeton de connexion invalide.');
  state.accessToken = token;
  state.expiresAt = expiresAt * 1000;
  state.user = { username: claims.sub, roles: claims.roles, patientId: claims.patientId };
  clearTimeout(state.refreshTimer);
  const delay = Math.max(state.expiresAt - Date.now() - 60_000, 0);
  state.refreshTimer = setTimeout(async () => {
    if (!(await refreshSession())) showLogin('Session expirée. Veuillez vous reconnecter.');
  }, delay);
}

function showLogin(message = '') {
  state.streamController?.abort();
  state.streamController = null;
  state.streamActive = false;
  clearTimeout(state.refreshTimer);
  state.accessToken = null;
  state.expiresAt = 0;
  state.user = null;
  $('#login-screen').hidden = false;
  document.querySelector('.rail').hidden = true;
  document.querySelector('main').hidden = true;
  document.body.classList.add('auth-locked');
  $('#login-error').textContent = message;
}

function rawFetch(path, options = {}) {
  const headers = new Headers(options.headers || {});
  if (state.accessToken) headers.set('Authorization', 'Bearer ' + state.accessToken);
  return fetch(API + path, { ...options, headers, credentials: 'include' });
}

async function refreshSession() {
  if (state.refreshPromise) return state.refreshPromise;
  state.refreshPromise = (async () => {
    try {
      const response = await rawFetch('/api/auth/refresh', { method: 'POST' });
      if (!response.ok) return false;
      const result = await response.json();
      acceptAccessToken(result.accessToken, result.expiresAt);
      return true;
    } catch (_) {
      return false;
    } finally {
      state.refreshPromise = null;
    }
  })();
  return state.refreshPromise;
}

async function authorizedFetch(path, options = {}) {
  if (state.accessToken && state.expiresAt <= Date.now() + 10_000 && !(await refreshSession())) {
    showLogin('Session expirée. Veuillez vous reconnecter.');
  }
  let response = await rawFetch(path, options);
  if (response.status === 401 && !path.startsWith('/api/auth/') && await refreshSession()) {
    response = await rawFetch(path, options);
  }
  if (response.status === 401 && !path.startsWith('/api/auth/')) {
    showLogin('Session expirée. Veuillez vous reconnecter.');
  }
  return response;
}

async function initializeAuthenticatedApp() {
  const roles = state.user.roles;
  document.querySelectorAll('#nav button').forEach((button) => {
    const allowed = button.dataset.roles.split(',');
    button.hidden = !roles.some((role) => allowed.includes(role));
  });
  $('#account-label').textContent = state.user.username + ' · ' + roles.join(', ');
  $('#login-screen').hidden = true;
  document.querySelector('.rail').hidden = false;
  document.querySelector('main').hidden = false;
  document.body.classList.remove('auth-locked');

  if (roles.includes('PATIENT')) {
    const patient = await rest('/patients/' + encodeURIComponent(state.user.patientId));
    state.patients = [patient];
  } else {
    state.patients = await rest('/patients');
  }
  fillPatientSelects();
  const firstAllowed = document.querySelector('#nav button:not([hidden])');
  document.querySelectorAll('main > section').forEach((section) => { section.hidden = true; });
  document.querySelectorAll('#nav button').forEach((button) => button.classList.toggle('on', button === firstAllowed));
  if (firstAllowed) {
    $('#view-' + firstAllowed.dataset.view).hidden = false;
    if (firstAllowed.dataset.view === 'praticien') loadPatientsTable();
    if (firstAllowed.dataset.view === 'patient') loadPatientSpace();
  }
  if (roles.includes('PRATICIEN') || roles.includes('ADMIN')) {
    await loadInterventions();
    connectStream();
  }
}

function toast(msg) {
  const t = $('#toast');
  t.textContent = msg;
  t.classList.add('show');
  setTimeout(() => t.classList.remove('show'), 3200);
}

async function http(path, opts = {}) {
  const res = await authorizedFetch(path, opts);
  if (!res.ok) {
    let detail = res.statusText;
    try {
      const payload = await res.json();
      detail = payload.message || payload.detail || payload.error || detail;
    } catch (_) { /* corps non JSON */ }
    throw new Error(`${res.status} : ${detail}`);
  }
  return res.status === 204 ? null : res.json();
}
const rest = (path, method = 'GET', body) => http('/api/portal' + path, {
  method, headers: { 'Content-Type': 'application/json' }, body: body ? JSON.stringify(body) : undefined });

async function gql(query, variables = {}) {
  const r = await http('/api/dashboard/graphql', {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ query, variables }) });
  if (r.errors) throw new Error(r.errors.map((e) => e.message).join(' ; '));
  return r.data;
}

// ---------------------------------------------------------------- Navigation
$('#login-form').addEventListener('submit', async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const submit = form.querySelector('button[type="submit"]');
  const values = new FormData(form);
  submit.disabled = true;
  $('#login-error').textContent = '';
  try {
    const response = await rawFetch('/api/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: values.get('username'), password: values.get('password') })
    });
    if (!response.ok) throw new Error('Identifiant ou mot de passe invalide.');
    const result = await response.json();
    acceptAccessToken(result.accessToken, result.expiresAt);
    form.reset();
    await initializeAuthenticatedApp();
  } catch (error) {
    showLogin(error.message || 'Connexion impossible.');
  } finally {
    submit.disabled = false;
  }
});

$('#logout').addEventListener('click', async () => {
  try { await rawFetch('/api/auth/logout', { method: 'POST' }); } catch (_) { /* La session locale est quand même fermée. */ }
  showLogin();
});

$('#nav').addEventListener('click', (e) => {
  const b = e.target.closest('button');
  if (!b) return;
  document.querySelectorAll('#nav button').forEach((x) => x.classList.toggle('on', x === b));
  document.querySelectorAll('main > section').forEach((s) => { s.hidden = s.id !== 'view-' + b.dataset.view; });
  if (b.dataset.view === 'praticien') loadPatientsTable();
  if (b.dataset.view === 'patient') loadPatientSpace();
});

function fillPatientSelects() {
  const opts = state.patients.map((p) => `<option value="${esc(p.id)}">${esc(p.prenom)} ${esc(p.nom)} (${esc(p.id)})</option>`).join('');
  ['#sim-patient', '#p-select', '#s-patient'].forEach((s) => { $(s).innerHTML = opts; });
}

// ---------------------------------------------------------------- Urgences (orchestrateur + SSE)
function caseCard(r, isNew) {
  const s = r.sheet;
  const steps = r.steps.map((st) => `<li class="${st.success ? '' : 'fail'}"><span class="proto">${esc(st.protocol)}</span><b>${esc(st.step)}</b><small>${esc(st.detail)}</small></li>`).join('');
  let sheet = '<p class="empty">Fiche non disponible.</p>';
  if (s) {
    const v = s.latestVitals;
    sheet = `<div class="sheet">
      <dl><dt>Patient</dt><dd>${esc(s.patient.firstName)} ${esc(s.patient.lastName)}, ${esc(s.patient.age)} ans</dd>
      <dt>Service</dt><dd>${esc(s.patient.service)} · ${esc(s.patient.pathologie)}</dd>
      <dt>Risque</dt><dd><span class="chip ${esc(s.patient.risk)}">${esc(s.patient.risk)}</span></dd>
      <dt>Couverture</dt><dd>${s.insuranceCovered ? 'Prise en charge à ' + esc(s.reimbursementRate) + ' %' : 'Droits non confirmés'}</dd></dl>
      ${v ? `<div class="vitals"><div><strong>${esc(v.heartRate)}</strong><span>bpm</span></div><div><strong>${esc(v.spo2)}</strong><span>SpO₂ %</span></div>
        <div><strong>${esc(v.temperature)}</strong><span>°C</span></div><div><strong>${esc(v.systolic)}/${esc(v.diastolic)}</strong><span>mmHg</span></div></div>` : ''}
      <b>Traitement en cours</b><ul>${s.treatment.map((m) => `<li>${esc(m.name)} ${esc(m.dosage)}, ${esc(m.frequency)}</li>`).join('')}</ul></div>`;
  }
  return `<article class="case ${isNew ? 'new' : ''}" id="${esc(r.id)}">
    <div><h3>${esc(r.patientName)} · ${esc(r.alertType)}</h3>
      <p class="meta">${new Date(r.createdAt).toLocaleString('fr-FR')} · <span class="chip ${esc(r.severity)}">${esc(r.severity)}</span> · ${esc(r.status)}</p>
      <ol class="steps">${steps}</ol></div>
    <div>${sheet}</div></article>`;
}

function addCase(r, isNew) {
  if (state.seen.has(r.id)) return;
  state.seen.add(r.id);
  const feed = $('#feed');
  const empty = feed.querySelector('.empty');
  if (empty) empty.remove();
  feed.insertAdjacentHTML('afterbegin', caseCard(r, isNew));
  if (isNew) toast(`Nouvelle intervention : ${r.patientName}`);
}

async function loadInterventions() {
  try {
    const list = await http('/api/orchestrator/interventions');
    $('#feed').innerHTML = list.length ? '' : '<p class="empty">Aucune intervention pour le moment. Déclenchez une alerte ou attendez un capteur.</p>';
    list.slice().reverse().forEach((r) => addCase(r, false));
  } catch (e) {
    $('#feed').innerHTML = `<p class="empty">Orchestrateur injoignable (${esc(e.message)}).</p>`;
  }
}

function connectStream() {
  if (state.streamActive || !state.accessToken) return;
  state.streamActive = true;
  const controller = new AbortController();
  state.streamController = controller;
  (async () => {
    while (state.accessToken && state.streamController === controller) {
      try {
        const response = await authorizedFetch('/api/orchestrator/stream', {
          headers: { Accept: 'text/event-stream' },
          signal: controller.signal
        });
        if (!response.ok || !response.body) throw new Error('Flux SSE indisponible.');
        $('#link-state').textContent = 'Flux temps réel : connecté';
        const reader = response.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';
        let eventName = 'message';
        let data = [];
        const dispatch = () => {
          if (eventName === 'intervention' && data.length) {
            try { addCase(JSON.parse(data.join('\n')), true); } catch (_) { toast('Événement reçu illisible.'); }
          }
          eventName = 'message';
          data = [];
        };
        while (state.accessToken && state.streamController === controller) {
          const { value, done } = await reader.read();
          if (done) break;
          buffer += decoder.decode(value, { stream: true });
          let newline;
          while ((newline = buffer.indexOf('\n')) !== -1) {
            const line = buffer.slice(0, newline).replace(/\r$/, '');
            buffer = buffer.slice(newline + 1);
            if (!line) dispatch();
            else if (line.startsWith('event:')) eventName = line.slice(6).trim();
            else if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''));
          }
        }
        if (state.accessToken && !controller.signal.aborted) throw new Error('Flux SSE interrompu.');
      } catch (error) {
        if (controller.signal.aborted || !state.accessToken) break;
        $('#link-state').textContent = 'Flux temps réel : reconnexion…';
        await new Promise((resolve) => setTimeout(resolve, 3000));
      }
    }
    if (state.streamController === controller) state.streamController = null;
    state.streamActive = false;
  })();
}

$('#sim-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const btn = e.target.querySelector('button');
  btn.disabled = true;
  try {
    await http('/api/orchestrator/simulate', { method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ patientId: $('#sim-patient').value, type: $('#sim-type').value, severity: 'CRITICAL' }) });
  } catch (err) { toast('Échec : ' + err.message); } finally { btn.disabled = false; }
});

// ---------------------------------------------------------------- Praticien (GraphQL)
async function loadPatientsTable() {
  const query = `query Patients($service: String, $pathologie: String, $risk: String) {
  patients(service: $service, pathologie: $pathologie, risk: $risk) {
    id firstName lastName age service pathologie risk
    vitals(last: 1) { heartRate spo2 }
    alerts(last: 1) { type severity }
  }
}`;
  const vars = { service: $('#f-service').value || null, pathologie: $('#f-patho').value || null, risk: $('#f-risk').value || null };
  $('#last-query').textContent = query + '\n\nvariables: ' + JSON.stringify(vars, null, 2);
  try {
    const { patients } = await gql(query, vars);
    $('#patients-table').innerHTML = `<tr><th>Patient</th><th>Service</th><th>Risque</th><th>FC</th><th>SpO₂</th><th>Dernière alerte</th></tr>` +
      (patients.length ? patients.map((p) => `<tr class="row" data-id="${esc(p.id)}"><td>${esc(p.firstName)} ${esc(p.lastName)}<br><small>${esc(p.pathologie)}</small></td>
        <td>${esc(p.service)}</td><td><span class="chip ${esc(p.risk)}">${esc(p.risk)}</span></td>
        <td>${p.vitals[0] ? esc(p.vitals[0].heartRate) : '–'}</td><td>${p.vitals[0] ? esc(p.vitals[0].spo2) : '–'}</td>
        <td>${p.alerts[0] ? esc(p.alerts[0].type) : '–'}</td></tr>`).join('') : '<tr><td colspan="6">Aucun patient ne correspond à ces filtres.</td></tr>');
  } catch (e) { toast(e.message); }
}
$('#filter-form').addEventListener('submit', (e) => { e.preventDefault(); loadPatientsTable(); });

$('#patients-table').addEventListener('click', async (e) => {
  const row = e.target.closest('tr.row');
  if (!row) return;
  document.querySelectorAll('tr.row').forEach((r) => r.classList.toggle('sel', r === row));
  const query = `query Dossier($id: ID!) {
  patientById(id: $id) {
    firstName lastName age service pathologie risk
    vitals(last: 3) { heartRate spo2 temperature systolic diastolic timestamp }
    alerts(last: 3) { type severity message timestamp }
    treatment { name dosage frequency }
    history(limit: 3) { date type description }
  }
}`;
  $('#last-query').textContent = query + '\n\nvariables: ' + JSON.stringify({ id: row.dataset.id });
  try {
    const { patientById: p } = await gql(query, { id: row.dataset.id });
    const t = (iso) => new Date(iso).toLocaleString('fr-FR', { dateStyle: 'short', timeStyle: 'short' });
    const vitals = [...p.vitals].reverse();
    const spark = (key) => {
      const values = vitals.map((v) => Number(v[key]) || 0);
      if (!values.length) return '';
      const min = Math.min(...values), max = Math.max(...values), range = max - min || 1;
      const pts = values.map((v, i) => `${values.length === 1 ? 50 : 8 + i * 84 / (values.length - 1)},${34 - ((v - min) / range) * 25}`).join(' ');
      return `<svg class="vital-spark" viewBox="0 0 100 40" role="img" aria-label="Évolution des mesures"><polyline points="${pts}" fill="none" stroke="currentColor" stroke-width="2.8" stroke-linecap="round" stroke-linejoin="round"/>${pts.split(' ').map(pt => { const [x,y]=pt.split(','); return `<circle cx="${x}" cy="${y}" r="2.7" fill="currentColor"/>`; }).join('')}</svg>`;
    };
    const latest = vitals[vitals.length - 1];
    const metric = (title, value, unit, key, tone, note='') => `<article class="metric-card ${tone}"><div class="metric-top"><span>${title}</span><span class="metric-dot"></span></div><div class="metric-value">${value}<small>${unit}</small></div>${spark(key)}<div class="metric-foot">${note}</div></article>`;
    $('#patient-detail').innerHTML = `<div class="patient-summary"><div><h3>${esc(p.firstName)} ${esc(p.lastName)}, ${esc(p.age)} ans</h3><p>${esc(p.service)} · ${esc(p.pathologie)}</p></div><span class="chip ${esc(p.risk)}">${esc(p.risk)}</span></div>
      <section class="vitals-section"><div class="section-heading"><b>Constantes vitales</b><small>${vitals.length} mesures · plus récente ${latest ? t(latest.timestamp) : '—'}</small></div>
      ${latest ? `<div class="metrics-grid">${metric('Fréquence cardiaque',esc(latest.heartRate),'bpm','heartRate','heart','BPM')}${metric('Saturation O₂',esc(latest.spo2),'%','spo2','oxygen','SpO₂')}${metric('Température',esc(latest.temperature),'°C','temperature','temperature','°C')}<article class="metric-card pressure"><div class="metric-top"><span>Tension artérielle</span><span class="metric-dot"></span></div><div class="metric-value">${esc(latest.systolic)}<small>/ ${esc(latest.diastolic)} mmHg</small></div>${spark('systolic')}<div class="metric-foot">Systolique / Diastolique</div></article></div>` : '<p class="empty">Aucune mesure disponible.</p>'}
      <div class="measure-history"><b>Historique des mesures</b><div class="measure-timeline">${vitals.map((v,i)=>`<div class="measure-point"><span class="measure-index">${i+1}</span><div class="measure-values"><b>${esc(v.heartRate)} <small>bpm</small></b><b>${esc(v.spo2)} <small>% SpO₂</small></b><b>${esc(v.temperature)} <small>°C</small></b><b>${esc(v.systolic)}/${esc(v.diastolic)} <small>mmHg</small></b></div><time>${t(v.timestamp)}</time></div>`).join('')}</div></div></section>
      <section class="alerts-section"><div class="section-heading"><b>Alertes récentes</b><small>${p.alerts.length} événement(s)</small></div>${p.alerts.length ? `<div class="alert-visual-list">${p.alerts.map((a) => `<div class="alert-visual"><span class="alert-symbol">${/card|rythme|heart/i.test(a.message)?'♥':/resp|spo/i.test(a.message)?'◉':'⚑'}</span><span class="alert-message">${esc(a.message)}</span><span class="chip ${esc(a.severity)}">${esc(a.severity)}</span></div>`).join('')}</div>` : '<p class="empty">Aucune alerte.</p>'}</section>
      <section class="detail-section"><b>Traitement en cours</b><ul>${p.treatment.map((m) => `<li>${esc(m.name)} ${esc(m.dosage)}, ${esc(m.frequency)}</li>`).join('')}</ul></section>
      <section class="detail-section"><b>Historique de soins</b><div class="list">${p.history.map((h) => `<div class="item"><span>${esc(h.description)}<small>${esc(h.type)}</small></span><small>${esc(h.date.slice(0, 10))}</small></div>`).join('')}</div></section>`;
  } catch (err) { toast(err.message); }
});

// ---------------------------------------------------------------- Patient (REST)
async function loadPatientSpace() {
  const id = $('#p-select').value;
  if (!id) return;
  try {
    const [p, slots, appts, rx] = await Promise.all([
      rest('/patients/' + encodeURIComponent(id)), rest('/slots'), rest('/appointments?patientId=' + encodeURIComponent(id)), rest(`/patients/${encodeURIComponent(id)}/prescriptions`)]);
    $('#profile-form').className = 'stack';
    $('#profile-form').innerHTML = `<label>Email <input name="email" value="${esc(p.email)}"></label>
      <label>Téléphone <input name="telephone" value="${esc(p.telephone)}"></label>
      <label>Adresse <input name="adresse" value="${esc(p.adresse)}"></label>
      <button class="primary" type="submit">Enregistrer les coordonnées</button>`;
    const active = appts.filter((a) => a.status === 'CONFIRMED');
    $('#appts').innerHTML = active.length ? `<div class="list">${active.map((a) => `<div class="item"><span>${new Date(a.dateTime).toLocaleString('fr-FR', { dateStyle: 'short', timeStyle: 'short' })} · ${esc(a.medecinNom)}<small>${esc(a.specialite)}${a.urgent ? ' · urgence' : ''} · ${esc(a.motif || '')}</small></span>
      <button class="danger" data-cancel="${esc(a.id)}">Annuler</button></div>`).join('')}</div>` : '<p class="empty">Aucun rendez-vous. Choisissez un créneau.</p>';
    $('#slots').innerHTML = `<div class="list">${slots.filter((s) => s.specialite !== 'Urgences').slice(0, 8).map((s) => `<div class="item"><span>${new Date(s.startTime).toLocaleString('fr-FR', { dateStyle: 'short', timeStyle: 'short' })} · ${esc(s.medecinNom)}<small>${esc(s.specialite)}</small></span>
      <button data-book="${esc(s.id)}">Réserver</button></div>`).join('')}</div>`;
    $('#rx').innerHTML = rx.length ? `<div class="list">${rx.map((r) => `<div class="item"><span>${esc(r.medicament)}<small>${esc(r.posologie)} · ${esc(r.duree)}</small></span><small>${esc(r.date)}</small></div>`).join('')}</div>` : '<p class="empty">Aucune ordonnance.</p>';
  } catch (e) { toast(e.message); }
}
$('#p-select').addEventListener('change', loadPatientSpace);
$('#profile-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const f = new FormData(e.target);
  try { await rest('/patients/' + encodeURIComponent($('#p-select').value), 'PUT', Object.fromEntries(f)); toast('Coordonnées enregistrées'); } catch (err) { toast(err.message); }
});
$('#view-patient').addEventListener('click', async (e) => {
  const book = e.target.closest('[data-book]');
  const cancel = e.target.closest('[data-cancel]');
  try {
    if (book) {
      await rest('/appointments', 'POST', { patientId: $('#p-select').value, slotId: Number(book.dataset.book), motif: 'Consultation' });
      toast('Rendez-vous réservé');
    } else if (cancel) {
      await rest('/appointments/' + encodeURIComponent(cancel.dataset.cancel), 'DELETE');
      toast('Rendez-vous annulé');
    } else return;
    loadPatientSpace();
  } catch (err) { toast(err.message); }
});

// ---------------------------------------------------------------- Assurance (SOAP)
const ACTES = [['URG', 'Consultation d\'urgence (80 %)'], ['C', 'Consultation généraliste (80 %)'], ['CS', 'Consultation spécialiste (80 %)'],
  ['ECG', 'Électrocardiogramme (80 %)'], ['K50', 'Acte chirurgical K50 (80 %)'], ['B100', 'Biologie B100 (50 %)'], ['Z20', 'Radiologie Z20 (50 %)'], ['AMM', 'Kinésithérapie AMM (50 %)']];
const NS = 'http://enicarthage.tn/health/patientrecord';

function xmlToObj(el) {
  const kids = [...el.children];
  if (!kids.length) return el.textContent;
  const o = {};
  kids.forEach((k) => {
    const v = xmlToObj(k);
    if (k.localName in o) { o[k.localName] = [].concat(o[k.localName], [v]); } else o[k.localName] = v;
  });
  return o;
}

async function soap(op, params) {
  const body = Object.entries(params).map(([k, v]) => `<hc:${k}>${esc(v)}</hc:${k}>`).join('');
  const xml = `<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:hc="${NS}"><soapenv:Body><hc:${op}Request>${body}</hc:${op}Request></soapenv:Body></soapenv:Envelope>`;
  const res = await authorizedFetch('/api/soap/ws', { method: 'POST', headers: { 'Content-Type': 'text/xml;charset=UTF-8' }, body: xml });
  if (!res.ok) throw new Error(`${res.status} : Accès refusé`);
  const doc = new DOMParser().parseFromString(await res.text(), 'text/xml');
  const fault = doc.getElementsByTagNameNS('*', 'faultstring')[0];
  if (fault) throw new Error(fault.textContent);
  const root = [...doc.getElementsByTagNameNS('*', '*')].find((n) => n.localName.endsWith('Response'));
  if (!root) throw new Error('Réponse SOAP inattendue');
  return xmlToObj(root);
}

const LABELS = { droitsOuverts: 'Droits ouverts', regime: 'Régime', tauxRemboursement: 'Taux de remboursement (%)', motif: 'Décision', numeroFeuille: 'Feuille de soins',
  montantTotal: 'Montant total (TND)', montantRembourse: 'Remboursé (TND)', resteACharge: 'Reste à charge (TND)', statut: 'Statut', signatureCertifiee: 'Signature certifiée',
  dateEmission: 'Date d\'émission', meilleureCouverture: 'Meilleure couverture', ecartRemboursement: 'Écart de remboursement (TND)', codeActe: 'Acte', libelle: 'Libellé', tarifBase: 'Tarif de base (TND)' };
function kv(o) {
  return `<dl class="sheet" style="display:grid;grid-template-columns:auto 1fr;gap:4px 14px;margin:0">${Object.entries(o).filter(([, v]) => typeof v === 'string')
    .map(([k, v]) => `<dt style="color:var(--muted)">${esc(LABELS[k] || k)}</dt><dd style="margin:0;overflow-wrap:anywhere">${esc(v)}</dd>`).join('')}</dl>`;
}

async function runSoap(op) {
  const patientId = $('#s-patient').value;
  const acte = $('#s-acte').value;
  const out = $('#soap-out');
  try {
    if (op === 'verif') {
      const p = await rest('/patients/' + encodeURIComponent(patientId));
      const r = await soap('verifierDroitsCNAM', { patientId, codeVignetteCNAM: p.codeVignetteCNAM, codeActe: acte });
      out.innerHTML = `<h3><span class="chip ${r.droitsOuverts === 'true' ? 'ok' : 'ko'}">${r.droitsOuverts === 'true' ? 'Droits ouverts' : 'Droits refusés'}</span></h3>` + kv(r);
    } else if (op === 'feuille') {
      const r = await soap('emettreFeuilleDeSoins', { patientId, codeActe: acte, medecinId: 'D01', dateActe: '' });
      out.innerHTML = '<h3>Feuille de soins certifiée</h3>' + kv(r);
    } else if (op === 'histo') {
      const r = await soap('consulterHistorique', { patientId });
      const list = r.acte === undefined ? [] : [].concat(r.acte);
      out.innerHTML = '<h3>Historique certifié</h3>' + (list.length ? `<table><tr><th>Feuille</th><th>Date</th><th>Acte</th><th>Total</th><th>Remboursé</th><th>Taux</th></tr>${list.map((a) =>
        `<tr><td>${esc(a.numeroFeuille)}</td><td>${esc(a.dateActe)}</td><td>${esc(a.codeActe)}</td><td>${esc(a.montantTotal)}</td><td>${esc(a.montantRembourse)}</td><td>${esc(a.tauxRemboursement)} %</td></tr>`).join('')}</table>` : '<p class="empty">Aucun acte enregistré pour ce patient.</p>');
    } else {
      const b = $('#s-acte2').value;
      const r = await soap('comparerGaranties', { patientId, codeActeA: acte, codeActeB: b });
      out.innerHTML = `<h3>${esc(acte)} contre ${esc(b)}</h3><div class="grid2"><div><b>${esc(acte)}</b>${kv(r.garantieA)}</div><div><b>${esc(b)}</b>${kv(r.garantieB)}</div></div>
        <p>Meilleure couverture : <b>${esc(r.meilleureCouverture)}</b> (écart de ${esc(r.ecartRemboursement)} TND)</p>`;
    }
  } catch (e) { out.innerHTML = `<p><span class="chip ko">Refusé</span> ${esc(e.message)}</p>`; }
}
document.querySelector('#view-assurance').addEventListener('click', (e) => {
  const b = e.target.closest('[data-op]');
  if (b) runSoap(b.dataset.op);
});

// ---------------------------------------------------------------- Démarrage
(async function init() {
  const options = ACTES.map(([c, l]) => `<option value="${esc(c)}">${esc(c)} · ${esc(l)}</option>`).join('');
  $('#s-acte').innerHTML = options;
  $('#s-acte2').innerHTML = options;
  $('#s-acte2').selectedIndex = 5;
  if (await refreshSession()) {
    try { await initializeAuthenticatedApp(); }
    catch (e) { showLogin('Impossible de charger votre espace : ' + e.message); }
  }
})();
