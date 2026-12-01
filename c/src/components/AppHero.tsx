import type { DashboardData } from '../types';
import { AppStoreButtons } from './AppStoreButtons';
import { detectPlatform, extractAiConclusion } from '../utils/appLinks';

interface Props {
    theme: string;
    rateInfo: { rate: number; time: string } | null;
    data: DashboardData | null;
}

/** 첫 화면: 지금 환율 + 한 줄 결론 + 환율알라미 앱 받기 */
export function AppHero({ theme, rateInfo, data }: Props) {
    const isDark = theme === 'dark';
    const usd = data?.majorRates?.find(r => r.id === 'usd-krw');
    const trend = usd?.trend;
    const trendColor = trend === 'up' ? 'text-red-500' : trend === 'down' ? 'text-blue-500' : isDark ? 'text-gray-400' : 'text-gray-500';
    const arrow = trend === 'up' ? '▲' : trend === 'down' ? '▼' : '';
    const conclusion = extractAiConclusion(data?.forecast?.aiAnalysis);
    const sentiment = data?.forecast?.sentiment;
    const sentimentColor = sentiment?.includes('상승') ? 'text-red-500' : sentiment?.includes('하락') ? 'text-blue-500' : isDark ? 'text-gray-300' : 'text-gray-600';
    const card = `rounded-2xl border ${isDark ? 'bg-gray-800 border-gray-700' : 'bg-white border-gray-200'}`;
    const muted = isDark ? 'text-gray-400' : 'text-gray-500';
    const rateText = rateInfo
        ? rateInfo.rate.toLocaleString('ko-KR', { minimumFractionDigits: 1, maximumFractionDigits: 2 })
        : usd?.value;

    return (
        <section className="grid grid-cols-1 lg:grid-cols-[1.4fr_1fr] gap-4 mb-6 text-left">
            {/* 지금 환율 */}
            <div className={`${card} p-5 md:p-7`}>
                <div className={`text-sm font-bold ${muted}`}>원/달러 환율</div>
                <div className="mt-1 flex flex-wrap items-baseline gap-x-3 gap-y-1">
                    <span className={`text-5xl md:text-6xl font-black tracking-tight tabular-nums ${isDark ? 'text-white' : 'text-gray-900'}`}>
                        {rateText ?? '—'}
                    </span>
                    <span className={`text-lg font-bold ${muted}`}>원</span>
                    {usd && usd.change !== undefined && (
                        <span className={`text-base md:text-lg font-bold tabular-nums ${trendColor}`}>
                            {arrow} {String(usd.change).replace(/^[+-]/, '')}원 ({String(usd.changePercent).replace(/^\+/, '')}%)
                        </span>
                    )}
                </div>
                <div className={`mt-1 text-xs ${muted}`}>
                    {rateInfo ? `${rateInfo.time.slice(0, 16)} 기준` : '불러오는 중'} · 변동은 직전 고시 대비
                </div>

                {(conclusion || sentiment) && (
                    <div className={`mt-5 pt-4 border-t ${isDark ? 'border-gray-700' : 'border-gray-100'}`}>
                        <div className="flex flex-wrap items-center gap-2 text-xs font-bold">
                            <span className={muted}>AI 한 줄 분석</span>
                            {sentiment && (
                                <span className={sentimentColor}>
                                    {sentiment}
                                    {data?.forecast?.upProb !== undefined && ` · 상승 ${data.forecast.upProb}%`}
                                </span>
                            )}
                        </div>
                        {conclusion && (
                            <p className={`mt-1.5 text-[15px] leading-relaxed font-medium ${isDark ? 'text-gray-200' : 'text-gray-800'}`}>
                                {conclusion}
                            </p>
                        )}
                        <p className={`mt-1 text-[11px] ${muted}`}>참고용 분석이며 투자 권유가 아닙니다.</p>
                    </div>
                )}
            </div>

            {/* 앱으로 알림 받기 */}
            <div className={`${card} p-5 md:p-7 flex flex-col justify-between gap-5`}>
                <div className="flex items-start gap-4">
                    <img src="/app-icon.png" alt="환율알라미 앱 아이콘" width={56} height={56} className="rounded-2xl shrink-0" />
                    <div>
                        <h2 className={`text-lg md:text-xl font-black leading-snug ${isDark ? 'text-white' : 'text-gray-900'}`}>
                            원하는 환율이 되면<br />바로 알려 드려요
                        </h2>
                        <p className={`mt-1 text-sm ${muted}`}>
                            환율알라미 앱 · 무료 푸시 알림
                        </p>
                    </div>
                </div>
                <AppStoreButtons theme={theme} showQr={detectPlatform() === 'desktop'} />
            </div>
        </section>
    );
}
