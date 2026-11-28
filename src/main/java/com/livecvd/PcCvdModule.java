package com.livecvd;


import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import p.Ap;
import p.Aq;
import com.livecvd.settings.SettingsModel;
import p.Ab;
import p.Aw;
import p.Av;
import p.Ac;
import p.Af;
import p.Ag;
import p.Aj;
import p.Am;
import p.An;
import p.Ao;
import velox.api.layer1.annotations.Layer1ApiVersion;
import velox.api.layer1.annotations.Layer1ApiVersionValue;
import velox.api.layer1.annotations.Layer1SimpleAttachable;
import velox.api.layer1.annotations.Layer1StrategyName;
import velox.api.layer1.data.InstrumentInfo;
import velox.api.layer1.data.TradeInfo;
import velox.api.layer1.simplified.Api;
import velox.api.layer1.simplified.BboListener;
import velox.api.layer1.simplified.CustomModule;
import velox.api.layer1.simplified.CustomSettingsPanelProvider;
import velox.api.layer1.simplified.DepthDataListener;
import velox.api.layer1.simplified.HistoricalModeListener;
import velox.api.layer1.simplified.InitialState;
import velox.api.layer1.simplified.MarketByOrderDepthDataListener;
import velox.api.layer1.simplified.SnapshotEndListener;
import velox.api.layer1.simplified.TimeListener;
import velox.api.layer1.simplified.TradeDataListener;
import velox.gui.StrategyPanel;

@Layer1StrategyName("PC_CVD Professional")
@Layer1ApiVersion(Layer1ApiVersionValue.VERSION2)
@Layer1SimpleAttachable
public final class PcCvdModule implements CustomModule, CustomSettingsPanelProvider, TimeListener, DepthDataListener, MarketByOrderDepthDataListener, TradeDataListener, BboListener, SnapshotEndListener, HistoricalModeListener {
    private static final String RC1_EXECUTION_ID = "RC1-WINREADY-20260721-803739D8-RUNTIME-FIRST";

    private static final long CONTINUITY_DIAGNOSTIC_INTERVAL_NS = 5000000000L;

    private Api api;

    private InstrumentInfo info;

    private InitialState initialState;

    private String alias;

    private final Object settingsLock = new Object();

    private volatile SettingsModel settings;

    private Aq timeSync;

    private Ap marketEventSequencer;

    private Ab dataIntegrityMonitor;

    private Af orderTracker;

    private Ac fillAggregator;

    private p.A bboCache;

    private An mboRouter;

    private Ao tradeHandler;

    private Am bookHandler;

    private Aj calculator;

    private Aw plotter;

    private final Ag continuityTelemetry = new Ag();

    private volatile long lastDiagnosticsNs = 0L;

    private volatile String lastRuntimeDiagnostics = "";

    private volatile long lastHardContainmentSequence = Long.MIN_VALUE;

    private final AtomicLong olderFrameDiagnosticCount = new AtomicLong();

    private final AtomicReference<A> lifecycle = new AtomicReference<>(A.NEW);

    private final Object lifecycleLock = new Object();

    private final ReentrantReadWriteLock lifecycleBarrier = new ReentrantReadWriteLock();

    private final Lock lifecycleReadLock = this.lifecycleBarrier.readLock();

    private final Lock lifecycleWriteLock = this.lifecycleBarrier.writeLock();

    private final AtomicBoolean dirty = new AtomicBoolean(true);

    public void initialize(String paramString, InstrumentInfo paramInstrumentInfo, Api paramApi, InitialState paramInitialState) {
        if (paramApi == null)
            throw new IllegalArgumentException("api must not be null");
        if (!this.lifecycle.compareAndSet(A.NEW, A.INITIALIZED)) {
            logError("Invalid lifecycle transition: expected NEW", null);
            return;
        }
        this.alias = (paramString == null || paramString.trim().isEmpty()) ? "unknown" : paramString.trim();
        this.info = paramInstrumentInfo;
        this.api = paramApi;
        this.initialState = paramInitialState;
        SettingsModel settingsModel = loadSettings();
        publishSettings(settingsModel);
        this.timeSync = new Aq();
        this.marketEventSequencer = new Ap();
        this.dataIntegrityMonitor = new Ab();
        this.dataIntegrityMonitor.resetForGeneration(this.timeSync.getRuntimeGeneration());
        this.orderTracker = new Af(this.dataIntegrityMonitor);
        this.orderTracker.updateLifecycleSnapshot(this.timeSync.getRuntimeGeneration(), true);
        this.bboCache = new p.A();
        this.tradeHandler = new Ao(this.bboCache, this.marketEventSequencer, this.dataIntegrityMonitor);
        this.fillAggregator = new Ac(this.orderTracker, this.bboCache, this.tradeHandler, this.dataIntegrityMonitor);
        this.mboRouter = new An(this.orderTracker, this.fillAggregator, this.marketEventSequencer, this.dataIntegrityMonitor);
        this.bookHandler = new Am(this.bboCache);
        this.calculator = new Aj(this.fillAggregator, this.mboRouter, this.tradeHandler, this.dataIntegrityMonitor);
        this.plotter = new Aw(paramApi, paramString);
        long l = (paramInitialState != null) ? paramInitialState.getCurrentTime() : 0L;
        this.timeSync.setChartNowNs(l);
        this.plotter.beginPublicationGeneration(this.timeSync.getRuntimeGeneration());
        this.plotter.registerIndicatorsOnce(settingsModel);
        this.lifecycle.set(A.HISTORICAL);
        this.continuityTelemetry.beginGeneration(A.HISTORICAL.name(), settingsModel.computeHistorical, this.timeSync.getRuntimeGeneration());
        emitRuntimeDiagnosticsIfDue(l, settingsModel, true);
        markDirty();
    }

