import { doc, setDoc, increment } from 'firebase/firestore';
import { db } from '../firebase';

// 환율알라미 앱 스토어 주소
export const APP_STORE_URL = 'https://apps.apple.com/kr/app/id6752878684';
export const PLAY_STORE_URL = 'https://play.google.com/store/apps/details?id=com.greego86.exchangealert';

export type Platform = 'ios' | 'android' | 'desktop';

export function detectPlatform(): Platform {
    if (typeof navigator === 'undefined') return 'desktop';
    const ua = navigator.userAgent;
    if (/iPhone|iPad|iPod/i.test(ua)) return 'ios';
    // iPadOS 사파리는 맥으로 보고함
    if (/Macintosh/i.test(ua) && navigator.maxTouchPoints > 1) return 'ios';
    if (/Android/i.test(ua)) return 'android';
    return 'desktop';
}

/** 스토어 버튼 클릭 수 (analytics/app_clicks_YYYY-MM-DD 의 ios·android 를 1씩) */
export function trackAppClick(store: 'ios' | 'android') {
    if (!db) return;
    const today = new Date().toLocaleDateString('en-CA', { timeZone: 'Asia/Seoul' });
    setDoc(
        doc(db, 'analytics', `app_clicks_${today}`),
        { date: today, [store]: increment(1) },
        { merge: true },
    ).catch(() => { /* 집계 실패는 무시 */ });
}

/** AI 분석 글의 "실전 투자 대응" 아래 "환율: …" 한 줄 */
export function extractAiConclusion(text?: string, label = '환율'): string | null {
    if (!text) return null;
    const m = text.match(new RegExp(`^\\s*-?\\s*${label}\\s*[:：]\\s*(.+)$`, 'm'));
    return m ? m[1].replace(/\*\*/g, '').trim() : null;
}
