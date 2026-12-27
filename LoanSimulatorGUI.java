import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Locale;

public class LoanSimulatorGUI extends JFrame {

    private final JComboBox<String> loanTypeBox = new JComboBox<>(
            new String[]{"Housing Loan", "Vehicle Lease", "Personal Loan"}
    );
    private final JTextField paysheetField = new JTextField("250000");
    private final JTextField principalField = new JTextField("10000000");
    private final JTextField monthsField = new JTextField("180");
    private final JTextField rateField = new JTextField("12.5");
    private final JTextField inflationField = new JTextField("6.0");

    private final JLabel statusLabel = new JLabel("Ready");
    private final JLabel maxAllowedLabel = new JLabel("-");
    private final JLabel emiLabel = new JLabel("-");
    private final JLabel dsrLabel = new JLabel("-");
    private final JLabel earLabel = new JLabel("-");
    private final JLabel realYieldLabel = new JLabel("-");

    private final DefaultTableModel scenarioModel = new DefaultTableModel(
            new String[]{"Scenario", "Nominal Rate", "Monthly EMI", "60% Rule", "Total Interest", "EIR (EAR)", "Real Yield"},
            0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final DefaultTableModel scheduleModel = new DefaultTableModel(
            new String[]{"Month", "Payment", "Interest", "Principal Paid", "Ending Balance"},
            0
    ) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };

    private final JTable scenarioTable = new JTable(scenarioModel);
    private final JTable scheduleTable = new JTable(scheduleModel);

    private final double[] scenarioRates = new double[4];
    private final String[] scenarioNames = {"Lower (-1.5%)", "Base Rate", "Hike (+1.5%)", "Stress (+3.0%)"};

