package p;

/*
 * Decompiled with CFR 0.152.
 */
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Ad {
    public static final int SAFE_RANK_COUNT = 5;
    public static final int NON_REMOVABLE_RANK = 255;
    public static final int MBO_ELIGIBILITY_PROMOTION_BUDGET = 64;
    private final Map<String, A> current = new HashMap<String, A>();
    private final List<Aa> delayedByRank = Ad.heaps(true);
    private final List<Aa> eligibleByRank = Ad.heaps(false);
    private long version;

    private static List<Aa> heaps(boolean bl) {
        ArrayList<Aa> arrayList = new ArrayList<Aa>(5);
        for (int i = 0; i < 5; ++i) {
            arrayList.add(new Aa(bl));
        }
        return arrayList;
    }

    void upsert(Ae ae, long l) {
        if (ae == null) {
            throw new IllegalArgumentException("order");
        }
        this.preflightVersion();
        A a = this.current.get(ae.id);
        A a2 = this.entryFor(ae, l);
        boolean bl = false;
        try {
            if (a != null) {
                this.detach(a);
                bl = true;
            }
            this.attach(a2);
            this.current.put(ae.id, a2);
            ++this.version;
        } catch (RuntimeException runtimeException) {
            try {
                if (a2.stage != Ac.NONE) {
                    this.detach(a2);
                }
                if (a != null && bl) {
                    this.attach(a);
                }
                if (a == null) {
                    this.current.remove(ae.id);
                } else {
                    this.current.put(ae.id, a);
                }
            } catch (RuntimeException runtimeException2) {
                runtimeException.addSuppressed(runtimeException2);
            }
            throw runtimeException;
        }
    }

    void remove(String string) {
        if (string == null) {
            return;
        }
        A a = this.current.get(string);
        if (a == null) {
            return;
        }
        this.preflightVersion();
        this.detach(a);
        this.current.remove(string);
        ++this.version;
    }

    void rebuild(Collection<Ae> collection, long l) {
        if (collection == null) {
            throw new IllegalArgumentException("orders");
        }
        this.preflightVersion();
        this.current.clear();
        for (Aa object : this.delayedByRank) {
            object.clear();
        }
        for (Aa aa : this.eligibleByRank) {
            aa.clear();
        }
        for (Ae ae : collection) {
            A a = this.entryFor(ae, l);
            if (this.current.put(ae.id, a) != null) {
                throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
            }
            this.attach(a);
        }
        ++this.version;
    }

    Ab promoteDue(long l, int n) {
        A a;
        int n2;
        if (l < 0L) {
            throw new IllegalStateException("MBO_STALE_AGE_TIME_INVARIANT");
        }
        int n3 = Math.max(0, n);
        for (n2 = 0; n2 < n3 && (a = this.globalDelayedRoot()) != null && a.staleEligibleAtNs <= l; ++n2) {
            this.delayedByRank.get(a.victimKey.rank()).poll();
            this.eligibleByRank.get(a.victimKey.rank()).add(a);
        }
        a = this.globalDelayedRoot();
        return new Ab(n2, a != null && a.staleEligibleAtNs <= l);
    }

    String peekVictimId() {
        A a = this.globalEligibleRoot();
        return a == null ? null : a.orderId;
    }

    long peekVictimNodeVersion() {
        A a = this.globalEligibleRoot();
        return a == null ? -1L : a.nodeVersion;
    }

    VictimKey peekVictimKey() {
        A a = this.globalEligibleRoot();
        return a == null ? null : a.victimKey;
    }

    void clear() {
        this.preflightVersion();
        this.current.clear();
        for (Aa aa : this.delayedByRank) {
            aa.clear();
        }
        for (Aa aa : this.eligibleByRank) {
            aa.clear();
        }
        ++this.version;
    }

    int indexedCount() {
        return this.current.size();
    }

    long version() {
        return this.version;
    }

    boolean contains(String string, long l) {
        A a = this.current.get(string);
        return a != null && a.nodeVersion == l;
    }

    boolean containsOrderId(String string) {
        return this.current.containsKey(string);
    }

    private A entryFor(Ae ae, long l) {
        int n = ae.victimRank();

        long l2 = n == 255
                ? Long.MAX_VALUE
                : Ad.staleEligibleAt(ae.lastChangedAtNs, l);

        VictimKey victimKey = new VictimKey(
                n,
                ae.lastMutationRuntimeGeneration,
                ae.lastChangedAtNs,
                ae.lastEventSerial,
                ae.insertionSequence,
                ae.id
        );

        return new A(
                ae.id,
                ae.nodeVersion,
                l2,
                victimKey
        );
    }

    private void attach(A a) {
        int n = a.victimKey.rank();
        if (n >= 0 && n < 5) {
            this.delayedByRank.get(n).add(a);
        } else if (n != 255) {
            throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
        }
    }

    private void detach(A a) {
        int n = a.victimKey.rank();
        if (n == 255) {
            if (a.stage != Ac.NONE || a.heapIndex != -1) {
                throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
            }
            return;
        }
        if (n < 0 || n >= 5) {
            throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
        }
        if (a.stage == Ac.DELAYED) {
            this.delayedByRank.get(n).remove(a);
        } else if (a.stage == Ac.ELIGIBLE) {
            this.eligibleByRank.get(n).remove(a);
        } else {
            throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
        }
    }

    private A globalDelayedRoot() {
        A a = null;
        for (int i = 0; i < 5; ++i) {
            A a2 = this.delayedByRank.get(i).peek();
            if (a2 == null || a != null && Ad.compareDelayed(a2, a) >= 0)
                continue;
            a = a2;
        }
        return a;
    }

    private A globalEligibleRoot() {
        A a = null;
        for (int i = 0; i < 5; ++i) {
            A a2 = this.eligibleByRank.get(i).peek();
            if (a2 == null || a != null && a2.victimKey.compareTo(a.victimKey) >= 0)
                continue;
            a = a2;
        }
        return a;
    }

    private static int compareDelayed(A a, A a2) {
        int n = Long.compare(a.staleEligibleAtNs, a2.staleEligibleAtNs);
        if (n != 0) {
            return n;
        }
        n = Integer.compare(a.victimKey.rank(), a2.victimKey.rank());
        if (n != 0) {
            return n;
        }
        return a.victimKey.compareTo(a2.victimKey);
    }

    private static long staleEligibleAt(long l, long l2) {
        if (l < 0L || l2 < 0L) {
            throw new IllegalStateException("MBO_STALE_AGE_TIME_INVARIANT");
        }
        try {
            return Math.addExact(Math.addExact(l, l2), 1L);
        } catch (ArithmeticException arithmeticException) {
            throw new IllegalStateException("MBO_STALE_AGE_TIME_INVARIANT", arithmeticException);
        }
    }

    static int compareUnsignedUtf8(String string, String string2) {
        if (string == null || string2 == null || string.isEmpty() || string2.isEmpty()) {
            throw new IllegalArgumentException("canonical order IDs must be nonempty");
        }
        byte[] byArray = string.getBytes(StandardCharsets.UTF_8);
        byte[] byArray2 = string2.getBytes(StandardCharsets.UTF_8);
        int n = Math.min(byArray.length, byArray2.length);
        for (int i = 0; i < n; ++i) {
            int n2 = Integer.compare(Byte.toUnsignedInt(byArray[i]), Byte.toUnsignedInt(byArray2[i]));
            if (n2 == 0)
                continue;
            return n2;
        }
        return Integer.compare(byArray.length, byArray2.length);
    }

    private void preflightVersion() {
        if (this.version == Long.MAX_VALUE) {
            throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
        }
    }

    static final class Aa {
        private final boolean delayed;
        private final ArrayList<A> nodes = new ArrayList();

        Aa(boolean bl) {
            this.delayed = bl;
        }

        A peek() {
            return this.nodes.isEmpty() ? null : this.nodes.get(0);
        }

        void add(A a) {
            if (a.heapIndex >= 0 || a.stage != Ac.NONE) {
                throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
            }
            a.stage = this.delayed ? Ac.DELAYED : Ac.ELIGIBLE;
            a.heapIndex = this.nodes.size();
            this.nodes.add(a);
            this.siftUp(a.heapIndex);
        }

        A poll() {
            A a = this.peek();
            if (a != null) {
                this.remove(a);
            }
            return a;
        }

        void remove(A a) {
            int n = a.heapIndex;
            if (n < 0 || n >= this.nodes.size() || this.nodes.get(n) != a) {
                throw new IllegalStateException("MBO_MAP_INDEX_INVARIANT_MISMATCH");
            }
            int n2 = this.nodes.size() - 1;
            A a2 = this.nodes.remove(n2);
            a.heapIndex = -1;
            a.stage = Ac.NONE;
            if (n == n2) {
                return;
            }
            this.nodes.set(n, a2);
            a2.heapIndex = n;
            if (!this.siftDown(n)) {
                this.siftUp(n);
            }
        }

        void clear() {
            for (A a : this.nodes) {
                a.heapIndex = -1;
                a.stage = Ac.NONE;
            }
            this.nodes.clear();
        }

        private void siftUp(int n) {
            int n2;
            int n3 = n;
            while (n3 > 0 && this.compare(this.nodes.get(n2 = n3 - 1 >>> 1), this.nodes.get(n3)) > 0) {
                this.swap(n2, n3);
                n3 = n2;
            }
        }

        private boolean siftDown(int n) {
            int n2 = n;
            boolean bl = false;
            int n3 = this.nodes.size();
            int n4;
            while ((n4 = (n2 << 1) + 1) < n3) {
                int n5;
                int n6 = n4 + 1;
                int n7 = n5 = n6 < n3 && this.compare(this.nodes.get(n6), this.nodes.get(n4)) < 0 ? n6 : n4;
                if (this.compare(this.nodes.get(n2), this.nodes.get(n5)) <= 0) {
                    return bl;
                }
                this.swap(n2, n5);
                n2 = n5;
                bl = true;
            }
            return bl;
        }

        private int compare(A a, A a2) {
            int n;
            if (this.delayed && (n = Long.compare(a.staleEligibleAtNs, a2.staleEligibleAtNs)) != 0) {
                return n;
            }
            return a.victimKey.compareTo(a2.victimKey);
        }

        private void swap(int n, int n2) {
            A a = this.nodes.get(n);
            A a2 = this.nodes.get(n2);
            this.nodes.set(n, a2);
            this.nodes.set(n2, a);
            a.heapIndex = n2;
            a2.heapIndex = n;
        }
    }

    static final class A {
        final String orderId;
        final long nodeVersion;
        final long staleEligibleAtNs;
        final VictimKey victimKey;
        Ac stage = Ac.NONE;
        int heapIndex = -1;

        A(String string, long l, long l2, VictimKey victimKey) {
            this.orderId = string;
            this.nodeVersion = l;
            this.staleEligibleAtNs = l2;
            this.victimKey = victimKey;
        }
    }

    static enum Ac {
        NONE,
        DELAYED,
        ELIGIBLE;

    }

    public record VictimKey(
            int rank,
            long lastMutationRuntimeGeneration,
            long lastChangedAtNs,
            long lastEventSerial,
            long insertionSequence,
            String canonicalOrderId
    ) implements Comparable<VictimKey> {

        public VictimKey {
            if (canonicalOrderId == null || canonicalOrderId.isEmpty()) {
                throw new IllegalArgumentException("canonicalOrderId");
            }
        }

        @Override
        public int compareTo(VictimKey other) {
            int n = Integer.compare(this.rank, other.rank);
            if (n != 0) {
                return n;
            }

            n = Long.compare(
                    this.lastMutationRuntimeGeneration,
                    other.lastMutationRuntimeGeneration
            );
            if (n != 0) {
                return n;
            }

            n = Long.compare(this.lastChangedAtNs, other.lastChangedAtNs);
            if (n != 0) {
                return n;
            }

            n = Long.compare(this.lastEventSerial, other.lastEventSerial);
            if (n != 0) {
                return n;
            }

            n = Long.compare(this.insertionSequence, other.insertionSequence);
            if (n != 0) {
                return n;
            }

            return Ad.compareUnsignedUtf8(
                    this.canonicalOrderId,
                    other.canonicalOrderId
            );
        }
    }

    public record Ab(int promoted, boolean dueBacklogRemaining) {
    }
}
