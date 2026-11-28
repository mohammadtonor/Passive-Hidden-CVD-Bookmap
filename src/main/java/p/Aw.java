package p;

import java.awt.Color;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import com.livecvd.settings.SettingsModel;
import velox.api.layer1.messages.indicators.Layer1ApiUserMessageModifyIndicator;
import velox.api.layer1.simplified.Api;
import velox.api.layer1.simplified.IndicatorModifiable;

public final class Aw {
    private static final int PRIMARY_BID = 1;

    private static final int PRIMARY_ASK = 2;

    private static final int PRIMARY_NET = 4;

    private static final int PRIMARY_ALL = 7;

    private static final int ADD_FAILED = 0;

    private static final int ADD_SUCCEEDED = 1;

    private static final int ADD_SUPPRESSED = 2;

    private final Api api;

    private final String alias;

    private final Object registrationLock = new Object();

    private final Object publicationLock = new Object();

    private volatile IndicatorModifiable passiveBidIndicator;

    private volatile IndicatorModifiable passiveAskIndicator;

    private volatile IndicatorModifiable netIndicator;

    private volatile IndicatorModifiable zeroLineIndicator;

    private final AtomicBoolean registered = new AtomicBoolean(false);

    private final ConcurrentHashMap<IndicatorModifiable, Boolean> lastPointWasNaN = new ConcurrentHashMap<>();

    private volatile int appliedBidColor = Integer.MIN_VALUE;

    private volatile int appliedAskColor = Integer.MIN_VALUE;

    private volatile int appliedNetColor = Integer.MIN_VALUE;

    private volatile int appliedZeroColor = Integer.MIN_VALUE;

    private volatile long lastPublishedFrameNs = Long.MIN_VALUE;

    private volatile long lastValidFrameNs = Long.MIN_VALUE;

    private volatile long lastInvalidSeamKey = Long.MIN_VALUE;

    private volatile long lastEpochStartSequence = Long.MIN_VALUE;

    private volatile long invalidSeamPublicationCount;

    private volatile long epochStartPublicationCount;

    private volatile long completePrimaryPublicationCount;

    private volatile long duplicatePublicationSuppressionCount;

    private volatile long outOfOrderPublicationRejectCount;

    private volatile boolean publicationFailClosed;

    private volatile long partialPrimaryPublicationFailureCount;

    private volatile long publicationFailClosedRejectCount;

    private volatile long zeroLinePublicationFailureCount;

    private volatile long passiveBidPublicationFailureCount;

    private volatile long passiveAskPublicationFailureCount;

    private volatile long netPublicationFailureCount;

    private volatile long failedLogicalPublicationKey = Long.MIN_VALUE;

    private volatile String failedPublicationType = "NONE";

    private volatile int failedPrimarySeriesMask;

    private volatile int lastPrimarySuccessMask;

    private volatile int lastPrimaryAddedMask;

    private volatile long indicatorRegistrationAttemptCount;

    private volatile long indicatorRegistrationSuccessCount;

    private volatile long indicatorRegistrationFailureCount;

    private volatile long primaryPublicationAttemptCount;

    private volatile long primaryAddPointSuccessCount;

    private volatile long primaryAddPointFailureCount;

    private volatile long primaryAddPointSuppressedCount;

    private volatile long lastAttemptedPublicationNs = Long.MIN_VALUE;

    private volatile long lastSuccessfulPublicationNs = Long.MIN_VALUE;

    private volatile long lastValidPublicationNs = Long.MIN_VALUE;

    private volatile long publicationGeneration = 1L;

    private volatile long previousGenerationLastPublishedFrameNs = Long.MIN_VALUE;

    private volatile boolean generationHasCompletedPublication;

    private volatile long lowerTimestampGenerationAttemptCount;

    private volatile long lowerTimestampApiRejectCount;

