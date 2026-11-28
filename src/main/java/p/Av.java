package p;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import com.livecvd.settings.SettingsModel;
import velox.api.layer1.simplified.CustomSettingsPanelProvider;
import velox.gui.StrategyPanel;

public final class Av
        implements CustomSettingsPanelProvider {
    private static final long NS_PER_MS = 1000000L;
    private static final long NS_PER_SECOND = 1000000000L;
    private final SettingsModel settings;
    private final A callback;

    public Av(SettingsModel settingsModel, A a) {
        if (settingsModel == null || a == null) {
            throw new IllegalArgumentException("Dependencies must not be null");
        }
        this.settings = settingsModel;
        this.callback = a;
    }

    public StrategyPanel[] getCustomSettingsPanels() {
        SettingsModel settingsModel = this.settings.clone();
        settingsModel.migrate();
        settingsModel.clamp();
        JSpinner jSpinner = Av.decimalSpinner(settingsModel.min_age_sec, 0.0, 60.0, 0.05);
        JSpinner jSpinner2 = Av.decimalSpinner(settingsModel.max_age_sec, 0.0, 300.0, 0.5);
        JCheckBox jCheckBox = new JCheckBox("Enable logarithmic weighting", settingsModel.age_weighting);
        JCheckBox jCheckBox2 = new JCheckBox("Only best bid/ask (exact distance 0; max distance ignored)", settingsModel.only_best_bid_ask);
        JSpinner jSpinner3 = Av.integerSpinner(settingsModel.levels_depth, 1L, 5L, 1L);
        JButton jButton = Av.createColorButton(settingsModel.pc_cvd_bull_color);
        JButton jButton2 = Av.createColorButton(settingsModel.pc_cvd_bear_color);
        JButton jButton3 = Av.createColorButton(settingsModel.pc_cvd_neutral_color);
        JButton jButton4 = Av.createColorButton(settingsModel.zero_line_color);
        JSpinner jSpinner4 = Av.integerSpinner(settingsModel.bestQuoteTtlNs / 1000000L, 100L, 30000L, 100L);
        JSpinner jSpinner5 = Av.integerSpinner(settingsModel.fillConfirmationWindowNs / 1000000L, 10L, 2000L, 10L);
        JSpinner jSpinner6 = Av.integerSpinner(settingsModel.mboFreshWindowNs / 1000000L, 100L, 60000L, 100L);
        JSpinner jSpinner7 = Av.integerSpinner(settingsModel.maxMboOrders, 1000L, 500000L, 1000L);
        JSpinner jSpinner8 = Av.integerSpinner(settingsModel.maxPendingDecreaseEvents, 1000L, 1000000L, 1000L);
        JSpinner jSpinner9 = Av.integerSpinner(settingsModel.maxTradeReferences, 1000L, 1000000L, 1000L);
        JSpinner jSpinner10 = Av.integerSpinner(settingsModel.tradeCleanupBudgetPerMaintenance, 100L, 200000L, 100L);
        JSpinner jSpinner11 = Av.integerSpinner(settingsModel.orderMaintenanceInspectionBudget, 100L, 200000L, 100L);
        JSpinner jSpinner12 = Av.integerSpinner(settingsModel.staleOrderAgeNs / 1000000000L, 1L, 3600L, 5L);
        JSpinner jSpinner13 = Av.integerSpinner(settingsModel.updatePeriodNs / 1000000L, 10L, 1000L, 10L);
        JSpinner jSpinner14 = Av.integerSpinner(settingsModel.prunePeriodNs / 1000000L, 100L, 60000L, 100L);
        JCheckBox jCheckBox3 = new JCheckBox("Compute historical data", settingsModel.computeHistorical);
        jCheckBox3.setToolTipText("When disabled, PC_CVD intentionally starts publishing only after realtime begins.");
        JLabel jLabel = new JLabel(Av.historicalStatusText(settingsModel.computeHistorical));
        JButton jButton5 = new JButton("Apply & Recalculate");
        JButton jButton6 = new JButton("Reset to Defaults");
        StrategyPanel strategyPanel = new StrategyPanel("Age Filter", (LayoutManager)new GridBagLayout());
        GridBagConstraints gridBagConstraints = Av.createConstraints();
        int n = 0;
        Av.addSettingRow(strategyPanel, gridBagConstraints, n++, "Min age (sec):", jSpinner);
        Av.addSettingRow(strategyPanel, gridBagConstraints, n++, "Max age (sec):", jSpinner2);
        Av.addFullWidth(strategyPanel, gridBagConstraints, n, jCheckBox);
        StrategyPanel strategyPanel2 = new StrategyPanel("Depth Filter", (LayoutManager)new GridBagLayout());
        GridBagConstraints gridBagConstraints2 = Av.createConstraints();
        int n2 = 0;
        Av.addFullWidth(strategyPanel2, gridBagConstraints2, n2++, jCheckBox2);
        Av.addSettingRow(strategyPanel2, gridBagConstraints2, n2, "Max distance from selected best quote (ticks, inclusive, 1-5):", jSpinner3);
        StrategyPanel strategyPanel3 = new StrategyPanel("Visuals", (LayoutManager)new GridBagLayout());
        GridBagConstraints gridBagConstraints3 = Av.createConstraints();
        int n3 = 0;
        Av.addSettingRow(strategyPanel3, gridBagConstraints3, n3++, "Passive Bid color:", jButton);
        Av.addSettingRow(strategyPanel3, gridBagConstraints3, n3++, "Passive Ask color:", jButton2);
        Av.addSettingRow(strategyPanel3, gridBagConstraints3, n3++, "Net PC_CVD color:", jButton3);
        Av.addSettingRow(strategyPanel3, gridBagConstraints3, n3, "Zero line:", jButton4);
        StrategyPanel strategyPanel4 = new StrategyPanel("Performance & Freshness", (LayoutManager)new GridBagLayout());
        GridBagConstraints gridBagConstraints4 = Av.createConstraints();
        int n4 = 0;
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "Best quote TTL (ms):", jSpinner4);
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "Trade confirmation (ms):", jSpinner5);
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "MBO source freshness (ms):", jSpinner6);
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "Max MBO orders:", jSpinner7);
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "Max pending decreases:", jSpinner8);
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "Max trade references:", jSpinner9);
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "Trade cleanup budget/pass:", jSpinner10);
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "Order inspection budget/pass:", jSpinner11);
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "Terminal/unknown retention (sec):", jSpinner12);
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "Update period (ms):", jSpinner13);
        Av.addSettingRow(strategyPanel4, gridBagConstraints4, n4++, "Maintenance period (ms):", jSpinner14);
        Av.addFullWidth(strategyPanel4, gridBagConstraints4, n4++, jCheckBox3);
        Av.addFullWidth(strategyPanel4, gridBagConstraints4, n4, jLabel);
        StrategyPanel strategyPanel5 = new StrategyPanel("Actions", (LayoutManager)new GridBagLayout());
        Av.addButtonRow(strategyPanel5, Av.createConstraints(), 0, jButton5, jButton6);
        Runnable runnable = () -> jSpinner3.setEnabled(!jCheckBox2.isSelected());
        jCheckBox2.addActionListener(actionEvent -> runnable.run());
        jCheckBox3.addActionListener(actionEvent -> jLabel.setText(Av.historicalStatusText(jCheckBox3.isSelected())));
        runnable.run();

        Runnable runnable2 = () -> {

            SettingsModel updatedSettings = this.settings.clone();

            updatedSettings.min_age_sec = Av.decimalValue(jSpinner);
            updatedSettings.max_age_sec = Av.decimalValue(jSpinner2);

            updatedSettings.age_weighting = jCheckBox.isSelected();
            updatedSettings.only_best_bid_ask = jCheckBox2.isSelected();

            updatedSettings.levels_depth =
                    (int) Av.integerValue(jSpinner3);

            updatedSettings.pc_cvd_bull_color =
                    jButton.getBackground().getRGB();

            updatedSettings.pc_cvd_bear_color =
                    jButton2.getBackground().getRGB();

            updatedSettings.pc_cvd_neutral_color =
                    jButton3.getBackground().getRGB();

            updatedSettings.zero_line_color =
                    jButton4.getBackground().getRGB();

            updatedSettings.bestQuoteTtlNs =
                    Av.integerValue(jSpinner4) * 1000000L;

            updatedSettings.fillConfirmationWindowNs =
                    Av.integerValue(jSpinner5) * 1000000L;

            updatedSettings.mboFreshWindowNs =
                    Av.integerValue(jSpinner6) * 1000000L;

            updatedSettings.maxMboOrders =
                    (int) Av.integerValue(jSpinner7);

            updatedSettings.maxPendingDecreaseEvents =
                    (int) Av.integerValue(jSpinner8);

            updatedSettings.maxTradeReferences =
                    (int) Av.integerValue(jSpinner9);

            updatedSettings.tradeCleanupBudgetPerMaintenance =
                    (int) Av.integerValue(jSpinner10);

            updatedSettings.orderMaintenanceInspectionBudget =
                    (int) Av.integerValue(jSpinner11);

            updatedSettings.staleOrderAgeNs =
                    Av.integerValue(jSpinner12) * 1000000000L;

            updatedSettings.updatePeriodNs =
                    Av.integerValue(jSpinner13) * 1000000L;

            updatedSettings.prunePeriodNs =
                    Av.integerValue(jSpinner14) * 1000000L;

            updatedSettings.computeHistorical =
                    jCheckBox3.isSelected();

            updatedSettings.bar_style = 1;

            updatedSettings.migrate();
            updatedSettings.clamp();

            if (!this.callback.applySettings(updatedSettings)) {
                System.err.println(
                        "SettingsPanelProvider - Apply failed"
                );
            }
        };

        jButton5.addActionListener(
                actionEvent -> runnable2.run()
        );

