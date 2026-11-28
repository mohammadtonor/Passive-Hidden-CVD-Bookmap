package p;


import com.livecvd.settings.SettingsModel;
import p.Ae;

public final class Ak {
    public static boolean passesAgeFilter(Ae ae, long l, SettingsModel settingsModel) {
        if (ae == null || l <= 0L || settingsModel == null) {
            return false;
        }
        long l2 = ae.getAgeNs(l);
        double d = (double)l2 / 1.0E9;
        if (d < settingsModel.min_age_sec) {
            return false;
        }
        return !(d > settingsModel.max_age_sec);
    }

    public static double calculateAgeWeight(Ae ae, long l, SettingsModel settingsModel) {
        if (ae == null || l <= 0L || settingsModel == null) {
            return 1.0;
        }
        if (!settingsModel.age_weighting) {
            return 1.0;
        }
        long l2 = ae.getAgeNs(l);
        double d = (double)l2 / 1.0E9;
        double d2 = (d - settingsModel.min_age_sec) / (settingsModel.max_age_sec - settingsModel.min_age_sec);
        d2 = Math.max(0.0, Math.min(1.0, d2));
        return 1.0 + Math.log(1.0 + d2);
    }

    public static double getAgeSeconds(Ae ae, long l) {
        if (ae == null || l <= 0L) {
            return 0.0;
        }
        return (double)ae.getAgeNs(l) / 1.0E9;
    }
}

