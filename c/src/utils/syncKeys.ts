// useSyncState로 localStorage·Firestore(users/{uid})에 같이 저장되는 키들.
export const SYNC_KEYS = [
    'seven-split-settings',
    'seven-split-slots',
    'asset-investments-v2',
    'fx-investments',
    'seven-split-editing-slot',
    'seven-split-edit-values',
] as const;

// 지금 localStorage의 투자 기록이 누구 것인지 (uid). 없으면 로그인 안 한 상태에서 만든 기록.
export const SYNC_OWNER_KEY = 'sync-owner-uid';

export function clearSyncedLocalData() {
    SYNC_KEYS.forEach(key => {
        localStorage.removeItem(key);
        localStorage.removeItem(`${key}_lastUpdated`);
    });
    localStorage.removeItem(SYNC_OWNER_KEY);
}

type KV = Pick<Storage, 'getItem' | 'setItem' | 'removeItem'>;

/**
 * 로그인 직후: 클라우드 기록(users/{uid})을 localStorage에 합치고, 클라우드에 올릴 항목을 돌려준다.
 * - 다른 계정 기록이 남아 있으면 지운 뒤 시작.
 * - 로그인 전에 만든 기록(주인 없음)은 클라우드에 있는 항목을 덮지 않음. 클라우드에 없는 항목만 올림.
 * - 같은 계정 기록은 시각이 더 새로운 쪽을 씀(로컬이 더 새로우면 올림).
 */
export function mergeCloudIntoLocal(store: KV, uid: string, cloud: Record<string, unknown>): Record<string, unknown> {
    const owner = store.getItem(SYNC_OWNER_KEY);
    if (owner && owner !== uid) {
        SYNC_KEYS.forEach(key => { store.removeItem(key); store.removeItem(`${key}_lastUpdated`); });
    }
    const sameOwner = owner === uid;
    const upload: Record<string, unknown> = {};
    const now = new Date().toISOString();

    SYNC_KEYS.forEach(key => {
        const localStr = store.getItem(key);
        const localTsStr = store.getItem(`${key}_lastUpdated`);
        const queueUpload = () => {
            try {
                upload[key] = JSON.parse(localStr as string);
                upload[`${key}_lastUpdated`] = localTsStr || now;
            } catch { /* 깨진 값은 건너뜀 */ }
        };

        if (cloud[key] === undefined) {
            if (localStr) queueUpload();
            return;
        }
        const cloudTsStr = (cloud[`${key}_lastUpdated`] || cloud.lastUpdated) as string | undefined;
        const cloudTs = cloudTsStr ? new Date(cloudTsStr).getTime() : 0;
        const localTs = localTsStr ? new Date(localTsStr).getTime() : 0;

        if (sameOwner && localStr && localTs > cloudTs) {
            queueUpload(); // 같은 계정이 이 기기에서 쓴 더 새 기록 (전에 올리기 실패)
        } else if (!sameOwner || !localStr || cloudTs > localTs) {
            store.setItem(key, JSON.stringify(cloud[key]));
            if (cloudTsStr) store.setItem(`${key}_lastUpdated`, cloudTsStr);
            else store.removeItem(`${key}_lastUpdated`);
        }
    });

    if (Object.keys(upload).length > 0) upload.lastUpdated = now;
    store.setItem(SYNC_OWNER_KEY, uid);
    return upload;
}
