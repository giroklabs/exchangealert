import { APP_STORE_URL, PLAY_STORE_URL, detectPlatform, trackAppClick } from '../utils/appLinks';

interface Props {
    theme: string;
    size?: 'md' | 'sm';
    /** 컴퓨터에서 QR 코드도 보여 줄지 */
    showQr?: boolean;
}

/** 기기에 맞는 스토어 버튼. 아이폰=App Store, 안드로이드=Google Play, 컴퓨터=둘 다(+QR) */
export function AppStoreButtons({ theme, size = 'md', showQr = false }: Props) {
    const platform = detectPlatform();
    const isDark = theme === 'dark';
    const pad = size === 'md' ? 'px-5 py-3 text-sm' : 'px-4 py-2 text-xs';

    const primary = `inline-flex items-center justify-center gap-2 rounded-xl font-bold whitespace-nowrap transition-colors bg-[#FFCC00] text-black hover:bg-[#F5C400] ${pad}`;
    const secondary = `inline-flex items-center justify-center gap-2 rounded-xl font-bold whitespace-nowrap transition-colors border ${pad} ${isDark ? 'border-gray-600 text-gray-100 hover:bg-gray-800' : 'border-gray-300 text-gray-900 hover:bg-gray-100'}`;

    const ios = (cls: string) => (
        <a href={APP_STORE_URL} target="_blank" rel="noopener noreferrer" onClick={() => trackAppClick('ios')} className={cls}>
            App Store에서 받기
        </a>
    );
    const android = (cls: string) => (
        <a href={PLAY_STORE_URL} target="_blank" rel="noopener noreferrer" onClick={() => trackAppClick('android')} className={cls}>
            Google Play에서 받기
        </a>
    );

    if (platform === 'ios') return <div className="flex flex-wrap gap-2">{ios(primary)}</div>;
    if (platform === 'android') return <div className="flex flex-wrap gap-2">{android(primary)}</div>;

    return (
        <div className="flex flex-wrap items-end gap-4">
            {showQr ? (
                <>
                    <QrLink label="App Store" img="/qr-appstore.svg" href={APP_STORE_URL} onClick={() => trackAppClick('ios')} isDark={isDark} />
                    <QrLink label="Google Play" img="/qr-googleplay.svg" href={PLAY_STORE_URL} onClick={() => trackAppClick('android')} isDark={isDark} />
                </>
            ) : (
                <div className="flex flex-wrap gap-2">
                    {ios(primary)}
                    {android(secondary)}
                </div>
            )}
        </div>
    );
}

function QrLink({ label, img, href, onClick, isDark }: { label: string; img: string; href: string; onClick: () => void; isDark: boolean }) {
    return (
        <a href={href} target="_blank" rel="noopener noreferrer" onClick={onClick} className="flex flex-col items-center gap-1.5 group">
            <img src={img} alt={`${label} QR 코드`} width={96} height={96} className="rounded-lg bg-white p-1" />
            <span className={`text-xs font-bold group-hover:underline ${isDark ? 'text-gray-300' : 'text-gray-700'}`}>{label}</span>
        </a>
    );
}
