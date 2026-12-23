/**
 * 다음 거래일 방향 예측 모델 v2 (2026-12-23)
 *
 * 왜 바꿨나: 옛 점수 더하기 모델은 지난 90일 실제 적중률이 "항상 하락"만 찍는 것과 같았다(환율 57%, 코스피 56%).
 * 10년 일별·2년 시간별 자료로 '그 시각에 알 수 있던 것만' 쓰는 걸어가기 검증(walk-forward)을 해 보니:
 *   - 코스피: 미국 장 마감(한국 시각 새벽 5~6시) 뒤에는 미국 밤사이 움직임(EWY·SOX·S&P500·VIX)으로 64% (항상 상승 55%),
 *             한국 장 마감 직후~미국 장 마감 전에는 53%로 힘이 거의 없다.
 *   - 환율(서울 오후 시세 15~16시 기준): 아침 8시 반엔 밤사이 움직임+미국 장으로 68%, 전날 밤 11시 50분엔 61% (항상 상승 51%).
 * 그래서 '지금 알 수 있는 것'에 따라 아침판/저녁판 모델을 골라 쓴다. 아침판이 없을 땐 확률이 50% 근처로 나오는 게 정상이다.
 *
 * 기록 규칙: prediction-history의 date = 예측 대상 거래일(D). D 당일 09:00(KST)까지 갱신, 그 뒤엔 고정.
 * 채점: 코스피 D 종가 vs 직전 거래일 종가, 환율 D 서울 오후 시세 vs 직전 서울 오후 시세.
 */
import fs from 'fs';
import path from 'path';
import https from 'https';
import { isTradingHoliday } from './holidays.js';

const KST = 'Asia/Seoul';
const dstr = (date, tz) => new Intl.DateTimeFormat('en-CA', { timeZone: tz, year: 'numeric', month: '2-digit', day: '2-digit' }).format(date);
const kstNow = () => { const n = new Date(); const p = new Intl.DateTimeFormat('en-GB', { timeZone: KST, hour: '2-digit', minute: '2-digit', hour12: false }).format(n).split(':'); return { date: dstr(n, KST), min: +p[0] * 60 + +p[1], now: n }; };

function getJson(url) {
    return new Promise((resolve) => {
        const req = https.get(url, { headers: { 'User-Agent': 'Mozilla/5.0' }, timeout: 20000 }, (res) => {
            let d = ''; res.on('data', c => d += c);
            res.on('end', () => { try { resolve(JSON.parse(d)); } catch (e) { resolve(null); } });
        });
        req.on('error', () => resolve(null));
        req.on('timeout', () => { req.destroy(); resolve(null); });
    });
}

/** Yahoo 차트 → [{t: Date(UTC), date: 거래소 현지 날짜, close}] (오래된 순) */
async function yahoo(symbol, range, interval) {
    const j = await getJson(`https://query1.finance.yahoo.com/v8/finance/chart/${encodeURIComponent(symbol)}?range=${range}&interval=${interval}`);
    const r = j?.chart?.result?.[0];
    if (!r?.timestamp) return [];
    const tz = r.meta?.exchangeTimezoneName || 'UTC';
    const c = r.indicators?.quote?.[0]?.close || [];
    const out = [];
    r.timestamp.forEach((ts, i) => {
        if (typeof c[i] !== 'number' || !(c[i] > 0)) return;
        const t = new Date(ts * 1000);
        out.push({ t, date: dstr(t, tz), close: c[i] });
    });
    if (interval === '1d') { // 같은 날 중복(장중 막대) → 마지막 것
        const m = new Map(); out.forEach(o => m.set(o.date, o)); return [...m.values()].sort((a, b) => a.date.localeCompare(b.date));
    }
    return out;
}

