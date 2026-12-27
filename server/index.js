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
async function loadUpcoming() {
  if (!API_KEY) return [];
  const from = dateInBolivia(), to = addDays(from, 7);
  const url = API_BASE + '/fixtures?from=' + encodeURIComponent(from) + '&to=' + encodeURIComponent(to) + '&timezone=America%2FLa_Paz';
  const response = await fetch(url, { headers: { 'x-apisports-key': API_KEY, 'Accept': 'application/json' }, signal: AbortSignal.timeout(15000) });
  if (!response.ok) throw new Error('Football data provider returned ' + response.status);
  const payload = await response.json();
  if (payload.errors && Object.keys(payload.errors).length) throw new Error('Football data provider reported an API error');
  return (Array.isArray(payload.response) ? payload.response : []).map(normalizeUpcoming).filter(Boolean).sort((a,b) => Date.parse(a.kickoff)-Date.parse(b.kickoff));
}
async function getUpcoming() {
  if (Date.now() - upcomingCachedAt < 600000) return upcomingCached;
  if (!upcomingRefreshing) upcomingRefreshing = loadUpcoming().then(items => { upcomingCached = items; upcomingCachedAt = Date.now(); return items; }).finally(() => { upcomingRefreshing = null; });
  return upcomingRefreshing;
}
function normalizeEvent(item, streams) {
  const fixture = item && item.fixture;
  const league = item && item.league;
  const teams = item && item.teams;
  const status = fixture && fixture.status && fixture.status.short;
  if (!fixture || !league || !teams || !LIVE_STATUSES.has(status)) return null;
  if (!LEAGUE_IDS.has(Number(league.id))) return null;

  const availableStreams = streams.filter(entry =>
    Number(entry.fixtureId) === Number(fixture.id) &&
    entry.authorized === true &&
    entry.country === 'BO' &&
    entry.language === 'es' &&
    typeof entry.watchUrl === 'string' &&
    isApprovedUrl(entry.watchUrl) &&
    typeof entry.provider === 'string' && entry.provider.trim()
  ).map(entry => ({
    provider: entry.provider.trim(),
    watchUrl: entry.watchUrl,
    authorized: true
  }));
  // Always expose verified live match data; stream links remain optional and are shown only when authorized.
  return {
    status: 'LIVE',
    sport: 'football',
    // Match data availability does not imply that a broadcast is licensed or available.
    fixtureId: Number(fixture.id),
    competition: String(league.name || 'Fútbol'),
    home: String(teams.home && teams.home.name || ''),
    away: String(teams.away && teams.away.name || ''),
    minute: fixture.status && fixture.status.elapsed ? String(fixture.status.elapsed) + "'" : '',
    homeGoals: item.goals && item.goals.home,
    awayGoals: item.goals && item.goals.away,
    streams: availableStreams
  };
}
async function loadLiveEvents() {
  if (!API_KEY) return [];
  const response = await fetch(API_BASE + '/fixtures?live=all&timezone=America%2FLa_Paz', {
    headers: { 'x-apisports-key': API_KEY, 'Accept': 'application/json' },
    signal: AbortSignal.timeout(12000)
  });
  if (!response.ok) throw new Error('Football data provider returned ' + response.status);
  const payload = await response.json();
  if (payload.errors && Object.keys(payload.errors).length) {
    liveFeedDiagnostics = { state: 'provider_error', upstreamCount: 0, matchedCount: 0, error: Object.keys(payload.errors).join(', ') };
    throw new Error('Football data provider reported a live-feed API error');
  }
  if (!Array.isArray(payload.response)) {
    liveFeedDiagnostics = { state: 'invalid_response', upstreamCount: 0, matchedCount: 0, error: 'response_not_array' };
    throw new Error('Football data provider returned an invalid live-feed response');
  }
  const streams = parseStreams();
  const events = payload.response.map(item => normalizeEvent(item, streams)).filter(Boolean);
  liveFeedDiagnostics = { state: 'ok', upstreamCount: payload.response.length, matchedCount: events.length, error: null };
  console.log('Live feed checked:', JSON.stringify(liveFeedDiagnostics));
  return events;
}
async function getLiveEvents() {
  const now = Date.now();
  if (now - cachedAt < 20000) return cachedEvents;
  if (!refreshing) {
    refreshing = loadLiveEvents().then(events => {
      cachedEvents = events;
      cachedAt = Date.now();
      return events;
    }).finally(() => { refreshing = null; });
  }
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
  if (url.pathname === '/health') return send(res, 200, { ok: true, apiKeyConfigured: Boolean(API_KEY), authorizedStreamsConfigured: parseStreams().length > 0, competitionsConfigured: LEAGUE_IDS.size });
  if (url.pathname !== '/api/live') return send(res, 404, { error: 'not_found' });
  if (!API_KEY) return send(res, 200, { events: [], upcoming: [], message: 'live_data_not_configured' });
  const [liveResult, upcomingResult] = await Promise.allSettled([getLiveEvents(), getUpcoming()]);
  const events = liveResult.status === 'fulfilled' ? liveResult.value : cachedEvents;
  const upcoming = upcomingResult.status === 'fulfilled' ? upcomingResult.value : upcomingCached;
  const warnings = [];
  if (liveResult.status === 'rejected') { liveFeedDiagnostics = { ...liveFeedDiagnostics, state: 'error', error: liveResult.reason && liveResult.reason.message || 'unknown_error' }; console.error('Live match feed unavailable:', liveFeedDiagnostics.error); warnings.push('live_feed_temporarily_unavailable'); }
  if (upcomingResult.status === 'rejected') { console.error('Upcoming fixtures feed unavailable:', upcomingResult.reason && upcomingResult.reason.message); warnings.push('upcoming_feed_temporarily_unavailable'); }
  return send(res, 200, { events, upcoming, warnings, diagnostics: { live: liveFeedDiagnostics, apiKeyConfigured: Boolean(API_KEY), competitionsConfigured: LEAGUE_IDS.size }, updatedAt: new Date().toISOString() });
});
server.listen(PORT, '0.0.0.0', () => console.log('CHENTE EN VIVO API listening on ' + PORT));
