package com.joiveser.solargram;

import com.radolyn.ayugram.messages.AyuMessagesController;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;

import tw.nekomimi.nekogram.BackButtonMenuRecent;

/**
 * The second thing the duress PIN can do: erase what SolarGram has collected on this device and close the app.
 * Nothing is sent to the server, and the accounts stay signed in.
 */
public final class SolarEraser {

    private static boolean erasing;

    private SolarEraser() {
    }

    /** Call on the main thread, and only for a code that is not the real passcode. */
    public static void eraseAndExit() {
        if (erasing) {
            return;
        }
        erasing = true;
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            BackButtonMenuRecent.clearRecentDialogs(account);
        }
        Utilities.globalQueue.postRunnable(() -> {
            try {
                SolarRadar.clear();
            } catch (Exception e) {
                FileLog.e(e);
            }
            try {
                // Deleted and edited messages, when people were last seen, and the saved media.
                AyuMessagesController.getInstance().clean();
            } catch (Exception e) {
                FileLog.e(e);
            }
            // Time for the settings that are written in the background.
            AndroidUtilities.runOnUIThread(SolarEraser::exit, 300);
        });
    }

    private static void exit() {
        if (org.telegram.ui.LaunchActivity.instance != null) {
            org.telegram.ui.LaunchActivity.instance.finishAndRemoveTask();
        }
        AndroidUtilities.runOnUIThread(() -> System.exit(0), 200);
    }
}
