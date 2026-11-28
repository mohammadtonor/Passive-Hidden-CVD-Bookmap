package com.livecvd.core;

import velox.api.layer1.data.TradeInfo;

public class CvdCalculator {

    private double buyerVolume = 0.0;
    private double sellerVolume = 0.0;

    public synchronized CvdValues processTrade(
            int size,
            TradeInfo tradeInfo) {

        if (tradeInfo == null || tradeInfo.isOtc || size <= 0) {
            return null;
        }

        // حفظ جهت صحیح CVD نسخه فعلی
        if (tradeInfo.isBidAggressor) {
            buyerVolume += size;
        } else {
            sellerVolume += size;
        }

        double netCvd = buyerVolume - sellerVolume;

        return new CvdValues(
                buyerVolume,
                sellerVolume,
                netCvd
        );
    }

    public synchronized void reset() {
        buyerVolume = 0.0;
        sellerVolume = 0.0;
    }
}