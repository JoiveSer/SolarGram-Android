package com.joiveser.solargram;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;

import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Dialogs shared by the SolarGram settings and the profile menu. */
public final class SolarDialogs {

    private SolarDialogs() {
    }

    private static EditTextBoldCursor createInput(Context context, String value, String hint, int inputType) {
        EditTextBoldCursor input = new EditTextBoldCursor(context);
        input.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        input.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));
        input.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        input.setHandlesColor(Theme.getColor(Theme.key_chat_TextSelectionCursor));
        input.setBackground(null);
        input.setLineColors(Theme.getColor(Theme.key_windowBackgroundWhiteInputField), Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated), Theme.getColor(Theme.key_text_RedRegular));
        input.setInputType(inputType);
        input.setMaxLines(8);
        input.setHint(hint);
        input.setPadding(0, 0, 0, dp(6));
        input.setText(value);
        input.setSelection(input.length());
        return input;
    }

    private static FrameLayout wrap(Context context, EditTextBoldCursor input) {
        FrameLayout container = new FrameLayout(context);
        container.addView(input, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.LEFT, 24, 8, 24, 0));
        return container;
    }

    private static void toast(BaseFragment fragment, String text) {
        if (BulletinFactory.canShowBulletin(fragment)) {
            BulletinFactory.of(fragment).createSimpleBulletin(R.raw.contact_check, text).show();
        }
    }

    public static void editReplacements(BaseFragment fragment) {
        Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        EditTextBoldCursor input = createInput(context, SolarConfig.getText(SolarOutgoing.CUSTOM_REPLACEMENTS_KEY), "спс => спасибо",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSingleLine(false);
        fragment.showDialog(new AlertDialog.Builder(context, fragment.getResourceProvider())
                .setTitle(getString(R.string.SolarCustomReplacements))
                .setMessage(getString(R.string.SolarCustomReplacementsInfo))
                .setView(wrap(context, input))
                .setPositiveButton(getString(R.string.Save), (dialog, which) -> SolarConfig.setText(SolarOutgoing.CUSTOM_REPLACEMENTS_KEY, input.getText().toString()))
                .setNegativeButton(getString(R.string.Cancel), null)
                .create());
    }

    public static void editDuressPin(BaseFragment fragment) {
        Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        // The lock screen checks a PIN as soon as four digits are typed.
        EditTextBoldCursor input = createInput(context, "", "0000", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        AlertDialog.Builder builder = new AlertDialog.Builder(context, fragment.getResourceProvider())
                .setTitle(getString(R.string.SolarDuressPin))
                .setMessage(getString(R.string.SolarDuressPinInfo))
                .setView(wrap(context, input))
                .setPositiveButton(getString(R.string.Save), (dialog, which) -> {
                    String pin = input.getText().toString();
                    if (pin.length() == 4) {
                        SolarHiddenChats.setDuressPin(pin);
                        toast(fragment, getString(R.string.SolarDuressPinSaved));
                    } else {
                        toast(fragment, getString(R.string.SolarDuressPinLength));
                    }
                })
                .setNegativeButton(getString(R.string.Cancel), null);
        if (SolarHiddenChats.hasDuressPin()) {
            builder.setNeutralButton(getString(R.string.Delete), (dialog, which) -> SolarHiddenChats.setDuressPin(""));
        }
        fragment.showDialog(builder.create());
    }

    static void chooseDuressAction(BaseFragment fragment, Runnable onChanged) {
        CharSequence[] items = {getString(R.string.SolarDuressActionDecoy), getString(R.string.SolarDuressActionWipe)};
        choose(fragment, R.string.SolarDuressAction, items, which -> {
            if (which == 0) {
                SolarConfig.DURESS_ERASES.set(false);
                onChanged.run();
                return;
            }
            Context context = fragment.getParentActivity();
            if (context == null) {
                return;
            }
            fragment.showDialog(new AlertDialog.Builder(context, fragment.getResourceProvider())
                    .setTitle(getString(R.string.SolarDuressWipeTitle))
                    .setMessage(getString(R.string.SolarDuressWipeText))
                    .setPositiveButton(getString(R.string.SolarDuressActionWipeShort), (dialog, button) -> {
                        SolarConfig.DURESS_ERASES.set(true);
                        onChanged.run();
                    })
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .makeRed(AlertDialog.BUTTON_POSITIVE)
                    .create());
        });
    }

    public static void editSectionPin(BaseFragment fragment) {
        Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        EditTextBoldCursor input = createInput(context, "", "PIN", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        AlertDialog.Builder builder = new AlertDialog.Builder(context, fragment.getResourceProvider())
                .setTitle(getString(R.string.SolarSectionPin))
                .setMessage(getString(R.string.SolarSectionPinAbout))
                .setView(wrap(context, input))
                .setPositiveButton(getString(R.string.Save), (dialog, which) -> {
                    if (input.length() >= 4) {
                        SolarHiddenChats.setSectionPin(input.getText().toString());
                    } else {
                        toast(fragment, getString(R.string.SolarDuressPinLength));
                    }
                })
                .setNegativeButton(getString(R.string.Cancel), null);
        if (SolarHiddenChats.hasSectionPin()) {
            builder.setNeutralButton(getString(R.string.Delete), (dialog, which) -> SolarHiddenChats.setSectionPin(""));
        }
        fragment.showDialog(builder.create());
    }

    /** Opens the SolarGram settings, asking for the PIN first when one is set. */
    public static void openSettings(BaseFragment fragment) {
        Context context = fragment.getParentActivity();
        if (context == null || !SolarHiddenChats.hasSectionPin()) {
            fragment.presentFragment(new SolarSettingsActivity());
            return;
        }
        EditTextBoldCursor input = createInput(context, "", "PIN", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        fragment.showDialog(new AlertDialog.Builder(context, fragment.getResourceProvider())
                .setTitle("SolarGram")
                .setMessage(getString(R.string.SolarSectionPinEnter))
                .setView(wrap(context, input))
                .setPositiveButton(getString(R.string.OK), (dialog, which) -> {
                    if (SolarHiddenChats.isSectionPin(input.getText().toString())) {
                        fragment.presentFragment(new SolarSettingsActivity());
                    } else {
                        toast(fragment, getString(R.string.SolarSectionPinWrong));
                    }
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .create());
    }

    public static void editStreakMinDays(BaseFragment fragment) {
        Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        EditTextBoldCursor input = createInput(context, Integer.toString(SolarStreaks.minDays()), "2", InputType.TYPE_CLASS_NUMBER);
        fragment.showDialog(new AlertDialog.Builder(context, fragment.getResourceProvider())
                .setTitle(getString(R.string.SolarStreakMinDays))
                .setView(wrap(context, input))
                .setPositiveButton(getString(R.string.Save), (dialog, which) -> {
                    try {
                        SolarStreaks.setMinDays(Integer.parseInt(input.getText().toString()));
                    } catch (NumberFormatException e) {
                        return;
                    }
                    fragment.getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload, true);
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .create());
    }

    private static void choose(BaseFragment fragment, int title, CharSequence[] items, IntConsumer onChosen) {
        Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        fragment.showDialog(new AlertDialog.Builder(context, fragment.getResourceProvider())
                .setTitle(getString(title))
                .setItems(items, (dialog, which) -> onChosen.accept(which))
                .setNegativeButton(getString(R.string.Cancel), null)
                .create());
    }

    static String describeCorners(int percent) {
        return percent == 100 ? getString(R.string.SolarAvatarCornersCircle) : percent == 0 ? getString(R.string.SolarAvatarCornersSquare) : percent + "%";
    }

    static String describeFont(int index) {
        return index == 0 ? getString(R.string.SolarFontDefault) : SolarFonts.NAMES[index];
    }

    static void chooseAvatarCorners(BaseFragment fragment, Runnable onChanged) {
        int[] percents = SolarAvatars.PERCENTS;
        CharSequence[] items = new CharSequence[percents.length];
        for (int a = 0; a < items.length; a++) {
            items[a] = describeCorners(percents[a]);
        }
        choose(fragment, R.string.SolarAvatarCorners, items, which -> {
            SolarAvatars.setPercent(percents[which]);
            onChanged.run();
        });
    }

    static void chooseFont(BaseFragment fragment, Runnable onChanged) {
        CharSequence[] items = new CharSequence[SolarFonts.FAMILIES.length];
        for (int a = 0; a < items.length; a++) {
            items[a] = describeFont(a);
        }
        choose(fragment, R.string.SolarMainFont, items, which -> {
            SolarFonts.select(which);
            onChanged.run();
            toast(fragment, getString(R.string.RestartAppToTakeEffect));
        });
    }

    static void chooseAttachmentsLimit(BaseFragment fragment, Runnable onChanged) {
        int[] limits = SolarAttachments.LIMITS_MB;
        CharSequence[] items = new CharSequence[limits.length];
        for (int a = 0; a < items.length; a++) {
            items[a] = SolarAttachments.describe(limits[a]);
        }
        choose(fragment, R.string.SolarAttachmentsMaxSize, items, which -> {
            SolarAttachments.setLimitMb(limits[which]);
            onChanged.run();
        });
    }

    /** Asks before something is sent when the setting says so, otherwise sends it at once. */
    public static void confirmSending(Context context, Theme.ResourcesProvider resourcesProvider, SolarConfig setting, int text, Runnable send) {
        if (context == null || !setting.get()) {
            send.run();
            return;
        }
        new AlertDialog.Builder(context, resourcesProvider)
                .setTitle("SolarGram")
                .setMessage(getString(text))
                .setPositiveButton(getString(R.string.Send), (dialog, which) -> send.run())
                .setNegativeButton(getString(R.string.Cancel), null)
                .show();
    }

    public static void showRadarLog(BaseFragment fragment) {
        showRadarLog(fragment, 0);
    }

    private static void showRadarLog(BaseFragment fragment, long userId) {
        Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        String log = SolarRadar.describe(userId);
        AlertDialog.Builder builder = new AlertDialog.Builder(context, fragment.getResourceProvider())
                .setTitle(getString(userId == 0 ? R.string.SolarRadarLog : R.string.SolarPresenceHistoryAction))
                .setMessage(log.isEmpty() ? getString(R.string.SolarRadarEmpty) : log)
                .setPositiveButton(getString(R.string.OK), null);
        if (!log.isEmpty() && userId == 0) {
            builder.setNeutralButton(getString(R.string.SolarRadarClear), (dialog, which) -> SolarRadar.clear());
        }
        fragment.showDialog(builder.create());
    }

    /** Everything SolarGram can do with one chat; opened from the profile menu. */
    public static void showPeerMenu(BaseFragment fragment, int account, long dialogId) {
        Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        List<CharSequence> titles = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        boolean hidden = SolarPeers.HIDDEN_CHATS.contains(account, dialogId);
        titles.add(getString(hidden ? R.string.SolarUnhideChat : R.string.SolarHideChat));
        actions.add(() -> {
            boolean hides = SolarPeers.HIDDEN_CHATS.toggle(account, dialogId);
            SolarHiddenChats.refresh();
            if (hides) {
                toast(fragment, getString(R.string.SolarChatHidden));
            }
        });
        if (SolarStreaks.isEligible(account, dialogId)) {
            titles.add(getString(R.string.SolarEditStreak));
            actions.add(() -> editStreak(fragment, account, dialogId));
        }
        if (fragment instanceof ChatActivity chat) {
            titles.add(getString(R.string.SolarSummarizeChat));
            actions.add(() -> SolarBrain.summarizeChat(chat));
        }
        if (!DialogObject.isEncryptedDialog(dialogId) && !ChatObject.isChannelAndNotMegaGroup(MessagesController.getInstance(account).getChat(-dialogId))) {
            titles.add(getString(R.string.SolarBulkDelete));
            actions.add(() -> SolarBulkDelete.choosePeriod(fragment, account, dialogId));
        }
        TLRPC.User user = dialogId > 0 ? MessagesController.getInstance(account).getUser(dialogId) : null;
        if (!DialogObject.isEncryptedDialog(dialogId)) {
            boolean storiesHidden = SolarPeers.HIDE_THEIR_STORIES.contains(account, dialogId);
            titles.add(getString(storiesHidden ? R.string.SolarUnhidePeerStoriesFeed : R.string.SolarHidePeerStoriesFeed));
            actions.add(() -> {
                SolarPeers.HIDE_THEIR_STORIES.toggle(account, dialogId);
                NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.storiesUpdated);
            });
        }
        if (user != null && !user.bot) {
            boolean hiddenFromUser = SolarPeers.HIDE_MY_STORIES.contains(account, dialogId);
            titles.add(getString(hiddenFromUser ? R.string.SolarUnhideMyStoriesFromUser : R.string.SolarHideMyStoriesFromUser));
            actions.add(() -> {
                boolean added = SolarPeers.HIDE_MY_STORIES.toggle(account, dialogId);
                if (added) {
                    SolarStories.updatePublished(account);
                }
                toast(fragment, getString(added ? R.string.SolarListAdded : R.string.SolarListRemoved));
            });
            boolean watched = SolarPeers.WATCH_ONLINE.contains(account, dialogId);
            titles.add(getString(R.string.SolarWatchOnlineAction) + (watched ? " ✓" : ""));
            actions.add(() -> toast(fragment, getString(SolarPeers.WATCH_ONLINE.toggle(account, dialogId) ? R.string.SolarListAdded : R.string.SolarListRemoved)));
            titles.add(getString(R.string.SolarPresenceHistoryAction));
            actions.add(() -> showRadarLog(fragment, dialogId));
            boolean banned = SolarPeers.AUTO_BAN.contains(account, dialogId);
            titles.add(getString(R.string.SolarAutoBan) + (banned ? " ✓" : ""));
            actions.add(() -> {
                boolean added = SolarPeers.AUTO_BAN.toggle(account, dialogId);
                if (added) {
                    SolarConfig.AUTO_BAN.set(true);
                }
                toast(fragment, getString(added ? R.string.SolarListAdded : R.string.SolarListRemoved));
            });
        }
        fragment.showDialog(new AlertDialog.Builder(context, fragment.getResourceProvider())
                .setTitle("SolarGram")
                .setItems(titles.toArray(new CharSequence[0]), (dialog, which) -> actions.get(which).run())
                .setNegativeButton(getString(R.string.Cancel), null)
                .create());
    }

    private static void editStreak(BaseFragment fragment, int account, long dialogId) {
        Context context = fragment.getParentActivity();
        if (context == null) {
            return;
        }
        int days = SolarStreaks.days(account, dialogId);
        EditTextBoldCursor input = createInput(context, days > 0 ? Integer.toString(days) : "", getString(R.string.SolarStreakHint), InputType.TYPE_CLASS_NUMBER);
        Consumer<Boolean> save = pinned -> {
            int value;
            try {
                value = Math.min(Integer.parseInt(input.getText().toString()), 99_999);
            } catch (NumberFormatException e) {
                return;
            }
            SolarStreaks.set(account, dialogId, value, pinned);
            NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload, true);
        };
        fragment.showDialog(new AlertDialog.Builder(context, fragment.getResourceProvider())
                .setTitle(getString(R.string.SolarEditStreak))
                .setView(wrap(context, input))
                .setPositiveButton(getString(R.string.Save), (dialog, which) -> save.accept(false))
                .setNegativeButton(getString(R.string.Cancel), null)
                .setNeutralButton(getString(R.string.SolarStreakPin), (dialog, which) -> save.accept(true))
                .create());
    }
}