    public void onSnapshotEnd() {
        this.lifecycleReadLock.lock();
        try {
            if (!isRunning())
                return;
            if (this.dataIntegrityMonitor.blocksNormalMarketMutation())
                this.dataIntegrityMonitor.rejectUnprovenHardResyncSignal("BOOKMAP_ON_SNAPSHOT_END_WITHOUT_ATTEMPT_TOKEN", this.timeSync.getChartNowNs());
            markDirty();
        } finally {
            this.lifecycleReadLock.unlock();
        }
        afterMarketCallback();
    }

    public void onRealtimeStart() {
        this.lifecycleWriteLock.lock();
        try {
            if (this.lifecycle.get() != A.HISTORICAL) {
                logError("Invalid lifecycle transition: expected HISTORICAL", null);
                return;
            }
            synchronized (this.lifecycleLock) {
                long l1 = this.timeSync.getChartNowNs();
                long l2 = this.timeSync.beginNewGeneration(l1);
                this.plotter.beginPublicationGeneration(l2);
                this.dataIntegrityMonitor.advanceGenerationPreserveIssues(l2);
                this.orderTracker.updateLifecycleSnapshot(l2, false);
                if (this.dataIntegrityMonitor.blocksNormalMarketMutation())
                    this.dataIntegrityMonitor.rejectUnprovenHardResyncSignal("BOOKMAP_ON_REALTIME_START_WITHOUT_ATTEMPT_TOKEN", l1);
                this.bookHandler.onRealtimeStart();
                this.mboRouter.resetSourceFreshnessForRealtime();
                this.fillAggregator.resetLiveState();
                this.tradeHandler.clearRecentReferences();
                this.calculator.onRealtimeStartPreserveCumulative();
                this.lastDiagnosticsNs = 0L;
                this.lifecycle.set(A.REALTIME);
                SettingsModel settingsModel = snapshotSettings();
                this.continuityTelemetry.beginGeneration(A.REALTIME.name(), settingsModel.computeHistorical, l2);
                emitRuntimeDiagnosticsIfDue(l1, settingsModel, true);
                markDirty();
            }
        } finally {
            this.lifecycleWriteLock.unlock();
        }
    }

    public void stop() {
        this.lifecycleWriteLock.lock();
        try {
            A a = this.lifecycle.get();
            if (a == A.STOPPED || a == A.STOPPING)
                return;
            this.lifecycle.set(A.STOPPING);
            SettingsModel settingsModel = (this.settings == null) ? new SettingsModel() : snapshotSettings();
            this.continuityTelemetry.recordLifecycle(A.STOPPING.name(), settingsModel.computeHistorical, (this.timeSync == null) ? 1L : this.timeSync.getRuntimeGeneration());
            emitRuntimeDiagnosticsIfDue((this.timeSync == null) ? 0L : this.timeSync.getChartNowNs(), settingsModel, true);
            synchronized (this.lifecycleLock) {
                if (this.plotter != null)
                    this.plotter.cleanup();
                if (this.orderTracker != null)
                    this.orderTracker.clear();
                if (this.fillAggregator != null)
                    this.fillAggregator.clear();
                if (this.tradeHandler != null)
                    this.tradeHandler.clear();
                if (this.calculator != null)
                    this.calculator.clear();
                if (this.dataIntegrityMonitor != null && this.timeSync != null)
                    this.dataIntegrityMonitor.resetForGeneration(this.timeSync.getRuntimeGeneration());
                if (this.marketEventSequencer != null)
                    this.marketEventSequencer.reset();
                this.lastDiagnosticsNs = 0L;
                if (this.bboCache != null)
                    this.bboCache.clear();
                Api api = this.api;
                this.api = null;
                if (api != null)
                    try {
                        api.unload();
                    } catch (Throwable throwable) {
                        logError("Bookmap unload failed", throwable);
                    }
                this.lifecycle.set(A.STOPPED);
                this.continuityTelemetry.recordLifecycle(A.STOPPED.name(), settingsModel.computeHistorical, (this.timeSync == null) ? 1L : this.timeSync.getRuntimeGeneration());
            }
        } finally {
            this.lifecycleWriteLock.unlock();
        }
    }

    long olderFrameDiagnosticCountForDiagnostics() {
        return this.olderFrameDiagnosticCount.get();
    }

    private void incrementOlderFrameDiagnosticSaturating() {
        long l1;
        long l2;
        do {
            l1 = this.olderFrameDiagnosticCount.get();
            if (l1 == Long.MAX_VALUE)
                return;
            l2 = l1 + 1L;
        } while (!this.olderFrameDiagnosticCount.compareAndSet(l1, l2));
    }

