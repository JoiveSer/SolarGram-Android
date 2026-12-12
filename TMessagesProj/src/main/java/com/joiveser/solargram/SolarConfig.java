package com.joiveser.solargram;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/** SolarGram's own switches. Names and defaults match SolarSettings.swift on iOS. */
public enum SolarConfig {
    ALWAYS_ONLINE("eternalOnline", false),
    RELAY_CALLS("forceRelayCalls", true),
    REJECT_SECRET_CHATS("autoRejectSecretChats", false),
    STREAMER_MODE("streamerMode", false),
    STREAMER_MASK_PRIVACY("streamerMaskPrivacy", true),
    STREAMER_MASK_NOTIFICATIONS("streamerMaskNotifications", true),
    LOGIN_CODE_GUARD("loginCodeLeakGuard", true),
    STRIP_TRACKING("stripTrackingOnSend", true),
    ANTI_CAPS("antiCapsEnabled", false),
    TEXT_REPLACEMENTS("textReplacementsEnabled", true),
    STREAKS("chatStreaksEnabled", true),
    STREAKS_ONLY_PRIVATE("streakOnlyPrivate", false),
    ONLINE_ALERTS("presenceOnlineAlerts", false),
    HIDE_BIRTHDAYS("hideBirthdays", false),
    HIDE_GIFTS("hideGiftsUi", false),
    HIDE_SIMILAR_CHANNELS("hideSimilarChannels", false),
    NO_FORWARDS("outgoingNoForwards", false),
    STORY_PROMPT("suggestGhostModeBeforeViewingStory", false),
    PHISHING_GUARD("phishingGuard", true),
    HIDE_DISCLAIMERS("stripForeignAgentDisclaimer", false),
    ACTIVITY_RADAR("activityRadarEnabled", false),
    AUTO_BAN("channelAutoBanEnabled", false),
    REVEAL_HIDDEN_CHATS("hiddenChatsRevealed", false),
    DURESS_ERASES("duressErases", false),
    LOCAL_FOLDERS("localFolders", false),
    SCHEDULED_SENDING("useScheduledMessages", false),
    ONLINE_BLINK("onlineBlink", false),
    RANDOM_FILE_NAMES("randomDownloadNames", false),
    BLOCK_LOOKUPS("blockExternalLookups", true),
    SIMPLE_REPLIES("simpleQuotesAndReplies", false),
    REMOVE_TAIL("removeMessageTail", false),
    ONLY_ADDED_STICKERS("showOnlyAddedEmojisAndStickers", false),
    SHOW_MESSAGE_SHOT("showMessageShot", true),
    SHOW_ATTACH_BUTTON("showAttachButtonInMessageField", true),
    SHOW_EMOJI_BUTTON("showEmojiButtonInMessageField", true),
    SHOW_MICROPHONE_BUTTON("showMicrophoneButtonInMessageField", true),
    SHOW_AI_BUTTON("showAiEditorButtonInMessageField", true),
    COPY_USERNAME_LINK("copyUsernameAsLink", true),
    CONFIRM_STICKERS("stickerConfirmation", false),
    CONFIRM_GIFS("gifConfirmation", false),
    HIDE_REACTIONS_CHANNELS("hideReactionsInChannels", false),
    HIDE_REACTIONS_GROUPS("hideReactionsInGroups", false),
    HIDE_REACTIONS_PRIVATE("hideReactionsInPrivateChats", false);

    private static SharedPreferences preferences;

    private final String key;
    private final boolean defaultValue;
    private volatile Boolean value;

    SolarConfig(String key, boolean defaultValue) {
        this.key = key;
        this.defaultValue = defaultValue;
    }

    static synchronized SharedPreferences preferences() {
        if (preferences == null) {
            preferences = ApplicationLoader.applicationContext.getSharedPreferences("solargram", Context.MODE_PRIVATE);
        }
        return preferences;
    }

    public boolean get() {
        Boolean current = value;
        if (current == null) {
            value = current = preferences().getBoolean(key, defaultValue);
        }
        return current;
    }

    /** The streamer mode hides the user's own phone number and username. */
    public static boolean masksPrivacy() {
        return STREAMER_MODE.get() && STREAMER_MASK_PRIVACY.get();
    }

    /** The streamer mode hides what notifications say. */
    public static boolean masksNotifications() {
        return STREAMER_MODE.get() && STREAMER_MASK_NOTIFICATIONS.get();
    }

    public boolean toggle() {
        boolean updated = !get();
        set(updated);
        return updated;
    }

    public void set(boolean updated) {
        value = updated;
        preferences().edit().putBoolean(key, updated).apply();
    }

    static String getText(String key) {
        return preferences().getString(key, "");
    }

    static void setText(String key, String text) {
        preferences().edit().putString(key, text).apply();
    }
}
