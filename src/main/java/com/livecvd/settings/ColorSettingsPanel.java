/*package com.livecvd.settings;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import com.livecvd.App;
import javax.swing.Timer;
import javax.swing.SwingUtilities;

import com.livecvd.indicators.CvdPlotter;

import velox.gui.StrategyPanel;

public class ColorSettingsPanel {

    private final CvdPlotter plotter;
    private final App app;

    public ColorSettingsPanel(CvdPlotter plotter, App app) {
        this.plotter = plotter;
        this.app = app;
    }

    public StrategyPanel[] createPanels() {

        JButton buyerButton = createColorButton(
                "Buyer Color",
                plotter.getBuyerColor()
        );

        JButton sellerButton = createColorButton(
                "Seller Color",
                plotter.getSellerColor()
        );

        JButton cvdButton = createColorButton(
                "Net CVD Color",
                plotter.getCvdColor()
        );

        String status = app.hasDroppedTrades()
                ? "WARNING: Trades Dropped"
                : app.isTradeBufferNearCapacity()
                ? "WARNING: Trade Buffer Near Capacity"
                : "Data Status: Healthy";

        JLabel healthLabel = new JLabel(status, SwingConstants.LEFT);

        healthLabel.setToolTipText(
                "Dropped Trades: " + app.getDroppedTradeCount()
                        + " | Buffer Usage: "
                        + String.format("%.2f%%", app.getTradeBufferUsagePercent())
        );

        Timer statusTimer = new Timer(500, e -> {
            String currentStatus = app.hasDroppedTrades()
                    ? "WARNING: Trades Dropped"
                    : app.isTradeBufferNearCapacity()
                    ? "WARNING: Trade Buffer Near Capacity"
                    : "Data Status: Healthy";

            healthLabel.setText(currentStatus);

            healthLabel.setToolTipText(
                    "Dropped Trades: " + app.getDroppedTradeCount()
                            + " | Buffer Usage: "
                            + String.format("%.2f%%", app.getTradeBufferUsagePercent())
            );
        });

        buyerButton.addActionListener(e -> {

            Color selected = chooseColor(
                    buyerButton,
                    plotter.getBuyerColor()
            );

            if (selected != null) {
                plotter.setBuyerColor(selected);
                updateButton(buyerButton, selected);
            }
        });

        sellerButton.addActionListener(e -> {

            Color selected = chooseColor(
                    sellerButton,
                    plotter.getSellerColor()
            );

            if (selected != null) {
                plotter.setSellerColor(selected);
                updateButton(sellerButton, selected);
            }
        });

        cvdButton.addActionListener(e -> {

            Color selected = chooseColor(
                    cvdButton,
                    plotter.getCvdColor()
            );

            if (selected != null) {
                plotter.setCvdColor(selected);
                updateButton(cvdButton, selected);
            }
        });

        StrategyPanel panel = new StrategyPanel(
                "Live CVD Visuals",
                new GridBagLayout()
        );

        GridBagConstraints gbc = new GridBagConstraints();

        gbc.gridx = 0;
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridy = 0;
        panel.add(buyerButton, gbc);

        gbc.gridy = 1;
        panel.add(sellerButton, gbc);

        gbc.gridy = 2;
        panel.add(cvdButton, gbc);

        gbc.gridy = 3;
        panel.add(healthLabel, gbc);

        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(statusTimer::start);
        } else {
            statusTimer.start();
        }

        return new StrategyPanel[]{panel};
    }

    private JButton createColorButton(
            String title,
            Color color) {

        JButton button = new JButton(title);

        button.setPreferredSize(new Dimension(150, 28));
        button.setOpaque(true);

        updateButton(button, color);

        return button;
    }

    private Color chooseColor(
            JButton button,
            Color current) {

        return JColorChooser.showDialog(
                button,
                "Choose Color",
                current
        );
    }

    private void updateButton(
            JButton button,
            Color color) {

        button.setBackground(color);

        double brightness =
                color.getRed() * 0.299
                + color.getGreen() * 0.587
                + color.getBlue() * 0.114;

        button.setForeground(
                brightness > 140
                        ? Color.BLACK
                        : Color.WHITE
        );
    }
}

 */