    private boolean isRunning() {
        A a = this.lifecycle.get();
        return (a == A.HISTORICAL || a == A.REALTIME);
    }

    private boolean isHistorical() {
        return (this.lifecycle.get() == A.HISTORICAL);
    }

    private boolean hasHardIntegrityFailure() {
        return (this.dataIntegrityMonitor != null && this.dataIntegrityMonitor.blocksNormalMarketMutation());
    }

    private boolean rejectBlockedMarketMutation() {
        if (!hasHardIntegrityFailure())
            return false;
        this.dataIntegrityMonitor.recordSuppressedMarketMutation();
        return true;
    }

    private void consumeLocalRecoveryRequestCommand() {
        if (this.dataIntegrityMonitor == null || this.calculator == null || this.marketEventSequencer == null)
            return;

        long l = this.dataIntegrityMonitor.claimLocalRecoveryRequest();
        if (l == 0L)
            return;

        this.lifecycleWriteLock.lock();
        try {
            synchronized (this.lifecycleLock) {
                long l1 = Math.max(0L, this.timeSync.getChartNowNs());

                if (!isRunning() || this.dataIntegrityMonitor.blocksNormalMarketMutation()) {
                    this.dataIntegrityMonitor.rejectClaimedLocalRecoveryRequest(
                            l, "LOCAL_RECOVERY_NOT_ADMISSIBLE", l1);
                    return;
                }

                long l2 = this.calculator.getCommittedEpoch();

                if (l2 == Long.MAX_VALUE) {
                    this.dataIntegrityMonitor.rejectClaimedLocalRecoveryRequest(
                            l, "CUMULATIVE_EPOCH_EXHAUSTED", l1);
                    this.dataIntegrityMonitor.reportContractContradiction(
                            "CUMULATIVE_EPOCH_EXHAUSTED", l1);
                    return;
                }

                long l3 = l2 + 1L;
                long l4 = this.timeSync.getLastObservedFrameNs();

                this.marketEventSequencer.executeExclusiveBarrier(paramLong5 -> {

                    if (!this.dataIntegrityMonitor.beginLocalRecoveryValidation(
                            l, paramLong5, l4, l3, l1))
                        return;

                    this.fillAggregator.clearMatchingStateForRecovery();
                    this.tradeHandler.clearMatchingStateForRecovery();

                    Ab.Ac ac = this.dataIntegrityMonitor.snapshot();

                    if (!this.calculator.beginPendingRecoveryEpoch(
                            l3, paramLong5, l4, ac.recoverySequence))
                        this.dataIntegrityMonitor.failRecoveryValidation(
                                "PENDING_EPOCH_START_REJECTED", l1);

                    markDirty();
                });
            }
        } finally {
            this.lifecycleWriteLock.unlock();
        }
    }

    private void containHardStateOnce() {
        if (this.dataIntegrityMonitor == null || this.calculator == null || this.marketEventSequencer == null)
            return;

        Ab.Ac ac = this.dataIntegrityMonitor.snapshot();

        if (!ac.blocksNormalMarketMutation())
            return;

        if (ac.recoverySequence == this.lastHardContainmentSequence
                && this.calculator.getPendingEpoch() == 0L)
            return;

        this.lifecycleWriteLock.lock();
        try {
            synchronized (this.lifecycleLock) {
                Ab.Ac ac1 = this.dataIntegrityMonitor.snapshot();

                if (!ac1.blocksNormalMarketMutation())
                    return;

                this.marketEventSequencer.executeExclusiveBarrier(() -> {

                    if (this.calculator.getPendingEpoch() != 0L)
                        this.calculator.discardPendingRecoveryEpoch(
                                "HARD_STATE_DURING_PENDING_VALIDATION",
                                Math.max(0L, this.timeSync.getChartNowNs()));

                    this.lastHardContainmentSequence = ac1.recoverySequence;

                    markDirty();
                });
            }
        } finally {
            this.lifecycleWriteLock.unlock();
        }
    }

    private void afterMarketCallback() {
        consumeLocalRecoveryRequestCommand();
        containHardStateOnce();
    }

    private void publishFailClosedInvalid(long paramLong) {
        if (paramLong <= 0L || this.plotter == null || this.dataIntegrityMonitor == null)
            return;
        SettingsModel settingsModel = snapshotSettings();
        long l1 = this.timeSync.quantizeToFrame(paramLong, Math.max(1L, settingsModel.updatePeriodNs));
        Ab.Ac ac = this.dataIntegrityMonitor.snapshot();
        long l2 = (ac.recoverySequence > 0L) ? ac.recoverySequence : 1L;
        this.continuityTelemetry.recordPublicationAttempt(l1, "FAIL_CLOSED_INVALID_SEAM");
        boolean bool = this.plotter.plotInvalidSeam(l1, l2, settingsModel);
        this.continuityTelemetry.recordPublicationResult(l1, bool, false, bool ? "PUBLISHED_FAIL_CLOSED_INVALID_SEAM" : "REJECTED_FAIL_CLOSED_INVALID_SEAM");
        if (bool)
            this.timeSync.setLastPlotNs(l1);
    }

