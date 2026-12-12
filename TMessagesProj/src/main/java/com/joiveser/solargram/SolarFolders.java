package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.AccountInstance;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.util.List;

/**
 * Folders that exist only in this app, the same six as on Windows. They are kept in memory after the user's own folders,
 * are never written to the database and never reach the server.
 */
public final class SolarFolders {

    /** Telegram's own folder ids fit into one byte. */
    private static final int FIRST_ID = 10_000;

    private SolarFolders() {
    }

    private static final class LocalFolder extends MessagesController.DialogFilter {
        private final boolean onlyManaged;

        LocalFolder(int index, int name, int flags, boolean onlyManaged) {
            this.id = FIRST_ID + index;
            this.order = FIRST_ID + index;
            this.name = getString(name);
            this.flags = flags | MessagesController.DIALOG_FILTER_FLAG_EXCLUDE_ARCHIVED;
            this.color = -1;
            this.onlyManaged = onlyManaged;
        }

        @Override
        public boolean includesDialog(AccountInstance account, long dialogId, TLRPC.Dialog dialog) {
            if (onlyManaged) {
                TLRPC.Chat chat = dialogId < 0 ? account.getMessagesController().getChat(-dialogId) : null;
                if (chat == null || !chat.creator && chat.admin_rights == null) {
                    return false;
                }
            }
            return super.includesDialog(account, dialogId, dialog);
        }
    }

    public static boolean isLocal(int id) {
        return id >= FIRST_ID;
    }

    public static boolean isLocal(MessagesController.DialogFilter filter) {
        return filter != null && isLocal(filter.id);
    }

    /** The user's own folders without the local ones; Telegram's limit applies only to them. */
    public static int countOwn(List<MessagesController.DialogFilter> filters) {
        int count = 0;
        for (MessagesController.DialogFilter filter : filters) {
            if (!isLocal(filter)) {
                count++;
            }
        }
        return count;
    }

    /** Puts the local folders after the user's own. Called on the main thread when the folders are loaded. */
    public static void append(List<MessagesController.DialogFilter> filters) {
        filters.removeIf(SolarFolders::isLocal);
        if (!SolarConfig.LOCAL_FOLDERS.get() || filters.isEmpty()) {
            return;
        }
        int all = MessagesController.DIALOG_FILTER_FLAG_ALL_CHATS;
        int groups = MessagesController.DIALOG_FILTER_FLAG_GROUPS;
        int channels = MessagesController.DIALOG_FILTER_FLAG_CHANNELS;
        int unread = MessagesController.DIALOG_FILTER_FLAG_EXCLUDE_READ;
        filters.add(new LocalFolder(0, R.string.SolarLocalFolderUnread, all | unread, false));
        filters.add(new LocalFolder(1, R.string.SolarLocalFolderUnmuted, all | unread | MessagesController.DIALOG_FILTER_FLAG_EXCLUDE_MUTED, false));
        filters.add(new LocalFolder(2, R.string.SolarLocalFolderAdmin, groups | channels, true));
        filters.add(new LocalFolder(3, R.string.SolarLocalFolderGroups, groups, false));
        filters.add(new LocalFolder(4, R.string.SolarLocalFolderChannels, channels, false));
        filters.add(new LocalFolder(5, R.string.SolarLocalFolderBots, MessagesController.DIALOG_FILTER_FLAG_BOTS, false));
    }

    static void refresh() {
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (!UserConfig.getInstance(account).isClientActivated()) {
                continue;
            }
            MessagesController controller = MessagesController.getInstance(account);
            append(controller.dialogFilters);
            controller.dialogFiltersById.clear();
            for (MessagesController.DialogFilter filter : controller.dialogFilters) {
                controller.dialogFiltersById.put(filter.id, filter);
            }
            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogFiltersUpdated);
        }
    }

    /** The last gate before the network: a change of a local folder is answered here, and an order is sent without them. */
    public static boolean intercept(TLObject request, RequestDelegate onComplete) {
        if (request instanceof TLRPC.TL_messages_updateDialogFiltersOrder order) {
            order.order.removeIf(SolarFolders::isLocal);
            return false;
        }
        if (request instanceof TLRPC.TL_messages_updateDialogFilter update && isLocal(update.id)) {
            if (onComplete != null) {
                onComplete.run(new TLRPC.TL_boolTrue(), null);
            }
            return true;
        }
        return false;
    }
}
