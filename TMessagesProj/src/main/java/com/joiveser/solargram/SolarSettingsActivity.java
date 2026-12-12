package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.FlagSecureReason;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.BulletinFactory;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.settings.BaseNekoSettingsActivity;
import tw.nekomimi.nekogram.settings.GhostModeActivity;
import tw.nekomimi.nekogram.ui.cells.HeaderCell;

/** Functions SolarGram has on every platform on top of the NagramX ones. */
public class SolarSettingsActivity extends BaseNekoSettingsActivity {

    private record Row(int type, int text, SolarConfig config) {
        static Row header(int text) {
            return new Row(TYPE_HEADER, text, null);
        }

        static Row check(int text, SolarConfig config) {
            return new Row(TYPE_CHECK, text, config);
        }

        static Row info(int text) {
            return new Row(TYPE_INFO_PRIVACY, text, null);
        }
    }

    private static final Row GHOST = new Row(TYPE_TEXT, R.string.SolarGhostMode, null);

    private static final Row MAX_ANONYMITY = new Row(TYPE_TEXT, R.string.SolarMaxAnonymity, null);

    private static final Row REPLACEMENTS = new Row(TYPE_TEXT, R.string.SolarCustomReplacements, null);

    private static final Row RADAR_LOG = new Row(TYPE_TEXT, R.string.SolarRadarLog, null);

    private static final Row DURESS_PIN = new Row(TYPE_TEXT, R.string.SolarDuressPin, null);

    private static final Row DURESS_ACTION = new Row(TYPE_TEXT, R.string.SolarDuressAction, null);

    private static final Row DURESS_INFO = Row.info(R.string.SolarDuressPinInfo);

    private static final Row SECTION_PIN = new Row(TYPE_TEXT, R.string.SolarSectionPin, null);

    private static final Row STREAK_MIN_DAYS = new Row(TYPE_TEXT, R.string.SolarStreakMinDays, null);

    private static final Row AVATAR_CORNERS = new Row(TYPE_TEXT, R.string.SolarAvatarCorners, null);

    private static final Row FONT = new Row(TYPE_TEXT, R.string.SolarMainFont, null);

    private static final Row ATTACHMENTS_LIMIT = new Row(TYPE_TEXT, R.string.SolarAttachmentsMaxSize, null);

