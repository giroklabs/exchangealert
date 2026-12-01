import { createContext, useContext, useEffect, useState } from 'react';
import type { User } from 'firebase/auth';
import { onAuthStateChanged } from 'firebase/auth';
import { auth, loginWithGoogle, logout } from '../firebase';
import { doc, getDoc, setDoc } from 'firebase/firestore';
import { db } from '../firebase';
import { SYNC_OWNER_KEY, clearSyncedLocalData, mergeCloudIntoLocal } from '../utils/syncKeys';

interface AuthContextType {
    user: User | null;
    loading: boolean;
    login: () => Promise<void>;
    logout: () => Promise<void>;
    userDataLoaded: boolean;
    dataVersion: number;
    isAdmin: boolean;
}

const AuthContext = createContext<AuthContextType | null>(null);

export const AuthProvider = ({ children }: { children: React.ReactNode }) => {
    const [user, setUser] = useState<User | null>(null);
    const [loading, setLoading] = useState(true);
    const [userDataLoaded, setUserDataLoaded] = useState(false);
    const [isAdmin, setIsAdmin] = useState(false);
    // 로그인·로그아웃으로 localStorage 기록이 바뀔 때마다 1씩 올라감 (useSyncState가 다시 읽는 신호)
    const [dataVersion, setDataVersion] = useState(0);

    // [CRITICAL] 시스템 관리자 권한 설정 (강제 지정)
    const DEVELOPER_EMAILS = [
        'javachip8686@gmail.com', // 주 관리자 계정
    ];

    useEffect(() => {
        if (!auth) {
            setLoading(false);
            setUserDataLoaded(true);
            return;
        }

        const unsubscribe = onAuthStateChanged(auth, async (currentUser) => {
            setUserDataLoaded(false);
            setUser(currentUser);
            setIsAdmin(!!currentUser?.email && DEVELOPER_EMAILS.includes(currentUser.email));

            const owner = localStorage.getItem(SYNC_OWNER_KEY);

            if (currentUser && db) {
                // 다른 계정의 기록이 이 기기에 남아 있으면 먼저 지움 (읽기에 실패해도 그 계정으로 올라가지 않게)
                if (owner && owner !== currentUser.uid) clearSyncedLocalData();
                try {
                    const docRef = doc(db, 'users', currentUser.uid);
                    const docSnap = await getDoc(docRef);
                    const firestoreData = docSnap.exists() ? docSnap.data() : {};
                    const upload = mergeCloudIntoLocal(localStorage, currentUser.uid, firestoreData);

                    if (Object.keys(upload).length > 0) {
                        await setDoc(docRef, upload, { merge: true });
                    }
                } catch (error) {
                    console.error("데이터 동기화 실패:", error);
                }
            } else if (owner) {
                // 로그아웃: 계정 기록은 클라우드에 있으니 이 기기에서는 지움 (공유 기기에서 다음 사람에게 안 보이게)
                clearSyncedLocalData();
            }
            setDataVersion(v => v + 1);
            setUserDataLoaded(true);
            setLoading(false);
        });

        return () => unsubscribe();
    }, []);

    const login = async () => {
        try {
            await loginWithGoogle();
        } catch (error: any) {
            console.error('로그인 실패:', error);
            alert(`로그인 중 문제가 발생했습니다: ${error.message || '알 수 없는 오류'}\nFirebase 콘솔의 승인된 도메인 설정을 확인해주세요.`);
        }
    };

    const logoutUser = async () => {
        try {
            await logout();
        } catch (error) {
            console.error('로그아웃 실패:', error);
        }
    };

    return (
        <AuthContext.Provider value={{ user, loading, login, logout: logoutUser, userDataLoaded, dataVersion, isAdmin }}>
            {children}
        </AuthContext.Provider>
    );
};

export const useAuth = () => {
    const context = useContext(AuthContext);
    if (!context) throw new Error('useAuth must be used within an AuthProvider');
    return context;
};
