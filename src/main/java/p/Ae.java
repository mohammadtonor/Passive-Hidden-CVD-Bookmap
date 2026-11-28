package p;

/*
 * Decompiled with CFR 0.152.
 */

import java.util.Objects;

public final class Ae {
    final String id;
    final boolean buy;
    final long createNs;
    final long creationRuntimeGeneration;
    final long createEventSerial;
    final long insertionSequence;
    long priceTicks;
    long displayed;
    long lastChangedAtNs;
    Aa lifecycle;
    long lastMutationRuntimeGeneration;
    long lastEventSerial;
    long nodeVersion;
    boolean historicalMode;

    Ae(String string, boolean bl, long l, long l2, long l3, long l4, long l5, long l6, boolean bl2) {
        this.id = Objects.requireNonNull(string, "id");
        this.buy = bl;
        this.priceTicks = l;
        this.displayed = Math.max(0L, l2);
        this.createNs = l3;
        this.lastChangedAtNs = l3;
        this.lifecycle = Aa.ACTIVE;
        this.creationRuntimeGeneration = l4;
        this.lastMutationRuntimeGeneration = l4;
        this.createEventSerial = l5;
        this.lastEventSerial = l5;
        this.insertionSequence = l6;
        this.nodeVersion = 1L;
        this.historicalMode = bl2;
    }

    public String getId() {
        return this.id;
    }

    public boolean isBuy() {
        return this.buy;
    }

    public long getCreateNs() {
        return this.createNs;
    }

    public long getPriceTicks() {
        return this.priceTicks;
    }

    public long getDisplayed() {
        return this.displayed;
    }

    public long getLastChangeNs() {
        return this.lastChangedAtNs;
    }

    public Aa getLifecycle() {
        return this.lifecycle;
    }

    public long getAgeNs(long l) {
        if (l < 0L || this.lastChangedAtNs < 0L) {
            return Long.MIN_VALUE;
        }
        try {
            long l2 = Math.subtractExact(l, this.lastChangedAtNs);
            return l2 < 0L ? Long.MIN_VALUE : l2;
        }
        catch (ArithmeticException arithmeticException) {
            return Long.MIN_VALUE;
        }
    }

    A captureMutableImage() {
        return new A(this);
    }

    void restoreMutableImage(A a) {
        Objects.requireNonNull(a, "image");
        this.priceTicks = a.priceTicks;
        this.displayed = a.displayed;
        this.lastChangedAtNs = a.lastChangedAtNs;
        this.lifecycle = a.lifecycle;
        this.lastMutationRuntimeGeneration = a.lastMutationRuntimeGeneration;
        this.lastEventSerial = a.lastEventSerial;
        this.nodeVersion = a.nodeVersion;
        this.historicalMode = a.historicalMode;
    }

    Ab snapshot(long l, long l2) {
        return new Ab(this.id, this.buy, this.createNs, this.priceTicks, this.displayed, this.lastChangedAtNs, this.lifecycle, this.creationRuntimeGeneration, this.lastMutationRuntimeGeneration, this.createEventSerial, this.lastEventSerial, this.insertionSequence, this.nodeVersion, this.historicalMode, this.victimRank(), l, l2);
    }

    int victimRank() {
        if (this.displayed > 0L) {
            return 255;
        }
        return switch (this.lifecycle.ordinal()) {
            case 3 -> 0;
            case 4 -> 1;
            case 7 -> 2;
            case 6 -> 3;
            default -> 4;
        };
    }

    long replace(long l, long l2, long l3, long l4, long l5, boolean bl) {
        if (this.terminal()) {
            return 0L;
        }
        if (l3 < this.lastChangedAtNs) {
            this.mutateVersion();
            this.lifecycle = Aa.UNKNOWN;
            this.lastMutationRuntimeGeneration = Math.max(this.lastMutationRuntimeGeneration, l5);
            this.lastEventSerial = Math.max(this.lastEventSerial, l4);
            this.historicalMode = bl;
            return 0L;
        }
        long l6 = Math.max(0L, l2);
        long l7 = l6 - this.displayed;
        this.mutateVersion();
        this.priceTicks = l;
        this.displayed = l6;
        this.lastChangedAtNs = Math.max(this.lastChangedAtNs, l3);
        this.lastEventSerial = Math.max(this.lastEventSerial, l4);
        this.lastMutationRuntimeGeneration = Math.max(this.lastMutationRuntimeGeneration, l5);
        this.lifecycle = Aa.REPLACED;
        this.historicalMode = bl;
        return l7;
    }