    private static final Row[] ROWS = {
            GHOST,
            MAX_ANONYMITY,
            SECTION_PIN,
            Row.info(R.string.SolarSectionPinAbout),
            Row.check(R.string.SolarUseScheduledMessages, SolarConfig.SCHEDULED_SENDING),
            Row.info(R.string.SolarUseScheduledMessagesDescription),
            Row.check(R.string.SolarOnlineBlink, SolarConfig.ONLINE_BLINK),
            Row.info(R.string.SolarOnlineBlinkAbout),
            Row.header(R.string.SolarPrivacyHeader),
            Row.check(R.string.SolarAlwaysOnline, SolarConfig.ALWAYS_ONLINE),
            Row.check(R.string.SolarRelayCalls, SolarConfig.RELAY_CALLS),
            Row.check(R.string.SolarRejectSecretChats, SolarConfig.REJECT_SECRET_CHATS),
            Row.check(R.string.SolarNoForwards, SolarConfig.NO_FORWARDS),
            Row.check(R.string.SolarRandomDownloadNames, SolarConfig.RANDOM_FILE_NAMES),
            Row.check(R.string.SolarStoryPrompt, SolarConfig.STORY_PROMPT),
            Row.check(R.string.SolarStreamerMode, SolarConfig.STREAMER_MODE),
            Row.check(R.string.SolarStreamerMaskPrivacy, SolarConfig.STREAMER_MASK_PRIVACY),
            Row.check(R.string.SolarStreamerMaskNotifications, SolarConfig.STREAMER_MASK_NOTIFICATIONS),
            Row.info(R.string.SolarStreamerInfo),
            Row.check(R.string.SolarBlockExternalLookups, SolarConfig.BLOCK_LOOKUPS),
            Row.info(R.string.SolarBlockExternalLookupsAbout),
            Row.header(R.string.SolarSecurityHeader),
            Row.check(R.string.SolarPhishingGuard, SolarConfig.PHISHING_GUARD),
            Row.check(R.string.SolarAutoBan, SolarConfig.AUTO_BAN),
            Row.check(R.string.SolarLoginCodeGuard, SolarConfig.LOGIN_CODE_GUARD),
            Row.info(R.string.SolarLoginCodeInfo),
            Row.header(R.string.SolarHiddenChatsHeader),
            Row.check(R.string.SolarRevealHidden, SolarConfig.REVEAL_HIDDEN_CHATS),
            DURESS_PIN,
            DURESS_ACTION,
            DURESS_INFO,
            Row.header(R.string.SolarTextHeader),
            Row.check(R.string.SolarStripTracking, SolarConfig.STRIP_TRACKING),
            Row.check(R.string.SolarAntiCaps, SolarConfig.ANTI_CAPS),
            Row.check(R.string.SolarHideDisclaimers, SolarConfig.HIDE_DISCLAIMERS),
            Row.check(R.string.SolarTextReplacements, SolarConfig.TEXT_REPLACEMENTS),
            REPLACEMENTS,
            Row.info(0),
            Row.header(R.string.SolarInterfaceHeader),
            Row.check(R.string.SolarStreaks, SolarConfig.STREAKS),
            Row.check(R.string.SolarStreakOnlyPrivate, SolarConfig.STREAKS_ONLY_PRIVATE),
            STREAK_MIN_DAYS,
            Row.check(R.string.SolarRadar, SolarConfig.ACTIVITY_RADAR),
            RADAR_LOG,
            Row.check(R.string.SolarOnlineAlerts, SolarConfig.ONLINE_ALERTS),
            AVATAR_CORNERS,
            FONT,
            Row.check(R.string.SolarRemoveMessageTail, SolarConfig.REMOVE_TAIL),
            Row.check(R.string.SolarShowOnlyAddedEmojisAndStickers, SolarConfig.ONLY_ADDED_STICKERS),
            Row.check(R.string.SolarSettingsShowMessageShot, SolarConfig.SHOW_MESSAGE_SHOT),
            Row.check(R.string.SolarCopyUsernameAsLink, SolarConfig.COPY_USERNAME_LINK),
            Row.check(R.string.SolarSimpleQuotesAndReplies, SolarConfig.SIMPLE_REPLIES),
            Row.check(R.string.SolarHideBirthdays, SolarConfig.HIDE_BIRTHDAYS),
            Row.check(R.string.SolarHideGifts, SolarConfig.HIDE_GIFTS),
            Row.check(R.string.SolarHideSimilarChannels, SolarConfig.HIDE_SIMILAR_CHANNELS),
            Row.info(0),
            Row.header(R.string.SolarMessageFieldElementsHeader),
            Row.check(R.string.SolarMessageFieldElementAttach, SolarConfig.SHOW_ATTACH_BUTTON),
            Row.check(R.string.SolarMessageFieldElementEmoji, SolarConfig.SHOW_EMOJI_BUTTON),
            Row.check(R.string.SolarMessageFieldElementVoice, SolarConfig.SHOW_MICROPHONE_BUTTON),
            Row.check(R.string.SolarMessageFieldElementAiEditor, SolarConfig.SHOW_AI_BUTTON),
            Row.info(0),
            Row.header(R.string.SolarConfirmationsTitle),
            Row.check(R.string.SolarStickerConfirmation, SolarConfig.CONFIRM_STICKERS),
            Row.check(R.string.SolarGIFConfirmation, SolarConfig.CONFIRM_GIFS),
            Row.info(0),
            Row.header(R.string.SolarHideReactions),
            Row.check(R.string.SolarHideReactionsInChannels, SolarConfig.HIDE_REACTIONS_CHANNELS),
            Row.check(R.string.SolarHideReactionsInGroups, SolarConfig.HIDE_REACTIONS_GROUPS),
            Row.check(R.string.SolarHideReactionsInPrivateChats, SolarConfig.HIDE_REACTIONS_PRIVATE),
            Row.info(0),
            Row.check(R.string.SolarLocalFolders, SolarConfig.LOCAL_FOLDERS),
            Row.info(R.string.SolarLocalFoldersAbout),
            ATTACHMENTS_LIMIT,
            Row.info(0),
    };

    @Override
    protected void updateRows() {
        super.updateRows();
        rowCount = ROWS.length;
    }

    @Override
    protected String getActionBarTitle() {
        return getString(R.string.SolarFunctions);
    }

