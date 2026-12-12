package com.joiveser.solargram;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;

import java.nio.charset.StandardCharsets;

/** Chats hidden from the chat list and the decoy mode that the duress PIN opens. */
public final class SolarHiddenChats {

    private static final String PIN_KEY = "duressPinHash";
    private static final String DECOY_KEY = "decoyModeActive";
    private static final String SECTION_PIN_KEY = "anonymousPasscodeHash";

    private static volatile Boolean decoy;

    private SolarHiddenChats() {
    }

    /** Without an app passcode there is nothing to leave the decoy mode with, so it is off then. */
    public static boolean isDecoy() {
        Boolean value = decoy;
        if (value == null) {
            value = !SolarConfig.getText(DECOY_KEY).isEmpty();
            decoy = value;
        }
        return value && !SharedConfig.passcodeHash.isEmpty();
    }

    public static boolean hides(int account, long dialogId) {
        return isDecoy() || !SolarConfig.REVEAL_HIDDEN_CHATS.get() && SolarPeers.HIDDEN_CHATS.contains(account, dialogId);
    }

    public static void setDecoy(boolean active) {
        if (active == !SolarConfig.getText(DECOY_KEY).isEmpty()) {
            return;
        }
        decoy = active;
        SolarConfig.setText(DECOY_KEY, active ? "1" : "");
        refresh();
    }

    public static void refresh() {
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (UserConfig.getInstance(account).isClientActivated()) {
                MessagesController.getInstance(account).sortDialogs(null);
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload, true);
            }
        }
    }

    public static boolean hasDuressPin() {
        return !SolarConfig.getText(PIN_KEY).isEmpty();
    }

    /** An empty PIN removes the duress PIN. */
    public static void setDuressPin(String pin) {
        SolarConfig.setText(PIN_KEY, pin.isEmpty() ? "" : hash(pin));
    }

    public static boolean isDuressPin(String code) {
        return hasDuressPin() && hash(code).equals(SolarConfig.getText(PIN_KEY));
    }

    public static boolean hasSectionPin() {
        return !SolarConfig.getText(SECTION_PIN_KEY).isEmpty();
    }

    /** An empty PIN removes the lock of the SolarGram settings. */
    public static void setSectionPin(String pin) {
        SolarConfig.setText(SECTION_PIN_KEY, pin.isEmpty() ? "" : hash(pin));
    }

    public static boolean isSectionPin(String pin) {
        return hash(pin).equals(SolarConfig.getText(SECTION_PIN_KEY));
    }

    private static String hash(String pin) {
        return Utilities.bytesToHex(Utilities.computeSHA256(("solar-duress-salt:" + pin).getBytes(StandardCharsets.UTF_8)));
    }
}
