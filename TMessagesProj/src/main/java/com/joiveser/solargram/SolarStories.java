package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_stories;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Stories.recorder.StoryPrivacyBottomSheet;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

import tw.nekomimi.nekogram.NekoConfig;

/** A warning before a story is opened, and who sees whose stories. */
public final class SolarStories {

    private static boolean confirmed;

    private SolarStories() {
    }

    /** The stories above the chat list without those of the chats that were hidden from it. */
    public static ArrayList<TL_stories.PeerStories> visible(int account, ArrayList<TL_stories.PeerStories> stories) {
        if (SolarPeers.HIDE_THEIR_STORIES.isEmpty(account)) {
            return stories;
        }
        ArrayList<TL_stories.PeerStories> result = new ArrayList<>();
        for (TL_stories.PeerStories peerStories : stories) {
            if (!SolarPeers.HIDE_THEIR_STORIES.contains(account, DialogObject.getPeerDialogId(peerStories.peer))) {
                result.add(peerStories);
            }
        }
        return result;
    }

    /** The audience of the user's own story without the chosen people. An audience that was picked by hand stays as it is. */
    public static ArrayList<TLRPC.InputPrivacyRule> privacyRules(int account, long dialogId, ArrayList<TLRPC.InputPrivacyRule> rules) {
        if (dialogId != UserConfig.getInstance(account).getClientUserId() || SolarPeers.HIDE_MY_STORIES.isEmpty(account)) {
            return rules;
        }
        boolean canNarrow = false;
        TLRPC.TL_inputPrivacyValueDisallowUsers disallow = new TLRPC.TL_inputPrivacyValueDisallowUsers();
        ArrayList<TLRPC.InputPrivacyRule> result = new ArrayList<>();
        Set<Long> known = new HashSet<>();
        for (TLRPC.InputPrivacyRule rule : rules) {
            if (rule instanceof TLRPC.TL_inputPrivacyValueDisallowUsers current) {
                for (TLRPC.InputUser user : current.users) {
                    disallow.users.add(user);
                    known.add(user.user_id);
                }
                continue;
            }
            if (rule instanceof TLRPC.TL_inputPrivacyValueAllowAll || rule instanceof TLRPC.TL_inputPrivacyValueAllowContacts || rule instanceof TLRPC.TL_inputPrivacyValueAllowCloseFriends) {
                canNarrow = true;
            }
            result.add(rule);
        }
        boolean added = false;
        for (long userId : SolarPeers.HIDE_MY_STORIES.list(account)) {
            TLRPC.InputUser user = MessagesController.getInstance(account).getInputUser(userId);
            if (!known.contains(userId) && !(user instanceof TLRPC.TL_inputUserEmpty)) {
                disallow.users.add(user);
                added = true;
            }
        }
        if (!canNarrow || !added) {
            return rules;
        }
        result.add(disallow);
        return result;
    }

    /** Hides the stories that are already published from the chosen people too. */
    static void updatePublished(int account) {
        long selfId = UserConfig.getInstance(account).getClientUserId();
        TL_stories.PeerStories published = MessagesController.getInstance(account).getStoriesController().getStories(selfId);
        if (published == null) {
            return;
        }
        for (TL_stories.StoryItem story : new ArrayList<>(published.stories)) {
            if (story.privacy == null || story.privacy.isEmpty()) {
                continue;
            }
            ArrayList<TLRPC.InputPrivacyRule> rules = StoryPrivacyBottomSheet.StoryPrivacy.toInput(account, story.privacy);
            ArrayList<TLRPC.InputPrivacyRule> updated = privacyRules(account, selfId, rules);
            if (updated == rules) {
                continue;
            }
            TL_stories.TL_stories_editStory request = new TL_stories.TL_stories_editStory();
            request.peer = new TLRPC.TL_inputPeerSelf();
            request.id = story.id;
            request.flags = 4;
            request.privacy_rules.addAll(updated);
            ConnectionsManager.getInstance(account).sendRequest(request, (response, error) -> {
                if (response instanceof TLRPC.Updates updates) {
                    MessagesController.getInstance(account).processUpdates(updates, false);
                }
            });
        }
    }

    /** Returns true when the story must wait for the answer; {@code open} is called again after it. */
    public static boolean askBeforeOpening(int account, Context context, TL_stories.StoryItem story, ArrayList<Long> peerIds, int position, TL_stories.PeerStories stories, Runnable open) {
        if (confirmed || !SolarConfig.STORY_PROMPT.get() || !NekoConfig.sendReadStoriesPackets.Bool()) {
            return false;
        }
        long ownerId = 0;
        if (stories != null) {
            ownerId = DialogObject.getPeerDialogId(stories.peer);
        } else if (peerIds != null && position >= 0 && position < peerIds.size()) {
            ownerId = peerIds.get(position);
        } else if (story != null) {
            ownerId = story.dialogId;
        }
        if (ownerId == 0 || ownerId == UserConfig.getInstance(account).getClientUserId()) {
            return false;
        }
        new AlertDialog.Builder(context)
                .setTitle(getString(R.string.SolarStoryTitle))
                .setMessage(getString(R.string.SolarStoryText))
                .setPositiveButton(getString(R.string.SolarStoryHide), (dialog, which) -> {
                    NekoConfig.sendReadStoriesPackets.setConfigBool(false);
                    open.run();
                })
                .setNeutralButton(getString(R.string.SolarStoryOpen), (dialog, which) -> {
                    confirmed = true;
                    try {
                        open.run();
                    } finally {
                        confirmed = false;
                    }
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .show();
        return true;
    }
}
