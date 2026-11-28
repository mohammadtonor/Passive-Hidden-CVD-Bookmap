/*
 * Decompiled with CFR 0.152.
 */
package p;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class Ab {
    public static final long CAUSE_PENDING_DECREASE_OVERFLOW = 1L;
    public static final long CAUSE_TRADE_REFERENCE_OVERFLOW = 2L;
    public static final long CAUSE_INCOMPLETE_ORDER_BOOK = 4L;
    public static final long CAUSE_ACTIVE_ORDER_EVICTION = 8L;
    public static final long CAUSE_OUT_OF_ORDER_FRAME = 16L;
    public static final long CAUSE_ORDER_IDENTITY_REUSE = 32L;
    public static final long CAUSE_CONTRACT_GENERATION_MISMATCH = 64L;
    public static final long CAUSE_INVALID_EVENT_SERIAL = 128L;
    public static final long CAUSE_CONTRACT_CONTRADICTION = 256L;
    public static final String STATE_HEALTHY = "HEALTHY";
    public static final String STATE_QUARANTINED_RECOVERABLE = "QUARANTINED_RECOVERABLE";
    public static final String STATE_RESYNC_REQUIRED = "RESYNC_REQUIRED";
    public static final String STATE_RESYNC_IN_PROGRESS = "RESYNC_IN_PROGRESS";
    public static final String STATE_RECOVERY_VALIDATING = "RECOVERY_VALIDATING";
    public static final Set<String> R1C_ISSUE_MATRIX_REASONS = Set.of("MBO_SAFE_ZERO_REMOVAL", "PENDING_CAPACITY_EVIDENCE_LOSS", "TRADE_REFERENCE_CAPACITY_EVIDENCE_LOSS", "MBO_CAPACITY_ADMISSION_REJECTED_NO_SAFE_VICTIM", "MBO_CAPACITY_DEBT_SETTING_REDUCTION", "MBO_CAPACITY_INVARIANT_BREACH", "MBO_MAP_INDEX_INVARIANT_MISMATCH", "MBO_ACTIVE_AUTHORITATIVE_EVIDENCE_LOSS_DETECTED", "MBO_INSERTION_SEQUENCE_EXHAUSTED", "MBO_NODE_VERSION_EXHAUSTED", "LOSS_SEQUENCE_EXHAUSTED", "EPISODE_SEQUENCE_EXHAUSTED", "CONTRACT_GENERATION_EXHAUSTED", "ATTACHMENT_ORDINAL_EXHAUSTED", "PRICE_CONTRACT_VERIFIED_CONTRADICTION", "AGGRESSOR_CONTRACT_VERIFIED_CONTRADICTION", "CONTRACT_GENERATION_MISMATCH", "INVALID_EVENT_SERIAL", "MBO_STALE_AGE_TIME_INVARIANT", "MBO_ADMISSION_TRANSACTION_ABORTED_PARITY_MISMATCH");
    public static final Set<String> AUTHORIZED_R1C_ISSUE_REASONS = Set.of("PENDING_CAPACITY_EVIDENCE_LOSS", "TRADE_REFERENCE_CAPACITY_EVIDENCE_LOSS", "MBO_CAPACITY_ADMISSION_REJECTED_NO_SAFE_VICTIM", "MBO_CAPACITY_DEBT_SETTING_REDUCTION", "MBO_CAPACITY_INVARIANT_BREACH", "MBO_MAP_INDEX_INVARIANT_MISMATCH", "MBO_ACTIVE_AUTHORITATIVE_EVIDENCE_LOSS_DETECTED", "MBO_INSERTION_SEQUENCE_EXHAUSTED", "MBO_NODE_VERSION_EXHAUSTED", "LOSS_SEQUENCE_EXHAUSTED", "EPISODE_SEQUENCE_EXHAUSTED", "CONTRACT_GENERATION_EXHAUSTED", "ATTACHMENT_ORDINAL_EXHAUSTED", "PRICE_CONTRACT_VERIFIED_CONTRADICTION", "AGGRESSOR_CONTRACT_VERIFIED_CONTRADICTION", "CONTRACT_GENERATION_MISMATCH", "INVALID_EVENT_SERIAL", "MBO_STALE_AGE_TIME_INVARIANT", "MBO_ADMISSION_TRANSACTION_ABORTED_PARITY_MISMATCH");
    private static final Map<String, A> R1C_ISSUE_CONTRACTS = Ab.createIssueContracts();
    private static final long RECOVERABLE_CAUSE_MASK = 323L;
    private static final long HARD_CAUSE_MASK = 188L;
    private long activeCauseMask;
    private long archivedCauseMask;
    private String recoveryState = "HEALTHY";
    private long generation = 1L;
    private long recoverySequence;
    private long transitionCount;
    private long repeatedIssueCount;
    private long firstIssueNs;
    private long lastIssueNs;
    private String lastReason = "";
    private String lastTransitionId = "";
    private long lastTransitionNs;
    private long pendingBidDroppedQuantity;
    private long pendingAskDroppedQuantity;
    private long tradeBuyAggressorDroppedVolume;
    private long tradeSellAggressorDroppedVolume;
    private long activeOrderEvictionCount;
    private long outOfOrderFrameCount;
    private long lastOutOfOrderFrameNs;
    private long lastAcceptedFrameNs;
    private long contractGenerationMismatchCount;
    private long contractContradictionCount;
    private long invalidEventSerialCount;
    private long orderIdentityReuseCount;
    private long lifecycleGenerationChangeCount;
    private long suppressedPendingEvidenceCount;
    private long suppressedPendingQuantity;
    private long suppressedTradeEvidenceCount;
    private long suppressedTradeVolume;
    private long suppressedMarketMutationCount;
    private long localRecoveryAttemptCount;
    private long localRecoveryRequestCount;
    private long localRecoveryStartCount;
    private long localRecoveryRejectedCount;
    private long localRecoveryCommitCount;
    private long localRecoveryFailureCount;
    private long nextLocalRecoveryRequestId;
    private long pendingLocalRecoveryRequestId;
    private long claimedLocalRecoveryRequestId;
    private long activeLocalRecoveryRequestId;
    private long localRecoveryRequestCauseMask;
    private long localRecoveryRequestSequence;
    private long hardResyncAttemptCount;
    private long hardResyncRejectedWitnessCount;
    private long recoveryFailureCount;
    private long recoveredEpochCount;
    private long activeResyncAttemptToken;
    private long validationBoundarySerial;
    private long validationBoundaryFrameNs = Long.MIN_VALUE;
    private long pendingEpoch;
    private long committedEpoch = 1L;
    private long attachmentOrdinal = 1L;
    private long episodeSequence;
    private long lossSequence;
    private long reservationSequence;
    private long emergencyReservationSequence;
    private final Map<Long,R1cReservationIdentity> issueReservations = new HashMap<Long, R1cReservationIdentity>();
    private final Map<String, Long> activeEpisodeByStructure = new HashMap<String, Long>();
    private Aa lastIssueRecord;
    private long safeMboRemovalCount;
    private long safeTradeCleanupCount;
    private long boundedWorkExhaustedCount;
    private long delayedFillMetadataSkippedVersionMismatchCount;

    private static Map<String, A> createIssueContracts() {
        LinkedHashMap<String, A> linkedHashMap = new LinkedHashMap<String, A>();
        Ab.addContract(linkedHashMap, "PENDING_CAPACITY_EVIDENCE_LOSS", "PENDING", "CAPACITY_ADMISSION", "LOSS", 1L, false, "reportPendingOverflow", "healthy-to-quarantine-pending", "EPISODE_AND_LOSS", "NEW_EPOCH_AFTER_ACCEPTED_RECOVERY");
        Ab.addContract(linkedHashMap, "TRADE_REFERENCE_CAPACITY_EVIDENCE_LOSS", "TRADE", "REFERENCE_ADMISSION", "LOSS", 2L, false, "reportTradeOverflow", "healthy-to-quarantine-trade", "EPISODE_AND_LOSS", "NEW_EPOCH_AFTER_ACCEPTED_RECOVERY");
        Ab.addContract(linkedHashMap, "MBO_CAPACITY_ADMISSION_REJECTED_NO_SAFE_VICTIM", "MBO", "SEND_REJECTION", "REJECTION", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "EPISODE_AND_LOSS", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "MBO_CAPACITY_DEBT_SETTING_REDUCTION", "MBO", "CAPACITY_DEBT_MAINTENANCE", "INVARIANT", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "EPISODE_ONLY", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "MBO_CAPACITY_INVARIANT_BREACH", "MBO", "CAPACITY_INVARIANT", "INVARIANT", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "EPISODE_ONLY", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "MBO_MAP_INDEX_INVARIANT_MISMATCH", "MBO", "MAP_INDEX_PARITY", "INVARIANT", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "EPISODE_ONLY", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "MBO_ACTIVE_AUTHORITATIVE_EVIDENCE_LOSS_DETECTED", "MBO", "ACTIVE_AUTHORITATIVE_EVIDENCE_LOSS", "LOSS", 12L, true, "reportActiveOrderEviction", "healthy-to-resync-active", "EPISODE_AND_LOSS", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "MBO_INSERTION_SEQUENCE_EXHAUSTED", "MBO", "INSERTION_SEQUENCE_EXHAUSTION", "REJECTION", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "EPISODE_AND_LOSS", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "MBO_NODE_VERSION_EXHAUSTED", "MBO", "NODE_VERSION_EXHAUSTION", "REJECTION", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "EPISODE_AND_LOSS", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "LOSS_SEQUENCE_EXHAUSTED", "PENDING_OR_TRADE_OR_MBO", "LOSS_SEQUENCE_EXHAUSTION", "INVARIANT", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "EPISODE_ONLY_NO_LOSS_ID", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "EPISODE_SEQUENCE_EXHAUSTED", "PENDING_OR_TRADE_OR_MBO", "EPISODE_SEQUENCE_EXHAUSTION", "INVARIANT", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "NONE", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "CONTRACT_GENERATION_EXHAUSTED", "CONTRACT", "GENERATION_EXHAUSTION", "INVARIANT", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "NONE", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "ATTACHMENT_ORDINAL_EXHAUSTED", "LIFECYCLE", "ATTACHMENT_ORDINAL_EXHAUSTION", "INVARIANT", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "NONE", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "PRICE_CONTRACT_VERIFIED_CONTRADICTION", "CONTRACT", "VERIFIED_PRICE_CONTRADICTION", "CONTRADICTION", 256L, false, "reportContractContradiction", "healthy-to-quarantine-contract", "NONE", "NEW_EPOCH_AFTER_ACCEPTED_RECOVERY");
        Ab.addContract(linkedHashMap, "AGGRESSOR_CONTRACT_VERIFIED_CONTRADICTION", "CONTRACT", "VERIFIED_AGGRESSOR_CONTRADICTION", "CONTRADICTION", 256L, false, "reportContractContradiction", "healthy-to-quarantine-contract", "NONE", "NEW_EPOCH_AFTER_ACCEPTED_RECOVERY");
        Ab.addContract(linkedHashMap, "CONTRACT_GENERATION_MISMATCH", "CONTRACT", "STALE_GENERATION", "MISMATCH", 64L, false, "reportContractGenerationMismatch", "healthy-to-quarantine-contract", "NONE", "NEW_EPOCH_AFTER_ACCEPTED_RECOVERY");
        Ab.addContract(linkedHashMap, "INVALID_EVENT_SERIAL", "SEQUENCER", "INVALID_EVENT_SERIAL", "INVALID", 128L, true, "reportInvalidEventSerial", "healthy-to-resync-older", "NONE", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "MBO_STALE_AGE_TIME_INVARIANT", "MBO", "STALE_AGE_TIME_INVARIANT", "INVARIANT", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "EPISODE_ONLY", "PENDING_EPOCH_CLEARED");
        Ab.addContract(linkedHashMap, "MBO_ADMISSION_TRANSACTION_ABORTED_PARITY_MISMATCH", "MBO", "ADMISSION_ABORT_PARITY", "INVARIANT", 4L, true, "reportIncompleteOrderBook", "healthy-to-resync-incomplete", "EPISODE_ONLY", "PENDING_EPOCH_CLEARED");
        if (linkedHashMap.size() != 19 || !linkedHashMap.keySet().equals(AUTHORIZED_R1C_ISSUE_REASONS)) {
            throw new ExceptionInInitializerError("R1C issue contract inventory");
        }
        return Collections.unmodifiableMap(linkedHashMap);
    }

    private static void addContract(Map<String, A> map, String string, String string2, String string3, String string4, long l, boolean bl, String string5, String string6, String string7, String string8) {
        A a = new A(string, string2, string3, string4, l, bl, string5, string6, string7, string8);
        if (map.put(string, a) != null) {
            throw new ExceptionInInitializerError("Duplicate issue contract " + string);
        }
    }

    public static Map<String, A> r1cIssueContracts() {
        return R1C_ISSUE_CONTRACTS;
    }

    public static A r1cIssueContract(String string) {
        return R1C_ISSUE_CONTRACTS.get(string);
    }

    public synchronized void resetForGeneration(long l) {
        if (l <= 0L) {
            throw new IllegalArgumentException("Generation must be positive");
        }
        this.generation = l;
        this.activeCauseMask = 0L;
        this.archivedCauseMask = 0L;
        this.recoveryState = STATE_HEALTHY;
        this.recoverySequence = 0L;
        this.transitionCount = 0L;
        this.repeatedIssueCount = 0L;
        this.firstIssueNs = 0L;
        this.lastIssueNs = 0L;
        this.lastReason = "";
        this.lastTransitionId = "";
        this.lastTransitionNs = 0L;
        this.pendingBidDroppedQuantity = 0L;
        this.pendingAskDroppedQuantity = 0L;
        this.tradeBuyAggressorDroppedVolume = 0L;
        this.tradeSellAggressorDroppedVolume = 0L;
        this.activeOrderEvictionCount = 0L;
        this.outOfOrderFrameCount = 0L;
        this.lastOutOfOrderFrameNs = 0L;
        this.lastAcceptedFrameNs = 0L;
        this.contractGenerationMismatchCount = 0L;
        this.contractContradictionCount = 0L;
        this.invalidEventSerialCount = 0L;
        this.orderIdentityReuseCount = 0L;
        this.lifecycleGenerationChangeCount = 0L;
        this.suppressedPendingEvidenceCount = 0L;
        this.suppressedPendingQuantity = 0L;
        this.suppressedTradeEvidenceCount = 0L;
        this.suppressedTradeVolume = 0L;
        this.suppressedMarketMutationCount = 0L;
        this.localRecoveryAttemptCount = 0L;
        this.localRecoveryRequestCount = 0L;
        this.localRecoveryStartCount = 0L;
        this.localRecoveryRejectedCount = 0L;
        this.localRecoveryCommitCount = 0L;
        this.localRecoveryFailureCount = 0L;
        this.nextLocalRecoveryRequestId = 0L;
        this.pendingLocalRecoveryRequestId = 0L;
        this.claimedLocalRecoveryRequestId = 0L;
        this.activeLocalRecoveryRequestId = 0L;
        this.localRecoveryRequestCauseMask = 0L;
        this.localRecoveryRequestSequence = 0L;
        this.hardResyncAttemptCount = 0L;
        this.hardResyncRejectedWitnessCount = 0L;
        this.recoveryFailureCount = 0L;
        this.recoveredEpochCount = 0L;
        this.activeResyncAttemptToken = 0L;
        this.validationBoundarySerial = 0L;
        this.validationBoundaryFrameNs = Long.MIN_VALUE;
        this.pendingEpoch = 0L;
        this.committedEpoch = 1L;
        this.attachmentOrdinal = 1L;
        this.episodeSequence = 0L;
        this.lossSequence = 0L;
        this.reservationSequence = 0L;
        this.emergencyReservationSequence = 0L;
        this.issueReservations.clear();
        this.activeEpisodeByStructure.clear();
        this.lastIssueRecord = null;
        this.safeMboRemovalCount = 0L;
        this.safeTradeCleanupCount = 0L;
        this.boundedWorkExhaustedCount = 0L;
        this.delayedFillMetadataSkippedVersionMismatchCount = 0L;
    }

    public synchronized void advanceGenerationPreserveIssues(long l) {
        if (l <= this.generation) {
            throw new IllegalArgumentException("Generation must increase");
        }
        this.generation = l;
        this.lifecycleGenerationChangeCount = Ab.saturatingAdd(this.lifecycleGenerationChangeCount, 1L);
        this.recordStatePreservingTransition(STATE_HEALTHY.equals(this.recoveryState) ? "healthy-lifecycle-generation-preserve" : "nonhealthy-lifecycle-generation-does-not-clear", 0L);
    }

    public synchronized void reportPendingOverflow(boolean bl, long l, long l2) {
        long l3 = Math.max(1L, l);
        if (bl) {
            this.pendingBidDroppedQuantity = Ab.saturatingAdd(this.pendingBidDroppedQuantity, l3);
        } else {
            this.pendingAskDroppedQuantity = Ab.saturatingAdd(this.pendingAskDroppedQuantity, l3);
        }
        this.applyIssue(1L, false, l2, "PENDING_DECREASE_OVERFLOW", "healthy-to-quarantine-pending");
    }

    public synchronized void reportTradeOverflow(boolean bl, long l, long l2) {
        long l3 = Math.max(1L, l);
        if (bl) {
            this.tradeBuyAggressorDroppedVolume = Ab.saturatingAdd(this.tradeBuyAggressorDroppedVolume, l3);
        } else {
            this.tradeSellAggressorDroppedVolume = Ab.saturatingAdd(this.tradeSellAggressorDroppedVolume, l3);
        }
        this.applyIssue(2L, false, l2, "TRADE_REFERENCE_OVERFLOW", "healthy-to-quarantine-trade");
    }

    public synchronized void reportIncompleteOrderBook(String string, long l) {
        this.applyIssue(4L, true, l, Ab.normalizeReason(string, "INCOMPLETE_ORDER_BOOK"), "healthy-to-resync-incomplete");
    }

    public synchronized void reportActiveOrderEviction(long l, long l2) {
        this.activeOrderEvictionCount = Ab.saturatingAdd(this.activeOrderEvictionCount, Math.max(1L, l));
        this.activeCauseMask |= 4L;
        this.archivedCauseMask |= 4L;
        this.applyIssue(12L, true, l2, "MBO_ACTIVE_AUTHORITATIVE_EVIDENCE_LOSS_DETECTED", "healthy-to-resync-active");
    }

    public synchronized void reportOutOfOrderFrame(long l, long l2, long l3) {
        this.outOfOrderFrameCount = Ab.saturatingAdd(this.outOfOrderFrameCount, 1L);
        this.lastOutOfOrderFrameNs = l;
        this.lastAcceptedFrameNs = l2;
        this.applyIssue(16L, true, l3, "OUT_OF_ORDER_FRAME_REQUIRES_GENERATION_RESET", "healthy-to-resync-older");
    }

    public synchronized void reportOrderIdentityReuse(String string, long l) {
        this.orderIdentityReuseCount = Ab.saturatingAdd(this.orderIdentityReuseCount, 1L);
        this.applyIssue(32L, true, l, Ab.normalizeReason(string, "ORDER_IDENTITY_REUSE"), "healthy-to-resync-older");
    }

    public synchronized void reportContractGenerationMismatch(long l, long l2, long l3) {
        this.contractGenerationMismatchCount = Ab.saturatingAdd(this.contractGenerationMismatchCount, 1L);
        this.applyIssue(64L, false, l3, "CONTRACT_GENERATION_MISMATCH", "healthy-to-quarantine-contract");
    }

    public synchronized void reportInvalidEventSerial(long l, long l2) {
        this.invalidEventSerialCount = Ab.saturatingAdd(this.invalidEventSerialCount, 1L);
        this.applyIssue(128L, true, l2, "INVALID_EVENT_SERIAL", "healthy-to-resync-older");
    }

    public synchronized void reportContractContradiction(String string, long l) {
        this.contractContradictionCount = Ab.saturatingAdd(this.contractContradictionCount, 1L);
        this.applyIssue(256L, false, l, Ab.normalizeReason(string, "CONTRACT_CONTRADICTION"), "healthy-to-quarantine-contract");
    }

    public synchronized void recordSuppressedPendingEvidence(long l) {
        this.suppressedPendingEvidenceCount = Ab.saturatingAdd(this.suppressedPendingEvidenceCount, 1L);
        this.suppressedPendingQuantity = Ab.saturatingAdd(this.suppressedPendingQuantity, Math.max(1L, l));
    }

    public synchronized void recordSuppressedTradeEvidence(long l) {
        this.suppressedTradeEvidenceCount = Ab.saturatingAdd(this.suppressedTradeEvidenceCount, 1L);
        this.suppressedTradeVolume = Ab.saturatingAdd(this.suppressedTradeVolume, Math.max(1L, l));
    }

    public synchronized void recordSuppressedMarketMutation() {
        this.suppressedMarketMutationCount = Ab.saturatingAdd(this.suppressedMarketMutationCount, 1L);
    }

    public synchronized long claimLocalRecoveryRequest() {
        if (this.pendingLocalRecoveryRequestId == 0L) {
            return 0L;
        }
        long l = this.pendingLocalRecoveryRequestId;
        this.pendingLocalRecoveryRequestId = 0L;
        if (!STATE_QUARANTINED_RECOVERABLE.equals(this.recoveryState) || !this.hasOnlyRecoverableActiveCauses()) {
            this.localRecoveryRejectedCount = Ab.saturatingAdd(this.localRecoveryRejectedCount, 1L);
            return 0L;
        }
        this.claimedLocalRecoveryRequestId = l;
        return l;
    }

    public synchronized void rejectClaimedLocalRecoveryRequest(long l, String string, long l2) {
        if (l <= 0L || l != this.claimedLocalRecoveryRequestId) {
            return;
        }
        this.claimedLocalRecoveryRequestId = 0L;
        this.localRecoveryRejectedCount = Ab.saturatingAdd(this.localRecoveryRejectedCount, 1L);
        this.recordIssue(l2, Ab.normalizeReason(string, "LOCAL_RECOVERY_REQUEST_REJECTED"));
    }

    public synchronized boolean beginLocalRecoveryValidation(long l, long l2, long l3, long l4, long l5) {
        this.localRecoveryAttemptCount = Ab.saturatingAdd(this.localRecoveryAttemptCount, 1L);
        if (l <= 0L || l != this.claimedLocalRecoveryRequestId || !STATE_QUARANTINED_RECOVERABLE.equals(this.recoveryState) || this.activeCauseMask == 0L || (this.activeCauseMask & 0xBCL) != 0L || (this.activeCauseMask & 0xFFFFFFFFFFFFFEBCL) != 0L || l2 < 0L || l4 <= this.committedEpoch) {
            this.localRecoveryRejectedCount = Ab.saturatingAdd(this.localRecoveryRejectedCount, 1L);
            this.localRecoveryFailureCount = Ab.saturatingAdd(this.localRecoveryFailureCount, 1L);
            this.claimedLocalRecoveryRequestId = 0L;
            this.transitionTo(STATE_RESYNC_REQUIRED, "quarantine-escalate-resync", l5);
            this.recoveryFailureCount = Ab.saturatingAdd(this.recoveryFailureCount, 1L);
            this.lastReason = "LOCAL_RECOVERY_GUARD_FAILED";
            return false;
        }
        this.activeLocalRecoveryRequestId = l;
        this.claimedLocalRecoveryRequestId = 0L;
        this.localRecoveryStartCount = Ab.saturatingAdd(this.localRecoveryStartCount, 1L);
        this.validationBoundarySerial = l2;
        this.validationBoundaryFrameNs = l3;
        this.pendingEpoch = l4;
        this.activeResyncAttemptToken = 0L;
        this.transitionTo(STATE_RECOVERY_VALIDATING, "quarantine-to-validation-local-epoch", l5);
        return true;
    }

    public synchronized boolean beginLocalRecoveryValidation(long l, long l2, long l3, long l4) {
        long l5 = this.claimLocalRecoveryRequest();
        return l5 != 0L && this.beginLocalRecoveryValidation(l5, l, l2, l3, l4);
    }

    public synchronized boolean hasPendingLocalRecoveryRequest() {
        return this.pendingLocalRecoveryRequestId != 0L;
    }

    public synchronized boolean beginHardResyncAttempt(long l, long l2, long l3) {
        this.hardResyncAttemptCount = Ab.saturatingAdd(this.hardResyncAttemptCount, 1L);
        if (!STATE_RESYNC_REQUIRED.equals(this.recoveryState) || l <= 0L || l2 < 0L) {
            this.repeatedIssueCount = Ab.saturatingAdd(this.repeatedIssueCount, 1L);
            return false;
        }
        this.cancelLocalRecoveryCommandForEscalation();
        this.activeResyncAttemptToken = l;
        this.validationBoundarySerial = l2;
        this.validationBoundaryFrameNs = Long.MIN_VALUE;
        this.pendingEpoch = 0L;
        this.transitionTo(STATE_RESYNC_IN_PROGRESS, "resync-required-to-in-progress", l3);
        return true;
    }

    synchronized boolean acceptBoundCompleteResyncWitnessForTestHarness(long l, long l2, long l3, long l4, long l5) {
        if (!STATE_RESYNC_IN_PROGRESS.equals(this.recoveryState) || l <= 0L || l != this.activeResyncAttemptToken || l2 != this.validationBoundarySerial || l4 <= this.committedEpoch) {
            this.hardResyncRejectedWitnessCount = Ab.saturatingAdd(this.hardResyncRejectedWitnessCount, 1L);
            return false;
        }
        this.validationBoundaryFrameNs = l3;
        this.pendingEpoch = l4;
        this.transitionTo(STATE_RECOVERY_VALIDATING, "in-progress-to-validation", l5);
        return true;
    }

    public synchronized void rejectUnprovenHardResyncSignal(String string, long l) {
        this.hardResyncRejectedWitnessCount = Ab.saturatingAdd(this.hardResyncRejectedWitnessCount, 1L);
        this.recordIssue(l, "UNPROVEN_HARD_RESYNC_SIGNAL:" + Ab.normalizeReason(string, "UNKNOWN"));
    }

    public synchronized void failHardResyncAttempt(String string, long l) {
        if (STATE_RESYNC_IN_PROGRESS.equals(this.recoveryState) || STATE_RECOVERY_VALIDATING.equals(this.recoveryState)) {
            this.recoveryFailureCount = Ab.saturatingAdd(this.recoveryFailureCount, 1L);
            this.pendingEpoch = 0L;
            this.activeResyncAttemptToken = 0L;
            this.transitionTo(STATE_RESYNC_REQUIRED, "in-progress-failure-to-required", l);
            this.recordIssue(l, Ab.normalizeReason(string, "HARD_RESYNC_FAILED"));
        }
    }

    public synchronized boolean commitRecoveryValidation(long l, long l2) {
        if (!STATE_RECOVERY_VALIDATING.equals(this.recoveryState) || l <= this.committedEpoch || l != this.pendingEpoch) {
            return false;
        }
        this.committedEpoch = l;
        this.pendingEpoch = 0L;
        this.activeResyncAttemptToken = 0L;
        this.activeCauseMask = 0L;
        this.recoveredEpochCount = Ab.saturatingAdd(this.recoveredEpochCount, 1L);
        if (this.activeLocalRecoveryRequestId != 0L) {
            this.localRecoveryCommitCount = Ab.saturatingAdd(this.localRecoveryCommitCount, 1L);
        }
        this.activeLocalRecoveryRequestId = 0L;
        this.transitionTo(STATE_HEALTHY, "validation-to-healthy-first-frame", l2);
        this.lastReason = "RECOVERED_NEW_EPOCH";
        this.validationBoundarySerial = 0L;
        this.validationBoundaryFrameNs = Long.MIN_VALUE;
        return true;
    }

    public synchronized void failRecoveryValidation(String string, long l) {
        if (!STATE_RECOVERY_VALIDATING.equals(this.recoveryState)) {
            return;
        }
        this.recoveryFailureCount = Ab.saturatingAdd(this.recoveryFailureCount, 1L);
        if (this.activeLocalRecoveryRequestId != 0L) {
            this.localRecoveryFailureCount = Ab.saturatingAdd(this.localRecoveryFailureCount, 1L);
        }
        this.activeLocalRecoveryRequestId = 0L;
        this.pendingEpoch = 0L;
        this.activeResyncAttemptToken = 0L;
        this.transitionTo(STATE_RESYNC_REQUIRED, "validation-new-issue-to-required", l);
        this.recordIssue(l, Ab.normalizeReason(string, "RECOVERY_VALIDATION_FAILED"));
    }

    public synchronized boolean acceptsValidationSerial(long l) {
        return !STATE_RECOVERY_VALIDATING.equals(this.recoveryState) || l > this.validationBoundarySerial;
    }

    public synchronized boolean isMatchingEvidenceRetentionAllowed() {
        return STATE_HEALTHY.equals(this.recoveryState) || STATE_RECOVERY_VALIDATING.equals(this.recoveryState);
    }

    public synchronized boolean isMatchingConsumptionAllowed() {
        return this.isMatchingEvidenceRetentionAllowed();
    }

    public synchronized boolean blocksNormalMarketMutation() {
        return STATE_RESYNC_REQUIRED.equals(this.recoveryState) || STATE_RESYNC_IN_PROGRESS.equals(this.recoveryState);
    }

    public synchronized boolean isHealthy() {
        return STATE_HEALTHY.equals(this.recoveryState);
    }

    public synchronized boolean isRecoveryValidating() {
        return STATE_RECOVERY_VALIDATING.equals(this.recoveryState);
    }

    public synchronized boolean isQuarantinedRecoverable() {
        return STATE_QUARANTINED_RECOVERABLE.equals(this.recoveryState);
    }

    public synchronized boolean hasOnlyRecoverableActiveCauses() {
        return this.activeCauseMask != 0L && (this.activeCauseMask & 0xBCL) == 0L && (this.activeCauseMask & 0xFFFFFFFFFFFFFEBCL) == 0L;
    }

    public synchronized boolean isOutputUsable() {
        return STATE_HEALTHY.equals(this.recoveryState) && this.activeCauseMask == 0L;
    }

    public synchronized long getValidationBoundarySerial() {
        return this.validationBoundarySerial;
    }

    public synchronized long getValidationBoundaryFrameNs() {
        return this.validationBoundaryFrameNs;
    }

    public synchronized long getCommittedEpoch() {
        return this.committedEpoch;
    }

    public synchronized long getPendingEpoch() {
        return this.pendingEpoch;
    }

    public synchronized boolean isHardResyncProductionSuccessAvailable() {
        return false;
    }

    public synchronized long getPendingLocalRecoveryRequestId() {
        return this.pendingLocalRecoveryRequestId;
    }

    public synchronized long getLocalRecoveryRequestCount() {
        return this.localRecoveryRequestCount;
    }

    public synchronized long getLocalRecoveryStartCount() {
        return this.localRecoveryStartCount;
    }

    public synchronized long getLocalRecoveryRejectedCount() {
        return this.localRecoveryRejectedCount;
    }

    public synchronized long getLocalRecoveryCommitCount() {
        return this.localRecoveryCommitCount;
    }

    public synchronized long getLocalRecoveryFailureCount() {
        return this.localRecoveryFailureCount;
    }

    public synchronized long getLocalRecoveryRequestCauseMask() {
        return this.localRecoveryRequestCauseMask;
    }

    public synchronized long getLocalRecoveryRequestSequence() {
        return this.localRecoveryRequestSequence;
    }

    public synchronized R1cReservationIdentity reserveIssueIdentity(String string, String string2, long l, long l2, String string3) {
        return this.reserveIdentity(string, string2, l, l2, string3, true, null, 0L, false, "LEGACY", "UNCHANGED", 0L, 0L, false, 0, 0, 0);
    }

    public synchronized R1cReservationIdentity reserveEpisodeIdentity(String string, String string2, long l, long l2, String string3) {
        return this.reserveIdentity(string, string2, l, l2, string3, false, null, 0L, false, "LEGACY", "UNCHANGED", 0L, 0L, false, 0, 0, 0);
    }

    public synchronized R1cReservationIdentity reserveExactIssueIdentity(String string, String string2, String string3, long l, long l2, String string4, long l3, long l4, boolean bl, int n, int n2, int n3) {
        return this.reserveExact(string, string2, string3, l, l2, string4, true, l3, l4, bl, n, n2, n3);
    }

    public synchronized R1cReservationIdentity reserveExactEpisodeIdentity(String string, String string2, String string3, long l, long l2, String string4, long l3, long l4, boolean bl, int n, int n2, int n3) {
        return this.reserveExact(string, string2, string3, l, l2, string4, false, l3, l4, bl, n, n2, n3);
    }

    private R1cReservationIdentity reserveExact(String string, String string2, String string3, long l, long l2, String string4, boolean bl, long l3, long l4, boolean bl2, int n, int n2, int n3) {
        boolean bl3;
        A a = Ab.requireIssueContract(string);
        if (!a.structure().equals(string2) || !a.event().equals(string3)) {
            throw new IllegalArgumentException("R1C_RESERVATION_ROW_MISMATCH:" + string);
        }
        boolean bl4 = "EPISODE_AND_LOSS".equals(a.reservationClass());
        boolean bl5 = bl3 = "EPISODE_ONLY".equals(a.reservationClass()) || "EPISODE_ONLY_NO_LOSS_ID".equals(a.reservationClass());
        if (bl4 && !bl || bl3 && bl || "NONE".equals(a.reservationClass())) {
            throw new IllegalArgumentException("R1C_RESERVATION_CLASS_MISMATCH:" + string);
        }
        return this.reserveIdentity(string2, string3, l, l2, string4, bl, string, a.causeMask(), a.hard(), a.reservationClass(), a.epochBehavior(), l3, l4, bl2, n, n2, n3);
    }

    private R1cReservationIdentity reserveIdentity(String string, String string2, long l, long l2, String string3, boolean bl, String string4, long l3, boolean bl2, String string5, String string6, long l4, long l5, boolean bl3, int n, int n2, int n3) {
        String string7 = Ab.normalizeReason(string, "UNKNOWN");
        boolean bl4 = !this.activeEpisodeByStructure.containsKey(string7);
        String string8 = null;
        if (this.reservationSequence == Long.MAX_VALUE) {
            string8 = "LOSS_SEQUENCE_EXHAUSTED";
        } else if (bl4 && this.episodeSequence == Long.MAX_VALUE) {
            string8 = "EPISODE_SEQUENCE_EXHAUSTED";
        } else if (bl && this.lossSequence == Long.MAX_VALUE) {
            string8 = "LOSS_SEQUENCE_EXHAUSTED";
        }
        if (string8 != null) {
            this.emitSequenceExhaustion(string8, string7, l, l2, string3, l4, l5, bl3, n, n2, n3);
            return null;
        }
        long l6 = bl4 ? this.episodeSequence + 1L : this.activeEpisodeByStructure.get(string7);
        long l7 = bl ? this.lossSequence + 1L : 0L;
        long l8 = ++this.reservationSequence;
        R1cReservationIdentity ab = new R1cReservationIdentity(
                l8, this.attachmentOrdinal, l6, l7,
                string7,
                Ab.normalizeReason(string2, "UNKNOWN_EVENT"),
                Math.max(0L, l),
                Math.max(0L, l2),
                Ab.normalizeReason(string3, "NONE"),
                bl4, bl, string4, l3, bl2, string5, string6,
                l4, l5, bl3,
                Math.max(0, n),
                Math.max(0, n2),
                Math.max(0, n3)
        );
        this.issueReservations.put(l8, ab);
        return ab;
    }

    private void emitSequenceExhaustion(String string, String string2, long l, long l2, String string3, long l3, long l4, boolean bl, int n, int n2, int n3) {
        A a = Ab.requireIssueContract(string);
        long l5 = --this.emergencyReservationSequence;
        boolean bl2 = "LOSS_SEQUENCE_EXHAUSTED".equals(string) && !this.activeEpisodeByStructure.containsKey(string2) && this.episodeSequence != Long.MAX_VALUE;
        long l6 = bl2 ? this.episodeSequence + 1L : this.activeEpisodeByStructure.getOrDefault(string2, 0L);
        R1cReservationIdentity ab = new R1cReservationIdentity(l5, this.attachmentOrdinal, l6, 0L, a.structure(), a.event(), Math.max(0L, l), Math.max(0L, l2), Ab.normalizeReason(string3, "NONE"), bl2, false, string, a.causeMask(), a.hard(), a.reservationClass(), a.epochBehavior(), l3, l4, bl, Math.max(0, n), Math.max(0, n2), Math.max(0, n3));
        this.issueReservations.put(l5, ab);
        this.finalizeIssueReservation(ab, a.causeMask(), a.hard(), string, a.epochBehavior(), 0L, 0L, "NONE", Math.max(0L, l), l3, l4, 0, false, bl, n, n2, n2, n3, n3, "R1C.0.4-SEQUENCE-EXHAUSTION", "R1C-EVIDENCE-20260721-5B699F31-C973816A", "SEQUENCE_EXHAUSTION");
    }

    public synchronized Aa emitExactIssueWithoutOwnerMutation(String string, long l, long l2, String string2, long l3, long l4, boolean bl, String string3, String string4, String string5) {
        A a = Ab.requireIssueContract(string);
        if (!"NONE".equals(a.reservationClass())) {
            throw new IllegalArgumentException("R1C_OWNER_RESERVATION_REQUIRED:" + string);
        }
        long l5 = this.reservationSequence == Long.MAX_VALUE ? (this.emergencyReservationSequence = this.emergencyReservationSequence - 1L) : (this.reservationSequence = this.reservationSequence + 1L);
        R1cReservationIdentity ab = new R1cReservationIdentity(l5, this.attachmentOrdinal, 0L, 0L, a.structure(), a.event(), Math.max(0L, l), Math.max(0L, l2), Ab.normalizeReason(string2, "NONE"), false, false, string, a.causeMask(), a.hard(), a.reservationClass(), a.epochBehavior(), l3, l4, bl, 0, 0, 0);
        this.issueReservations.put(l5, ab);
        return this.finalizeIssueReservation(ab, a.causeMask(), a.hard(), string, a.epochBehavior(), 0L, 0L, "NONE", l, l3, l4, 0, false, bl, 0, 0, 0, 0, 0, string3, string4, string5);
    }

    private static A requireIssueContract(String string) {
        A a = R1C_ISSUE_CONTRACTS.get(string);
        if (a == null) {
            throw new IllegalArgumentException("UNAUTHORIZED_R1C_ISSUE_REASON:" + string);
        }
        return a;
    }

    public synchronized void cancelIssueReservation(R1cReservationIdentity ab) {
        if (ab != null) {
            this.issueReservations.remove(ab.reservationId());
        }
    }

    public synchronized Aa finalizeIssueReservation(R1cReservationIdentity ab, long l, boolean bl, String string, String string2, long l2, long l3, String string3, long l4, long l5, long l6, int n, boolean bl2, boolean bl3, int n2, int n3, int n4, int n5, int n6, String string4, String string5, String string6) {
        if (!AUTHORIZED_R1C_ISSUE_REASONS.contains(string)) {
            throw new IllegalArgumentException("UNAUTHORIZED_R1C_ISSUE_REASON:" + string);
        }
        A a = Ab.requireIssueContract(string);
        if (ab == null || !ab.exactR1cContractBound()) {
            throw new IllegalStateException("R1C_EXACT_RESERVATION_REQUIRED:" + string);
        }
        if (!(string.equals(ab.expectedReason()) && l == ab.expectedCauseMask() && bl == ab.expectedHard() && a.structure().equals(ab.structure()) && a.event().equals(ab.event()) && a.reservationClass().equals(ab.expectedReservationClass()) && a.epochBehavior().equals(ab.expectedEpochBehavior()) && a.epochBehavior().equals(string2) && l == a.causeMask() && bl == a.hard())) {
            throw new IllegalStateException("R1C_ISSUE_MATRIX_CONTRACT_MISMATCH:" + string);
        }
        boolean bl4 = "EPISODE_AND_LOSS".equals(a.reservationClass());
        boolean bl5 = "NONE".equals(a.reservationClass());
        if (bl4 != ab.allocatesLossSequence() || bl5 && (ab.startsEpisode() || ab.allocatesLossSequence())) {
            throw new IllegalStateException("R1C_ISSUE_RESERVATION_CLASS_MISMATCH:" + string);
        }
        if (l5 != ab.runtimeGeneration() || l6 != ab.contractGeneration() || bl3 != ab.historicalMode() || Math.max(0, n2) != ab.capacity() || Math.max(0, n3) != ab.sizeBefore() || Math.max(0, n5) != ab.debtBefore()) {
            throw new IllegalStateException("R1C_ISSUE_CONTEXT_MISMATCH:" + string);
        }
        if ("MBO_CAPACITY_ADMISSION_REJECTED_NO_SAFE_VICTIM".equals(string) && !"NONE".equals(string3)) {
            throw new IllegalStateException("R1C_REJECTION_VICTIM_MUST_BE_NONE");
        }
        if (ab == null || this.issueReservations.remove(ab.reservationId()) == null || ab.attachmentOrdinal() != this.attachmentOrdinal) {
            throw new IllegalStateException("UNKNOWN_ISSUE_RESERVATION");
        }
        if (ab.startsEpisode() && ab.proposedEpisodeSequence() != this.episodeSequence + 1L) {
            throw new IllegalStateException("EPISODE_SEQUENCE_RESERVATION_MISMATCH");
        }
        if (ab.allocatesLossSequence() && ab.proposedLossSequence() != this.lossSequence + 1L) {
            throw new IllegalStateException("LOSS_SEQUENCE_RESERVATION_MISMATCH");
        }
        String string7 = this.recoveryState;
        if (ab.startsEpisode()) {
            this.episodeSequence = ab.proposedEpisodeSequence();
            this.activeEpisodeByStructure.put(ab.structure(), this.episodeSequence);
        }
        if (ab.allocatesLossSequence()) {
            this.lossSequence = ab.proposedLossSequence();
        }
        this.applyIssue(l, bl, l4, string, bl ? "r1c-hard-issue" : "r1c-recoverable-issue");
        String string8 = Ab.causeSet(l);
        this.lastIssueRecord = new Aa(ab.attachmentOrdinal(), ab.proposedEpisodeSequence(), ab.proposedLossSequence(), ab.structure(), ab.event(), a.safeOrLoss(), l, string8, Ab.normalizeReason(string, string8), a.hard() ? "HARD" : "RECOVERABLE", string7, this.recoveryState, ab.startsEpisode(), !ab.startsEpisode(), true, Ab.normalizeReason(string2, "UNCHANGED"), ab.triggerEventTimeNs(), ab.triggerEventSerial(), ab.triggerIdentity(), Math.max(0L, l2), Math.max(0L, l3), Ab.normalizeReason(string3, "NONE"), Math.max(0L, l4), l5, l6, this.recoverySequence, this.validationBoundarySerial, this.pendingEpoch, this.committedEpoch, "ATTACHMENT", "STRUCTURE", ab.allocatesLossSequence() ? "COMMITTED_EVENT" : "NONE", Math.max(0, n), bl2, bl3, Math.max(0, n2), Math.max(0, n3), Math.max(0, n4), Math.max(0, n5), Math.max(0, n6), Ab.normalizeReason(string4, "UNKNOWN"), Ab.normalizeReason(string5, "UNKNOWN"), Ab.normalizeReason(string6, "UNKNOWN"));
        return this.lastIssueRecord;
    }

    public synchronized boolean rearmEpisodeIfEligible(String string, boolean bl, boolean bl2, boolean bl3, boolean bl4) {
        if (!(string != null && !string.isEmpty() && STATE_HEALTHY.equals(this.recoveryState) && bl && bl2 && bl3 && bl4)) {
            return false;
        }
        return this.activeEpisodeByStructure.remove(string) != null;
    }

    public synchronized void rearmEpisode(String string) {
        this.rearmEpisodeIfEligible(string, true, true, true, (this.activeCauseMask & 0xBCL) == 0L);
    }

    public synchronized boolean hasActiveEpisode(String string) {
        return string != null && this.activeEpisodeByStructure.containsKey(string);
    }

    public synchronized boolean hasActiveHardCause() {
        return (this.activeCauseMask & 0xBCL) != 0L;
    }

    public synchronized long getActiveCauseMask() {
        return this.activeCauseMask;
    }

    public synchronized void recordPendingOverflowQuantity(boolean bl, long l) {
        long l2 = Math.max(1L, l);
        if (bl) {
            this.pendingBidDroppedQuantity = Ab.saturatingAdd(this.pendingBidDroppedQuantity, l2);
        } else {
            this.pendingAskDroppedQuantity = Ab.saturatingAdd(this.pendingAskDroppedQuantity, l2);
        }
    }

    public synchronized void recordTradeOverflowVolume(boolean bl, long l) {
        long l2 = Math.max(1L, l);
        if (bl) {
            this.tradeBuyAggressorDroppedVolume = Ab.saturatingAdd(this.tradeBuyAggressorDroppedVolume, l2);
        } else {
            this.tradeSellAggressorDroppedVolume = Ab.saturatingAdd(this.tradeSellAggressorDroppedVolume, l2);
        }
    }

    public synchronized void recordSafeMboRemoval() {
        this.recordSafeMboRemovalCount(1L);
    }

    public synchronized void recordSafeMboRemovalCount(long l) {
        this.safeMboRemovalCount = Ab.saturatingAdd(this.safeMboRemovalCount, Math.max(0L, l));
    }

    public synchronized void recordSafeTradeCleanup() {
        this.recordSafeTradeCleanupCount(1L);
    }

    public synchronized void recordSafeTradeCleanupCount(long l) {
        this.safeTradeCleanupCount = Ab.saturatingAdd(this.safeTradeCleanupCount, Math.max(0L, l));
    }

    public synchronized void recordBoundedWorkExhausted() {
        this.boundedWorkExhaustedCount = Ab.saturatingAdd(this.boundedWorkExhaustedCount, 1L);
    }

    public synchronized void recordDelayedFillMetadataSkippedVersionMismatch() {
        this.delayedFillMetadataSkippedVersionMismatchCount = Ab.saturatingAdd(this.delayedFillMetadataSkippedVersionMismatchCount, 1L);
    }

    public synchronized Aa getLastIssueRecord() {
        return this.lastIssueRecord;
    }

    public synchronized long getAttachmentOrdinal() {
        return this.attachmentOrdinal;
    }

    public synchronized long getEpisodeSequence() {
        return this.episodeSequence;
    }

    public synchronized long getLossSequence() {
        return this.lossSequence;
    }

    public synchronized long getSafeMboRemovalCount() {
        return this.safeMboRemovalCount;
    }

    public synchronized long getSafeTradeCleanupCount() {
        return this.safeTradeCleanupCount;
    }

    public synchronized long getBoundedWorkExhaustedCount() {
        return this.boundedWorkExhaustedCount;
    }

    public synchronized long getDelayedFillMetadataSkippedVersionMismatchCount() {
        return this.delayedFillMetadataSkippedVersionMismatchCount;
    }

    public synchronized void advanceAttachmentOrdinal() {
        if (this.attachmentOrdinal == Long.MAX_VALUE) {
            this.applyIssue(4L, true, 0L, "ATTACHMENT_ORDINAL_EXHAUSTED", "attachment-ordinal-exhausted");
            throw new IllegalStateException("ATTACHMENT_ORDINAL_EXHAUSTED");
        }
        ++this.attachmentOrdinal;
        this.episodeSequence = 0L;
        this.lossSequence = 0L;
        this.reservationSequence = 0L;
        this.emergencyReservationSequence = 0L;
        this.issueReservations.clear();
        this.activeEpisodeByStructure.clear();
        this.lastIssueRecord = null;
    }

    public synchronized Ac snapshot() {
        return new Ac(this.resolveStatus(), this.recoveryState, this.generation, this.activeCauseMask, this.archivedCauseMask, this.recoverySequence, this.transitionCount, this.repeatedIssueCount, this.firstIssueNs, this.lastIssueNs, this.lastReason, this.lastTransitionId, this.lastTransitionNs, this.pendingBidDroppedQuantity, this.pendingAskDroppedQuantity, this.tradeBuyAggressorDroppedVolume, this.tradeSellAggressorDroppedVolume, this.activeOrderEvictionCount, this.outOfOrderFrameCount, this.lastOutOfOrderFrameNs, this.lastAcceptedFrameNs, this.contractGenerationMismatchCount, this.contractContradictionCount, this.invalidEventSerialCount, this.orderIdentityReuseCount, this.lifecycleGenerationChangeCount, this.suppressedPendingEvidenceCount, this.suppressedPendingQuantity, this.suppressedTradeEvidenceCount, this.suppressedTradeVolume, this.suppressedMarketMutationCount, this.localRecoveryAttemptCount, this.localRecoveryRequestCount, this.localRecoveryStartCount, this.localRecoveryRejectedCount, this.localRecoveryCommitCount, this.localRecoveryFailureCount, this.pendingLocalRecoveryRequestId, this.claimedLocalRecoveryRequestId, this.localRecoveryRequestCauseMask, this.localRecoveryRequestSequence, this.hardResyncAttemptCount, this.hardResyncRejectedWitnessCount, this.recoveryFailureCount, this.recoveredEpochCount, this.activeResyncAttemptToken, this.validationBoundarySerial, this.validationBoundaryFrameNs, this.pendingEpoch, this.committedEpoch);
    }

    private void applyIssue(long l, boolean bl, long l2, String string, String string2) {
        boolean bl2 = (this.activeCauseMask & l) != 0L;
        this.activeCauseMask |= l;
        this.archivedCauseMask |= l;
        this.recordIssue(l2, string);
        if (bl) {
            this.cancelLocalRecoveryCommandForEscalation();
            if (!STATE_RESYNC_REQUIRED.equals(this.recoveryState)) {
                this.pendingEpoch = 0L;
                this.activeResyncAttemptToken = 0L;
                String string3 = string2;
                if (STATE_QUARANTINED_RECOVERABLE.equals(this.recoveryState)) {
                    string3 = "quarantine-escalate-resync";
                } else if (STATE_RECOVERY_VALIDATING.equals(this.recoveryState)) {
                    string3 = "validation-new-issue-to-required";
                } else if (STATE_RESYNC_IN_PROGRESS.equals(this.recoveryState)) {
                    string3 = "in-progress-failure-to-required";
                }
                this.transitionTo(STATE_RESYNC_REQUIRED, string3, l2);
            } else {
                this.repeatedIssueCount = Ab.saturatingAdd(this.repeatedIssueCount, 1L);
            }
            return;
        }
        if (STATE_HEALTHY.equals(this.recoveryState)) {
            this.transitionTo(STATE_QUARANTINED_RECOVERABLE, string2, l2);
            this.createLocalRecoveryRequest();
        } else if (STATE_RECOVERY_VALIDATING.equals(this.recoveryState) || STATE_RESYNC_IN_PROGRESS.equals(this.recoveryState)) {
            boolean bl3 = STATE_RESYNC_IN_PROGRESS.equals(this.recoveryState);
            this.cancelLocalRecoveryCommandForEscalation();
            this.pendingEpoch = 0L;
            this.activeResyncAttemptToken = 0L;
            this.recoveryFailureCount = Ab.saturatingAdd(this.recoveryFailureCount, 1L);
            this.transitionTo(STATE_RESYNC_REQUIRED, bl3 ? "in-progress-failure-to-required" : "validation-new-issue-to-required", l2);
        } else if (bl2 || STATE_QUARANTINED_RECOVERABLE.equals(this.recoveryState) || STATE_RESYNC_REQUIRED.equals(this.recoveryState)) {
            this.repeatedIssueCount = Ab.saturatingAdd(this.repeatedIssueCount, 1L);
            if (STATE_QUARANTINED_RECOVERABLE.equals(this.recoveryState) && !"quarantine-repeat-idempotent".equals(this.lastTransitionId)) {
                this.recordIdempotentTransition("quarantine-repeat-idempotent", l2);
            }
        }
    }

    private void createLocalRecoveryRequest() {
        if (this.pendingLocalRecoveryRequestId != 0L || this.claimedLocalRecoveryRequestId != 0L || this.activeLocalRecoveryRequestId != 0L) {
            return;
        }
        if (this.nextLocalRecoveryRequestId == Long.MAX_VALUE) {
            this.activeCauseMask |= 0x100L;
            this.archivedCauseMask |= 0x100L;
            this.transitionTo(STATE_RESYNC_REQUIRED, "quarantine-escalate-resync", this.lastIssueNs);
            this.lastReason = "LOCAL_RECOVERY_REQUEST_ID_EXHAUSTED";
            return;
        }
        ++this.nextLocalRecoveryRequestId;
        this.pendingLocalRecoveryRequestId = this.nextLocalRecoveryRequestId;
        this.localRecoveryRequestCauseMask = this.activeCauseMask;
        this.localRecoveryRequestSequence = this.recoverySequence;
        this.localRecoveryRequestCount = Ab.saturatingAdd(this.localRecoveryRequestCount, 1L);
    }

    private void cancelLocalRecoveryCommandForEscalation() {
        if (this.pendingLocalRecoveryRequestId != 0L || this.claimedLocalRecoveryRequestId != 0L) {
            this.localRecoveryRejectedCount = Ab.saturatingAdd(this.localRecoveryRejectedCount, 1L);
        }
        if (this.activeLocalRecoveryRequestId != 0L) {
            this.localRecoveryFailureCount = Ab.saturatingAdd(this.localRecoveryFailureCount, 1L);
        }
        this.pendingLocalRecoveryRequestId = 0L;
        this.claimedLocalRecoveryRequestId = 0L;
        this.activeLocalRecoveryRequestId = 0L;
    }

    private void recordIdempotentTransition(String string, long l) {
        this.transitionCount = Ab.saturatingAdd(this.transitionCount, 1L);
        this.lastTransitionId = string == null ? "" : string;
        this.lastTransitionNs = Math.max(0L, l);
    }

    private void recordStatePreservingTransition(String string, long l) {
        this.recoverySequence = Ab.saturatingAdd(this.recoverySequence, 1L);
        this.transitionCount = Ab.saturatingAdd(this.transitionCount, 1L);
        this.lastTransitionId = string == null ? "" : string;
        this.lastTransitionNs = Math.max(0L, l);
    }

    private void transitionTo(String string, String string2, long l) {
        if (string.equals(this.recoveryState)) {
            return;
        }
        this.recoveryState = string;
        this.recoverySequence = Ab.saturatingAdd(this.recoverySequence, 1L);
        this.transitionCount = Ab.saturatingAdd(this.transitionCount, 1L);
        this.lastTransitionId = string2 == null ? "" : string2;
        this.lastTransitionNs = Math.max(0L, l);
    }

    private Ad resolveStatus() {
        if ((this.activeCauseMask & 0xB8L) != 0L) {
            return Ad.RESYNC_REQUIRED;
        }
        if ((this.activeCauseMask & 4L) != 0L) {
            return Ad.INCOMPLETE_ORDER_BOOK;
        }
        if (STATE_RESYNC_REQUIRED.equals(this.recoveryState) || STATE_RESYNC_IN_PROGRESS.equals(this.recoveryState)) {
            return Ad.RESYNC_REQUIRED;
        }
        if (STATE_RECOVERY_VALIDATING.equals(this.recoveryState)) {
            return Ad.RECOVERY_VALIDATING;
        }
        if ((this.activeCauseMask & 2L) != 0L) {
            return Ad.DEGRADED_TRADE_OVERFLOW;
        }
        if ((this.activeCauseMask & 1L) != 0L) {
            return Ad.DEGRADED_PENDING_OVERFLOW;
        }
        if (this.activeCauseMask != 0L || STATE_QUARANTINED_RECOVERABLE.equals(this.recoveryState)) {
            return Ad.QUARANTINED_RECOVERABLE;
        }
        return Ad.OK;
    }

    private void recordIssue(long l, String string) {
        long l2 = Math.max(0L, l);
        if (this.firstIssueNs == 0L) {
            this.firstIssueNs = l2;
        }
        this.lastIssueNs = l2;
        this.lastReason = string == null ? "" : string;
    }

    private static String normalizeReason(String string, String string2) {
        return string == null || string.isEmpty() ? string2 : string;
    }

    private static String causeSet(long l) {
        if (l == 0L) {
            return "NONE";
        }
        StringBuilder stringBuilder = new StringBuilder();
        Ab.appendCause(stringBuilder, l, 1L, "PENDING_DECREASE_OVERFLOW");
        Ab.appendCause(stringBuilder, l, 2L, "TRADE_REFERENCE_OVERFLOW");
        Ab.appendCause(stringBuilder, l, 4L, "INCOMPLETE_ORDER_BOOK");
        Ab.appendCause(stringBuilder, l, 8L, "ACTIVE_ORDER_EVICTION");
        Ab.appendCause(stringBuilder, l, 16L, "OUT_OF_ORDER_FRAME");
        Ab.appendCause(stringBuilder, l, 32L, "ORDER_IDENTITY_REUSE");
        Ab.appendCause(stringBuilder, l, 64L, "CONTRACT_GENERATION_MISMATCH");
        Ab.appendCause(stringBuilder, l, 128L, "INVALID_EVENT_SERIAL");
        Ab.appendCause(stringBuilder, l, 256L, "CONTRACT_CONTRADICTION");
        return stringBuilder.toString();
    }

    private static void appendCause(StringBuilder stringBuilder, long l, long l2, String string) {
        if ((l & l2) == 0L) {
            return;
        }
        if (stringBuilder.length() > 0) {
            stringBuilder.append('|');
        }
        stringBuilder.append(string);
    }

    private static long saturatingAdd(long l, long l2) {
        if (l2 <= 0L) {
            return l;
        }
        if (l >= Long.MAX_VALUE - l2) {
            return Long.MAX_VALUE;
        }
        return l + l2;
    }

    public record A(String reason, String structure, String event, String safeOrLoss, long causeMask, boolean hard, String r1bMethod, String transition, String reservationClass, String epochBehavior) {
    }

    public record Aa(long attachmentOrdinal, long episodeSequence, long lossSequence, String structure, String event, String safeOrLoss, long causeMask, String causeName, String reason, String recoverableOrHard, String recoveryStateBefore, String recoveryStateAfter, boolean episodeStarted, boolean episodeReused, boolean identityReserved, String epochBehavior, long triggerEventTimeNs, long triggerEventSerial, String triggerIdentity, long victimEventTimeNs, long victimEventSerial, String victimIdentityOrNone, long operationNowNs, long runtimeGeneration, long contractGeneration, long recoverySequence, long validationBoundarySerial, long pendingEpoch, long committedEpoch, String attachmentScope, String episodeScope, String lossScope, int workUnits, boolean boundedWorkExhausted, boolean historicalMode, int capacity, int sizeBefore, int sizeAfter, int debtBefore, int debtAfter, String sourceSha256, String executionId, String invocationToken) {
    }



    public static final class Ac {
        public final Ad status;
        public final String recoveryState;
        public final long generation;
        public final long activeCauseMask;
        public final long archivedCauseMask;
        public final String activeCauseSet;
        public final String archivedCauseSet;
        public final long recoverySequence;
        public final long transitionCount;
        public final long repeatedIssueCount;
        public final long firstIssueNs;
        public final long lastIssueNs;
        public final String reason;
        public final String lastTransitionId;
        public final long lastTransitionNs;
        public final long pendingBidDroppedQuantity;
        public final long pendingAskDroppedQuantity;
        public final long tradeBuyAggressorDroppedVolume;
        public final long tradeSellAggressorDroppedVolume;
        public final long activeOrderEvictionCount;
        public final long outOfOrderFrameCount;
        public final long lastOutOfOrderFrameNs;
        public final long lastAcceptedFrameNs;
        public final long contractGenerationMismatchCount;
        public final long contractContradictionCount;
        public final long invalidEventSerialCount;
        public final long orderIdentityReuseCount;
        public final long lifecycleGenerationChangeCount;
        public final long suppressedPendingEvidenceCount;
        public final long suppressedPendingQuantity;
        public final long suppressedTradeEvidenceCount;
        public final long suppressedTradeVolume;
        public final long suppressedMarketMutationCount;
        public final long localRecoveryAttemptCount;
        public final long localRecoveryRequestCount;
        public final long localRecoveryStartCount;
        public final long localRecoveryRejectedCount;
        public final long localRecoveryCommitCount;
        public final long localRecoveryFailureCount;
        public final long pendingLocalRecoveryRequestId;
        public final long claimedLocalRecoveryRequestId;
        public final long localRecoveryRequestCauseMask;
        public final long localRecoveryRequestSequence;
        public final long hardResyncAttemptCount;
        public final long hardResyncRejectedWitnessCount;
        public final long recoveryFailureCount;
        public final long recoveredEpochCount;
        public final long activeResyncAttemptToken;
        public final long validationBoundarySerial;
        public final long validationBoundaryFrameNs;
        public final long pendingEpoch;
        public final long committedEpoch;
        public final boolean hardResyncProductionSuccessAvailable;

        private Ac(Ad ad, String string, long l, long l2, long l3, long l4, long l5, long l6, long l7, long l8, String string2, String string3, long l9, long l10, long l11, long l12, long l13, long l14, long l15, long l16, long l17, long l18, long l19, long l20, long l21, long l22, long l23, long l24, long l25, long l26, long l27, long l28, long l29, long l30, long l31, long l32, long l33, long l34, long l35, long l36, long l37, long l38, long l39, long l40, long l41, long l42, long l43, long l44, long l45, long l46) {
            this.status = ad;
            this.recoveryState = string;
            this.generation = l;
            this.activeCauseMask = l2;
            this.archivedCauseMask = l3;
            this.activeCauseSet = Ab.causeSet(l2);
            this.archivedCauseSet = Ab.causeSet(l3);
            this.recoverySequence = l4;
            this.transitionCount = l5;
            this.repeatedIssueCount = l6;
            this.firstIssueNs = l7;
            this.lastIssueNs = l8;
            this.reason = string2 == null ? "" : string2;
            this.lastTransitionId = string3 == null ? "" : string3;
            this.lastTransitionNs = l9;
            this.pendingBidDroppedQuantity = l10;
            this.pendingAskDroppedQuantity = l11;
            this.tradeBuyAggressorDroppedVolume = l12;
            this.tradeSellAggressorDroppedVolume = l13;
            this.activeOrderEvictionCount = l14;
            this.outOfOrderFrameCount = l15;
            this.lastOutOfOrderFrameNs = l16;
            this.lastAcceptedFrameNs = l17;
            this.contractGenerationMismatchCount = l18;
            this.contractContradictionCount = l19;
            this.invalidEventSerialCount = l20;
            this.orderIdentityReuseCount = l21;
            this.lifecycleGenerationChangeCount = l22;
            this.suppressedPendingEvidenceCount = l23;
            this.suppressedPendingQuantity = l24;
            this.suppressedTradeEvidenceCount = l25;
            this.suppressedTradeVolume = l26;
            this.suppressedMarketMutationCount = l27;
            this.localRecoveryAttemptCount = l28;
            this.localRecoveryRequestCount = l29;
            this.localRecoveryStartCount = l30;
            this.localRecoveryRejectedCount = l31;
            this.localRecoveryCommitCount = l32;
            this.localRecoveryFailureCount = l33;
            this.pendingLocalRecoveryRequestId = l34;
            this.claimedLocalRecoveryRequestId = l35;
            this.localRecoveryRequestCauseMask = l36;
            this.localRecoveryRequestSequence = l37;
            this.hardResyncAttemptCount = l38;
            this.hardResyncRejectedWitnessCount = l39;
            this.recoveryFailureCount = l40;
            this.recoveredEpochCount = l41;
            this.activeResyncAttemptToken = l42;
            this.validationBoundarySerial = l43;
            this.validationBoundaryFrameNs = l44;
            this.pendingEpoch = l45;
            this.committedEpoch = l46;
            this.hardResyncProductionSuccessAvailable = false;
        }

        public boolean isOutputUsable() {
            return Ab.STATE_HEALTHY.equals(this.recoveryState) && this.activeCauseMask == 0L;
        }

        public boolean isQuarantinedRecoverable() {
            return Ab.STATE_QUARANTINED_RECOVERABLE.equals(this.recoveryState);
        }

        public boolean isRecoveryValidating() {
            return Ab.STATE_RECOVERY_VALIDATING.equals(this.recoveryState);
        }

        public boolean blocksNormalMarketMutation() {
            return Ab.STATE_RESYNC_REQUIRED.equals(this.recoveryState) || Ab.STATE_RESYNC_IN_PROGRESS.equals(this.recoveryState);
        }

        public String describe() {
            return "status=" + String.valueOf((Object)this.status) + ",recoveryState=" + this.recoveryState + ",generation=" + this.generation + ",activeCauses=" + this.activeCauseSet + ",archivedCauses=" + this.archivedCauseSet + ",recoverySequence=" + this.recoverySequence + ",reason=" + this.reason + ",pendingBidDrop=" + this.pendingBidDroppedQuantity + ",pendingAskDrop=" + this.pendingAskDroppedQuantity + ",tradeBuyDrop=" + this.tradeBuyAggressorDroppedVolume + ",tradeSellDrop=" + this.tradeSellAggressorDroppedVolume + ",activeEvicted=" + this.activeOrderEvictionCount + ",olderFrames=" + this.outOfOrderFrameCount + ",lastOlderFrame=" + this.lastOutOfOrderFrameNs + ",lastAcceptedFrame=" + this.lastAcceptedFrameNs + ",localRecoveryRequest=" + this.pendingLocalRecoveryRequestId + ",localRecoveryRequests=" + this.localRecoveryRequestCount + ",localRecoveryStarts=" + this.localRecoveryStartCount + ",localRecoveryCommits=" + this.localRecoveryCommitCount + ",localRecoveryFailures=" + this.localRecoveryFailureCount + ",boundarySerial=" + this.validationBoundarySerial + ",pendingEpoch=" + this.pendingEpoch + ",committedEpoch=" + this.committedEpoch;
        }
    }

    public static enum Ad {
        OK,
        DEGRADED_PENDING_OVERFLOW,
        DEGRADED_TRADE_OVERFLOW,
        QUARANTINED_RECOVERABLE,
        RECOVERY_VALIDATING,
        INCOMPLETE_ORDER_BOOK,
        RESYNC_REQUIRED;

    }
    public record R1cReservationIdentity(
            long reservationId,
            long attachmentOrdinal,
            long proposedEpisodeSequence,
            long proposedLossSequence,
            String structure,
            String event,
            long triggerEventTimeNs,
            long triggerEventSerial,
            String triggerIdentity,
            boolean startsEpisode,
            boolean allocatesLossSequence,
            String expectedReason,
            long expectedCauseMask,
            boolean expectedHard,
            String expectedReservationClass,
            String expectedEpochBehavior,
            long runtimeGeneration,
            long contractGeneration,
            boolean historicalMode,
            int capacity,
            int sizeBefore,
            int debtBefore
    ) {
        public boolean exactR1cContractBound() {
            return this.expectedReason != null
                    && !this.expectedReason.isEmpty();
        }

        public long reservationId() {
            return this.reservationId;
        }

        public long attachmentOrdinal() {
            return this.attachmentOrdinal;
        }

        public long proposedEpisodeSequence() {
            return this.proposedEpisodeSequence;
        }

        public long proposedLossSequence() {
            return this.proposedLossSequence;
        }

        public String structure() {
            return this.structure;
        }

        public String event() {
            return this.event;
        }

        public long triggerEventTimeNs() {
            return this.triggerEventTimeNs;
        }

        public long triggerEventSerial() {
            return this.triggerEventSerial;
        }

        public String triggerIdentity() {
            return this.triggerIdentity;
        }

        public boolean startsEpisode() {
            return this.startsEpisode;
        }

        public boolean allocatesLossSequence() {
            return this.allocatesLossSequence;
        }

        public String expectedReason() {
            return this.expectedReason;
        }

        public long expectedCauseMask() {
            return this.expectedCauseMask;
        }

        public boolean expectedHard() {
            return this.expectedHard;
        }

        public String expectedReservationClass() {
            return this.expectedReservationClass;
        }

        public String expectedEpochBehavior() {
            return this.expectedEpochBehavior;
        }

        public long runtimeGeneration() {
            return this.runtimeGeneration;
        }

        public long contractGeneration() {
            return this.contractGeneration;
        }

        public boolean historicalMode() {
            return this.historicalMode;
        }

        public int capacity() {
            return this.capacity;
        }

        public int sizeBefore() {
            return this.sizeBefore;
        }

        public int debtBefore() {
            return this.debtBefore;
        }
    }

}