    public StrategyPanel[] getCustomSettingsPanels() {
        SettingsModel settingsModel = snapshotSettings();

        Av.A a = paramSettingsModel -> {
            if (paramSettingsModel == null)
                return false;

            SettingsModel validatedSettings = paramSettingsModel.clone();
            validatedSettings.migrate();
            validatedSettings.clamp();

            publishSettings(validatedSettings);

            this.continuityTelemetry.recordLifecycle(
                    ((A) this.lifecycle.get()).name(),
                    validatedSettings.computeHistorical,
                    (this.timeSync == null) ? 1L : this.timeSync.getRuntimeGeneration()
            );

            emitRuntimeDiagnosticsIfDue(
                    (this.timeSync == null) ? 0L : this.timeSync.getChartNowNs(),
                    validatedSettings,
                    true
            );

            if (!persistSettingsNow())
                return false;

            try {
                this.api.reload();
                return true;
            } catch (Throwable throwable) {
                logError("Module reload failed after settings apply", throwable);
                return false;
            }
        };

        Av av = new Av(settingsModel, a);
        return av.getCustomSettingsPanels();
    }

    public void onTimestamp(long paramLong) {
        if (paramLong <= 0L || !isRunning())
            return;
        this.continuityTelemetry.recordFeedEvent(paramLong);
        boolean bool = false;
        if (this.dataIntegrityMonitor.isRecoveryValidating()) {
            this.lifecycleWriteLock.lock();
            try {
                if (isRunning()) {
                    boolean[] arrayOfBoolean = { false };
                    this.marketEventSequencer.executeExclusiveBarrier(() -> {
                        if (!this.dataIntegrityMonitor.blocksNormalMarketMutation()) {
                            updateOnEvent(paramLong);
                            arrayOfBoolean[0] = true;
                        }
                    });
                    bool = arrayOfBoolean[0];
                }
            } finally {
                this.lifecycleWriteLock.unlock();
            }
        } else {
            this.lifecycleReadLock.lock();
            try {
                if (isRunning())
                    bool = this.marketEventSequencer.executeNonSerialMutation(() -> (isRunning() && !this.dataIntegrityMonitor.blocksNormalMarketMutation()), () -> updateOnEvent(paramLong));
            } finally {
                this.lifecycleReadLock.unlock();
            }
        }
        if (!bool && this.dataIntegrityMonitor.blocksNormalMarketMutation()) {
            this.dataIntegrityMonitor.recordSuppressedMarketMutation();
            publishFailClosedInvalid(paramLong);
        }
        afterMarketCallback();
        emitRuntimeDiagnosticsIfDue(paramLong, snapshotSettings(), false);
    }

    public void onDepth(boolean paramBoolean, int paramInt1, int paramInt2) {
        this.lifecycleReadLock.lock();
        try {
            if (!isRunning())
                return;

            SettingsModel settingsModel = this.settings;
            if (settingsModel == null)
                return;

            boolean bool = this.marketEventSequencer.executeNonSerialMutation(
                    () -> (isRunning() && !this.dataIntegrityMonitor.blocksNormalMarketMutation()),
                    () -> {
                        this.bookHandler.onDepth(
                                paramBoolean,
                                paramInt1,
                                paramInt2,
                                this.timeSync.getChartNowNs(),
                                settingsModel
                        );
                        markDirty();
                    }
            );

            if (!bool)
                this.dataIntegrityMonitor.recordSuppressedMarketMutation();

        } finally {
            this.lifecycleReadLock.unlock();
        }

        afterMarketCallback();
    }

    public void send(String paramString, boolean paramBoolean, int paramInt1, int paramInt2) {
        this.lifecycleReadLock.lock();
        try {
            if (!isRunning())
                return;
            SettingsModel settingsModel = this.settings;
            this.mboRouter.onSend(paramString, paramBoolean, paramInt1, paramInt2, this.timeSync.getChartNowNs(), settingsModel);
            markDirty();
        } finally {
            this.lifecycleReadLock.unlock();
        }
        afterMarketCallback();
    }

    public void replace(String paramString, int paramInt1, int paramInt2) {
        this.lifecycleReadLock.lock();
        try {
            if (!isRunning())
                return;
            SettingsModel settingsModel = this.settings;
            this.mboRouter.onReplace(paramString, paramInt1, paramInt2, this.timeSync.getChartNowNs(), settingsModel);
            markDirty();
        } finally {
            this.lifecycleReadLock.unlock();
        }
        afterMarketCallback();
    }

    public void cancel(String paramString) {
        this.lifecycleReadLock.lock();
        try {
            if (!isRunning())
                return;
            SettingsModel settingsModel = this.settings;
            this.mboRouter.onCancel(paramString, this.timeSync.getChartNowNs(), settingsModel);
            markDirty();
        } finally {
            this.lifecycleReadLock.unlock();
        }
        afterMarketCallback();
    }

    public void onTrade(double paramDouble, int paramInt, TradeInfo paramTradeInfo) {
        this.lifecycleReadLock.lock();
        try {
            if (!isRunning())
                return;
            this.tradeHandler.onTrade(paramDouble, paramInt, paramTradeInfo, this.timeSync.getChartNowNs(), this.info, this.settings);
            markDirty();
        } finally {
            this.lifecycleReadLock.unlock();
        }
        afterMarketCallback();
    }

