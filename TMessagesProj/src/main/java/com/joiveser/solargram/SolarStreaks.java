package com.joiveser.solargram;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;

/** Chat streaks: days in a row on which both sides wrote. The same rules as SolarStreakStore on iOS. */
public final class SolarStreaks {

    private static final int MIN_DAYS = 2;
    private static final ConcurrentHashMap<String, Streak> CACHE = new ConcurrentHashMap<>();

    private record Streak(int current, int best, int outDay, int inDay, int streakDay) {
        static Streak parse(String value) {
            try {
                String[] parts = value.split(",");
                return new Streak(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), Integer.parseInt(parts[4]));
            } catch (RuntimeException e) {
                return new Streak(0, 0, 0, 0, 0);
            }
        }

        String serialize() {
            return current + "," + best + "," + outDay + "," + inDay + "," + streakDay;
        }
    }

    private SolarStreaks() {
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("solargram_streaks", Context.MODE_PRIVATE);
    }

    private static Streak load(String key) {
        return CACHE.computeIfAbsent(key, k -> Streak.parse(preferences().getString(k, "")));
    }

    private static String key(int account, long dialogId) {
        return UserConfig.getInstance(account).getClientUserId() + "_" + dialogId;
    }

    private static int today() {
        return (int) LocalDate.now().toEpochDay();
    }

    private static boolean isEligible(int account, long dialogId) {
        if (dialogId == UserConfig.getInstance(account).getClientUserId() || DialogObject.isEncryptedDialog(dialogId)) {
            return false;
        }
        MessagesController controller = MessagesController.getInstance(account);
        if (dialogId > 0) {
            TLRPC.User user = controller.getUser(dialogId);
            return user != null && !user.bot && !UserObject.isService(dialogId) && !UserObject.isDeleted(user);
        }
        TLRPC.Chat chat = controller.getChat(-dialogId);
        return chat != null && !ChatObject.isChannelAndNotMegaGroup(chat);
    }

    public static void observe(int account, long dialogId, ArrayList<MessageObject> messages) {
        if (!SolarConfig.STREAKS.get() || !isEligible(account, dialogId)) {
            return;
        }
        String key = key(account, dialogId);
        Streak streak = load(key);
        Streak updated = streak;
        int today = today();
        for (MessageObject message : messages) {
            if (message == null || message.messageOwner == null || message.messageOwner.action != null && !(message.messageOwner.action instanceof TLRPC.TL_messageActionEmpty)) {
                continue;
            }
            int day = (int) Instant.ofEpochSecond(message.messageOwner.date).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay();
            if (Math.abs(day - today) > 1) {
                continue;
            }
            int outDay = message.isOutOwner() ? Math.max(updated.outDay(), day) : updated.outDay();
            int inDay = message.isOutOwner() ? updated.inDay() : Math.max(updated.inDay(), day);
            int current = updated.current();
            int streakDay = updated.streakDay();
            if (outDay == day && inDay == day && streakDay < day) {
                current = streakDay == day - 1 ? current + 1 : 1;
                streakDay = day;
            }
            updated = new Streak(current, Math.max(updated.best(), current), outDay, inDay, streakDay);
        }
        if (!updated.equals(streak)) {
            CACHE.put(key, updated);
            preferences().edit().putString(key, updated.serialize()).apply();
        }
    }

    /** Adds "🔥5" to a chat's name in the chat list. */
    public static CharSequence decorate(int account, long dialogId, CharSequence name) {
        if (name == null || dialogId == 0 || !SolarConfig.STREAKS.get()) {
            return name;
        }
        Streak streak = load(key(account, dialogId));
        if (streak.current() < MIN_DAYS || streak.streakDay() < today() - 1) {
            return name;
        }
        return TextUtils.concat(name, " 🔥" + streak.current());
    }
}
