'use strict';

const http = require('node:http');
const { URL } = require('node:url');

const PORT = Number(process.env.PORT || 3000);
const API_KEY = process.env.API_FOOTBALL_KEY || '';
const API_BASE = 'https://v3.football.api-sports.io';
const LIVE_STATUSES = new Set(['1H', 'HT', '2H', 'ET', 'BT', 'P', 'LIVE']);
const LEAGUE_IDS = new Set([39, 71, 128, 344, 2, 140, 135, 78, 61]);
const ALLOWED_HOSTS = (process.env.CHENTE_ALLOWED_HOSTS || 'disneyplus.com,entel.bo,dazn.com,espn.com,foxsports.com,fox.com,telemundo.com,vix.com,tudn.com,beinsports.com,tntsports.com').split(',').map(x => x.trim().toLowerCase()).filter(Boolean);
let cachedAt = 0;
let cachedEvents = [];
let refreshing = null;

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
  // A live score alone is never enough to expose watch options.
  if (!availableStreams.length) return null;

  return {
    status: 'LIVE',
    sport: 'football',
    language: 'es',
    countryAvailable: true,
    authorized: true,
    fixtureId: Number(fixture.id),
    competition: String(league.name || 'Fútbol'),
    home: String(teams.home && teams.home.name || ''),
    away: String(teams.away && teams.away.name || ''),
    minute: fixture.status && fixture.status.elapsed ? String(fixture.status.elapsed) + "'" : '',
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
  if (!Array.isArray(payload.response)) return [];
  const streams = parseStreams();
  return payload.response.map(item => normalizeEvent(item, streams)).filter(Boolean);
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
  if (url.pathname === '/health') return send(res, 200, { ok: true, apiKeyConfigured: Boolean(API_KEY), authorizedStreamsConfigured: parseStreams().length > 0 });
  if (url.pathname !== '/api/live') return send(res, 404, { error: 'not_found' });
  if (!API_KEY) return send(res, 200, { events: [], message: 'live_data_not_configured' });
  try {
    const events = await getLiveEvents();
    return send(res, 200, { events, updatedAt: new Date().toISOString() });
  } catch (error) {
    console.error('Live feed unavailable:', error.message);
    return send(res, 200, { events: [], message: 'live_feed_temporarily_unavailable' });
  }
});
server.listen(PORT, '0.0.0.0', () => console.log('CHENTE EN VIVO API listening on ' + PORT));
