package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.getString;

import com.radolyn.ayugram.utils.AyuState;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;

import java.util.ArrayList;

/** Deletes the user's own messages in one chat: the last hundred, a day or a week. */
public final class SolarBulkDelete {

    private static final int DAY = 24 * 60 * 60;
    private static final int PAGE = 100;

    private final BaseFragment fragment;
    private final int account;
    private final long dialogId;
    private final String title;
    private final int minDate;
    private final int maxCount;
    private final ArrayList<Integer> found = new ArrayList<>();

    private SolarBulkDelete(BaseFragment fragment, int account, long dialogId, String title, int minDate, int maxCount) {
        this.fragment = fragment;
        this.account = account;
        this.dialogId = dialogId;
        this.title = title;
        this.minDate = minDate;
        this.maxCount = maxCount;
    }

    public static void choosePeriod(BaseFragment fragment, int account, long dialogId) {
        String[] titles = {getString(R.string.SolarBulkDelete100), getString(R.string.SolarBulkDeleteDay), getString(R.string.SolarBulkDeleteWeek), getString(R.string.SolarBulkDeleteMonth)};
        int now = ConnectionsManager.getInstance(account).getCurrentTime();
        int[] minDates = {0, now - DAY, now - 7 * DAY, now - 30 * DAY};
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                .setTitle(getString(R.string.SolarBulkDelete))
                .setItems(titles, (dialog, which) -> new SolarBulkDelete(fragment, account, dialogId, titles[which], minDates[which], which == 0 ? PAGE : Integer.MAX_VALUE).search(0))
                .setNegativeButton(getString(R.string.Cancel), null)
                .create());
    }

    private void search(int offsetId) {
        TLRPC.TL_messages_search request = new TLRPC.TL_messages_search();
        request.peer = MessagesController.getInstance(account).getInputPeer(dialogId);
        request.q = "";
        request.filter = new TLRPC.TL_inputMessagesFilterEmpty();
        request.min_date = minDate;
        request.offset_id = offsetId;
        request.limit = PAGE;
        if (DialogObject.isChatDialog(dialogId)) {
            request.from_id = new TLRPC.TL_inputPeerSelf();
            request.flags |= 1;
        }
        ConnectionsManager.getInstance(account).sendRequest(request, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (!(response instanceof TLRPC.messages_Messages result)) {
                if (error != null && BulletinFactory.canShowBulletin(fragment)) {
                    BulletinFactory.of(fragment).createSimpleBulletin(R.raw.error, error.text).show();
                }
                return;
            }
            int oldestId = Integer.MAX_VALUE;
            for (TLRPC.Message message : result.messages) {
                oldestId = Math.min(oldestId, message.id);
                // The server's answer is checked again: only own messages of this chat and period are taken.
                if (message.out && !message.post && message.date >= minDate && DialogObject.getPeerDialogId(message.peer_id) == dialogId && found.size() < maxCount) {
                    found.add(message.id);
                }
            }
            if (result.messages.isEmpty() || found.size() >= maxCount) {
                confirm();
            } else {
                search(oldestId);
            }
        }));
    }

    private void confirm() {
        if (fragment.getParentActivity() == null) {
            return;
        }
        if (found.isEmpty()) {
            if (BulletinFactory.canShowBulletin(fragment)) {
                BulletinFactory.of(fragment).createSimpleBulletin(R.raw.error, getString(R.string.NoMessages)).show();
            }
            return;
        }
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                .setTitle(title)
                .setMessage(MessagesController.getInstance(account).getPeerName(dialogId) + "\n" + LocaleController.formatPluralString("messages", found.size()))
                .setPositiveButton(getString(R.string.Delete), (dialog, which) -> delete())
                .setNegativeButton(getString(R.string.Cancel), null)
                .create());
    }

    private void delete() {
        for (int start = 0; start < found.size(); start += PAGE) {
            ArrayList<Integer> ids = new ArrayList<>(found.subList(start, Math.min(found.size(), start + PAGE)));
            for (int id : ids) {
                AyuState.permitDeleteMessage(dialogId, id);
            }
            MessagesController.getInstance(account).deleteMessages(ids, null, null, dialogId, 0, true, 0);
        }
    }
}
