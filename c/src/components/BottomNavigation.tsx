import React, { useState } from 'react';
import { useTheme } from '../contexts/ThemeContext';
import {
  BarChart2,
  ArrowDownUp,
  PieChart,
  Calculator,
  Newspaper,
  Users,
  History,
  LayoutDashboard,
  MoreHorizontal,
  Home,
} from 'lucide-react';

interface Tab {
  id: string;
  label: string;
}

interface BottomNavigationProps {
  activeTab: string;
  onTabChange: (tabId: string) => void;
  tabs: Tab[];
}

// 휴대폰 하단에 늘 보이는 4개. 나머지는 "더보기" 목록으로.
const PRIMARY_IDS = ['dashboard', 'sevensplit', 'fx-profit', 'news'];
const SHORT_LABEL: Record<string, string> = {
  dashboard: '대시보드',
  sevensplit: '환율 스플릿',
  'fx-profit': '환차익',
  news: '뉴스',
};

// 아이콘 매핑
const getIcon = (id: string, className: string) => {
  switch (id) {
    case 'dashboard': return <LayoutDashboard className={className} />;
    case 'analysis': return <BarChart2 className={className} />;
    case 'sevensplit': return <ArrowDownUp className={className} />;
    case 'asset-split': return <PieChart className={className} />;
    case 'fx-profit': return <Calculator className={className} />;
    case 'news': return <Newspaper className={className} />;
    case 'community': return <Users className={className} />;
    case 'history': return <History className={className} />;
    default: return <LayoutDashboard className={className} />;
  }
};

export const BottomNavigation: React.FC<BottomNavigationProps> = ({ activeTab, onTabChange, tabs }) => {
  const { theme } = useTheme();
  const isDark = theme === 'dark';
  const [moreOpen, setMoreOpen] = useState(false);

  const primary = PRIMARY_IDS.map(id => tabs.find(t => t.id === id)).filter((t): t is Tab => !!t);
  const more = tabs.filter(t => !PRIMARY_IDS.includes(t.id));
  const moreActive = more.some(t => t.id === activeTab);

  const go = (id: string) => {
    setMoreOpen(false);
    onTabChange(id);
    window.scrollTo({ top: 0 });
  };

  const item = (id: string, label: string, isActive: boolean, onClick: () => void, icon: React.ReactNode) => (
    <button
      key={id}
      onClick={onClick}
      aria-current={isActive ? 'page' : undefined}
      className={`flex-1 flex flex-col items-center justify-center min-w-0 px-1 py-1 transition-colors duration-200 ${
        isActive
          ? (isDark ? 'text-yellow-400' : 'text-yellow-700')
          : (isDark ? 'text-gray-500' : 'text-gray-500')
      }`}
    >
      <div className={`p-1.5 rounded-2xl mb-0.5 ${isActive ? (isDark ? 'bg-yellow-400/10' : 'bg-yellow-100') : ''}`}>
        {icon}
      </div>
      <span className={`text-[11px] tracking-tight whitespace-nowrap ${isActive ? 'font-bold' : 'font-medium'}`}>{label}</span>
    </button>
  );

  return (
    <>
      {/* 더보기 목록 */}
      {moreOpen && (
        <div className="md:hidden fixed inset-0 z-[55]" onClick={() => setMoreOpen(false)}>
          <div className="absolute inset-0 bg-black/40" />
          <div
            className={`absolute left-0 right-0 bottom-0 rounded-t-3xl pt-3 pb-24 px-4 ${isDark ? 'bg-gray-900' : 'bg-white'}`}
            onClick={e => e.stopPropagation()}
          >
            <div className={`mx-auto mb-3 h-1 w-10 rounded-full ${isDark ? 'bg-gray-700' : 'bg-gray-300'}`} />
            <div className="grid grid-cols-2 gap-2">
              {more.map(t => {
                const isActive = activeTab === t.id;
                return (
                  <button
                    key={t.id}
                    onClick={() => go(t.id)}
                    className={`flex items-center gap-3 rounded-2xl px-4 py-4 text-left text-sm font-bold ${
                      isActive
                        ? (isDark ? 'bg-yellow-400/10 text-yellow-400' : 'bg-yellow-100 text-yellow-800')
                        : (isDark ? 'bg-gray-800 text-gray-100' : 'bg-gray-100 text-gray-900')
                    }`}
                  >
                    {getIcon(t.id, 'w-5 h-5 shrink-0')}
                    {t.label}
                  </button>
                );
              })}
              <a
                href="https://giroklabs.github.io/jeonse/"
                target="_blank"
                rel="noopener"
                className={`flex items-center gap-3 rounded-2xl px-4 py-4 text-left text-sm font-bold ${isDark ? 'bg-gray-800 text-gray-100' : 'bg-gray-100 text-gray-900'}`}
              >
                <Home className="w-5 h-5 shrink-0" />
                전세 vs 매매
              </a>
            </div>
          </div>
        </div>
      )}

      <nav className={`md:hidden fixed bottom-0 left-0 right-0 z-[60] border-t pb-safe shadow-lg backdrop-blur-lg ${
        isDark ? 'bg-black/80 border-gray-800' : 'bg-white/90 border-gray-200'
      }`}>
        <div className="flex px-1 py-1.5">
          {primary.map(t => item(t.id, SHORT_LABEL[t.id] ?? t.label, activeTab === t.id && !moreOpen, () => go(t.id),
            getIcon(t.id, `w-5 h-5 ${activeTab === t.id ? 'stroke-[2.5px]' : 'stroke-2'}`)))}
          {item('more', '더보기', moreActive || moreOpen,
            () => setMoreOpen(o => !o),
            <MoreHorizontal className="w-5 h-5 stroke-2" />)}
        </div>
      </nav>
    </>
  );
};
