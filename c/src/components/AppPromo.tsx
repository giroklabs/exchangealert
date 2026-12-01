import { AppStoreButtons } from './AppStoreButtons';

/** 계산기·분석 화면 끝에 붙는 한 줄 앱 안내 */
export function AppPromo({ theme }: { theme: string }) {
    const isDark = theme === 'dark';
    return (
        <aside className={`text-left mt-10 rounded-2xl border p-4 md:p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 ${isDark ? 'bg-gray-800 border-gray-700' : 'bg-white border-gray-200'}`}>
            <div className="flex items-center gap-3">
                <img src="/app-icon.png" alt="" width={40} height={40} className="rounded-xl shrink-0" />
                <div>
                    <div className={`text-sm font-bold ${isDark ? 'text-white' : 'text-gray-900'}`}>이 환율이 오면 알려 드릴까요?</div>
                    <div className={`text-xs ${isDark ? 'text-gray-400' : 'text-gray-500'}`}>환율알라미 앱에서 목표 환율 알림을 무료로 받으세요.</div>
                </div>
            </div>
            <AppStoreButtons theme={theme} size="sm" />
        </aside>
    );
}