    void cancel(long l, long l2, long l3, boolean bl) {
        this.mutateVersion();
        this.displayed = 0L;
        this.lastChangedAtNs = Math.max(this.lastChangedAtNs, l);
        this.lastEventSerial = Math.max(this.lastEventSerial, l2);
        this.lastMutationRuntimeGeneration = Math.max(this.lastMutationRuntimeGeneration, l3);
        this.lifecycle = Aa.CANCELED;
        this.historicalMode = bl;
    }

    void markActive(long l, long l2, long l3, boolean bl) {
        if (this.lifecycle == Aa.ACTIVE || this.lifecycle == Aa.CANCELED || this.lifecycle == Aa.FULLY_FILLED || this.lifecycle == Aa.RESET) {
            return;
        }
        this.mutateVersion();
        this.lastChangedAtNs = Math.max(this.lastChangedAtNs, l);
        this.lastEventSerial = Math.max(this.lastEventSerial, l2);
        this.lastMutationRuntimeGeneration = Math.max(this.lastMutationRuntimeGeneration, l3);
        this.lifecycle = Aa.ACTIVE;
        this.historicalMode = bl;
    }

    void markUnknown(long l, long l2, long l3, boolean bl) {
        this.mutateVersion();
        this.lastChangedAtNs = Math.max(this.lastChangedAtNs, l);
        this.lastEventSerial = Math.max(this.lastEventSerial, l2);
        this.lastMutationRuntimeGeneration = Math.max(this.lastMutationRuntimeGeneration, l3);
        this.lifecycle = Aa.UNKNOWN;
        this.historicalMode = bl;
    }

    void markFillConfirmed(boolean bl, long l, long l2, long l3, boolean bl2) {
        this.mutateVersion();
        this.lastChangedAtNs = Math.max(this.lastChangedAtNs, l);
        this.lastEventSerial = Math.max(this.lastEventSerial, l2);
        this.lastMutationRuntimeGeneration = Math.max(this.lastMutationRuntimeGeneration, l3);
        this.lifecycle = bl ? Aa.FULLY_FILLED : Aa.PARTIALLY_FILLED;
        this.historicalMode = bl2;
        if (bl) {
            this.displayed = 0L;
        }
    }

    void reset(long l, long l2, long l3, boolean bl) {
        this.mutateVersion();
        this.lastChangedAtNs = Math.max(this.lastChangedAtNs, l);
        this.lastEventSerial = Math.max(this.lastEventSerial, l2);
        this.lastMutationRuntimeGeneration = Math.max(this.lastMutationRuntimeGeneration, l3);
        this.lifecycle = Aa.RESET;
        this.historicalMode = bl;
    }

    boolean terminal() {
        return this.lifecycle == Aa.FULLY_FILLED || this.lifecycle == Aa.CANCELED || this.lifecycle == Aa.RESET;
    }

    private void mutateVersion() {
        if (this.nodeVersion == Long.MAX_VALUE) {
            throw new IllegalStateException("MBO_NODE_VERSION_EXHAUSTED");
        }
        ++this.nodeVersion;
    }

    public static enum Aa {
        NEW,
        ACTIVE,
        PARTIALLY_FILLED,
        FULLY_FILLED,
        CANCELED,
        REPLACED,
        UNKNOWN,
        RESET;

    }

    static final class A {
        final long priceTicks;
        final long displayed;
        final long lastChangedAtNs;
        final Aa lifecycle;
        final long lastMutationRuntimeGeneration;
        final long lastEventSerial;
        final long nodeVersion;
        final boolean historicalMode;

        A(Ae ae) {
            this.priceTicks = ae.priceTicks;
            this.displayed = ae.displayed;
            this.lastChangedAtNs = ae.lastChangedAtNs;
            this.lifecycle = ae.lifecycle;
            this.lastMutationRuntimeGeneration = ae.lastMutationRuntimeGeneration;
            this.lastEventSerial = ae.lastEventSerial;
            this.nodeVersion = ae.nodeVersion;
            this.historicalMode = ae.historicalMode;
        }
    }

    public record Ab(
            String id,
            boolean buy,
            long createNs,
            long priceTicks,
            long displayed,
            long lastChangedAtNs,
            Aa lifecycle,
            long creationRuntimeGeneration,
            long lastMutationRuntimeGeneration,
            long createEventSerial,
            long lastEventSerial,
            long insertionSequence,
            long nodeVersion,
            boolean historicalMode,
            int victimRank,
            long registryVersion,
            long indexVersion
    ) {
        public Ab {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(lifecycle, "lifecycle");
        }

        public long identityVersion() {
            return this.insertionSequence;
        }

        public boolean activePositiveDisplayed() {
            return this.displayed > 0L
                    && (this.lifecycle == Aa.NEW
                    || this.lifecycle == Aa.ACTIVE
                    || this.lifecycle == Aa.REPLACED
                    || this.lifecycle == Aa.PARTIALLY_FILLED);
        }
    }
}


