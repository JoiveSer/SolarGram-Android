package com.joiveser.solargram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Lists of chats and people kept on this device, separately for every account. */
public enum SolarPeers {
    HIDDEN_CHATS("hiddenChatIds"),
    AUTO_BAN("channelBlockedUserIds"),
    WATCH_ONLINE("watchOnlineUserIds"),
    /** People who don't see the user's stories. */
    HIDE_MY_STORIES("storyHiddenUserIds"),
    /** Chats whose stories are not shown above the chat list. */
    HIDE_THEIR_STORIES("storyFeedHiddenPeerIds");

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

    /** Whether reactions are hidden in chats of this type. */
    public static boolean hidesReactions(int account, long dialogId) {
        boolean inChannels = SolarConfig.HIDE_REACTIONS_CHANNELS.get();
        boolean inGroups = SolarConfig.HIDE_REACTIONS_GROUPS.get();
        if (dialogId > 0) {
            return SolarConfig.HIDE_REACTIONS_PRIVATE.get();
        }
        if (inChannels == inGroups) {
            return inChannels;
        }
        return ChatObject.isChannelAndNotMegaGroup(MessagesController.getInstance(account).getChat(-dialogId)) ? inChannels : inGroups;
    }

    public boolean isEmpty(int account) {
        return ids(account).isEmpty();
    }

    public List<Long> list(int account) {
        List<Long> result = new ArrayList<>();
        for (String id : ids(account)) {
            result.add(Long.parseLong(id));
        }
        return result;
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