    public void onBbo(int paramInt1, int paramInt2, int paramInt3, int paramInt4) {
        this.lifecycleReadLock.lock();
        try {
            if (!isRunning())
                return;

            SettingsModel settingsModel = this.settings;
            if (settingsModel == null)
                return;

            boolean bool = this.marketEventSequencer.executeNonSerialMutation(
                    () -> (isRunning() && !this.dataIntegrityMonitor.blocksNormalMarketMutation()),
                    () -> {
                        this.bookHandler.onBbo(
                                paramInt1,
                                paramInt2,
                                paramInt3,
                                paramInt4,
                                this.timeSync.getChartNowNs(),
                                settingsModel
                        );
                        markDirty();
                    }
            );

            if (!bool)
                this.dataIntegrityMonitor.recordSuppressedMarketMutation();

        } finally {
            this.lifecycleReadLock.unlock();
        }

        afterMarketCallback();
    }

    private void updateOnEvent(long paramLong) {
        if (paramLong <= 0L)
            return;

        this.lifecycleReadLock.lock();
        try {
            if (!isRunning())
                return;

            SettingsModel settingsModel = snapshotSettings();

            boolean bool = this.marketEventSequencer.executeNonSerialMutation(
                    () -> isRunning(),
                    () -> processFrameUnderSequencer(paramLong, settingsModel)
            );

            if (!bool)
                this.dataIntegrityMonitor.recordSuppressedMarketMutation();

        } finally {
            this.lifecycleReadLock.unlock();
        }
    }

    private void processFrameUnderSequencer(long paramLong, SettingsModel paramSettingsModel) {
        long l1 = Math.max(1L, paramSettingsModel.updatePeriodNs);
        long l2 = this.timeSync.quantizeToFrame(paramLong, l1);
        Aq.Aa aa = this.timeSync.observeFrame(l2);
        this.continuityTelemetry.recordObservedFrame(aa.frameNs, aa.generation);
        if (aa.decision == Aq.A.INVALID)
            return;
        if (aa.decision == Aq.A.OLDER_FRAME) {
            this.dataIntegrityMonitor.reportOutOfOrderFrame(aa.frameNs, aa.previousObservedFrameNs, paramLong);
            markDirty();
            incrementOlderFrameDiagnosticSaturating();
            return;
        }
        if (aa.decision == Aq.A.SAME_FRAME)
            return;
        this.timeSync.setChartNowNs(paramLong);
        boolean bool = false;
        this.fillAggregator.enterSequencerMutationContext();
        try {
            synchronized (this.lifecycleLock) {
                if (!isRunning())
                    return;
                if (this.timeSync.maintenanceDue(l2, paramSettingsModel.prunePeriodNs)) {
                    runMaintenance(l2, paramSettingsModel);
                    this.timeSync.setLastPruneNs(l2);
                }
                bool = claimDirty();
                if (bool || !isHistorical()) {
                    computeOnceAt(l2, paramSettingsModel);
                    this.timeSync.markFrameProcessed(l2);
                    this.continuityTelemetry.recordProcessedFrame(l2);
                }
                rearmPressureEpisodes(paramSettingsModel);
            }
        } catch (Throwable throwable) {
            if (bool)
                markDirty();
            logError("Frame update failed", throwable);
        } finally {
            this.fillAggregator.exitSequencerMutationContext();
        }
    }

