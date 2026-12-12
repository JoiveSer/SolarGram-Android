package com.joiveser.solargram;

import com.radolyn.ayugram.messages.AyuMessagesController;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

/** Keeps the folder with the media of deleted messages below the chosen size by removing the oldest files. */
public final class SolarAttachments {

    static final int[] LIMITS_MB = {512, 1024, 2048, 5120, 10240};

    private static final String KEY = "attachmentsMaxSizeMb";
    private static final int DEFAULT_LIMIT_MB = 2048;

    /** Files saved since the start: a moved file keeps its old date, so they are not judged by it. */
    private static final Set<String> savedNow = Collections.synchronizedSet(new HashSet<>());

    private static final Runnable prune = SolarAttachments::prune;

    private SolarAttachments() {
    }

    static int limitMb() {
        try {
            return Math.max(LIMITS_MB[0], Integer.parseInt(SolarConfig.getText(KEY)));
        } catch (NumberFormatException e) {
            return DEFAULT_LIMIT_MB;
        }
    }

    static void setLimitMb(int value) {
        SolarConfig.setText(KEY, Integer.toString(value));
        schedule();
    }

    static String describe(int limitMb) {
        return limitMb < 1024 ? limitMb + " MB" : limitMb / 1024 + " GB";
    }

    public static void onSaved(File file) {
        savedNow.add(file.getName());
        schedule();
    }

    private static void schedule() {
        Utilities.globalQueue.cancelRunnable(prune);
        Utilities.globalQueue.postRunnable(prune, 5000);
    }

    private static void prune() {
        try {
            File[] files = AyuMessagesController.attachmentsPath.listFiles(file -> file.isFile() && !file.getName().startsWith("."));
            if (files == null) {
                return;
            }
            long size = 0;
            for (File file : files) {
                size += file.length();
            }
            long limit = limitMb() * 1024L * 1024L;
            if (size <= limit) {
                return;
            }
            Arrays.sort(files, Comparator.comparingLong(File::lastModified));
            for (File file : files) {
                if (size <= limit) {
                    break;
                }
                if (savedNow.contains(file.getName())) {
                    continue;
                }
                // A file left by an earlier installation can't be deleted: newer files must not pay for it.
                size -= file.length();
                file.delete();
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }
}
