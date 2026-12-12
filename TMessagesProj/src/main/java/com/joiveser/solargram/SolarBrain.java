package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.getString;

import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.BulletinFactory;

import java.util.List;

import tw.nekomimi.nekogram.llm.LlmConfig;
import tw.nekomimi.nekogram.llm.net.LlmResponse;
import tw.nekomimi.nekogram.llm.net.OpenAICompatClient;
import tw.nekomimi.nekogram.llm.net.VertexGeminiClient;
import tw.nekomimi.nekogram.llm.preset.PresetRegistry;
import tw.nekomimi.nekogram.settings.NekoTranslatorSettingsActivity;
import xyz.nextalone.nagram.NaConfig;

/** The assistant. It uses the AI provider and key from the translator settings; text is sent only after an action is chosen. */
public final class SolarBrain {

    private static final int SUMMARY_LIMIT = 50;
    private static final int MAX_LENGTH = 12_000;

    // The same prompts as in solar_brain.cpp on Windows.
    private static final String[] PROMPTS = {
            "You are SolarBrain, a concise assistant. Summarize the text into crisp bullet points in the original language. Do not invent facts.",
            "You are SolarBrain. Generate 3 concise, natural reply drafts (short, neutral, detailed) in the language of the message.",
            "You are SolarBrain. Rewrite the message clearly, fix grammar/typos, and remove harsh or caps-heavy tone while preserving meaning.",
            "You are SolarBrain. Explain the message clearly, translate key technical or foreign phrases if any, and list any action items.",
    };

    private SolarBrain() {
    }

    public static void summarizeChat(ChatActivity chat) {
        showActions(chat, chat.messages);
    }

    /** {@code messages} go from the newest to the oldest, as in an open chat. */
    public static void showActions(BaseFragment fragment, List<MessageObject> messages) {
        if (fragment.getParentActivity() == null) {
            return;
        }
        String text = describe(fragment.getCurrentAccount(), messages);
        if (text.isEmpty()) {
            if (BulletinFactory.canShowBulletin(fragment)) {
                BulletinFactory.of(fragment).createSimpleBulletin(R.raw.error, getString(R.string.SolarSummaryEmpty)).show();
            }
            return;
        }
        int preset = NaConfig.INSTANCE.getLlmProviderPreset().Int();
        if (LlmConfig.getFirstApiKey(preset) == null) {
            fragment.presentFragment(new NekoTranslatorSettingsActivity());
            return;
        }
        CharSequence[] titles = {getString(R.string.SolarBrainSummarize), getString(R.string.SolarBrainReplies), getString(R.string.SolarBrainProofread), getString(R.string.SolarBrainExplain)};
        fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                .setTitle("SolarBrain AI")
                .setItems(titles, (dialog, which) -> run(fragment, titles[which], PROMPTS[which], text, preset))
                .setNegativeButton(getString(R.string.Cancel), null)
                .setNeutralButton(getString(R.string.SolarBrainConfig), (dialog, which) -> fragment.presentFragment(new NekoTranslatorSettingsActivity()))
                .create());
    }

    private static String describe(int account, List<MessageObject> messages) {
        StringBuilder result = new StringBuilder();
        int count = 0;
        for (MessageObject message : messages) {
            if (message == null || message.messageOwner == null || message.messageOwner.action != null || TextUtils.isEmpty(message.messageOwner.message)) {
                continue;
            }
            result.insert(0, MessagesController.getInstance(account).getPeerName(message.getFromChatId()) + ": " + message.messageOwner.message.trim() + "\n");
            if (++count == SUMMARY_LIMIT) {
                break;
            }
        }
        // The newest messages matter most.
        return result.substring(Math.max(0, result.length() - MAX_LENGTH)).trim();
    }

    private static void run(BaseFragment fragment, CharSequence title, String prompt, String text, int preset) {
        JSONArray messages = new JSONArray();
        try {
            messages.put(new JSONObject().put("role", "system").put("content", prompt));
            messages.put(new JSONObject().put("role", "user").put("content", text));
        } catch (JSONException e) {
            return;
        }
        AlertDialog progress = new AlertDialog(fragment.getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER, fragment.getResourceProvider());
        progress.show();
        // A request may take a minute, so it gets its own thread instead of a shared queue.
        new Thread(() -> {
            String url = LlmConfig.getEffectiveBaseUrl(preset);
            String key = LlmConfig.getFirstApiKey(preset);
            String model = LlmConfig.getEffectiveModelName(preset);
            LlmResponse<String> response = preset == PresetRegistry.GOOGLE_AGENT_PLATFORM
                    ? VertexGeminiClient.generateContent(url, key, model, messages)
                    : OpenAICompatClient.chatCompletions(url, key, model, messages);
            AndroidUtilities.runOnUIThread(() -> {
                progress.dismiss();
                showAnswer(fragment, title, response);
            });
        }, "SolarBrain").start();
    }

    private static void showAnswer(BaseFragment fragment, CharSequence title, LlmResponse<String> response) {
        if (fragment.getParentActivity() == null) {
            return;
        }
        String answer = response.isSuccess() ? response.data() : response.error();
        boolean empty = TextUtils.isEmpty(answer);
        AlertDialog.Builder builder = new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                .setTitle(title)
                .setMessage(empty ? getString(R.string.SolarBrainEmpty) : answer)
                .setNegativeButton(getString(R.string.Close), null);
        if (!empty) {
            builder.setPositiveButton(getString(R.string.Copy), (dialog, which) -> AndroidUtilities.addToClipboard(answer));
        }
        fragment.showDialog(builder.create());
    }
}
