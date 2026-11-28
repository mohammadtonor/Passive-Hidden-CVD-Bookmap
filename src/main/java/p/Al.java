package p;


import com.livecvd.settings.SettingsModel;
import p.A;
import p.Ae;

public final class Al {
    public static boolean passesDepthFilter(Ae ae, A a, long l, SettingsModel settingsModel) {
        long l2;
        boolean bl;
        if (ae == null || a == null || l <= 0L || settingsModel == null) {
            return false;
        }
        boolean bl2 = ae.isBuy();
        long l3 = ae.getPriceTicks();
        boolean bl3 = bl = bl2 ? a.isBestBidUsable(l, settingsModel) : a.isBestAskUsable(l, settingsModel);
        if (!bl) {
            return false;
        }
        long l4 = l2 = bl2 ? a.getBestBidTicks() : a.getBestAskTicks();
        if (settingsModel.only_best_bid_ask) {
            return l3 == l2;
        }
        long l5 = bl2 ? l2 - l3 : l3 - l2;
        if (l5 < 0L) {
            return false;
        }
        return l5 <= (long)settingsModel.levels_depth;
    }

    public static long getDistanceFromBest(Ae ae, A a, long l, SettingsModel settingsModel) {
        boolean bl;
        if (ae == null || a == null || l <= 0L || settingsModel == null) {
            return -1L;
        }
        boolean bl2 = ae.isBuy();
        long l2 = ae.getPriceTicks();
        boolean bl3 = bl = bl2 ? a.isBestBidUsable(l, settingsModel) : a.isBestAskUsable(l, settingsModel);
        if (!bl) {
            return -1L;
        }
        long l3 = bl2 ? a.getBestBidTicks() : a.getBestAskTicks();
        long l4 = bl2 ? l3 - l2 : l2 - l3;
        return l4;
    }
}


