# Loan Amortization, EIR & Refinancing Simulator

Java Swing GUI (`LoanSimulatorGUI.java`) and Python helper scripts (`demo.py`, `eir.py`, `schedule.py`) for loan schedules, effective interest rates, and refinancing checks.

## Features & Methodology
- **Loan Types:** Standard amortization and refinancing scenarios.
- **DSR Gate:** 60% paysheet Debt Service Ratio check.
- **EIR / EAR & Real Yield:** Effective rate calculation and Fisher equation adjustment using inflation (`pi`).

## Build & Run (JDK 25)
```powershell
& "C:\Program Files\Java\jdk-25\bin\javac.exe" LoanSimulatorGUI.java
& "C:\Program