    private void runMaintenance(long paramLong, SettingsModel paramSettingsModel) {
        int i = this.orderTracker.getOrderCount();
        int j = Math.max(0, i - paramSettingsModel.maxMboOrders);
        Ab.R1cReservationIdentity ab = (j > 0) ? this.dataIntegrityMonitor.reserveExactEpisodeIdentity("MBO_CAPACITY_DEBT_SETTING_REDUCTION", "MBO", "CAPACITY_DEBT_MAINTENANCE", paramLong, this.marketEventSequencer.getLastEventSerial(), "capacity=" + paramSettingsModel.maxMboOrders + ";size=" + i, this.orderTracker.getRuntimeGeneration(), this.tradeHandler.getContractGeneration(), this.orderTracker.isHistoricalMode(), paramSettingsModel.maxMboOrders, i, j) : null;
        if (j > 0 && ab == null)
            return;
        Af.Ad ad = this.orderTracker.maintainIndexed(paramLong, paramSettingsModel);
        if (ad.removed() > 0)
            this.dataIntegrityMonitor.recordSafeMboRemovalCount(ad.removed());
        if (ad.boundedWorkExhausted())
            this.dataIntegrityMonitor.recordBoundedWorkExhausted();
        if (j > 0 && ab != null) {
            this.dataIntegrityMonitor.finalizeIssueReservation(ab, 4L, true, "MBO_CAPACITY_DEBT_SETTING_REDUCTION", "PENDING_EPOCH_CLEARED", 0L, 0L, "NONE", paramLong, this.orderTracker.getRuntimeGeneration(), this.tradeHandler.getContractGeneration(), ad.promoted() + ad.removed(), ad.boundedWorkExhausted(), this.orderTracker.isHistoricalMode(), paramSettingsModel.maxMboOrders, i, this.orderTracker.getOrderCount(), j, ad.debtAtPassEnd(), "5b699f31236129849dee354bc6d8ef57e6b97f09e24f85f065c3a76af7095f22", "R1C-EVIDENCE-20260721-5B699F31-C973816A", "MBO_CAPACITY_DEBT_MAINTENANCE");
            return;
        }
        if (ad.hardFailure()) {
            String str = "MBO_NODE_VERSION_EXHAUSTED".equals(ad.reason()) ? "MBO_NODE_VERSION_EXHAUSTED" : "MBO_MAP_INDEX_INVARIANT_MISMATCH";
            Ab.A a = Ab.r1cIssueContract(str);
            Ab.R1cReservationIdentity ab1 = "EPISODE_AND_LOSS".equals(a.reservationClass()) ? this.dataIntegrityMonitor.reserveExactIssueIdentity(str, a.structure(), a.event(), paramLong, this.marketEventSequencer.getLastEventSerial(), "MAINTENANCE", this.orderTracker.getRuntimeGeneration(), this.tradeHandler.getContractGeneration(), this.orderTracker.isHistoricalMode(), paramSettingsModel.maxMboOrders, i, Math.max(0, i - paramSettingsModel.maxMboOrders)) : this.dataIntegrityMonitor.reserveExactEpisodeIdentity(str, a.structure(), a.event(), paramLong, this.marketEventSequencer.getLastEventSerial(), "MAINTENANCE", this.orderTracker.getRuntimeGeneration(), this.tradeHandler.getContractGeneration(), this.orderTracker.isHistoricalMode(), paramSettingsModel.maxMboOrders, i, Math.max(0, i - paramSettingsModel.maxMboOrders));
            if (ab1 != null)
                this.dataIntegrityMonitor.finalizeIssueReservation(ab1, a.causeMask(), a.hard(), str, a.epochBehavior(), 0L, 0L, "NONE", paramLong, this.orderTracker.getRuntimeGeneration(), this.tradeHandler.getContractGeneration(), ad.promoted(), ad.boundedWorkExhausted(), this.orderTracker.isHistoricalMode(), paramSettingsModel.maxMboOrders, i, this.orderTracker.getOrderCount(), 0, 0, "5b699f31236129849dee354bc6d8ef57e6b97f09e24f85f065c3a76af7095f22", "R1C-EVIDENCE-20260721-5B699F31-C973816A", "MBO_STALE_MAINTENANCE");
        }
    }

    private void rearmPressureEpisodes(SettingsModel paramSettingsModel) {
        if (!this.dataIntegrityMonitor.isHealthy())
            return;
        boolean bool1 = !this.dataIntegrityMonitor.hasActiveHardCause() ? true : false;
        boolean bool2 = !this.dataIntegrityMonitor.blocksNormalMarketMutation() ? true : false;
        int i = this.fillAggregator.getPendingDecreaseCount();
        this.dataIntegrityMonitor.rearmEpisodeIfEligible("PENDING", (i < Math.max(1, paramSettingsModel.maxPendingDecreaseEvents)), (i <= Math.max(1, paramSettingsModel.maxPendingDecreaseEvents)), bool2, bool1);
        int j = this.tradeHandler.getRetainedTradeCount();
        this.dataIntegrityMonitor.rearmEpisodeIfEligible("TRADE", (j < Math.max(1, paramSettingsModel.maxTradeReferences)), (j <= Math.max(1, paramSettingsModel.maxTradeReferences)), bool2, bool1);
        int k = this.orderTracker.getOrderCount();
        int m = Math.max(0, k - paramSettingsModel.maxMboOrders);
        this.dataIntegrityMonitor.rearmEpisodeIfEligible("MBO", (k < paramSettingsModel.maxMboOrders), (m == 0), bool2, bool1);
    }

