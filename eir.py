import numpy as np
from scipy.optimize import brentq


def solve_monthly_eir(cash_flows: list[float]) -> float:
    """NPV(r) = sum(cf_t / (1 + r)^t) = 0 wenna monthly periodic rate r hoyanawa."""
    cf = np.asarray(cash_flows, dtype=float)
    t = np.arange(len(cf), dtype=float)

    def npv(r: float) -> float:
        return float(np.sum(cf / ((1.0 + r) ** t)))

    return float(brentq(npv, -0.99, 1.0, xtol=1e-12, maxiter=200))


def monthly_to_ear(monthly_rate: float) -> float:
    """Monthly rate -> Effective Annual Rate (EAR)."""
    return (1.0 + monthly_rate) ** 12 - 1.0


def real_yield(ear: float, inflation_rate: float) -> float:
    """Exact Fisher equation: (1 + EAR) / (1 + inflation) - 1."""
    return (1.0 + ear) / (1.0 + inflation_rate) - 1.0