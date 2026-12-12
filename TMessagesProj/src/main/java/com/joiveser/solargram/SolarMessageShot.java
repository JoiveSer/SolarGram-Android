package com.joiveser.solargram;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.view.View;

import androidx.core.content.FileProvider;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.RecyclerListView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Makes one picture out of the selected messages that are on the screen and opens the share menu. */
public final class SolarMessageShot {

    /** Long enough for the check marks of the selection mode to slide away. */
    private static final long SELECTION_ANIMATION = 400L;

    private SolarMessageShot() {
    }

    public static void share(ChatActivity chat, List<MessageObject> messages) {
        Set<Integer> ids = new HashSet<>();
        for (MessageObject message : messages) {
            ids.add(message.getId());
        }
        chat.clearSelectionMode();
        AndroidUtilities.runOnUIThread(() -> {
            Activity activity = chat.getParentActivity();
            Bitmap bitmap = activity == null ? null : render(chat.getChatListView(), ids);
            if (bitmap != null) {
                Utilities.globalQueue.postRunnable(() -> save(activity, bitmap));
            }
        }, SELECTION_ANIMATION);
    }

    private static Bitmap render(RecyclerListView list, Set<Integer> ids) {
        if (list == null || list.getWidth() == 0) {
            return null;
        }
        List<View> cells = new ArrayList<>();
        int height = 0;
        for (int i = 0; i < list.getChildCount(); i++) {
            if (list.getChildAt(i) instanceof ChatMessageCell cell && cell.getMessageObject() != null && ids.contains(cell.getMessageObject().getId())) {
                cells.add(cell);
                height += cell.getHeight();
            }
        }
        if (height == 0) {
            return null;
        }
        cells.sort((first, second) -> Float.compare(first.getY(), second.getY()));
        int width = list.getWidth();
        try {
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Theme.getColor(Theme.key_windowBackgroundWhite));
            int top = 0;
            for (View cell : cells) {
                // The list draws names, times and avatars itself, so it is drawn instead of the cell.
                canvas.save();
                canvas.clipRect(0, top, width, top + cell.getHeight());
                canvas.translate(0, top - cell.getY());
                list.draw(canvas);
                canvas.restore();
                top += cell.getHeight();
            }
            return bitmap;
        } catch (RuntimeException | OutOfMemoryError e) {
            FileLog.e(e);
            return null;
        }
    }

    private static void save(Activity activity, Bitmap bitmap) {
        File file = new File(AndroidUtilities.getCacheDir(), "solargram_shot.png");
        try (FileOutputStream stream = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            FileLog.e(e);
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            try {
                Uri uri = FileProvider.getUriForFile(activity, ApplicationLoader.getApplicationId() + ".provider", file);
                Intent intent = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                activity.startActivity(Intent.createChooser(intent, getString(R.string.SolarMessageShot)));
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }
}