    private void computeOnceAt(long paramLong, SettingsModel paramSettingsModel) {
        Aj.A a;
        if (paramSettingsModel == null || !isRunning())
            return;
        if (isHistorical() && !paramSettingsModel.computeHistorical) {
            this.continuityTelemetry.recordHistoricalDisabled(paramLong);
            return;
        }
        this.continuityTelemetry.recordCalculationAttempt(paramLong);
        try {
            a = this.calculator.compute(paramLong, paramSettingsModel);
        } catch (Throwable throwable) {
            this.continuityTelemetry.recordCalculationResult(paramLong, false, "CALCULATION_EXCEPTION_" + throwable.getClass().getSimpleName());
            throw throwable;
        }
        this.continuityTelemetry.recordCalculationResult(paramLong, a.valid, a.status);
        if (this.plotter.isPlotDue(paramLong, paramSettingsModel)) {
            boolean bool;
            String str;
            if (a.valid && a.epochStart) {
                str = "EPOCH_START";
                this.continuityTelemetry.recordPublicationAttempt(paramLong, str);
                bool = this.plotter.plotEpochStart(a.netValue, a.passiveBidValue, a.passiveAskValue, paramLong, a.recoverySequence, paramSettingsModel);
            } else if (a.valid) {
                str = "NORMAL";
                this.continuityTelemetry.recordPublicationAttempt(paramLong, str);
                bool = this.plotter.plotValuesIfAccepted(a.netValue, a.passiveBidValue, a.passiveAskValue, paramLong, paramSettingsModel);
            } else {
                Ab.Ac ac = this.dataIntegrityMonitor.snapshot();
                if (!ac.isOutputUsable()) {
                    str = "INVALID_SEAM";
                    this.continuityTelemetry.recordPublicationAttempt(paramLong, str);
                    long l = (ac.recoverySequence > 0L) ? ac.recoverySequence : 1L;
                    bool = this.plotter.plotInvalidSeam(paramLong, l, paramSettingsModel);
                } else {
                    str = "INVALID_NORMAL";
                    this.continuityTelemetry.recordPublicationAttempt(paramLong, str);
                    bool = this.plotter.plotValuesIfAccepted(Double.NaN, Double.NaN, Double.NaN, paramLong, paramSettingsModel);
                }
            }
            this.continuityTelemetry.recordPublicationResult(paramLong, bool, (bool && a.valid), bool ? ("PUBLISHED_" + str) : ("REJECTED_" + str));
            if (bool)
                this.timeSync.setLastPlotNs(paramLong);
        } else {
            this.continuityTelemetry.recordPublicationSkipped(paramLong, this.plotter.isPublicationFailClosed() ? "PUBLICATION_FAIL_CLOSED" : "PLOT_NOT_DUE");
        }
    }

    private SettingsModel snapshotSettings() {
        synchronized (this.settingsLock) {
            SettingsModel settingsModel1 = (this.settings == null) ? new SettingsModel() : this.settings;
            SettingsModel settingsModel2 = settingsModel1.clone();
            settingsModel2.migrate();
            settingsModel2.clamp();
            return settingsModel2;
        }
    }

    private SettingsModel loadSettings() {
        SettingsModel settingsModel = null;
        if (this.api != null)
            try {
                settingsModel = (SettingsModel)this.api.getSettings(SettingsModel.class);
            } catch (Throwable throwable) {
                logError("Settings load failed", throwable);
            }
        if (settingsModel == null)
            settingsModel = new SettingsModel();
        settingsModel.migrate();
        settingsModel.clamp();
        return settingsModel;
    }

    private void publishSettings(SettingsModel paramSettingsModel) {
        if (paramSettingsModel == null)
            throw new IllegalArgumentException("validatedSettings");
        synchronized (this.settingsLock) {
            this.settings = paramSettingsModel;
        }
    }

    private boolean persistSettingsNow() {
        if (this.api == null)
            return false;
        SettingsModel settingsModel = snapshotSettings();
        try {
            this.api.setSettings(settingsModel);
            return true;
        } catch (Throwable throwable) {
            logError("Settings persistence failed", throwable);
            return false;
        }
    }

    private void markDirty() {
        this.dirty.set(true);
    }

    private boolean claimDirty() {
        return this.dirty.getAndSet(false);
    }

    public String getLastRuntimeDiagnosticsForDiagnostics() {
        return this.lastRuntimeDiagnostics;
    }

    public Ag.A getContinuitySnapshotForDiagnostics() {
        return this.continuityTelemetry.snapshot();
    }

