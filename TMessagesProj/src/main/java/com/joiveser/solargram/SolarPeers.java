package com.joiveser.solargram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Lists of chats and people kept on this device, separately for every account. */
public enum SolarPeers {
    HIDDEN_CHATS("hiddenChatIds"),
    AUTO_BAN("channelBlockedUserIds");

    private final String key;
    private final ConcurrentHashMap<Long, Set<String>> cache = new ConcurrentHashMap<>();

    SolarPeers(String key) {
        this.key = key;
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("solargram_peers", Context.MODE_PRIVATE);
    }

    private Set<String> ids(int account) {
        long selfId = UserConfig.getInstance(account).getClientUserId();
        // The set returned by SharedPreferences must not be changed, so it is copied on every update.
        return cache.computeIfAbsent(selfId, id -> new HashSet<>(preferences().getStringSet(key + "_" + id, Set.of())));
    }

    public boolean isEmpty(int account) {
        return ids(account).isEmpty();
    }

    public boolean contains(int account, long peerId) {
        Set<String> ids = ids(account);
        return !ids.isEmpty() && ids.contains(Long.toString(peerId));
    }

    /** Returns true when the peer is in the list after the call. */
    public boolean toggle(int account, long peerId) {
        Set<String> updated = new HashSet<>(ids(account));
        String id = Long.toString(peerId);
        boolean added = updated.add(id);
        if (!added) {
            updated.remove(id);
        }
        long selfId = UserConfig.getInstance(account).getClientUserId();
        cache.put(selfId, updated);
        preferences().edit().putStringSet(key + "_" + selfId, updated).apply();
        return added;
    }
}
