import { useState, useEffect, useRef } from 'react';
import { useAuth } from '../contexts/AuthContext';
import { doc, setDoc } from 'firebase/firestore';
import { db } from '../firebase';

function readLocal<T>(key: string): { found: boolean; value?: T } {
    try {
        const item = window.localStorage.getItem(key);
        if (item) return { found: true, value: JSON.parse(item) };
    } catch (error) {
        console.warn(`Error reading localStorage key "${key}":`, error);
    }
    return { found: false };
}

export function useSyncState<T>(key: string, initialValue: T | (() => T)): [T, (val: T | ((prev: T) => T)) => void] {
    const { user, userDataLoaded, dataVersion } = useAuth();
    const initialRef = useRef(initialValue);

    // 1. 초기 상태 불러오기 (localStorage 우선)
    const [state, setState] = useState<T>(() => {
        const local = readLocal<T>(key);
        if (local.found) return local.value as T;
        return initialValue instanceof Function ? initialValue() : initialValue;
    });

    // 언제 불려도 최신 값을 쓰도록 (setInterval 등 오래된 함수에서 불려도 옛 상태로 덮지 않게).
    // setState는 아래 두 곳에서만 부르고, 둘 다 이 ref도 같이 바꾼다.
    const stateRef = useRef(state);

    // 2. 로그인·로그아웃으로 저장소 내용이 바뀔 때마다 다시 읽기 (없으면 처음 값으로)
    useEffect(() => {
        if (!userDataLoaded) return;
        const local = readLocal<T>(key);
        const init = initialRef.current;
        const next = local.found ? (local.value as T) : (init instanceof Function ? init() : init);
        stateRef.current = next;
        setState(next);
    }, [userDataLoaded, dataVersion, key]);

    // 3. 상태 변경 시 localStorage와 Firestore 동시 쓰기
    const setSyncState = (value: T | ((val: T) => T)) => {
        try {
            const valueToStore = value instanceof Function ? value(stateRef.current) : value;
            stateRef.current = valueToStore;
            setState(valueToStore);

            const now = new Date().toISOString();

            // LocalStorage 저장
            window.localStorage.setItem(key, JSON.stringify(valueToStore));
            window.localStorage.setItem(`${key}_lastUpdated`, now);

            // Firestore 저장 (로그인 되어 있고, 그 계정 기록을 다 읽은 뒤에만)
            if (user && db && userDataLoaded) {
                const docRef = doc(db, 'users', user.uid);
                // merge: true로 부분 업데이트 처리
                setDoc(docRef, {
                    [key]: valueToStore,
                    [`${key}_lastUpdated`]: now, // 개별 항목별 업데이트 시간 기록
                    lastUpdated: now
                }, { merge: true }).catch(err => console.error("Firestore sync failed:", err));
            }
        } catch (error) {
            console.warn(`Error setting state for key "${key}":`, error);
        }
    };

    return [state, setSyncState];
}
