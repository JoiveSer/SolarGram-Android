package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.tl.TL_stories;
import org.telegram.ui.ActionBar.AlertDialog;

import java.util.ArrayList;

import tw.nekomimi.nekogram.NekoConfig;

/** Warns that the owner will see the view before a story is opened. */
public final class SolarStories {

    private static boolean confirmed;

    private SolarStories() {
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
