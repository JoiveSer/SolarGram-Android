package tw.nekomimi.nekogram.settings;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.Cells.TextDetailSettingsCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;

import tw.nekomimi.nekogram.DatacenterActivity;

/** SolarGram credits. Every project whose code or ideas are used belongs here and in README.md. */
public class NekoAboutActivity extends BaseNekoSettingsActivity {

    private record Credit(String name, String url, int details) {
    }

    private static final String SOURCE_URL = "https://github.com/JoiveSer/SolarGram-Android";

    private static final Credit[] CREDITS = {
            new Credit("NagramX", "https://github.com/risin42/NagramX", R.string.SolarCreditNagramX),
            new Credit("Telegram for Android", "https://github.com/TelegramMessenger/Telegram-Android", R.string.SolarCreditTelegram),
            new Credit("AyuGram", "https://github.com/AyuGram/AyuGram4A", R.string.SolarCreditAyuGram),
            new Credit("Partisan Telegram / Vartagram", "https://github.com/wrwrabbit/tdesktop", R.string.SolarCreditPartisan),
            new Credit("SereinGram", "https://github.com/eltavine/SereinGram", R.string.SolarCreditSerein),
            new Credit("Ghostgram", "https://github.com/ichmagmaus111/GhostgramPC", R.string.SolarCreditGhostgram),
            new Credit("LuxuryGram", "https://github.com/GofMan5/LuxuryGram", R.string.SolarCreditLuxury),
            new Credit("Kotatogram", "https://github.com/kotatogram/kotatogram-desktop", R.string.SolarCreditKotatogram),
            new Credit("entinyGram / Donutgram", "https://github.com/entaytion/entinyGram", R.string.SolarCreditEntinygram),
            new Credit("64Gram / NFGram", "https://github.com/TDesktop-x64/tdesktop", R.string.SolarCreditNFGram),
            new Credit("decoder-dev/Telegram-iOS", "https://github.com/decoder-dev/Telegram-iOS", R.string.SolarCreditDecoder),
            new Credit("Nagram", "https://github.com/NextAlone/Nagram", 0),
            new Credit("NekoX", "https://github.com/NekoX-Dev/NekoX", 0),
            new Credit("Nekogram", "https://github.com/Nekogram/Nekogram", 0),
            new Credit("Cherrygram", "https://github.com/arsLan4k1390/Cherrygram", 0),
            new Credit("exteraGram", "https://github.com/exteraSquad/exteraGram", 0),
            new Credit("NotSoAndroidAyuGram", "https://github.com/Dr4iv3rNope/NotSoAndroidAyuGram", 0),
            new Credit("Nullgram", "https://github.com/qwq233/Nullgram", 0)
    };

    private int sourceCodeRow;
    private int datacenterStatusRow;
    private int infoRow;
    private int creditsStartRow;

    @Override
    protected void updateRows() {
        super.updateRows();

        sourceCodeRow = addRow();
        datacenterStatusRow = addRow();
        infoRow = addRow();
        creditsStartRow = rowCount;
        rowCount += CREDITS.length;
    }

    @Override
    protected String getActionBarTitle() {
        return getString(R.string.SolarCredits);
    }

    @Override
    protected void onItemClick(View view, int position, float x, float y) {
        if (position == sourceCodeRow) {
            Browser.openUrl(getParentActivity(), SOURCE_URL);
        } else if (position == datacenterStatusRow) {
            presentFragment(new DatacenterActivity(0));
        } else if (position >= creditsStartRow && position < creditsStartRow + CREDITS.length) {
            Browser.openUrl(getParentActivity(), CREDITS[position - creditsStartRow].url());
        }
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
            if (holder.itemView instanceof TextSettingsCell cell) {
                if (position == sourceCodeRow) {
                    cell.setTextAndValue(getString(R.string.SolarSourceCode), "GitHub", true);
                } else if (position == datacenterStatusRow) {
                    cell.setText(getString(R.string.DatacenterStatus), false);
                }
            } else if (holder.itemView instanceof TextInfoPrivacyCell cell) {
                cell.setText(getString(R.string.SolarCreditsInfo));
            } else if (holder.itemView instanceof TextDetailSettingsCell cell) {
                Credit credit = CREDITS[position - creditsStartRow];
                cell.setMultilineDetail(true);
                cell.setTextAndValue(credit.name(), credit.details() != 0 ? getString(credit.details()) : credit.url(), position + 1 < rowCount);
            }
        }

        @Override
        public int getItemViewType(int position) {
            if (position == infoRow) {
                return TYPE_INFO_PRIVACY;
            }
            return position >= creditsStartRow ? TYPE_DETAIL_SETTINGS : TYPE_SETTINGS;
        }
    }
}
