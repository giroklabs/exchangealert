/**
 * 알림 작업 멈춤 감시.
 * FX Spike Alert(alert-fx-spike.yml)는 환율 수집 → 알림 트리거로 평소 5분마다 돈다.
 * 평일 장중에 마지막 성공 실행이 STALE_MIN분보다 오래됐으면 텔레그램으로 알린다.
 * 같은 멈춤에 대해서는 REPEAT_MIN분마다 한 번만 다시 알린다(상태 파일).
 *
 * 환경 변수
 *   GITHUB_TOKEN, GITHUB_REPOSITORY  — 실행 기록 읽기
 *   TELEGRAM_BOT_TOKEN, TELEGRAM_CHAT_ID — 알림 (없으면 콘솔에만)
 *   WATCH_STATE_FILE — 마지막으로 알린 시각 기록 (선택)
 *   DRY_RUN=1 — 텔레그램 안 보냄
 */
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';

const WORKFLOW = 'alert-fx-spike.yml';
const STALE_MIN = Number(process.env.STALE_MIN || 30);
const REPEAT_MIN = Number(process.env.REPEAT_MIN || 120);

/** 판정만 (시험용으로 떼어 둠). runs: [{status, conclusion, updated_at}] 최신순 */
export function judge(runs, nowMs, staleMin = STALE_MIN) {
  const ok = runs.find((r) => r.status === 'completed' && r.conclusion === 'success');
  const lastOkMs = ok ? Date.parse(ok.updated_at) : null;
  const ageMin = lastOkMs == null ? Infinity : (nowMs - lastOkMs) / 60000;
  const recent = runs.filter((r) => r.status === 'completed').slice(0, 3);
  const failStreak = recent.length === 3 && recent.every((r) => r.conclusion === 'failure');
  return { stale: ageMin > staleMin, failStreak, ageMin, lastOkMs };
}

function kst(ms) {
  return new Date(ms).toLocaleString('ko-KR', { timeZone: 'Asia/Seoul', hour12: false });
}

async function main() {
  const repo = process.env.GITHUB_REPOSITORY;
  const res = await fetch(
    `https://api.github.com/repos/${repo}/actions/workflows/${WORKFLOW}/runs?per_page=20`,
    { headers: { Accept: 'application/vnd.github+json', ...(process.env.GITHUB_TOKEN ? { Authorization: `Bearer ${process.env.GITHUB_TOKEN}` } : {}) } },
  );
  if (!res.ok) throw new Error(`실행 기록 읽기 실패: HTTP ${res.status}`);
  const runs = (await res.json()).workflow_runs || [];
  const now = Date.now();
  const v = judge(runs, now);
  console.log(`마지막 성공: ${v.lastOkMs ? kst(v.lastOkMs) : '없음'} (${Math.round(v.ageMin)}분 전), 연속 실패: ${v.failStreak}`);

  const stateFile = process.env.WATCH_STATE_FILE;
  let state = {};
  try { if (stateFile) state = JSON.parse(fs.readFileSync(stateFile, 'utf8')); } catch {}

  if (!v.stale && !v.failStreak) {
    if (state.alertedAt) {
      await send(`✅ 환율알라미 알림 작업 다시 돌고 있습니다 (마지막 성공 ${kst(v.lastOkMs)}).`);
    }
    if (stateFile) fs.writeFileSync(stateFile, JSON.stringify({}));
    return;
  }
  if (state.alertedAt && now - state.alertedAt < REPEAT_MIN * 60000) {
    console.log('이미 알림 — 다시 알릴 때 아님');
    return;
  }
  const why = v.stale
    ? `마지막 성공이 ${v.lastOkMs ? `${kst(v.lastOkMs)} (${Math.round(v.ageMin)}분 전)` : '최근 20번 안에 없음'}`
    : '최근 3번 연속 실패';
  await send(
    `⚠️ 환율알라미 목표 환율 푸시 작업이 멈췄습니다.\n${why}.\n` +
      `확인: https://github.com/${repo}/actions/workflows/${WORKFLOW}`,
  );
  if (stateFile) fs.writeFileSync(stateFile, JSON.stringify({ alertedAt: now }));
}

async function send(text) {
  console.log(text);
  const token = process.env.TELEGRAM_BOT_TOKEN;
  const chat = process.env.TELEGRAM_CHAT_ID;
  if (process.env.DRY_RUN === '1' || !token || !chat) return;
  const r = await fetch(`https://api.telegram.org/bot${token}/sendMessage`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ chat_id: chat, text, disable_web_page_preview: true }),
  });
  if (!r.ok) throw new Error(`텔레그램 실패: HTTP ${r.status}`);
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  main().catch((e) => { console.error(e.message); process.exit(1); });
}
