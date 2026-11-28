package com.livecvd.indicators;

import java.awt.Color;

import com.livecvd.core.CvdValues;

import velox.api.layer1.simplified.Api;
import velox.api.layer1.simplified.Indicator;

import velox.api.layer1.messages.indicators.Layer1ApiUserMessageModifyIndicator.GraphType;

public class CvdPlotter {

    private Indicator buyerIndicator;
    private Indicator sellerIndicator;
    private Indicator cvdIndicator;

    private volatile Color buyerColor = Color.GREEN;
    private volatile Color sellerColor = Color.RED;
    private volatile Color cvdColor = Color.BLUE;

    public void initialize(Api api) {

        buyerIndicator = api.registerIndicator(
                "Buyer Volume",
                GraphType.BOTTOM,
                0.0
        );

        sellerIndicator = api.registerIndicator(
                "Seller Volume",
                GraphType.BOTTOM,
                0.0
        );

        cvdIndicator = api.registerIndicator(
                "Net CVD",
                GraphType.BOTTOM,
                0.0
        );

        applyColors();
    }

    public void publish(CvdValues values) {

        if (values == null ||
                buyerIndicator == null ||
                sellerIndicator == null ||
                cvdIndicator == null) {
            return;
        }

        buyerIndicator.addPoint(values.getBuyerVolume());
        sellerIndicator.addPoint(values.getSellerVolume());
        cvdIndicator.addPoint(values.getNetCvd());
    }

    private void applyColors() {

        if (buyerIndicator != null) {
            buyerIndicator.setColor(buyerColor);
            buyerIndicator.setWidth(3);
        }

        if (sellerIndicator != null) {
            sellerIndicator.setColor(sellerColor);
            sellerIndicator.setWidth(3);
        }

        if (cvdIndicator != null) {
            cvdIndicator.setColor(cvdColor);
            cvdIndicator.setWidth(3);
        }
    }

    public void setBuyerColor(Color color) {

        if (color == null) {
            return;
        }

        buyerColor = color;

        if (buyerIndicator != null) {
            buyerIndicator.setColor(color);
        }
    }

    public void setSellerColor(Color color) {

        if (color == null) {
            return;
        }

        sellerColor = color;

        if (sellerIndicator != null) {
            sellerIndicator.setColor(color);
        }
    }

    public void setCvdColor(Color color) {

        if (color == null) {
            return;
        }

        cvdColor = color;

        if (cvdIndicator != null) {
            cvdIndicator.setColor(color);
        }
    }

    public Color getBuyerColor() {
        return buyerColor;
    }

    public Color getSellerColor() {
        return sellerColor;
    }

    public Color getCvdColor() {
        return cvdColor;
    }
}