
package com.livecvd.settings;

import velox.api.layer1.settings.StrategySettingsVersion;

import java.io.Serializable;

@StrategySettingsVersion(currentVersion = 1, compatibleVersions = {})
public final class SettingsModel implements Serializable, Cloneable {

    private static final long serialVersionUID = 4L;

    public int version = 6;

    public long updatePeriodNs = 80_000_000L;
    public long prunePeriodNs = 3_000_000_000L;

    public boolean computeHistorical = false;

    public long bestQuoteTtlNs = 2_000_000_000L;
    public long fillConfirmationWindowNs = 250_000_000L;
    public long mboFreshWindowNs = 5_000_000_000L;

    public double min_age_sec = 0.55;
    public double max_age_sec = 10.0;

    public boolean age_weighting = false;
    public boolean only_best_bid_ask = true;

    public int levels_depth = 1;

    public int pc_cvd_bull_color = -14244198;
    public int pc_cvd_bear_color = -1092784;
    public int pc_cvd_neutral_color = -13312;

    public int zero_line_color = 0x4DFFFFFF;

    public int bar_style = 1;

    public int maxMboOrders = 50_000;
    public long staleOrderAgeNs = 30_000_000_000L;

    public int maxPendingDecreaseEvents = 50_000;
    public int maxTradeReferences = 100_000;

    public int tradeCleanupBudgetPerMaintenance = 10_000;
    public int orderMaintenanceInspectionBudget = 10_000;

    public void clamp() {

        version = clampInt(version, 1, 10_000);

        updatePeriodNs = clampLong(
                updatePeriodNs, 10_000_000L, 1_000_000_000L);

        prunePeriodNs = clampLong(
                prunePeriodNs, 100_000_000L, 60_000_000_000L);

        bestQuoteTtlNs = clampLong(
                bestQuoteTtlNs, 100_000_000L, 30_000_000_000L);

        fillConfirmationWindowNs = clampLong(
                fillConfirmationWindowNs, 10_000_000L, 2_000_000_000L);

        mboFreshWindowNs = clampLong(
                mboFreshWindowNs, 100_000_000L, 60_000_000_000L);

        min_age_sec = clampDouble(min_age_sec, 0.0, 60.0);
        max_age_sec = clampDouble(max_age_sec, 0.0, 300.0);

        if (min_age_sec > max_age_sec) {
            double temp = min_age_sec;
            min_age_sec = max_age_sec;
            max_age_sec = temp;
        }

        levels_depth = clampInt(levels_depth, 1, 5);

        bar_style = 1;

        maxMboOrders = clampInt(maxMboOrders, 1_000, 500_000);

        staleOrderAgeNs = clampLong(
                staleOrderAgeNs, 1_000_000_000L, 3_600_000_000_000L);

        maxPendingDecreaseEvents = clampInt(
                maxPendingDecreaseEvents, 1_000, 1_000_000);

        maxTradeReferences = clampInt(
                maxTradeReferences, 1_000, 1_000_000);

        tradeCleanupBudgetPerMaintenance = clampInt(
                tradeCleanupBudgetPerMaintenance, 100, 200_000);

        orderMaintenanceInspectionBudget = clampInt(
                orderMaintenanceInspectionBudget, 100, 200_000);

        pc_cvd_bull_color = normalizeArgb(
                pc_cvd_bull_color, -14244198);

        pc_cvd_bear_color = normalizeArgb(
                pc_cvd_bear_color, -1092784);

        pc_cvd_neutral_color = normalizeArgb(
                pc_cvd_neutral_color, -7297874);

        zero_line_color = normalizeArgb(
                zero_line_color, 0x4DFFFFFF);
    }

    public void migrate() {
        if (version < 6) {
            bar_style = 1;
        }

        version = 6;
        clamp();
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static long clampLong(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clampDouble(
            double value, double min, double max) {

        if (!Double.isFinite(value)) {
            return min;
        }

        return Math.max(min, Math.min(max, value));
    }

    private static int normalizeArgb(int color, int defaultColor) {

        if (color == 0) {
            return defaultColor;
        }

        if ((color & 0xFF000000) == 0) {
            return color | 0xFF000000;
        }

        return color;
    }

    @Override
    public SettingsModel clone() {
        try {
            return (SettingsModel) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
}
