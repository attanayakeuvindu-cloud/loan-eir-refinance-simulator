import pandas as pd


def build_reducing_schedule(principal: float, annual_rate: float, months: int) -> pd.DataFrame:
    """Reducing balance loan amortization schedule ekak hadanawa."""
    monthly_rate = annual_rate / 12.0

    # Standard annuity (PMT) formula
    if monthly_rate == 0:
        pmt = principal / months
    else:
        pmt = principal * (monthly_rate * (1 + monthly_rate) ** months) / ((1 + monthly_rate) ** months - 1)

    balance = principal
    rows = []

    for month in range(1, months + 1):
        interest = balance * monthly_rate
        principal_paid = pmt - interest
        balance = max(0.0, balance - principal_paid)

        rows.append({
            "month": month,
            "payment": round(pmt, 2),
            "interest": round(interest, 2),
            "principal_paid": round(principal_paid, 2),
            "ending_balance": round(balance, 2),
        })

    return pd.DataFrame(rows)


if __name__ == "__main__":
    # Example: Rs. 100,000 loan, 12% annual rate, 3 months
    df = build_reducing_schedule(principal=100_000, annual_rate=0.12, months=3)
    print(df.to_string(index=False))
    print(f"\nTotal Interest: Rs. {df['interest'].sum():,.2f}")