    public Aw(Api paramApi, String paramString) {
        if (paramApi == null)
            throw new IllegalArgumentException("Api must not be null");
        this.api = paramApi;
        this.alias = (paramString == null) ? "unknown" : paramString;
    }

    public void beginPublicationGeneration(long paramLong) {
        synchronized (this.publicationLock) {
            if (paramLong <= 0L)
                throw new IllegalArgumentException("Publication generation must be positive");
            if (paramLong < this.publicationGeneration)
                throw new IllegalArgumentException("Publication generation cannot regress");
            if (paramLong == this.publicationGeneration)
                return;
            this.previousGenerationLastPublishedFrameNs = this.lastPublishedFrameNs;
            this.publicationGeneration = paramLong;
            this.lastPublishedFrameNs = Long.MIN_VALUE;
            this.lastValidFrameNs = Long.MIN_VALUE;
            this.lastInvalidSeamKey = Long.MIN_VALUE;
            this.lastEpochStartSequence = Long.MIN_VALUE;
            this.lastAttemptedPublicationNs = Long.MIN_VALUE;
            this.lastSuccessfulPublicationNs = Long.MIN_VALUE;
            this.lastValidPublicationNs = Long.MIN_VALUE;
            this.generationHasCompletedPublication = false;
        }
    }

    public void registerIndicatorsOnce(SettingsModel paramSettingsModel) {
        if (this.registered.get()) {
            if (this.zeroLineIndicator == null)
                synchronized (this.registrationLock) {
                    if (this.zeroLineIndicator == null)
                        this.zeroLineIndicator = register("PC_CVD Zero");
                }
            applyVisualSettings(paramSettingsModel);
            return;
        }
        synchronized (this.registrationLock) {
            if (this.passiveBidIndicator == null)
                this.passiveBidIndicator = register("Bid Passive");
            if (this.passiveAskIndicator == null)
                this.passiveAskIndicator = register("Ask Passive");
            if (this.netIndicator == null)
                this.netIndicator = register("Net Passive CVD");
            if (this.zeroLineIndicator == null)
                this.zeroLineIndicator = register("Zero");
            boolean bool = (this.passiveBidIndicator != null && this.passiveAskIndicator != null && this.netIndicator != null) ? true : false;
            this.registered.set(bool);
            if (bool)
                applyVisualSettings(paramSettingsModel);
        }
    }

    private IndicatorModifiable register(String paramString) {
        String str = paramString + " [" + paramString + "]";
        this.indicatorRegistrationAttemptCount = saturatingIncrement(this.indicatorRegistrationAttemptCount);
        try {
            IndicatorModifiable indicatorModifiable = this.api.registerIndicatorModifiable(str, Layer1ApiUserMessageModifyIndicator.GraphType.BOTTOM);
            if (indicatorModifiable == null) {
                this.indicatorRegistrationFailureCount = saturatingIncrement(this.indicatorRegistrationFailureCount);
            } else {
                this.indicatorRegistrationSuccessCount = saturatingIncrement(this.indicatorRegistrationSuccessCount);
            }
            return indicatorModifiable;
        } catch (Throwable throwable) {
            this.indicatorRegistrationFailureCount = saturatingIncrement(this.indicatorRegistrationFailureCount);
            System.err.println("SignalPlotter - Registration failed for " + str + ": " + throwable.getMessage());
            return null;
        }
    }

    public void applyVisualSettings(SettingsModel paramSettingsModel) {
        if (paramSettingsModel == null)
            return;
        applyColor(this.passiveBidIndicator, paramSettingsModel.pc_cvd_bull_color, 0);
        applyColor(this.passiveAskIndicator, paramSettingsModel.pc_cvd_bear_color, 1);
        applyColor(this.netIndicator, paramSettingsModel.pc_cvd_neutral_color, 2);
        applyColor(this.zeroLineIndicator, paramSettingsModel.zero_line_color, 3);
    }

