package p;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;

public final class Ap {
    private final ReentrantLock eventOrderLock = new ReentrantLock(true);

    private final AtomicLong lastEventSerial = new AtomicLong(0L);

    private final AtomicLong exclusiveBarrierCount = new AtomicLong(0L);

    private final AtomicLong admittedSerialMutationCount = new AtomicLong(0L);

    private final AtomicLong admittedNonSerialMutationCount = new AtomicLong(0L);

    private final AtomicLong rejectedMutationAdmissionCount = new AtomicLong(0L);

    public long beginEvent() {
        this.eventOrderLock.lock();
        try {
            return allocateNextSerialLocked();
        } catch (RuntimeException runtimeException) {
            this.eventOrderLock.unlock();
            throw runtimeException;
        }
    }

    public void endEvent() {
        this.eventOrderLock.unlock();
    }

    public boolean executeSerialMutation(BooleanSupplier paramBooleanSupplier, LongConsumer paramLongConsumer) {
        if (paramBooleanSupplier == null || paramLongConsumer == null)
            throw new IllegalArgumentException("Admission and action must not be null");
        this.eventOrderLock.lock();
        try {
            if (!paramBooleanSupplier.getAsBoolean()) {
                this.rejectedMutationAdmissionCount.incrementAndGet();
                return false;
            }
            long l = allocateNextSerialLocked();
            this.admittedSerialMutationCount.incrementAndGet();
            paramLongConsumer.accept(l);
            return true;
        } finally {
            this.eventOrderLock.unlock();
        }
    }

    public boolean executeNonSerialMutation(BooleanSupplier paramBooleanSupplier, Runnable paramRunnable) {
        if (paramBooleanSupplier == null || paramRunnable == null)
            throw new IllegalArgumentException("Admission and action must not be null");
        this.eventOrderLock.lock();
        try {
            if (!paramBooleanSupplier.getAsBoolean()) {
                this.rejectedMutationAdmissionCount.incrementAndGet();
                return false;
            }
            this.admittedNonSerialMutationCount.incrementAndGet();
            paramRunnable.run();
            return true;
        } finally {
            this.eventOrderLock.unlock();
        }
    }

    private long allocateNextSerialLocked() {
        long l = this.lastEventSerial.get();
        if (l == Long.MAX_VALUE)
            throw new IllegalStateException("Market event serial exhausted");
        return this.lastEventSerial.incrementAndGet();
    }

    public long getLastEventSerial() {
        return this.lastEventSerial.get();
    }

    public long executeExclusiveBarrier(Runnable paramRunnable) {
        if (paramRunnable == null)
            throw new IllegalArgumentException("Barrier action must not be null");
        return executeExclusiveBarrier(paramLong -> paramRunnable.run());
    }

    public long executeExclusiveBarrier(LongConsumer paramLongConsumer) {
        if (paramLongConsumer == null)
            throw new IllegalArgumentException("Barrier action must not be null");
        this.eventOrderLock.lock();
        try {
            long l = this.lastEventSerial.get();
            paramLongConsumer.accept(l);
            this.exclusiveBarrierCount.incrementAndGet();
            return l;
        } finally {
            this.eventOrderLock.unlock();
        }
    }

    public long getExclusiveBarrierCount() {
        return this.exclusiveBarrierCount.get();
    }

    public long getAdmittedSerialMutationCount() {
        return this.admittedSerialMutationCount.get();
    }

    public long getAdmittedNonSerialMutationCount() {
        return this.admittedNonSerialMutationCount.get();
    }

    public long getRejectedMutationAdmissionCount() {
        return this.rejectedMutationAdmissionCount.get();
    }

    public void reset() {
        this.eventOrderLock.lock();
        try {
            this.lastEventSerial.set(0L);
            this.exclusiveBarrierCount.set(0L);
            this.admittedSerialMutationCount.set(0L);
            this.admittedNonSerialMutationCount.set(0L);
            this.rejectedMutationAdmissionCount.set(0L);
        } finally {
            this.eventOrderLock.unlock();
        }
    }
}
