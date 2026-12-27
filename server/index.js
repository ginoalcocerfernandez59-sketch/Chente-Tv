'use strict';

const http = require('node:http');
const { URL } = require('node:url');

const PORT = Number(process.env.PORT || 3000);
const API_KEY = process.env.API_FOOTBALL_KEY || '';
const API_BASE = 'https://v3.football.api-sports.io';
const LIVE_STATUSES = new Set(['1H', 'HT', '2H', 'ET', 'BT', 'P', 'LIVE']);
const LEAGUE_IDS = new Set([39, 71, 128, 344, 2, 140, 135, 78, 61, 13, 11]);
const UPCOMING_STATUSES = new Set(['NS', 'TBD', 'PST']);
const ALLOWED_HOSTS = (process.env.CHENTE_ALLOWED_HOSTS || 'disneyplus.com,entel.bo,dazn.com,espn.com,foxsports.com,fox.com,telemundo.com,vix.com,tudn.com,beinsports.com,tntsports.com').split(',').map(x => x.trim().toLowerCase()).filter(Boolean);
let cachedAt = 0;
let cachedEvents = [];
let refreshing = null;
let upcomingCachedAt = 0;
let upcomingCached = [];
let upcomingRefreshing = null;
let liveFeedDiagnostics = { state: 'not_checked', upstreamCount: 0, matchedCount: 0, error: null };