    private void emitRuntimeDiagnosticsIfDue(long paramLong, SettingsModel paramSettingsModel, boolean paramBoolean) {
        if (paramSettingsModel == null || this.timeSync == null || this.plotter == null || this.dataIntegrityMonitor == null || this.mboRouter == null || this.tradeHandler == null)
            return;
        long l = (paramLong > 0L) ? paramLong : this.timeSync.getChartNowNs();
        this.continuityTelemetry.recordLifecycle(((A)this.lifecycle.get()).name(), paramSettingsModel.computeHistorical, this.timeSync.getRuntimeGeneration());
        Ab.Ac ac = this.dataIntegrityMonitor.snapshot();
        boolean bool1 = this.continuityTelemetry.evaluateFirstStop(paramSettingsModel.updatePeriodNs, this.plotter.arePrimaryIndicatorsRegistered(), this.plotter.isPublicationFailClosed(), this.plotter.getFailedPublicationType(), this.plotter.getFailedLogicalPublicationKey(), this.plotter.getFailedPrimarySeriesMask(), ac.status.name(), ac.activeCauseSet);
        if (!paramBoolean && !bool1 && !diagnosticIntervalElapsed(l))
            return;
        if (l > 0L)
            this.lastDiagnosticsNs = l;
        Ag.A a = this.continuityTelemetry.snapshot();
        boolean bool2 = this.mboRouter.isMboFresh(l, paramSettingsModel);
        String str = "executionId=RC1-WINREADY-20260721-803739D8-RUNTIME-FIRST;alias=" + diagnosticToken(this.alias) + ";lifecycle=" + a.lifecycleState() + ";computeHistorical=" + a.computeHistorical() + ";generation=" + a.runtimeGeneration() + ";lastFeed=" + diagnosticTimestamp(a.lastFeedEventNs()) + ";lastObserved=" + diagnosticTimestamp(a.lastObservedFrameNs()) + ";lastProcessed=" + diagnosticTimestamp(a.lastProcessedFrameNs()) + ";lastCalculated=" + diagnosticTimestamp(a.lastCalculatedFrameNs()) + ";lastValidCalculation=" + diagnosticTimestamp(a.lastValidCalculationNs()) + ";calculationStatus=" + diagnosticToken(a.lastCalculationStatus()) + ";lastAttemptedPublication=" + diagnosticTimestamp(a.lastAttemptedPublicationNs()) + ";lastSuccessfulPublication=" + diagnosticTimestamp(a.lastSuccessfulPublicationNs()) + ";lastValidPublication=" + diagnosticTimestamp(a.lastValidPublicationNs()) + ";plotterLastAttempt=" + diagnosticTimestamp(this.plotter.getLastAttemptedPublicationNs()) + ";plotterLastSuccess=" + diagnosticTimestamp(this.plotter.getLastSuccessfulPublicationNs()) + ";plotterLastValid=" + diagnosticTimestamp(this.plotter.getLastValidPublicationNs()) + ";registration=" + this.plotter.getIndicatorRegistrationStatus() + ";registrationAttempts=" + this.plotter.getIndicatorRegistrationAttemptCount() + ";registrationSuccess=" + this.plotter.getIndicatorRegistrationSuccessCount() + ";registrationFailure=" + this.plotter.getIndicatorRegistrationFailureCount() + ";publicationGeneration=" + this.plotter.getPublicationGeneration() + ";previousGenerationLastPublication=" + diagnosticTimestamp(this.plotter.getPreviousGenerationLastPublishedFrameNs()) + ";lowerTimestampGenerationAttempts=" + this.plotter.getLowerTimestampGenerationAttemptCount() + ";lowerTimestampApiRejects=" + this.plotter.getLowerTimestampApiRejectCount() + ";publicationFailClosed=" + this.plotter.isPublicationFailClosed() + ";failedPublicationType=" + diagnosticToken(this.plotter.getFailedPublicationType()) + ";failedPublicationKey=" + this.plotter.getFailedLogicalPublicationKey() + ";failedPublicationMask=" + this.plotter.getFailedPrimarySeriesMask() + ";outOfOrderFrames=" + this.timeSync.getOlderFrameCount() + ";sameFrames=" + this.timeSync.getSameFrameCount() + ";mboFresh=" + bool2 + ";lastMboTimestamp=" + diagnosticTimestamp(this.mboRouter.getLastMboEventNs()) + ";mboSeen=" + this.mboRouter.hasSeenMboSinceSourceReset() + ";tradePriceDomain=" + this.tradeHandler.getPriceDomain().name() + ";tradeAggressor=" + this.tradeHandler.getAggressorConvention().name() + ";tradeGeneration=" + this.tradeHandler.getContractGeneration() + ";lastTradeTimestamp=" + diagnosticTimestamp(this.tradeHandler.getLastTradeSeenNs()) + ";integrityState=" + ac.status.name() + ";integrityCause=" + diagnosticToken(ac.activeCauseSet) + ";integrityReason=" + diagnosticToken(ac.reason) + ";recoverySequence=" + ac.recoverySequence + ";nanSeams=" + this.plotter.getInvalidSeamPublicationCount() + ";primaryPublicationAttempts=" + this.plotter.getPrimaryPublicationAttemptCount() + ";primaryAddSuccess=" + this.plotter.getPrimaryAddPointSuccessCount() + ";primaryAddFailure=" + this.plotter.getPrimaryAddPointFailureCount() + ";primaryAddSuppressed=" + this.plotter.getPrimaryAddPointSuppressedCount() + ";completePrimaryPublications=" + this.plotter.getCompletePrimaryPublicationCount() + ";firstStopFeed=" + diagnosticTimestamp(a.firstContinuityStopFeedNs()) + ";firstStopFrame=" + diagnosticTimestamp(a.firstContinuityStopFrameNs()) + ";firstStopGeneration=" + a.firstContinuityStopGeneration() + ";firstStopReason=" + diagnosticToken(a.firstContinuityStopReason());
        this.lastRuntimeDiagnostics = str;
        System.out.println("[PC_CVD][CONTINUITY] " + str);
    }

    private boolean diagnosticIntervalElapsed(long paramLong) {
        if (this.lastDiagnosticsNs <= 0L || paramLong <= 0L || paramLong < this.lastDiagnosticsNs)
            return true;
        try {
            return (Math.subtractExact(paramLong, this.lastDiagnosticsNs) >= 5000000000L);
        } catch (ArithmeticException arithmeticException) {
            return true;
        }
    }

    private static long diagnosticTimestamp(long paramLong) {
        return (paramLong == Long.MIN_VALUE) ? 0L : paramLong;
    }

    private static String diagnosticToken(String paramString) {
        return (paramString == null || paramString.isBlank()) ? "NONE" : paramString.replace(';', ',').replace('\n', '_').replace('\r', '_').replace(' ', '_');
    }

    private void logError(String paramString, Throwable paramThrowable) {
        String str = (paramThrowable == null) ? "" : (": " + paramThrowable.getMessage());
        System.err.println("PcCvdModule - " + paramString + str);
    }

    public enum A {
        NEW, INITIALIZED, HISTORICAL, REALTIME, STOPPING, STOPPED;
    }
}