    private void applyColor(IndicatorModifiable paramIndicatorModifiable, int paramInt1, int paramInt2) {
        if (paramIndicatorModifiable == null || appliedColor(paramInt2) == paramInt1)
            return;
        try {
            paramIndicatorModifiable.setColor(new Color(paramInt1, true));
            setAppliedColor(paramInt2, paramInt1);
        } catch (Throwable throwable) {
            System.err.println("SignalPlotter - Color update failed: " + throwable.getMessage());
        }
    }

    private int appliedColor(int paramInt) {

        return switch (paramInt) {
            case 0 -> this.appliedBidColor;
            case 1 -> this.appliedAskColor;
            case 2 -> this.appliedNetColor;
            default -> this.appliedZeroColor;
        };
    }

    private void setAppliedColor(int paramInt1, int paramInt2) {
        switch (paramInt1) {
            case 0:
                this.appliedBidColor = paramInt2;
                return;
            case 1:
                this.appliedAskColor = paramInt2;
                return;
            case 2:
                this.appliedNetColor = paramInt2;
                return;
        }
        this.appliedZeroColor = paramInt2;
    }

    public boolean isPlotDue(long paramLong, SettingsModel paramSettingsModel) {
        return (paramLong > 0L && paramSettingsModel != null && !this.publicationFailClosed);
    }

    public void plotValues(double paramDouble1, double paramDouble2, double paramDouble3, long paramLong, SettingsModel paramSettingsModel) {
        plotValuesIfAccepted(paramDouble1, paramDouble2, paramDouble3, paramLong, paramSettingsModel);
    }

    public boolean plotValuesIfAccepted(double paramDouble1, double paramDouble2, double paramDouble3, long paramLong, SettingsModel paramSettingsModel) {
        synchronized (this.publicationLock) {
            if (!preparePublication(paramLong, paramSettingsModel, "NORMAL", paramLong))
                return false;
            if (paramLong < this.lastPublishedFrameNs) {
                this.outOfOrderPublicationRejectCount++;
                return false;
            }
            boolean bool = Double.isFinite(paramDouble1) && Double.isFinite(paramDouble2) && Double.isFinite(paramDouble3);
            if (paramLong == this.lastValidFrameNs && bool) {
                this.duplicatePublicationSuppressionCount++;
                return false;
            }
            if (!bool && (!Double.isNaN(paramDouble1) || !Double.isNaN(paramDouble2) || !Double.isNaN(paramDouble3)))
                return false;
            applyVisualSettings(paramSettingsModel);
            boolean bool1 = isLowerTimestampGenerationStart(paramLong);
            if (bool1)
                this.lowerTimestampGenerationAttemptCount = saturatingIncrement(this.lowerTimestampGenerationAttemptCount);
            publishZeroLine(paramLong);
            String str = bool1 ? "GENERATION_LOWER_TIMESTAMP_API_REJECTION" : (bool ? "NORMAL" : "INVALID_NORMAL");
            boolean bool2 = publishPrimarySet(str, paramLong, paramLong, paramDouble2, paramDouble3, paramDouble1, false);
            if (!bool2 && bool1 && this.publicationFailClosed)
                this.lowerTimestampApiRejectCount = saturatingIncrement(this.lowerTimestampApiRejectCount);
            if (!bool2)
                return false;
            if (this.lastPrimaryAddedMask == 0) {
                this.duplicatePublicationSuppressionCount++;
                return false;
            }
            this.lastPublishedFrameNs = Math.max(this.lastPublishedFrameNs, paramLong);
            if (bool)
                this.lastValidFrameNs = paramLong;
            recordCompletePrimaryPublication(paramLong, bool);
            this.generationHasCompletedPublication = true;
            this.completePrimaryPublicationCount++;
            return true;
        }
    }