// Reset to Defaults
        jButton6.addActionListener(actionEvent -> {

            SettingsModel defaultSettings = new SettingsModel();

            defaultSettings.migrate();
            defaultSettings.clamp();

            jSpinner.setValue(defaultSettings.min_age_sec);
            jSpinner2.setValue(defaultSettings.max_age_sec);

            jCheckBox.setSelected(defaultSettings.age_weighting);
            jCheckBox2.setSelected(defaultSettings.only_best_bid_ask);

            jSpinner3.setValue(defaultSettings.levels_depth);

            jButton.setBackground(
                    new Color(defaultSettings.pc_cvd_bull_color, true)
            );

            jButton2.setBackground(
                    new Color(defaultSettings.pc_cvd_bear_color, true)
            );

            jButton3.setBackground(
                    new Color(defaultSettings.pc_cvd_neutral_color, true)
            );

            jButton4.setBackground(
                    new Color(defaultSettings.zero_line_color, true)
            );

            jButton.setForeground(
                    Av.contrastColor(jButton.getBackground())
            );

            jButton2.setForeground(
                    Av.contrastColor(jButton2.getBackground())
            );

            jButton3.setForeground(
                    Av.contrastColor(jButton3.getBackground())
            );

            jButton4.setForeground(
                    Av.contrastColor(jButton4.getBackground())
            );

            jSpinner4.setValue(
                    defaultSettings.bestQuoteTtlNs / 1000000L
            );

            jSpinner5.setValue(
                    defaultSettings.fillConfirmationWindowNs / 1000000L
            );

            jSpinner6.setValue(
                    defaultSettings.mboFreshWindowNs / 1000000L
            );

            jSpinner7.setValue(defaultSettings.maxMboOrders);
            jSpinner8.setValue(defaultSettings.maxPendingDecreaseEvents);
            jSpinner9.setValue(defaultSettings.maxTradeReferences);

            jSpinner10.setValue(
                    defaultSettings.tradeCleanupBudgetPerMaintenance
            );

            jSpinner11.setValue(
                    defaultSettings.orderMaintenanceInspectionBudget
            );

            jSpinner12.setValue(
                    defaultSettings.staleOrderAgeNs / 1000000000L
            );

            jSpinner13.setValue(
                    defaultSettings.updatePeriodNs / 1000000L
            );

            jSpinner14.setValue(
                    defaultSettings.prunePeriodNs / 1000000L
            );

            jCheckBox3.setSelected(defaultSettings.computeHistorical);

            jLabel.setText(
                    Av.historicalStatusText(defaultSettings.computeHistorical)
            );

            runnable.run();

            if (!this.callback.applySettings(defaultSettings)) {
                System.err.println(
                        "SettingsPanelProvider - Reset failed"
                );
            }
        });

        return new StrategyPanel[]{strategyPanel, strategyPanel2, strategyPanel3, strategyPanel4, strategyPanel5};
    }

    private static GridBagConstraints createConstraints() {
        GridBagConstraints gridBagConstraints = new GridBagConstraints();
        gridBagConstraints.insets = new Insets(3, 5, 3, 5);
        gridBagConstraints.fill = 2;
        gridBagConstraints.weightx = 1.0;
        return gridBagConstraints;
    }

    private static void addSettingRow(StrategyPanel strategyPanel, GridBagConstraints gridBagConstraints, int n, String string, JComponent jComponent) {
        gridBagConstraints.gridy = n;
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridwidth = 1;
        gridBagConstraints.weightx = 0.0;
        strategyPanel.add((Component)new JLabel(string), (Object)gridBagConstraints);
        gridBagConstraints.gridx = 1;
        gridBagConstraints.weightx = 1.0;
        strategyPanel.add((Component)jComponent, (Object)gridBagConstraints);
    }

    private static void addFullWidth(StrategyPanel strategyPanel, GridBagConstraints gridBagConstraints, int n, JComponent jComponent) {
        gridBagConstraints.gridy = n;
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.weightx = 1.0;
        strategyPanel.add((Component)jComponent, (Object)gridBagConstraints);
        gridBagConstraints.gridwidth = 1;
    }

    private static void addButtonRow(StrategyPanel strategyPanel, GridBagConstraints gridBagConstraints, int n, JButton jButton, JButton jButton2) {
        gridBagConstraints.gridy = n;
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridwidth = 1;
        gridBagConstraints.weightx = 1.0;
        strategyPanel.add((Component)jButton, (Object)gridBagConstraints);
        gridBagConstraints.gridx = 1;
        strategyPanel.add((Component)jButton2, (Object)gridBagConstraints);
    }

    private static String historicalStatusText(boolean bl) {
        return bl ? "History status: ENABLED \u2014 available historical frames are calculated and published." : "History status: DISABLED \u2014 no historical points are expected; publication starts at realtime.";
    }

    private static JSpinner integerSpinner(long l, long l2, long l3, long l4) {
        return new JSpinner(new SpinnerNumberModel(l, l2, l3, l4));
    }

    private static JSpinner decimalSpinner(double d, double d2, double d3, double d4) {
        return new JSpinner(new SpinnerNumberModel(d, d2, d3, d4));
    }

    private static void commitSpinner(JSpinner jSpinner) {
        try {
            jSpinner.commitEdit();
        }
        catch (Exception exception) {
            // empty catch block
        }
    }

    private static long integerValue(JSpinner jSpinner) {
        Av.commitSpinner(jSpinner);
        Object object = jSpinner.getValue();
        return object instanceof Number ? ((Number)object).longValue() : 0L;
    }

    private static double decimalValue(JSpinner jSpinner) {
        Av.commitSpinner(jSpinner);
        Object object = jSpinner.getValue();
        return object instanceof Number ? ((Number)object).doubleValue() : 0.0;
    }

    private static JButton createColorButton(int n) {
        JButton jButton = new JButton("Choose\u2026");
        jButton.setPreferredSize(new Dimension(120, 25));
        jButton.setBackground(new Color(n, true));
        jButton.setForeground(Av.contrastColor(jButton.getBackground()));
        jButton.setOpaque(true);
        jButton.setContentAreaFilled(true);
        jButton.setBorderPainted(true);
        jButton.addActionListener(actionEvent -> {
            Color color = jButton.getBackground();
            Color color2 = JColorChooser.showDialog(jButton, "Choose Color", color);
            if (color2 != null) {
                jButton.setBackground(color2);
                jButton.setForeground(Av.contrastColor(color2));
            }
        });
        return jButton;
    }

    private static Color contrastColor(Color color) {
        if (color == null) {
            return Color.WHITE;
        }
        double d = 0.2126 * (double)color.getRed() + 0.7152 * (double)color.getGreen() + 0.0722 * (double)color.getBlue();
        return d >= 140.0 ? Color.BLACK : Color.WHITE;
    }

    public static interface A {
        public boolean applySettings(SettingsModel var1);
    }
}

