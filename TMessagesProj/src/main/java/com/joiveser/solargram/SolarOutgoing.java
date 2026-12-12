package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.net.Uri;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessageChatArguments;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.LaunchActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.helpers.MessageHelper;

/** Filters applied to outgoing text. The same rules as SolarOutgoingGuard.swift on iOS and outgoing_guard.cpp on Windows. */
public final class SolarOutgoing {

    private static final long TELEGRAM_SERVICE_ID = 777000L;
    private static final int CODE_LIFETIME_SECONDS = 15 * 60;
    static final String CUSTOM_REPLACEMENTS_KEY = "customTextReplacements";

    private static final Set<String> TRACKING_PARAMS = Set.of(
            "fbclid", "gclid", "dclid", "msclkid", "twclid", "yclid", "ysclid",
            "mc_cid", "mc_eid", "igshid", "ref_src", "si", "mkt_tok");
    private static final String[] LOGIN_CODE_WORDS = {"code", "код", "login", "вход", "password", "código", "codigo", "codice", "kod"};

    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"')\\]]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern CODE_SPAN = Pattern.compile("`[^`]*`");
    private static final Pattern LOGIN_CODE = Pattern.compile("(?<!\\d)\\d{5}(?!\\d)");
    private static final Pattern REPLACEMENT = Pattern.compile(":shrug:|:lenny:|:tableflip:|:unflip:|:disapprove:|:check:|:cross:|:tm:|<-->|-->|<--|!=");
    private static final Map<String, String> REPLACEMENTS = new HashMap<>();
    private static final Pattern DISCLAIMER = Pattern.compile("(?:^|\\n+)[ \\t]*(?:18\\+[ \\t]+)?ДАННОЕ[ \\t]+СООБЩЕНИЕ[ \\t]*\\([ \\t]*МАТЕРИАЛ[ \\t]*\\)[ \\t]+СОЗДАНО[ \\t]+И[ \\t]*(?:\\([ \\t]*ИЛИ[ \\t]*\\)[ \\t]*)?РАСПРОСТРАНЕНО[^\\n]{0,480}?ИНОСТРАННОГО[ \\t]+АГЕНТА\\.?[ \\t]*(?=\\n|$)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    static {
        REPLACEMENTS.put(":shrug:", "¯\\_(ツ)_/¯");
        REPLACEMENTS.put(":lenny:", "( ͡° ͜ʖ ͡°)");
        REPLACEMENTS.put(":tableflip:", "(╯°□°)╯︵ ┻━┻");
        REPLACEMENTS.put(":unflip:", "┬─┬ ノ( ゜-゜ノ)");
        REPLACEMENTS.put(":disapprove:", "ಠ_ಠ");
        REPLACEMENTS.put(":check:", "✓");
        REPLACEMENTS.put(":cross:", "✗");
        REPLACEMENTS.put(":tm:", "™");
        REPLACEMENTS.put("<-->", "↔");
        REPLACEMENTS.put("-->", "→");
        REPLACEMENTS.put("<--", "←");
        REPLACEMENTS.put("!=", "≠");
    }

    private record Edit(int start, int end, String replacement) {
        int delta() {
            return replacement.length() - (end - start);
        }
    }

    private SolarOutgoing() {
    }

    /** What "Copy username" puts on the clipboard. */
    public static String usernameToCopy(String username) {
        return (SolarConfig.COPY_USERNAME_LINK.get() ? "https://t.me/" : "@") + username;
    }

    /** Asks Telegram to forbid forwarding and saving the message. Works only in chats where the server supports it. */
    public static void applyNoForwards(int account, TLObject request) {
        if (!SolarConfig.NO_FORWARDS.get()) {
            return;
        }
        if (request instanceof TLRPC.TL_messages_sendMessage message) {
            message.noforwards |= !isSelf(account, message.peer);
        } else if (request instanceof TLRPC.TL_messages_sendMedia media) {
            media.noforwards |= !isSelf(account, media.peer);
        } else if (request instanceof TLRPC.TL_messages_sendMultiMedia album) {
            album.noforwards |= !isSelf(account, album.peer);
        }
    }

    private static boolean isSelf(int account, TLRPC.InputPeer peer) {
        return peer instanceof TLRPC.TL_inputPeerSelf || peer != null && peer.user_id != 0 && peer.user_id == UserConfig.getInstance(account).getClientUserId();
    }

    /** The text added to the "share your phone number" question when the other side is not verified. */
    public static String phishingNotice(TLRPC.User user) {
        return user == null || user.verified || !SolarConfig.PHISHING_GUARD.get() ? "" : "\n\n" + getString(R.string.SolarPhishingNotice);
    }

    /** Every hidden char becomes a word joiner, so the length and the entity offsets stay the same. */
    public static CharSequence hideDisclaimer(CharSequence text) {
        if (text == null || text.length() < 32 || !SolarConfig.HIDE_DISCLAIMERS.get()) {
            return text;
        }
        Matcher matcher = DISCLAIMER.matcher(text);
        SpannableStringBuilder result = null;
        while (matcher.find()) {
            if (result == null) {
                result = new SpannableStringBuilder(text);
            }
            result.replace(matcher.start(), matcher.end(), "\u2060".repeat(matcher.end() - matcher.start()));
        }
        return result == null ? text : result;
    }

    /** Returns true when the message was held back; {@code resend} sends it after the user confirms. */
    public static boolean intercept(int account, SendMessagesHelper.SendMessageParams params, Runnable resend) {
        if (params.solarProcessed || params.retryMessageObject != null || isForward(params)) {
            return false;
        }
        String code = SolarConfig.LOGIN_CODE_GUARD.get() && params.peer != UserConfig.getInstance(account).getClientUserId()
                ? findLeakedLoginCode(account, params.message, params.caption) : null;
        if (code != null) {
            SolarRadar.logEvent("SolarGram", getString(R.string.SolarLoginCodeTitle));
            AndroidUtilities.runOnUIThread(() -> askToSend(code, params, () -> {
                process(params);
                schedule(account, params);
                resend.run();
            }));
            return true;
        }
        process(params);
        schedule(account, params);
        return false;
    }

    /** In the ghost mode a message can go through the scheduled ones, so that sending it does not show the user online. The same delay as on Windows. */
    private static void schedule(int account, SendMessagesHelper.SendMessageParams params) {
        if (!SolarConfig.SCHEDULED_SENDING.get() || !NekoConfig.isGhostModeActive() || params.scheduleDate != 0
                || params.payStars != 0 || params.suggestionParams != null || params.monoForumPeer != 0 || params.game != null || params.ttl != 0
                || params.quick_reply_shortcut != null || params.quick_reply_shortcut_id != 0 || isTemplate(params.sendMessageChatArguments)
                || DialogObject.isEncryptedDialog(params.peer) || params.peer == UserConfig.getInstance(account).getClientUserId()) {
            return;
        }
        TLRPC.User user = params.peer > 0 ? MessagesController.getInstance(account).getUser(params.peer) : null;
        if (user != null && user.bot) {
            return;
        }
        int delay = 12;
        // A new file needs time for its upload; one that Telegram already has does not.
        if (params.photo != null && params.photo.id == 0 || params.document != null && params.document.id == 0) {
            long size = params.path == null ? 0 : new File(params.path).length();
            delay += (int) Math.max(6, Math.ceil(size / 1024.0 / 1024.0 * 0.7)) + 1;
        }
        if (SharedConfig.isProxyEnabled()) {
            delay = (delay * 6 + 4) / 5; // everything is slower through a proxy
        }
        params.scheduleDate = ConnectionsManager.getInstance(account).getCurrentTime() + delay;
    }

    /** Quick replies and welcome messages are stored, not sent. */
    private static boolean isTemplate(SendMessageChatArguments arguments) {
        return arguments != null && (arguments.welcomeMessageChatId != 0 || arguments.quickReplyShortcut != null || arguments.quickReplyShortcutId != 0);
    }

    /** A saved file keeps its extension but not the name that tells where it came from. */
    public static String savedFileName(String name) {
        if (name == null || !SolarConfig.RANDOM_FILE_NAMES.get()) {
            return name;
        }
        int dot = name.lastIndexOf('.');
        String random = Long.toString(Utilities.random.nextLong() & Long.MAX_VALUE, 36);
        return dot > 0 ? random + name.substring(dot) : random;
    }

    private static boolean isForward(SendMessagesHelper.SendMessageParams params) {
        return params.params != null && (params.params.containsKey("fwd_id") || params.params.containsKey("fwd_peer"));
    }

    private static void askToSend(String code, SendMessagesHelper.SendMessageParams params, Runnable send) {
        BaseFragment fragment = LaunchActivity.getLastFragment();
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                .setTitle(getString(R.string.SolarLoginCodeTitle))
                .setMessage(formatString(R.string.SolarLoginCodeText, code))
                .setPositiveButton(getString(R.string.SolarSendAnyway), (dialog, which) -> send.run())
                .setNegativeButton(getString(R.string.Cancel), (dialog, which) -> restoreText(fragment, params))
                .create());
    }

    /** The input field is cleared as soon as the user taps Send, so a cancelled message is put back. */
    private static void restoreText(BaseFragment fragment, SendMessagesHelper.SendMessageParams params) {
        if (params.message == null || !(fragment instanceof ChatActivity chat) || chat.getDialogId() != params.peer) {
            return;
        }
        ChatActivityEnterView enterView = chat.getChatActivityEnterView();
        if (enterView != null && TextUtils.isEmpty(enterView.getFieldText())) {
            enterView.setFieldText(params.message);
        }
    }

    private static String findLeakedLoginCode(int account, String... texts) {
        ArrayList<MessageObject> service = MessagesController.getInstance(account).dialogMessage.get(TELEGRAM_SERVICE_ID);
        if (service == null) {
            return null;
        }
        int now = ConnectionsManager.getInstance(account).getCurrentTime();
        for (MessageObject message : service) {
            if (message == null || message.messageOwner == null || message.messageOwner.message == null
                    || now - message.messageOwner.date > CODE_LIFETIME_SECONDS) {
                continue;
            }
            String text = message.messageOwner.message;
            String lower = text.toLowerCase(Locale.ROOT);
            boolean mentionsCode = false;
            for (String word : LOGIN_CODE_WORDS) {
                mentionsCode |= lower.contains(word);
            }
            if (!mentionsCode) {
                continue;
            }
            Matcher matcher = LOGIN_CODE.matcher(text);
            while (matcher.find()) {
                for (String outgoing : texts) {
                    if (containsCode(outgoing, matcher.group())) {
                        return matcher.group();
                    }
                }
            }
        }
        return null;
    }

    private static boolean containsCode(String text, String code) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        // "1 2 3-4.5" gives the code away just as well.
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            } else if (c != ' ' && c != '-' && c != '.' && c != '_') {
                digits.append(' ');
            }
        }
        Pattern pattern = Pattern.compile("(?<!\\d)" + code + "(?!\\d)");
        return pattern.matcher(text).find() || pattern.matcher(digits).find();
    }

    private static void process(SendMessagesHelper.SendMessageParams params) {
        params.solarProcessed = true;
        if (params.entities != null) {
            // The list may belong to the message that is being copied.
            ArrayList<TLRPC.MessageEntity> entities = new ArrayList<>(params.entities.size());
            for (TLRPC.MessageEntity entity : params.entities) {
                TLRPC.MessageEntity copy = MessageHelper.copyMessageEntity(entity);
                entities.add(copy != null ? copy : entity);
            }
            params.entities = entities;
        }
        if (params.message != null) {
            params.message = process(params.message, params.entities);
        } else if (params.caption != null) {
            params.caption = process(params.caption, params.entities);
        }
    }

    /** {@code entities} are adjusted in place. */
    static String process(String text, ArrayList<TLRPC.MessageEntity> entities) {
        if (text.isEmpty()) {
            return text;
        }
        if (SolarConfig.STRIP_TRACKING.get()) {
            text = stripTracking(text, entities);
        }
        if (SolarConfig.ANTI_CAPS.get()) {
            text = antiCaps(text, entities);
        }
        if (SolarConfig.TEXT_REPLACEMENTS.get()) {
            text = applyCustomReplacements(text, entities);
            BitSet locked = lockedOffsets(text, entities);
            List<Edit> edits = new ArrayList<>();
            Matcher matcher = REPLACEMENT.matcher(text);
            while (matcher.find()) {
                if (!locked.get(matcher.start())) {
                    edits.add(new Edit(matcher.start(), matcher.end(), REPLACEMENTS.get(matcher.group())));
                }
            }
            text = apply(edits, text, entities);
        }
        return text;
    }

    /** One "what => with what" rule per line, as on Windows. */
    private static String applyCustomReplacements(String text, ArrayList<TLRPC.MessageEntity> entities) {
        for (String line : SolarConfig.getText(CUSTOM_REPLACEMENTS_KEY).split("\n")) {
            int separator = line.indexOf("=>");
            String from = separator <= 0 ? "" : line.substring(0, separator).trim();
            if (from.isEmpty()) {
                continue;
            }
            String to = line.substring(separator + 2).trim();
            BitSet locked = lockedOffsets(text, entities);
            List<Edit> edits = new ArrayList<>();
            for (int start = text.indexOf(from); start >= 0; start = text.indexOf(from, start + from.length())) {
                if (!locked.get(start)) {
                    edits.add(new Edit(start, start + from.length(), to));
                }
            }
            text = apply(edits, text, entities);
        }
        return text;
    }

    private static String stripTracking(String text, ArrayList<TLRPC.MessageEntity> entities) {
        if (entities != null) {
            for (TLRPC.MessageEntity entity : entities) {
                if (entity instanceof TLRPC.TL_messageEntityTextUrl && entity.url != null && entity.url.toLowerCase(Locale.ROOT).startsWith("http")) {
                    entity.url = stripTrackingUrl(entity.url);
                }
            }
        }
        List<Edit> edits = new ArrayList<>();
        for (int[] range : urlRanges(text)) {
            String url = text.substring(range[0], range[1]);
            String cleaned = stripTrackingUrl(url);
            if (!cleaned.equals(url)) {
                edits.add(new Edit(range[0], range[1], cleaned));
            }
        }
        return apply(edits, text, entities);
    }

    /** Rebuilding the URL with a parser would re-encode it, so the query is edited as text. */
    static String stripTrackingUrl(String url) {
        int queryStart = url.indexOf('?');
        if (queryStart < 0) {
            return url;
        }
        int queryEnd = url.indexOf('#', queryStart);
        if (queryEnd < 0) {
            queryEnd = url.length();
        }
        StringBuilder kept = new StringBuilder();
        boolean changed = false;
        for (String part : url.substring(queryStart + 1, queryEnd).split("&", -1)) {
            int separator = part.indexOf('=');
            String name = Uri.decode(separator < 0 ? part : part.substring(0, separator)).toLowerCase(Locale.ROOT);
            if (name.equals("signature") || name.equals("sig") || name.startsWith("x-amz-") || name.startsWith("x-goog-")) {
                // Removing anything would break the signature.
                return url;
            }
            if (name.startsWith("utm_") || TRACKING_PARAMS.contains(name)) {
                changed = true;
            } else if (!part.isEmpty()) {
                kept.append(kept.length() == 0 ? '?' : '&').append(part);
            }
        }
        return changed ? url.substring(0, queryStart) + kept + url.substring(queryEnd) : url;
    }

    private static String antiCaps(String text, ArrayList<TLRPC.MessageEntity> entities) {
        if (text.trim().startsWith("/")) {
            return text;
        }
        BitSet locked = lockedOffsets(text, entities);
        int letters = 0;
        int uppercase = 0;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetter(text.charAt(i)) && !locked.get(i)) {
                letters++;
                if (Character.isUpperCase(text.charAt(i))) {
                    uppercase++;
                }
            }
        }
        if (letters < 4 || uppercase * 100 < letters * 75) {
            return text;
        }
        // Case is changed one char at a time, so the length and the entity offsets stay.
        StringBuilder result = new StringBuilder(text);
        boolean sentenceStart = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isLetter(c) && !locked.get(i)) {
                result.setCharAt(i, sentenceStart ? Character.toUpperCase(c) : Character.toLowerCase(c));
                sentenceStart = false;
            } else if (c == '.' || c == '!' || c == '?' || c == '\n') {
                sentenceStart = true;
            }
        }
        return result.toString();
    }

    private static List<int[]> urlRanges(String text) {
        List<int[]> ranges = new ArrayList<>();
        Matcher matcher = URL.matcher(text);
        while (matcher.find()) {
            int end = matcher.end();
            while (end > matcher.start() && ".,;!?".indexOf(text.charAt(end - 1)) >= 0) {
                end--;
            }
            ranges.add(new int[]{matcher.start(), end});
        }
        return ranges;
    }

    /** Offsets that must be sent exactly as typed: code, links, mentions and the like. */
    private static BitSet lockedOffsets(String text, ArrayList<TLRPC.MessageEntity> entities) {
        BitSet locked = new BitSet(text.length());
        for (int[] range : urlRanges(text)) {
            locked.set(range[0], range[1]);
        }
        Matcher matcher = CODE_SPAN.matcher(text);
        while (matcher.find()) {
            locked.set(matcher.start(), matcher.end());
        }
        if (entities != null) {
            for (TLRPC.MessageEntity entity : entities) {
                if (entity instanceof TLRPC.TL_messageEntityCode || entity instanceof TLRPC.TL_messageEntityPre
                        || entity instanceof TLRPC.TL_messageEntityUrl || entity instanceof TLRPC.TL_messageEntityEmail
                        || entity instanceof TLRPC.TL_messageEntityMention || entity instanceof TLRPC.TL_messageEntityHashtag
                        || entity instanceof TLRPC.TL_messageEntityBotCommand || entity instanceof TLRPC.TL_messageEntityCustomEmoji) {
                    locked.set(Math.max(0, entity.offset), Math.max(0, entity.offset + entity.length));
                }
            }
        }
        return locked;
    }

    /** {@code edits} are sorted and do not overlap. */
    private static String apply(List<Edit> edits, String text, ArrayList<TLRPC.MessageEntity> entities) {
        if (edits.isEmpty()) {
            return text;
        }
        StringBuilder result = new StringBuilder(text);
        for (int i = edits.size() - 1; i >= 0; i--) {
            Edit edit = edits.get(i);
            result.replace(edit.start(), edit.end(), edit.replacement());
        }
        if (entities != null) {
            for (int i = entities.size() - 1; i >= 0; i--) {
                TLRPC.MessageEntity entity = entities.get(i);
                int start = Math.min(adjusted(edits, entity.offset), result.length());
                int end = Math.min(adjusted(edits, entity.offset + entity.length), result.length());
                if (end <= start) {
                    entities.remove(i);
                } else {
                    entity.offset = start;
                    entity.length = end - start;
                }
            }
        }
        return result.toString();
    }

    private static int adjusted(List<Edit> edits, int position) {
        int shift = 0;
        for (Edit edit : edits) {
            if (position >= edit.end()) {
                shift += edit.delta();
            } else if (position > edit.start()) {
                int relative = position - edit.start();
                shift += Math.min(relative, edit.replacement().length()) - relative;
            }
        }
        return position + shift;
    }
}
