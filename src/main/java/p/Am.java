package p;

import com.livecvd.settings.SettingsModel;
import p.A;

public final class Am {
    private final A bboCache;

    public Am(A a) {
        if (a == null) {
            throw new IllegalArgumentException("BboStateCache must not be null");
        }
        this.bboCache = a;
    }

    public void onDepth(boolean bl, int n, int n2, long l) {
        if (l <= 0L) {
            return;
        }
        this.bboCache.onDepth(bl, n, n2, l);
    }

    public void onDepth(boolean bl, int n, int n2, long l, SettingsModel settingsModel) {
        if (l <= 0L || settingsModel == null) {
            return;
        }
        this.bboCache.onDepth(bl, n, n2, l, settingsModel);
    }

    public void onBbo(int n, int n2, int n3, int n4, long l) {
        if (l <= 0L) {
            return;
        }
        this.bboCache.onBbo(n, n2, n3, n4, l);
    }

    public void onBbo(int n, int n2, int n3, int n4, long l, SettingsModel settingsModel) {
        if (l <= 0L || settingsModel == null) {
            return;
        }
        this.bboCache.onBbo(n, n2, n3, n4, l, settingsModel);
    }

    public boolean isBestBidUsable(long l, SettingsModel settingsModel) {
        return this.bboCache.isBestBidUsable(l, settingsModel);
    }

    public boolean isBestAskUsable(long l, SettingsModel settingsModel) {
        return this.bboCache.isBestAskUsable(l, settingsModel);
    }

    public boolean hasUsableMbp(long l, SettingsModel settingsModel) {
        A.QuoteSnapshot a = this.bboCache.capture();
        return a.hasCompleteUsableQuote(l, settingsModel);
    }

    public void onRealtimeStart() {
        this.bboCache.invalidateForRealtime();
    }

    public A.QuoteSnapshot capture() {
        return this.bboCache.capture();
    }

    public void clear() {
        this.bboCache.clear();
    }
}

