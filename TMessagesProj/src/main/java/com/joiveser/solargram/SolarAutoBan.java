package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.formatString;

import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_update;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Bans users from the black list as soon as they write in, join or ask to join a channel or group the user moderates. */
public final class SolarAutoBan {

    private static final long REPEAT_INTERVAL = 60_000L;
    private static final Map<String, Long> RECENT = new HashMap<>();

    private SolarAutoBan() {
    }

    private static boolean isActive(int account) {
        return SolarConfig.AUTO_BAN.get() && !SolarPeers.AUTO_BAN.isEmpty(account);
    }

    public static void observeMessages(int account, long dialogId, ArrayList<MessageObject> messages) {
        if (dialogId >= 0 || !isActive(account)) {
            return;
        }
        for (MessageObject message : messages) {
            if (message == null || message.messageOwner == null) {
                continue;
            }
            if (message.messageOwner.from_id instanceof TLRPC.TL_peerUser) {
                ban(account, -dialogId, message.messageOwner.from_id.user_id, false);
            }
            if (message.messageOwner.action instanceof TLRPC.TL_messageActionChatAddUser action) {
                for (long userId : action.users) {
                    ban(account, -dialogId, userId, false);
                }
            }
        }
    }

    public static void observeJoinRequests(int account, TL_update.TL_updatePendingJoinRequests update) {
        if (!(update.peer instanceof TLRPC.TL_peerChannel) || !isActive(account)) {
            return;
        }
        for (long userId : new ArrayList<>(update.recent_requesters)) {
            ban(account, update.peer.channel_id, userId, true);
        }
    }

    private static void ban(int account, long chatId, long userId, boolean isJoinRequest) {
        if (userId == UserConfig.getInstance(account).getClientUserId() || !SolarPeers.AUTO_BAN.contains(account, userId)) {
            return;
        }
        MessagesController controller = MessagesController.getInstance(account);
        TLRPC.Chat chat = controller.getChat(chatId);
        TLRPC.User user = controller.getUser(userId);
        if (user == null || chat == null || !ChatObject.isChannel(chat) || !ChatObject.canBlockUsers(chat)) {
            return;
        }
        long now = System.currentTimeMillis();
        RECENT.values().removeIf(time -> now - time > REPEAT_INTERVAL);
        if (RECENT.putIfAbsent(account + ":" + chatId + ":" + userId + ":" + isJoinRequest, now) != null) {
            return;
        }
        if (isJoinRequest) {
            TLRPC.TL_messages_hideChatJoinRequest decline = new TLRPC.TL_messages_hideChatJoinRequest();
            decline.approved = false;
            decline.peer = controller.getInputPeer(-chatId);
            decline.user_id = controller.getInputUser(user);
            ConnectionsManager.getInstance(account).sendRequest(decline, (response, error) -> {
                if (response instanceof TLRPC.Updates updates) {
                    controller.processUpdates(updates, false);
                }
            });
        }
        TLRPC.TL_channels_editBanned request = new TLRPC.TL_channels_editBanned();
        request.channel = controller.getInputChannel(chatId);
        request.participant = controller.getInputPeer(user);
        request.banned_rights = new TLRPC.TL_chatBannedRights();
        request.banned_rights.view_messages = true;
        request.banned_rights.until_date = Integer.MAX_VALUE;
        ConnectionsManager.getInstance(account).sendRequest(request, (response, error) -> {
            if (response instanceof TLRPC.Updates updates) {
                controller.processUpdates(updates, false);
                SolarRadar.logEvent(chat.title, formatString(R.string.SolarAutoBanned, UserObject.getUserName(user)));
            }
        });
    }
}