    @Override
    protected void onItemClick(View view, int position, float x, float y) {
        Row row = ROWS[position];
        if (row == GHOST) {
            presentFragment(new GhostModeActivity());
            return;
        }
        if (row == MAX_ANONYMITY) {
            enableMaxAnonymity();
            return;
        }
        if (row == REPLACEMENTS) {
            SolarDialogs.editReplacements(this);
            return;
        }
        if (row == RADAR_LOG) {
            SolarDialogs.showRadarLog(this);
            return;
        }
        if (row == SECTION_PIN) {
            SolarDialogs.editSectionPin(this);
            return;
        }
        if (row == STREAK_MIN_DAYS) {
            SolarDialogs.editStreakMinDays(this);
            return;
        }
        if (row == AVATAR_CORNERS) {
            SolarDialogs.chooseAvatarCorners(this, () -> {
                listAdapter.notifyItemChanged(position);
                getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload, true);
            });
            return;
        }
        if (row == FONT) {
            SolarDialogs.chooseFont(this, () -> listAdapter.notifyItemChanged(position));
            return;
        }
        if (row == ATTACHMENTS_LIMIT) {
            SolarDialogs.chooseAttachmentsLimit(this, () -> listAdapter.notifyItemChanged(position));
            return;
        }
        if (row == DURESS_PIN) {
            SolarDialogs.editDuressPin(this);
            return;
        }
        if (row == DURESS_ACTION) {
            SolarDialogs.chooseDuressAction(this, () -> listAdapter.notifyItemRangeChanged(position, 2));
            return;
        }
        if (row.config() == null) {
            return;
        }
        ((TextCheckCell) view).setChecked(row.config().toggle());
        if (row.config() == SolarConfig.STREAMER_MODE && getParentActivity() != null) {
            FlagSecureReason.refresh(getParentActivity().getWindow());
        } else if (row.config() == SolarConfig.LOCAL_FOLDERS) {
            SolarFolders.refresh();
        } else if (row.config() == SolarConfig.REVEAL_HIDDEN_CHATS) {
            SolarHiddenChats.refresh();
        } else if (row.config() == SolarConfig.STREAKS || row.config() == SolarConfig.STREAKS_ONLY_PRIVATE) {
            getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload, true);
        }
    }

    /** The same set as on iOS. */
    private void enableMaxAnonymity() {
        NekoConfig.sendReadMessagePackets.setConfigBool(false);
        NekoConfig.sendReadStoriesPackets.setConfigBool(false);
        NekoConfig.sendOnlinePackets.setConfigBool(false);
        NekoConfig.sendUploadProgress.setConfigBool(false);
        NekoConfig.sendOfflinePacketAfterOnline.setConfigBool(false);
        NekoConfig.disableLinkPreviewByDefault.setConfigBool(true);
        NekoConfig.skipOpenLinkConfirm.setConfigBool(false);
        SolarConfig.ALWAYS_ONLINE.set(false);
        SolarConfig.RELAY_CALLS.set(true);
        listAdapter.notifyItemRangeChanged(0, rowCount);
        BulletinFactory.of(this).createSimpleBulletin(R.raw.contact_check, getString(R.string.SolarMaxAnonymityDone)).show();
    }

    @Override
    protected BaseListAdapter createAdapter(Context context) {
        return new ListAdapter(context);
    }

    private class ListAdapter extends BaseListAdapter {

        public ListAdapter(Context context) {
            super(context);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, boolean partial) {
            Row row = ROWS[position];
            boolean divider = position + 1 < ROWS.length && (ROWS[position + 1].type() == TYPE_CHECK || ROWS[position + 1].type() == TYPE_TEXT);
            if (holder.itemView instanceof TextCheckCell cell) {
                cell.setTextAndCheck(getString(row.text()), row.config().get(), divider);
            } else if (holder.itemView instanceof HeaderCell cell) {
                cell.setText(getString(row.text()));
            } else if (holder.itemView instanceof TextInfoPrivacyCell cell) {
                if (row == DURESS_INFO && SolarConfig.DURESS_ERASES.get()) {
                    cell.setText(getString(R.string.SolarDuressWipeText));
                } else {
                    cell.setText(row.text() == 0 ? null : getString(row.text()));
                }
            } else if (holder.itemView instanceof TextCell cell) {
                if (row == GHOST) {
                    cell.setTextAndIcon(getString(row.text()), R.drawable.ayu_ghost, true);
                } else if (row == AVATAR_CORNERS) {
                    cell.setTextAndValue(getString(row.text()), SolarDialogs.describeCorners(SolarAvatars.percent()), divider);
                } else if (row == DURESS_ACTION) {
                    cell.setTextAndValue(getString(row.text()), getString(SolarConfig.DURESS_ERASES.get() ? R.string.SolarDuressActionWipeShort : R.string.SolarDuressActionDecoyShort), divider);
                } else if (row == FONT) {
                    cell.setTextAndValue(getString(row.text()), SolarDialogs.describeFont(SolarFonts.selected()), divider);
                } else if (row == ATTACHMENTS_LIMIT) {
                    cell.setTextAndValue(getString(row.text()), SolarAttachments.describe(SolarAttachments.limitMb()), divider);
                } else {
                    cell.setText(getString(row.text()), divider);
                }
            }
        }

        @Override
        public int getItemViewType(int position) {
            return ROWS[position].type();
        }
    }
}
