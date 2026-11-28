package com.livecvd.core;

public class CvdValues {

    private final double buyerVolume;
    private final double sellerVolume;
    private final double netCvd;

    public CvdValues(
            double buyerVolume,
            double sellerVolume,
            double netCvd) {

        this.buyerVolume = buyerVolume;
        this.sellerVolume = sellerVolume;
        this.netCvd = netCvd;
    }

    public double getBuyerVolume() {
        return buyerVolume;
    }

    public double getSellerVolume() {
        return sellerVolume;
    }

    public double getNetCvd() {
        return netCvd;
    }
}