function parseStreams() {
  try {
    const value = JSON.parse(process.env.CHENTE_STREAMS_JSON || '[]');
    return Array.isArray(value) ? value : [];
  } catch {
    return [];
  }
}
function isApprovedUrl(value) {
  try {
    const url = new URL(value);
    const host = url.hostname.toLowerCase();
    return url.protocol === 'https:' && ALLOWED_HOSTS.some(allowed => host === allowed || host.endsWith('.' + allowed));
  } catch {
    return false;
  }
}
function normalizeUpcoming(item) {
  const fixture = item && item.fixture, league = item && item.league, teams = item && item.teams;
  const status = fixture && fixture.status && fixture.status.short;
  if (!fixture || !league || !LEAGUE_IDS.has(Number(league.id)) || !teams || !UPCOMING_STATUSES.has(status)) return null;
  return { status: 'UPCOMING', fixtureId: Number(fixture.id), competition: String(league.name || 'Fútbol'), home: String(teams.home && teams.home.name || ''), away: String(teams.away && teams.away.name || ''), kickoff: fixture.date || '' };
}
function dateInBolivia() {
  const parts = new Intl.DateTimeFormat('en-CA', { timeZone: 'America/La_Paz', year: 'numeric', month: '2-digit', day: '2-digit' }).formatToParts(new Date());
  const get = type => parts.find(part => part.type === type).value;
  return get('year') + '-' + get('month') + '-' + get('day');
}
function addDays(dateString, days) { const d = new Date(dateString + 'T12:00:00Z'); d.setUTCDate(d.getUTCDate() + days); return d.toISOString().slice(0, 10); }
function allowedCompetition(name) {
  const value = String(name || '').toLowerCase().normalize('NFD').replace(/[\\u0300-\\u036f]/g, '');
  return [
    /premier league/,
    /brasileir|brazilian serie a|brazil serie a/,
    /argentin.*(primera|liga profesional)|primera division argentina/,
    /bolivia.*(division|primera)|bolivian.*(division|primera)|division profesional|liga boliviana/,
    /champions league/,
    /la liga|laliga|spanish la liga/,
    /italian serie a|serie a italy/,
    /bundesliga/,
    /ligue 1|french ligue/,
    /libertadores/,
    /sudamericana/
  ].some(pattern => pattern.test(value));
}
function extractMatches(payload) {
  if (Array.isArray(payload)) return payload;
  for (const key of ['matches', 'response', 'data', 'fixtures', 'results']) {
    if (Array.isArray(payload && payload[key])) return payload[key];
  }
  if (payload && payload.match) return [payload];
  return [];
}
function matchObject(item) { return item && item.match && typeof item.match === 'object' ? item.match : item; }
function statusText(value) { return String(value || '').toLowerCase(); }
function isLiveStatus(value) {
  const s = statusText(value);
  return /live|in.play|1st half|first half|2nd half|second half|half.time|extra.time|penalt|in.progress|playing/.test(s);
}
function isUpcomingStatus(value, kickoff) {
  const s = statusText(value);
  if (/finished|full.time|after.penalt|cancel|abandon|postpon|suspended/.test(s)) return false;
  return /not.started|scheduled|upcoming|fixture|timed|^ns$|^tbd$/.test(s) || (kickoff && Date.parse(kickoff) > Date.now());
}
function normalizeSportScore(item, live) {
  const m = matchObject(item);
  if (!m) return null;
  const competition = String(m.competition || m.league || (item && item.competition) || '');
  const home = String(m.home || (m.teams && m.teams.home && m.teams.home.name) || '');
  const away = String(m.away || (m.teams && m.teams.away && m.teams.away.name) || '');
  const kickoff = m.time || m.date || m.kickoff || '';
  const status = m.status || (m.fixture && m.fixture.status && m.fixture.status.short) || '';
  if (!home || !away || !allowedCompetition(competition)) return null;
  if (live && !isLiveStatus(status)) return null;
  if (!live && !isUpcomingStatus(status, kickoff)) return null;
  const id = m.id || m.fixture_id || (m.fixture && m.fixture.id) || item.id || '';
  return {
    status: live ? 'LIVE' : 'UPCOMING',
    sport: 'football',
    fixtureId: String(id),
    competition,
    home,
    away,
    minute: String(m.minute || m.elapsed || m.clock || ''),
    homeGoals: m.home_score === undefined ? (m.goals && m.goals.home) : Number(m.home_score),
    awayGoals: m.away_score === undefined ? (m.goals && m.goals.away) : Number(m.away_score),
    kickoff,
    streams: []
  };
}
async function sportScoreFetch(path) {
  const response = await fetch('https://sportscore.com' + path, {
    headers: { 'Accept': 'application/json', 'User-Agent': 'CHENTE-EN-VIVO/1.0 (football scores app)' },
    signal: AbortSignal.timeout(15000)
  });
  if (!response.ok) throw new Error('SportScore returned HTTP ' + response.status);
  return response.json();
}
async function loadUpcoming() {
  const today = dateInBolivia();
  const dates = Array.from({ length: 7 }, (_, i) => addDays(today, i));
  const results = await Promise.allSettled(dates.map(date =>
    sportScoreFetch('/api/v1/fixtures/?sport=football&date=' + encodeURIComponent(date))
  ));
  const all = [];
  for (const result of results) {
    if (result.status !== 'fulfilled') continue;
    all.push(...extractMatches(result.value));
  }
  return all.map(item => normalizeSportScore(item, false)).filter(Boolean)
    .sort((a, b) => Date.parse(a.kickoff) - Date.parse(b.kickoff)).slice(0, 100);
}
async function getUpcoming() {
  if (Date.now() - upcomingCachedAt < 600000) return upcomingCached;
  if (!upcomingRefreshing) upcomingRefreshing = loadUpcoming().then(items => {
    upcomingCached = items; upcomingCachedAt = Date.now(); return items;
  }).finally(() => { upcomingRefreshing = null; });
  return upcomingRefreshing;
}
async function loadLiveEvents() {
  const payload = await sportScoreFetch('/api/v1/football/live/');
  const raw = extractMatches(payload);
  const streams = parseStreams();
  const events = raw.map(item => {
    const normalized = normalizeSportScore(item, true);
    if (!normalized) return null;
    const approved = streams.filter(entry =>
      String(entry.fixtureId) === String(normalized.fixtureId) &&
      entry.authorized === true && entry.country === 'BO' && entry.language === 'es' &&
      typeof entry.watchUrl === 'string' && isApprovedUrl(entry.watchUrl) &&
      typeof entry.provider === 'string' && entry.provider.trim()
    ).map(entry => ({ provider: entry.provider.trim(), watchUrl: entry.watchUrl, authorized: true }));
    normalized.streams = approved;
    return normalized;
  }).filter(Boolean);
  liveFeedDiagnostics = {
    state: 'ok', provider: 'SportScore', upstreamCount: raw.length,
    matchedCount: events.length, error: null
  };
  console.log('SportScore live feed checked:', JSON.stringify(liveFeedDiagnostics));
  return events;
}
async function getLiveEvents() {
  if (Date.now() - cachedAt < 60000) return cachedEvents;
  if (!refreshing) refreshing = loadLiveEvents().then(events => {
    cachedEvents = events; cachedAt = Date.now(); return events;
  }).finally(() => { refreshing = null; });
  return refreshing;
}
function send(res, status, body) {
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff',
    'Referrer-Policy': 'no-referrer',
    'Access-Control-Allow-Origin': '*'
  });
  res.end(JSON.stringify(body));
}
const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://localhost');
  if (req.method === 'OPTIONS') {
    res.writeHead(204, { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Methods': 'GET,OPTIONS', 'Access-Control-Allow-Headers': 'Accept' });
    return res.end();
  }
  if (req.method !== 'GET') return send(res, 405, { error: 'method_not_allowed' });
  if (url.pathname === '/health') return send(res, 200, { ok: true, scoreProvider: 'SportScore', scoreProviderConfigured: true, apiKeyConfigured: Boolean(API_KEY), authorizedStreamsConfigured: parseStreams().length > 0, competitionsConfigured: 11 });
  if (url.pathname !== '/api/live') return send(res, 404, { error: 'not_found' });
  
  const [liveResult, upcomingResult] = await Promise.allSettled([getLiveEvents(), getUpcoming()]);
  const events = liveResult.status === 'fulfilled' ? liveResult.value : cachedEvents;
  const upcoming = upcomingResult.status === 'fulfilled' ? upcomingResult.value : upcomingCached;
  const warnings = [];
  if (liveResult.status === 'rejected') { liveFeedDiagnostics = { ...liveFeedDiagnostics, state: 'error', error: liveResult.reason && liveResult.reason.message || 'unknown_error' }; console.error('Live match feed unavailable:', liveFeedDiagnostics.error); warnings.push('live_feed_temporarily_unavailable'); }
  if (upcomingResult.status === 'rejected') { console.error('Upcoming fixtures feed unavailable:', upcomingResult.reason && upcomingResult.reason.message); warnings.push('upcoming_feed_temporarily_unavailable'); }
  return send(res, 200, { events, upcoming, warnings, diagnostics: { live: liveFeedDiagnostics, scoreProvider: 'SportScore', apiKeyConfigured: Boolean(API_KEY), competitionsConfigured: 11 }, updatedAt: new Date().toISOString() });
});
server.listen(PORT, '0.0.0.0', () => console.log('CHENTE EN VIVO API listening on ' + PORT));
