package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.formatString;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.LaunchActivity;

/** Shows a short notice when a contact comes online while the app is open. */
public final class SolarRadar {

    private SolarRadar() {
    }

    /** Called on the main thread before the new status replaces the user's current one. */
    public static void onStatus(int account, TLRPC.User user, TLRPC.UserStatus status) {
        if (!SolarConfig.ONLINE_ALERTS.get() || account != UserConfig.selectedAccount || ApplicationLoader.mainInterfacePaused) {
            return;
        }
        if (user == null || user.status == null || !(status instanceof TLRPC.TL_userStatusOnline)
                || user.status.expires > ConnectionsManager.getInstance(account).getCurrentTime()
                || user.id == UserConfig.getInstance(account).getClientUserId()
                || !ContactsController.getInstance(account).isContact(user.id)) {
            return;
        }
        BaseFragment fragment = LaunchActivity.getLastFragment();
        if (BulletinFactory.canShowBulletin(fragment)) {
            BulletinFactory.of(fragment).createSimpleBulletin(R.raw.contact_check, formatString(R.string.SolarContactOnline, UserObject.getUserName(user))).show();
        }
    }
}
