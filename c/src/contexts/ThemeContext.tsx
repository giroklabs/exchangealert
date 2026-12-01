import { createContext, useContext, useState, useEffect } from 'react';
import type { ReactNode } from 'react';

export type Theme = 'light' | 'dark';

interface ThemeContextType {
  theme: Theme;
  toggleTheme: () => void;
}

const ThemeContext = createContext<ThemeContextType | undefined>(undefined);

export function ThemeProvider({ children }: { children: ReactNode }) {
  // 기본은 라이트. 사용자가 테마 버튼을 눌러 고른 경우에만 그 값을 기억한다.
  // (예전 'theme' 키는 첫 방문 때 다크가 자동 저장돼 있어서 쓰지 않음)
  const [theme, setTheme] = useState<Theme>(() => {
    try {
      const chosen = localStorage.getItem('theme-choice');
      if (chosen === 'dark' || chosen === 'light') return chosen;
    } catch { /* 저장소를 못 쓰면 기본값 */ }
    return 'light';
  });

  useEffect(() => {
    document.body.className = theme === 'dark' ? 'bg-black text-gray-100' : 'bg-gray-100 text-gray-900';
  }, [theme]);

  const toggleTheme = () => {
    setTheme((prevTheme) => {
      const next = prevTheme === 'light' ? 'dark' : 'light';
      try { localStorage.setItem('theme-choice', next); } catch { /* 무시 */ }
      return next;
    });
  };

  return (
    <ThemeContext.Provider value={{ theme, toggleTheme }}>
      {children}
    </ThemeContext.Provider>
  );
}

// eslint-disable-next-line react-refresh/only-export-components
export function useTheme() {
  const context = useContext(ThemeContext);
  if (context === undefined) {
    throw new Error('useTheme must be used within a ThemeProvider');
  }
  return context;
}