    public boolean plotInvalidSeam(long paramLong1, long paramLong2, SettingsModel paramSettingsModel) {
        synchronized (this.publicationLock) {
            if (paramLong2 <= 0L || paramLong2 == this.lastInvalidSeamKey) {
                this.duplicatePublicationSuppressionCount++;
                return false;
            }
            if (!preparePublication(paramLong1, paramSettingsModel, "INVALID_SEAM", paramLong2))
                return false;
            long l = paramLong1;
            if (l <= 0L || (this.lastPublishedFrameNs != Long.MIN_VALUE && l < this.lastPublishedFrameNs)) {
                this.outOfOrderPublicationRejectCount++;
                return false;
            }
            applyVisualSettings(paramSettingsModel);
            publishZeroLine(l);
            if (!publishPrimarySet("INVALID_SEAM", paramLong2, l, Double.NaN, Double.NaN, Double.NaN, true))
                return false;
            this.lastInvalidSeamKey = paramLong2;
            this.lastPublishedFrameNs = l;
            recordCompletePrimaryPublication(l, false);
            this.invalidSeamPublicationCount++;
            this.generationHasCompletedPublication = true;
            this.completePrimaryPublicationCount++;
            return true;
        }
    }

    public boolean plotEpochStart(double paramDouble1, double paramDouble2, double paramDouble3, long paramLong1, long paramLong2, SettingsModel paramSettingsModel) {
        synchronized (this.publicationLock) {
            if (paramLong2 <= 0L || paramLong2 == this.lastEpochStartSequence) {
                this.duplicatePublicationSuppressionCount++;
                return false;
            }
            if (!Double.isFinite(paramDouble1) || !Double.isFinite(paramDouble2) || !Double.isFinite(paramDouble3) || !preparePublication(paramLong1, paramSettingsModel, "EPOCH_START", paramLong2))
                return false;
            applyVisualSettings(paramSettingsModel);
            if (this.lastInvalidSeamKey != paramLong2) {
                long l1 = paramLong1;
                if (l1 <= 0L || (this.lastPublishedFrameNs != Long.MIN_VALUE && l1 < this.lastPublishedFrameNs)) {
                    this.outOfOrderPublicationRejectCount++;
                    return false;
                }
                publishZeroLine(l1);
                if (!publishPrimarySet("INVALID_SEAM", paramLong2, l1, Double.NaN, Double.NaN, Double.NaN, true))
                    return false;
                this.lastInvalidSeamKey = paramLong2;
                this.lastPublishedFrameNs = l1;
                recordCompletePrimaryPublication(l1, false);
                this.invalidSeamPublicationCount++;
                this.completePrimaryPublicationCount++;
            }
            long l = paramLong1;
            if (l <= 0L || (this.lastPublishedFrameNs != Long.MIN_VALUE && l < this.lastPublishedFrameNs)) {
                this.outOfOrderPublicationRejectCount++;
                return false;
            }
            publishZeroLine(l);
            if (!publishPrimarySet("EPOCH_START", paramLong2, l, paramDouble2, paramDouble3, paramDouble1, false))
                return false;
            this.lastPublishedFrameNs = l;
            this.lastValidFrameNs = paramLong1;
            recordCompletePrimaryPublication(l, true);
            this.lastEpochStartSequence = paramLong2;
            this.epochStartPublicationCount++;
            this.generationHasCompletedPublication = true;
            this.completePrimaryPublicationCount++;
            return true;
        }
    }

    public void plotValue(double paramDouble, long paramLong, SettingsModel paramSettingsModel) {
        plotValues(paramDouble, Double.NaN, Double.NaN, paramLong, paramSettingsModel);
    }

    private boolean preparePublication(long paramLong1, SettingsModel paramSettingsModel, String paramString, long paramLong2) {
        if (paramLong1 <= 0L || paramSettingsModel == null)
            return false;
        if (this.publicationFailClosed) {
            this.publicationFailClosedRejectCount++;
            return false;
        }
        if (!this.registered.get())
            registerIndicatorsOnce(paramSettingsModel);
        if (!this.registered.get()) {
            latchPrimaryFailure(paramString, paramLong2, 7, 0);
            return false;
        }
        return true;
    }

