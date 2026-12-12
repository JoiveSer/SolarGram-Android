package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.LaunchActivity;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** The activity log (contacts coming online and leaving, bans, stopped login codes) and the "contact is online" notice. */
public final class SolarRadar {

    private static final int MAX_EVENTS = 400;
    private static final char SEPARATOR = '\t';

    private static List<String> events;

    private SolarRadar() {
    }

    private static File file() {
        return new File(ApplicationLoader.getFilesDirFixed(), "solar_radar.txt");
    }

    private static List<String> load() {
        if (events == null) {
            events = new ArrayList<>();
            try {
                if (file().exists()) {
                    events.addAll(Files.readAllLines(file().toPath(), StandardCharsets.UTF_8));
                }
            } catch (IOException e) {
                FileLog.e(e);
            }
        }
        return events;
    }

    private static void save() {
        try {
            Files.write(file().toPath(), events, StandardCharsets.UTF_8);
        } catch (IOException e) {
            FileLog.e(e);
        }
    }

    private static String singleLine(String text) {
        return text == null ? "" : text.replace(SEPARATOR, ' ').replace('\n', ' ').replace('\r', ' ');
    }

    public static void logEvent(String title, String details) {
        logEvent(title, details, 0);
    }

    private static synchronized void logEvent(String title, String details, long userId) {
        if (!SolarConfig.ACTIVITY_RADAR.get()) {
            return;
        }
        List<String> list = load();
        list.add(0, System.currentTimeMillis() + "" + SEPARATOR + singleLine(title) + SEPARATOR + singleLine(details) + SEPARATOR + userId);
        while (list.size() > MAX_EVENTS) {
            list.remove(list.size() - 1);
        }
        save();
    }

    /** The log as text, newest first; zero means everybody. Empty in the decoy mode. */
    public static synchronized String describe(long userId) {
        if (SolarHiddenChats.isDecoy()) {
            return "";
        }
        DateFormat format = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
        StringBuilder result = new StringBuilder();
        for (String line : load()) {
            String[] parts = line.split(String.valueOf(SEPARATOR));
            if (parts.length < 3 || userId != 0 && (parts.length < 4 || !parts[3].equals(Long.toString(userId)))) {
                continue;
            }
            try {
                result.append(format.format(new Date(Long.parseLong(parts[0])))).append("  ").append(parts[1]).append(" — ").append(parts[2]).append('\n');
            } catch (NumberFormatException e) {
                FileLog.e(e);
            }
        }
        return result.toString().trim();
    }

    public static synchronized void clear() {
        load().clear();
        save();
    }

    /** Called on the main thread before the new status replaces the user's current one. */
    public static void onStatus(int account, TLRPC.User user, TLRPC.UserStatus status) {
        boolean log = SolarConfig.ACTIVITY_RADAR.get();
        boolean alert = SolarConfig.ONLINE_ALERTS.get();
        if (user == null || user.status == null || user.id == UserConfig.getInstance(account).getClientUserId()) {
            return;
        }
        boolean watched = SolarPeers.WATCH_ONLINE.contains(account, user.id);
        if (!watched && (!log && !alert || !ContactsController.getInstance(account).isContact(user.id))) {
            return;
        }
        boolean wasOnline = user.status.expires > ConnectionsManager.getInstance(account).getCurrentTime();
        boolean isOnline = status instanceof TLRPC.TL_userStatusOnline;
        if (wasOnline == isOnline) {
            return;
        }
        String name = UserObject.getUserName(user);
        logEvent(name, getString(isOnline ? R.string.SolarRadarOnline : R.string.SolarRadarOffline), user.id);
        if (!alert && !watched || !isOnline || account != UserConfig.selectedAccount || ApplicationLoader.mainInterfacePaused
                || SolarHiddenChats.hides(account, user.id)) {
            return;
        }
        BaseFragment fragment = LaunchActivity.getLastFragment();
        if (BulletinFactory.canShowBulletin(fragment)) {
            BulletinFactory.of(fragment).createSimpleBulletin(R.raw.contact_check, formatString(R.string.SolarContactOnline, name)).show();
        }
    }
}