    public LoanSimulatorGUI() {
        super("Loan Eligibility, EIR & Amortization Simulator (Java Swing)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1080, 760);
        setLocationRelativeTo(null);

        setLayout(new BorderLayout(10, 10));
        ((JComponent) getContentPane()).setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        add(buildInputPanel(), BorderLayout.NORTH);
        add(buildCenterPanel(), BorderLayout.CENTER);
        add(buildBottomPanel(), BorderLayout.SOUTH);

        loanTypeBox.addActionListener(e -> applyPreset());
        scenarioTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int row = scenarioTable.getSelectedRow();
                if (row >= 0 && row < scenarioRates.length) {
                    refreshSelectedMetricsAndSchedule(scenarioRates[row], scenarioNames[row]);
                }
            }
        });

        calculateAll();
    }

    private JPanel buildInputPanel() {
        JPanel panel = new JPanel(new GridLayout(2, 5, 8, 8));
        panel.setBorder(BorderFactory.createTitledBorder("Inputs (Illustrative Presets)"));

        panel.add(labeled("Loan Type", loanTypeBox));
        panel.add(labeled("Paysheet Net (LKR)", paysheetField));
        panel.add(labeled("Principal (LKR)", principalField));
        panel.add(labeled("Months", monthsField));
        panel.add(labeled("Base Rate (%)", rateField));
        panel.add(labeled("Inflation (%)", inflationField));

        JButton calcBtn = new JButton("Calculate");
        calcBtn.addActionListener(e -> calculateAll());
        panel.add(labeled("Action", calcBtn));

        JButton csvBtn = new JButton("Export CSV");
        csvBtn.addActionListener(e -> exportScheduleCsv());
        panel.add(csvBtn);

        return panel;
    }

    private JSplitPane buildCenterPanel() {
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        split.setResizeWeight(0.38);

        JPanel scenarioPanel = new JPanel(new BorderLayout());
        scenarioPanel.setBorder(BorderFactory.createTitledBorder("Rate Scenarios (Click a row to inspect schedule)"));
        scenarioPanel.add(new JScrollPane(scenarioTable), BorderLayout.CENTER);

        JPanel schedulePanel = new JPanel(new BorderLayout());
        schedulePanel.setBorder(BorderFactory.createTitledBorder("Amortization Schedule"));
        schedulePanel.add(new JScrollPane(scheduleTable), BorderLayout.CENTER);

        split.setTopComponent(scenarioPanel);
        split.setBottomComponent(schedulePanel);
        return split;
    }

    private JPanel buildBottomPanel() {
        JPanel wrap = new JPanel(new BorderLayout(8, 8));

        JPanel kpis = new JPanel(new GridLayout(1, 5, 8, 8));
        kpis.add(kpiCard("Max Allowed (60%)", maxAllowedLabel));
        kpis.add(kpiCard("Selected EMI", emiLabel));
        kpis.add(kpiCard("DSR Used", dsrLabel));
        kpis.add(kpiCard("EIR (EAR)", earLabel));
        kpis.add(kpiCard("Real Yield", realYieldLabel));

        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD, 13f));
        wrap.add(statusLabel, BorderLayout.NORTH);
        wrap.add(kpis, BorderLayout.CENTER);
        return wrap;
    }

    private JPanel labeled(String title, JComponent comp) {
        JPanel p = new JPanel(new BorderLayout(2, 2));
        p.add(new JLabel(title), BorderLayout.NORTH);
        p.add(comp, BorderLayout.CENTER);
        return p;
    }
    

    private JPanel kpiCard(String title, JLabel valueLabel) {
        JPanel p = new JPanel(new BorderLayout(2, 2));
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)
        ));
        p.add(new JLabel(title), BorderLayout.NORTH);
        valueLabel.setFont(valueLabel.getFont().deriveFont(Font.BOLD, 14f));
        p.add(valueLabel, BorderLayout.CENTER);
        return p;
    }

    private void applyPreset() {
        String selected = (String) loanTypeBox.getSelectedItem();
        if ("Vehicle Lease".equals(selected)) {
            principalField.setText("5000000");
            monthsField.setText("60");
            rateField.setText("15.5");
        } else if ("Personal Loan".equals(selected)) {
            principalField.setText("1500000");
            monthsField.setText("36");
            rateField.setText("18.0");
        } else {
            principalField.setText("10000000");
            monthsField.setText("180");
            rateField.setText("12.5");
        }
        calculateAll();
    }

    private void calculateAll() {
        try {
            double paysheet = parsePositive(paysheetField.getText(), "Paysheet");
            double principal = parsePositive(principalField.getText(), "Principal");
            int months = Math.max(1, Integer.parseInt(monthsField.getText().trim()));
            double baseRate = Math.max(0.0, Double.parseDouble(rateField.getText().trim()));
            double inflation = Double.parseDouble(inflationField.getText().trim()) / 100.0;

            double maxAllowed = paysheet * 0.60;
            double[] deltas = {-1.5, 0.0, 1.5, 3.0};

            scenarioModel.setRowCount(0);
            for (int i = 0; i < deltas.length; i++) {
                double r = Math.max(0.0, baseRate + deltas[i]);
                scenarioRates[i] = r;

                double emi = calcPmt(principal, r, months);
                double totalInterest = calcTotalInterest(principal, r, months, emi);
                double ear = solveEar(principal, months, emi);
                double realYield = (1.0 + ear) / (1.0 + inflation) - 1.0;
                String rule = emi <= maxAllowed ? "PASS (<=60%)" : "FAIL (>60%)";

                scenarioModel.addRow(new Object[]{
                        scenarioNames[i],
                        fmtPct(r),
                        fmtRs(emi),
                        rule,
                        fmtRs(totalInterest),
                        fmtPct(ear * 100.0),
                        fmtPct(realYield * 100.0)
                });
            }

            refreshSelectedMetricsAndSchedule(baseRate, "Base Rate");
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid numeric input: " + ex.getMessage(), "Input Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshSelectedMetricsAndSchedule(double ratePct, String label) {
        double paysheet = Double.parseDouble(paysheetField.getText().trim());
        double principal = Double.parseDouble(principalField.getText().trim());
        int months = Math.max(1, Integer.parseInt(monthsField.getText().trim()));
        double inflation = Double.parseDouble(inflationField.getText().trim()) / 100.0;

        double maxAllowed = paysheet * 0.60;
        double emi = calcPmt(principal, ratePct, months);
        double ear = solveEar(principal, months, emi);
        double realYield = (1.0 + ear) / (1.0 + inflation) - 1.0;
        double dsr = paysheet > 0 ? (emi / paysheet) * 100.0 : 0.0;
        boolean ok = emi <= maxAllowed;

        maxAllowedLabel.setText(fmtRs(maxAllowed));
        emiLabel.setText(fmtRs(emi));
        dsrLabel.setText(fmtPct(dsr));
        earLabel.setText(fmtPct(ear * 100.0));
        realYieldLabel.setText(fmtPct(realYield * 100.0));

        if (ok) {
            statusLabel.setForeground(new Color(22, 101, 52));
            statusLabel.setText("ELIGIBLE — Within 60% Paysheet Cap (" + label + " @ " + fmtPct(ratePct) + ")");
        } else {
            statusLabel.setForeground(new Color(153, 27, 27));
            statusLabel.setText("NOT ELIGIBLE — Exceeds 60% Paysheet Cap (" + label + " @ " + fmtPct(ratePct) + ")");
        }

        scheduleModel.setRowCount(0);
        double iRate = (ratePct / 100.0) / 12.0;
        double bal = principal;
        for (int m = 1; m <= months; m++) {
            double interest = bal * iRate;
            double prin = Math.min(emi - interest, bal);
            bal = Math.max(0.0, bal - prin);
            scheduleModel.addRow(new Object[]{
                    m,
                    fmtRs(interest + prin),
                    fmtRs(interest),
                    fmtRs(prin),
                    fmtRs(bal)
            });
        }
    }

    private void exportScheduleCsv() {
        if (scheduleModel.getRowCount() == 0) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("loan_schedule_java.csv"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try (PrintWriter out = new PrintWriter(new FileWriter(chooser.getSelectedFile()))) {
                out.println("Month,Payment,Interest,Principal_Paid,Ending_Balance");
                for (int r = 0; r < scheduleModel.getRowCount(); r++) {
                    out.printf(Locale.US, "%s,%s,%s,%s,%s%n",
                            scheduleModel.getValueAt(r, 0),
                            cleanNum(scheduleModel.getValueAt(r, 1)),
                            cleanNum(scheduleModel.getValueAt(r, 2)),
                            cleanNum(scheduleModel.getValueAt(r, 3)),
                            cleanNum(scheduleModel.getValueAt(r, 4))
                    );
                }
                JOptionPane.showMessageDialog(this, "CSV exported successfully.");
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private static double parsePositive(String s, String name) {
        double v = Double.parseDouble(s.trim());
        if (v <= 0) throw new NumberFormatException(name + " must be > 0");
        return v;
    }

    private static double calcPmt(double principal, double annualRatePct, int months) {
        double i = (annualRatePct / 100.0) / 12.0;
        if (i == 0.0) return principal / months;
        double factor = Math.pow(1.0 + i, months);
        return principal * (i * factor) / (factor - 1.0);
    }

    private static double calcTotalInterest(double principal, double annualRatePct, int months, double emi) {
        double iRate = (annualRatePct / 100.0) / 12.0;
        double bal = principal;
        double totalInt = 0.0;
        for (int m = 1; m <= months; m++) {
            double interest = bal * iRate;
            double prin = Math.min(emi - interest, bal);
            bal = Math.max(0.0, bal - prin);
            totalInt += interest;
        }
        return totalInt;
    }

    private static double solveEar(double principal, int months, double payment) {
        double lo = 0.0, hi = 0.25;
        for (int k = 0; k < 80; k++) {
            double mid = (lo + hi) / 2.0;
            double npv = principal;
            double denom = 1.0;
            for (int t = 1; t <= months; t++) {
                denom *= (1.0 + mid);
                npv -= payment / denom;
            }
            if (npv > 0.0) lo = mid; else hi = mid;
        }
        double rMonthly = (lo + hi) / 2.0;
        return Math.pow(1.0 + rMonthly, 12.0) - 1.0;
    }

    private static String fmtRs(double v) {
        return String.format(Locale.US, "Rs. %,.2f", v);
    }

    private static String fmtPct(double v) {
        return String.format(Locale.US, "%.2f%%", v);
    }

    private static String cleanNum(Object val) {
        return val.toString().replace("Rs. ", "").replace(",", "");
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LoanSimulatorGUI().setVisible(true));
    }
}
/*
 * Methodology Note — Variable Impact on Final Outcomes:
 * 1. Upfront Fee (processing/valuation/insurance):
 *    - Reduces net loan proceeds in solveEar() (NPV cash-flow solver), which raises
 *      Effective Interest Rate (EIR / EAR) and subsequently shifts Real Yield.
 *    - Does NOT affect monthly EMI (PMT), the 60% paysheet DSR gate, total
 *      scheduled interest, or the amortization table.
 * 2. Inflation Rate (pi):
 *    - Used only in the exact Fisher equation: realYield = (1 + EAR) / (1 + pi) - 1.
 *    - Does NOT affect EMI, the 60% paysheet DSR gate, EIR (EAR), total
 *      scheduled interest, or the amortization table.
 */