    private void publishZeroLine(long paramLong) {
        if (addPointStatus(this.zeroLineIndicator, paramLong, 0.0D, false) == 0)
            this.zeroLinePublicationFailureCount++;
    }

    private boolean publishPrimarySet(String paramString, long paramLong1, long paramLong2, double paramDouble1, double paramDouble2, double paramDouble3, boolean paramBoolean) {
        this.primaryPublicationAttemptCount = saturatingIncrement(this.primaryPublicationAttemptCount);
        this.lastAttemptedPublicationNs = paramLong2;
        int i = addPointStatus(this.passiveBidIndicator, paramLong2, paramDouble1, paramBoolean);
        int j = addPointStatus(this.passiveAskIndicator, paramLong2, paramDouble2, paramBoolean);
        int k = addPointStatus(this.netIndicator, paramLong2, paramDouble3, paramBoolean);
        accountPrimaryAddStatus(i);
        accountPrimaryAddStatus(j);
        accountPrimaryAddStatus(k);
        int m = 0;
        int n = 0;
        int i1 = 0;
        if (i == 0) {
            i1 |= 0x1;
        } else {
            m |= 0x1;
            if (i == 1)
                n |= 0x1;
        }
        if (j == 0) {
            i1 |= 0x2;
        } else {
            m |= 0x2;
            if (j == 1)
                n |= 0x2;
        }
        if (k == 0) {
            i1 |= 0x4;
        } else {
            m |= 0x4;
            if (k == 1)
                n |= 0x4;
        }
        this.lastPrimarySuccessMask = m;
        this.lastPrimaryAddedMask = n;
        if (i1 != 0) {
            if ((i1 & 0x1) != 0)
                this.passiveBidPublicationFailureCount++;
            if ((i1 & 0x2) != 0)
                this.passiveAskPublicationFailureCount++;
            if ((i1 & 0x4) != 0)
                this.netPublicationFailureCount++;
            latchPrimaryFailure(paramString, paramLong1, i1, m);
            return false;
        }
        if (n != 0 && n != 7) {
            latchPrimaryFailure(paramString, paramLong1, 0x7 ^ n, m);
            return false;
        }
        return (m == 7);
    }

    private void accountPrimaryAddStatus(int paramInt) {
        if (paramInt == 1) {
            this.primaryAddPointSuccessCount = saturatingIncrement(this.primaryAddPointSuccessCount);
        } else if (paramInt == 2) {
            this.primaryAddPointSuppressedCount = saturatingIncrement(this.primaryAddPointSuppressedCount);
        } else {
            this.primaryAddPointFailureCount = saturatingIncrement(this.primaryAddPointFailureCount);
        }
    }

    private void recordCompletePrimaryPublication(long paramLong, boolean paramBoolean) {
        this.lastSuccessfulPublicationNs = paramLong;
        if (paramBoolean)
            this.lastValidPublicationNs = paramLong;
    }

    private void latchPrimaryFailure(String paramString, long paramLong, int paramInt1, int paramInt2) {
        this.publicationFailClosed = true;
        this.partialPrimaryPublicationFailureCount++;
        this.failedPublicationType = (paramString == null) ? "UNKNOWN" : paramString;
        this.failedLogicalPublicationKey = paramLong;
        this.failedPrimarySeriesMask = paramInt1;
        this.lastPrimarySuccessMask = paramInt2;


    }

    private int addPointStatus(IndicatorModifiable paramIndicatorModifiable, long paramLong, double paramDouble, boolean paramBoolean) {
        if (paramIndicatorModifiable == null || paramLong <= 0L)
            return 0;
        boolean bool = Double.isNaN(paramDouble);
        if (!bool && !Double.isFinite(paramDouble))
            return 0;
        if (bool && !paramBoolean && Boolean.TRUE.equals(this.lastPointWasNaN.get(paramIndicatorModifiable)))
            return 2;
        try {
            paramIndicatorModifiable.addPoint(paramLong, paramDouble);
            this.lastPointWasNaN.put(paramIndicatorModifiable, Boolean.valueOf(bool));
            return 1;
        } catch (Throwable throwable) {
            System.err.println("SignalPlotter - Plot failed: " + throwable.getMessage());
            return 0;
        }
    }