// ── 날짜·막대 도우미 ──
const lastIdxBefore = (arr, date) => { let i = -1; for (let k = 0; k < arr.length && arr[k].date < date; k++) i = k; return i; };
const r1 = (arr, i, n = 1) => (i - n >= 0 ? arr[i].close / arr[i - n].close - 1 : NaN);
const d1 = (arr, i) => (i >= 1 ? arr[i].close - arr[i - 1].close : NaN);
const addDays = (date, n) => { const d = new Date(date + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };
function isKrxDay(date) {
    const wd = new Date(date + 'T00:00:00Z').getUTCDay();
    if (wd === 0 || wd === 6) return false;
    if (date.endsWith('-12-31')) return false; // 연말 휴장
    try { if (isTradingHoliday(date, 'KR')) return false; } catch (e) { }
    return true;
}
export function nextKrxDay(date) { let d = addDays(date, 1); for (let k = 0; k < 15 && !isKrxDay(d); k++) d = addDays(d, 1); return d; }

/** 미국 일봉: 그날 장이 끝난(21:15 UTC 지난) 막대만 */
const usDone = (arr, now, h = 21, m = 15) => arr.filter(b => now >= new Date(b.date + `T${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:00Z`));

/** 서울 오후 시세: 시간봉 중 06:00 UTC(15:00 KST)에 시작하는 막대의 종가(≈16:00 KST), 평일만 */
function seoulCloses(hourly, now) {
    const out = [];
    for (const b of hourly) {
        if (b.t.getUTCHours() !== 6) continue;
        const date = b.t.toISOString().slice(0, 10);
        const wd = b.t.getUTCDay(); if (wd === 0 || wd === 6) continue;
        if (now < new Date(date + 'T07:05:00Z')) continue; // 막대가 아직 안 끝남
        out.push({ date, close: b.close });
    }
    const m = new Map(); out.forEach(o => m.set(o.date, o)); return [...m.values()].sort((a, b) => a.date.localeCompare(b.date));
}
const priceAt = (hourly, when) => { let p = null; for (const b of hourly) { if (b.t.getTime() + 3600e3 <= when.getTime()) p = b.close; else break; } return p; };

// ── 특징 ──
const K_FEATS = ['ewy_r1', 'sox_r1', 'spx_r1', 'vix_d1', 'krw_r1', 'k_r1'];
const F_FEATS = ['on', 'prev', 'dxy_r1', 'ewy_r1', 'spx_r1', 'vix_d1'];

function usFeats(U, date) { // 날짜 < date 인 마지막 미국 막대
    const f = {};
    for (const k of ['spx', 'sox', 'ewy', 'dxy']) { const i = lastIdxBefore(U[k], date); f[k + '_r1'] = r1(U[k], i); }
    const vi = lastIdxBefore(U.vix, date); f.vix_d1 = d1(U.vix, vi);
    return f;
}

function kospiRow(U, kospi, krw, j, mode, target) {
    const k0 = kospi[j].date;
    const f = usFeats(U, mode === 'morning' ? target : k0);
    const bi = lastIdxBefore(krw, k0); f.krw_r1 = r1(krw, bi);
    f.k_r1 = r1(kospi, j);
    return f;
}

function fxRow(U, sc, hourly, j, mode, asOf, target) {
    const k0 = sc[j].date;
    const p = priceAt(hourly, asOf);
    const f = usFeats(U, mode === 'morning' ? target : k0);
    f.on = p ? p / sc[j].close - 1 : NaN;
    f.prev = r1(sc, j);
    return f;
}

// ── 로지스틱 회귀(뉴턴법, L2) ──
function solve(A, b) { // 가우스 소거
    const n = b.length; const M = A.map((r, i) => [...r, b[i]]);
    for (let c = 0; c < n; c++) {
        let p = c; for (let r = c + 1; r < n; r++) if (Math.abs(M[r][c]) > Math.abs(M[p][c])) p = r;
        [M[c], M[p]] = [M[p], M[c]]; const v = M[c][c] || 1e-12;
        for (let r = 0; r < n; r++) if (r !== c) { const k = M[r][c] / v; for (let q = c; q <= n; q++) M[r][q] -= k * M[c][q]; }
    }
    return M.map((r, i) => r[n] / (M[i][i] || 1e-12));
}
function fitLogit(X, y, C) {
    const n = X.length, p = X[0].length;
    const mu = Array(p).fill(0), sd = Array(p).fill(0);
    X.forEach(r => r.forEach((v, k) => mu[k] += v / n));
    X.forEach(r => r.forEach((v, k) => sd[k] += (v - mu[k]) ** 2 / n));
    for (let k = 0; k < p; k++) sd[k] = Math.sqrt(sd[k]) || 1;
    const Z = X.map(r => [1, ...r.map((v, k) => (v - mu[k]) / sd[k])]);
    let w = Array(p + 1).fill(0); const lam = 1 / C; // sklearn과 같은 꼴: 0.5|w|² + C·Σloss (절편은 벌점 없음)
    for (let it = 0; it < 25; it++) {
        const g = Array(p + 1).fill(0), H = Array.from({ length: p + 1 }, () => Array(p + 1).fill(0));
        for (let i = 0; i < n; i++) {
            const z = Z[i].reduce((s, v, k) => s + v * w[k], 0); const q = 1 / (1 + Math.exp(-z)); const e = q - y[i], s = q * (1 - q);
            for (let a = 0; a <= p; a++) { g[a] += e * Z[i][a]; for (let b = 0; b <= p; b++) H[a][b] += s * Z[i][a] * Z[i][b]; }
        }
        for (let a = 1; a <= p; a++) { g[a] += lam * w[a]; H[a][a] += lam; }
        const step = solve(H, g); w = w.map((v, k) => v - step[k]);
        if (Math.max(...step.map(Math.abs)) < 1e-7) break;
    }
    return { mu, sd, w };
}
const predict = (m, x) => 1 / (1 + Math.exp(-(m.w[0] + x.reduce((s, v, k) => s + m.w[k + 1] * (v - m.mu[k]) / m.sd[k], 0))));

/** 걸어가기 검증: 앞 minTrain행으로 시작, every행마다 다시 맞춤 */
function walkForward(rows, feats, C, minTrain, every = 40) {
    let m = null, hit = 0, n = 0, up = 0, brier = 0; const last = [];
    for (let i = minTrain; i < rows.length; i++) {
        if ((i - minTrain) % every === 0) m = fitLogit(rows.slice(0, i).map(r => feats.map(f => r[f])), rows.slice(0, i).map(r => r.y), C);
        const p = predict(m, feats.map(f => rows[i][f]));
        n++; up += rows[i].y; hit += (p > 0.5) === (rows[i].y === 1) ? 1 : 0; brier += (p - rows[i].y) ** 2;
        last.push((p > 0.5) === (rows[i].y === 1));
    }
    const recent = last.slice(-250);
    return { n, hitRate: Math.round(hit / n * 1000) / 10, alwaysMajority: Math.round(Math.max(up, n - up) / n * 1000) / 10,
        recent250: Math.round(recent.filter(Boolean).length / recent.length * 1000) / 10, brier: Math.round(brier / n * 10000) / 10000,
        from: rows[minTrain]?.date, to: rows[rows.length - 1]?.date };
}
const clean = rows => rows.filter(r => Object.values(r).every(v => typeof v !== 'number' || Number.isFinite(v)));

// ── 자료 받기 ──
async function loadData(train) {
    const R = train ? '10y' : '6mo';
    const [kospi, ewy, sox, spx, vix, krw, dxy, hourly] = await Promise.all([
        yahoo('^KS11', R, '1d'), yahoo('EWY', R, '1d'), yahoo('^SOX', R, '1d'), yahoo('^GSPC', R, '1d'), yahoo('^VIX', R, '1d'),
        yahoo('KRW=X', R, '1d'), yahoo('DX-Y.NYB', R, '1d'), yahoo('KRW=X', train ? '730d' : '60d', '60m')
    ]);
    return { kospi, ewy, sox, spx, vix, krw, dxy, hourly };
}
/** 야후 코스피 일봉에 빠진 날이 있어(예: 2026-12-22) 스크립트가 받은 kospi-history-6m.json으로 메우고 덮음 */
function mergeKospi(yh, dataDir) {
    try {
        const rows = JSON.parse(fs.readFileSync(path.join(dataDir, 'kospi-history-6m.json'), 'utf8')).data || [];
        const m = new Map(yh.map(b => [b.date, b]));
        rows.forEach(r => { if (r?.date && r.close > 0) m.set(String(r.date).slice(0, 10), { date: String(r.date).slice(0, 10), close: r.close }); });
        return [...m.values()].sort((a, b) => a.date.localeCompare(b.date));
    } catch (e) { return yh; }
}

function trainAll(D, now) {
    const U = { spx: usDone(D.spx, now), sox: usDone(D.sox, now), ewy: usDone(D.ewy, now), vix: usDone(D.vix, now), dxy: usDone(D.dxy, now, 22, 15) };
    const kospi = D.kospi, krw = D.krw.filter(b => now >= new Date(addDays(b.date, 1) + 'T00:05:00Z'));
    const out = { trainedAt: new Date().toISOString(), kospi: {}, fx: {} };
    for (const mode of ['morning', 'evening']) {
        const rows = [];
        for (let j = 25; j < kospi.length - 1; j++) rows.push({ date: kospi[j + 1].date, y: kospi[j + 1].close > kospi[j].close ? 1 : 0, ...kospiRow(U, kospi, krw, j, mode, kospi[j + 1].date) });
        const rr = clean(rows); const C = 0.05;
        out.kospi[mode] = { feats: K_FEATS, C, ...fitLogit(rr.map(r => K_FEATS.map(f => r[f])), rr.map(r => r.y), C), backtest: walkForward(rr, K_FEATS, C, Math.min(500, Math.floor(rr.length / 3))) };
    }
    const sc = seoulCloses(D.hourly, now);
    for (const mode of ['morning', 'evening']) {
        const rows = [];
        for (let j = 6; j < sc.length - 1; j++) {
            const target = sc[j + 1].date;
            const asOf = mode === 'morning' ? new Date(addDays(target, -1) + 'T22:30:00Z') : new Date(sc[j].date + 'T14:50:00Z');
            rows.push({ date: target, y: sc[j + 1].close > sc[j].close ? 1 : 0, ...fxRow(U, sc, D.hourly, j, mode, asOf, target) });
        }
        const rr = clean(rows); const C = 0.1;
        if (rr.length < 120) continue;
        out.fx[mode] = { feats: F_FEATS, C, ...fitLogit(rr.map(r => F_FEATS.map(f => r[f])), rr.map(r => r.y), C), backtest: walkForward(rr, F_FEATS, C, Math.min(200, Math.floor(rr.length / 3))) };
    }
    return out;
}

/** 채점용 서울 오후 시세: 있던 파일과 합쳐 저장(받은 값이 앞섬) */
function saveSeoulCloses(dataDir, sc) {
    if (!sc?.length) return;
    const f = path.join(dataDir, 'fx-seoul-close.json');
    let old = [];
    try { old = JSON.parse(fs.readFileSync(f, 'utf8')).data || []; } catch (e) { }
    const m = new Map(old.map(o => [o.date, o])); sc.forEach(o => m.set(o.date, { date: o.date, close: o.close }));
    const data = [...m.values()].sort((a, b) => a.date.localeCompare(b.date)).slice(-400);
    fs.writeFileSync(f, JSON.stringify({ note: 'KRW=X 시간봉 06:00 UTC 막대 종가(≈15~16시 KST)', data }), 'utf8');
}

/**
 * 지금 시각 기준 예측. 반환: { target, kospiUp, fxUp, kospiMode, fxMode, model } 또는 { locked: true } / null
 *  - 대상 거래일 D: 오늘이 거래일이고 09:00 전이면 오늘, 아니면 다음 거래일. 09:00~16:05(장중·서울 시세 확정 전)은 갱신 안 함(locked).
 */
export async function runForecastModel(dataDir, opts = {}) {
    const { date: today, min, now } = kstNow();
    if (!opts.ignoreLock && isKrxDay(today) && min >= 9 * 60 && min < 16 * 60 + 5) {
        try { saveSeoulCloses(dataDir, seoulCloses(await yahoo('KRW=X', '60d', '60m'), now)); } catch (e) { }
        return { locked: true, target: today };
    }
    const target = (isKrxDay(today) && min < 9 * 60) ? today : nextKrxDay(today);

    const modelPath = path.join(dataDir, 'forecast-model.json');
    let model = null;
    try { model = JSON.parse(fs.readFileSync(modelPath, 'utf8')); } catch (e) { }
    const needTrain = !model || dstr(new Date(model.trainedAt), KST) !== today || !model.kospi?.morning;
    const D = await loadData(needTrain);
    D.kospi = mergeKospi(D.kospi, dataDir);
    if (!D.kospi.length || !D.spx.length) { console.warn('⚠️ [Model v2] Yahoo 자료 없음 → 건너뜀'); return null; }
    if (needTrain) {
        try {
            model = trainAll(D, now);
            fs.writeFileSync(modelPath, JSON.stringify(model, null, 1), 'utf8');
            const b = model.kospi.morning.backtest, e = model.kospi.evening.backtest, fm = model.fx.morning?.backtest, fe = model.fx.evening?.backtest;
            console.log(`🧠 [Model v2] 다시 학습: 코스피 아침 ${b.hitRate}%(다수쪽 ${b.alwaysMajority}%) 저녁 ${e.hitRate}% | 환율 아침 ${fm?.hitRate}%(다수쪽 ${fm?.alwaysMajority}%) 저녁 ${fe?.hitRate}%`);
        } catch (err) { console.warn('⚠️ [Model v2] 학습 실패:', err.message); if (!model) return null; }
    }

    const U = { spx: usDone(D.spx, now), sox: usDone(D.sox, now), ewy: usDone(D.ewy, now), vix: usDone(D.vix, now), dxy: usDone(D.dxy, now, 22, 15) };
    // 코스피
    const kospi = D.kospi.filter(b => b.date < today || (b.date === today && min >= 15 * 60 + 40));
    const krw = D.krw.filter(b => now >= new Date(addDays(b.date, 1) + 'T00:05:00Z'));
    const j = kospi.length - 1; const k0 = kospi[j]?.date;
    const lastUs = U.spx[U.spx.length - 1]?.date;
    const kMode = lastUs && k0 && lastUs >= k0 ? 'morning' : 'evening';
    const kx = kospiRow(U, kospi, krw, j, kMode, target);
    let kospiUp = null;
    if (K_FEATS.every(f => Number.isFinite(kx[f]))) kospiUp = Math.round(predict(model.kospi[kMode], K_FEATS.map(f => kx[f])) * 100);
    // 환율
    const sc = seoulCloses(D.hourly, now);
    const fj = sc.length - 1; const f0 = sc[fj]?.date;
    const fMode = lastUs && f0 && lastUs >= f0 ? 'morning' : 'evening';
    let fxUp = null;
    if (model.fx?.[fMode] && fj >= 1) {
        const fx = fxRow(U, sc, D.hourly, fj, fMode, now, target);
        if (F_FEATS.every(f => Number.isFinite(fx[f]))) fxUp = Math.round(predict(model.fx[fMode], F_FEATS.map(f => fx[f])) * 100);
    }
    saveSeoulCloses(dataDir, sc);
    console.log(`🎯 [Model v2] 대상 ${target}: 코스피 상승 ${kospiUp}% (${kMode}, 기준 ${k0}) · 환율 상승 ${fxUp}% (${fMode}, 기준 ${f0})`);
    return { target, kospiUp, fxUp, kospiMode: kMode, fxMode: fMode, model };
}

/** 예전 기록(date = 예측한 날) → v2(date = 대상 거래일)로 한 번 옮김 */
export function migrateRecordsV2(records, kospiDates) {
    if (!Array.isArray(records) || records.every(r => r.v === 2)) return records;
    const nextDay = (d) => { const i = kospiDates.findIndex(x => x > d); return i >= 0 ? kospiDates[i] : nextKrxDay(d); };
    const m = new Map();
    for (const r of [...records].sort((a, b) => a.date.localeCompare(b.date))) {
        if (r.v === 2) { m.set(r.date, r); continue; }
        const nr = { ...r, madeOn: r.date, date: nextDay(r.date), v: 2 };
        m.set(nr.date, nr); // 같은 대상일이면 더 늦게 낸 예측(주말 등)을 남김
    }
    return [...m.values()].sort((a, b) => a.date.localeCompare(b.date));
}
