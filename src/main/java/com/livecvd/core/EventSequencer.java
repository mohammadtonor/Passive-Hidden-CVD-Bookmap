
package com.livecvd.core;

public final class EventSequencer {

    private long eventSerial = 0;
    private long currentTimestampNs = 0;

    private boolean timestampInitialized = false;

    public synchronized void updateTimestamp(long timestampNs) {

        if (timestampNs < 0) {
            return;
        }

        if (timestampInitialized && timestampNs < currentTimestampNs) {
            return;
        }

        currentTimestampNs = timestampNs;
        timestampInitialized = true;
    }

    public synchronized EventStamp next() {

        if (!timestampInitialized) {
            return null;
        }

        long serial = ++eventSerial;

        return new EventStamp(
                currentTimestampNs,
                serial
        );
    }

    public static final class EventStamp {

        private final long timestampNs;
        private final long eventSerial;

        private EventStamp(long timestampNs, long eventSerial) {
            this.timestampNs = timestampNs;
            this.eventSerial = eventSerial;
        }

        public long getTimestampNs() {
            return timestampNs;
        }

        public long getEventSerial() {
            return eventSerial;
        }
    }
}