    private static long saturatingIncrement(long paramLong) {
        return (paramLong == Long.MAX_VALUE) ? Long.MAX_VALUE : (paramLong + 1L);
    }

    private boolean isLowerTimestampGenerationStart(long paramLong) {
        return (!this.generationHasCompletedPublication && this.previousGenerationLastPublishedFrameNs != Long.MIN_VALUE && paramLong < this.previousGenerationLastPublishedFrameNs);
    }

    public long getLastPublishedFrameNs() {
        return this.lastPublishedFrameNs;
    }

    public long getLastValidFrameNs() {
        return this.lastValidFrameNs;
    }

    public long getLastInvalidSeamKey() {
        return this.lastInvalidSeamKey;
    }

    public long getLastEpochStartSequence() {
        return this.lastEpochStartSequence;
    }

    public long getInvalidSeamPublicationCount() {
        return this.invalidSeamPublicationCount;
    }

    public long getEpochStartPublicationCount() {
        return this.epochStartPublicationCount;
    }

    public long getCompletePrimaryPublicationCount() {
        return this.completePrimaryPublicationCount;
    }

    public long getDuplicatePublicationSuppressionCount() {
        return this.duplicatePublicationSuppressionCount;
    }

    public long getOutOfOrderPublicationRejectCount() {
        return this.outOfOrderPublicationRejectCount;
    }

    public boolean isPublicationFailClosed() {
        return this.publicationFailClosed;
    }

    public long getPartialPrimaryPublicationFailureCount() {
        return this.partialPrimaryPublicationFailureCount;
    }

    public long getPublicationFailClosedRejectCount() {
        return this.publicationFailClosedRejectCount;
    }

    public long getZeroLinePublicationFailureCount() {
        return this.zeroLinePublicationFailureCount;
    }

    public long getPassiveBidPublicationFailureCount() {
        return this.passiveBidPublicationFailureCount;
    }

    public long getPassiveAskPublicationFailureCount() {
        return this.passiveAskPublicationFailureCount;
    }

    public long getNetPublicationFailureCount() {
        return this.netPublicationFailureCount;
    }

    public long getFailedLogicalPublicationKey() {
        return this.failedLogicalPublicationKey;
    }

    public String getFailedPublicationType() {
        return this.failedPublicationType;
    }

    public int getFailedPrimarySeriesMask() {
        return this.failedPrimarySeriesMask;
    }

    public int getLastPrimarySuccessMask() {
        return this.lastPrimarySuccessMask;
    }

    public int getLastPrimaryAddedMask() {
        return this.lastPrimaryAddedMask;
    }

    public boolean arePrimaryIndicatorsRegistered() {
        return this.registered.get();
    }

    public String getIndicatorRegistrationStatus() {
        boolean bool = (this.passiveBidIndicator != null && this.passiveAskIndicator != null && this.netIndicator != null) ? true : false;
        return !bool ? ((this.indicatorRegistrationAttemptCount == 0L) ? "NOT_ATTEMPTED" : "PRIMARY_INCOMPLETE") : ((this.zeroLineIndicator == null) ? "PRIMARY_READY_ZERO_MISSING" : "PRIMARY_READY_ZERO_READY");
    }

    public long getIndicatorRegistrationAttemptCount() {
        return this.indicatorRegistrationAttemptCount;
    }

    public long getIndicatorRegistrationSuccessCount() {
        return this.indicatorRegistrationSuccessCount;
    }

    public long getIndicatorRegistrationFailureCount() {
        return this.indicatorRegistrationFailureCount;
    }

