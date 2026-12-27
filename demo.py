from eir import monthly_to_ear, real_yield, solve_monthly_eir
from schedule import build_reducing_schedule

principal = 10_000_000     # Rs. 10M (illustrative housing loan)
annual_rate = 0.14         # 14% nominal annual rate
months = 60                # 5 years
upfront_fee = 150_000      # Processing + valuation/insurance fee
inflation_rate = 0.06      # Illustrative inflation assumption

df = build_reducing_schedule(principal=principal, annual_rate=annual_rate, months=months)

# Month 0: loan proceeds minus upfront fee; Month 1..n: negative monthly payments
cash_flows = [principal - upfront_fee] + (-df["payment"]).tolist()

monthly_eir = solve_monthly_eir(cash_flows)
ear = monthly_to_ear(monthly_eir)
r_real = real_yield(ear, inflation_rate=inflation_rate)

print(f"Monthly Instalment (PMT): Rs. {df['payment'].iloc[0]:,.2f}")
print(f"Total Interest Paid:      Rs. {df['interest'].sum():,.2f}")
print(f"Nominal Annual Rate:      {annual_rate * 100:.2f}%")
print(f"Effective Annual Rate:    {ear * 100:.2f}%")
print(f"Real Yield (6% infl.):    {r_real * 100:.2f}%")