    public long getPrimaryPublicationAttemptCount() {
        return this.primaryPublicationAttemptCount;
    }

    public long getPrimaryAddPointSuccessCount() {
        return this.primaryAddPointSuccessCount;
    }

    public long getPrimaryAddPointFailureCount() {
        return this.primaryAddPointFailureCount;
    }

    public long getPrimaryAddPointSuppressedCount() {
        return this.primaryAddPointSuppressedCount;
    }

    public long getLastAttemptedPublicationNs() {
        return this.lastAttemptedPublicationNs;
    }

    public long getLastSuccessfulPublicationNs() {
        return this.lastSuccessfulPublicationNs;
    }

    public long getLastValidPublicationNs() {
        return this.lastValidPublicationNs;
    }

    public long getPublicationGeneration() {
        return this.publicationGeneration;
    }

    public long getPreviousGenerationLastPublishedFrameNs() {
        return this.previousGenerationLastPublishedFrameNs;
    }

    public long getLowerTimestampGenerationAttemptCount() {
        return this.lowerTimestampGenerationAttemptCount;
    }

    public long getLowerTimestampApiRejectCount() {
        return this.lowerTimestampApiRejectCount;
    }

    public void cleanup() {
        synchronized (this.publicationLock) {
            synchronized (this.registrationLock) {
                this.lastPointWasNaN.clear();
                this.passiveBidIndicator = null;
                this.passiveAskIndicator = null;
                this.netIndicator = null;
                this.zeroLineIndicator = null;
                this.appliedBidColor = Integer.MIN_VALUE;
                this.appliedAskColor = Integer.MIN_VALUE;
                this.appliedNetColor = Integer.MIN_VALUE;
                this.appliedZeroColor = Integer.MIN_VALUE;
                this.lastPublishedFrameNs = Long.MIN_VALUE;
                this.lastValidFrameNs = Long.MIN_VALUE;
                this.lastInvalidSeamKey = Long.MIN_VALUE;
                this.lastEpochStartSequence = Long.MIN_VALUE;
                this.invalidSeamPublicationCount = 0L;
                this.epochStartPublicationCount = 0L;
                this.completePrimaryPublicationCount = 0L;
                this.duplicatePublicationSuppressionCount = 0L;
                this.outOfOrderPublicationRejectCount = 0L;
                this.publicationFailClosed = false;
                this.partialPrimaryPublicationFailureCount = 0L;
                this.publicationFailClosedRejectCount = 0L;
                this.zeroLinePublicationFailureCount = 0L;
                this.passiveBidPublicationFailureCount = 0L;
                this.passiveAskPublicationFailureCount = 0L;
                this.netPublicationFailureCount = 0L;
                this.failedLogicalPublicationKey = Long.MIN_VALUE;
                this.failedPublicationType = "NONE";
                this.failedPrimarySeriesMask = 0;
                this.lastPrimarySuccessMask = 0;
                this.lastPrimaryAddedMask = 0;
                this.indicatorRegistrationAttemptCount = 0L;
                this.indicatorRegistrationSuccessCount = 0L;
                this.indicatorRegistrationFailureCount = 0L;
                this.primaryPublicationAttemptCount = 0L;
                this.primaryAddPointSuccessCount = 0L;
                this.primaryAddPointFailureCount = 0L;
                this.primaryAddPointSuppressedCount = 0L;
                this.lastAttemptedPublicationNs = Long.MIN_VALUE;
                this.lastSuccessfulPublicationNs = Long.MIN_VALUE;
                this.lastValidPublicationNs = Long.MIN_VALUE;
                this.publicationGeneration = 1L;
                this.previousGenerationLastPublishedFrameNs = Long.MIN_VALUE;
                this.generationHasCompletedPublication = false;
                this.lowerTimestampGenerationAttemptCount = 0L;
                this.lowerTimestampApiRejectCount = 0L;
                this.registered.set(false);
            }
        }
    }
}
