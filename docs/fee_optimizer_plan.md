# Fee & Tax Optimizer — Feature Plan

## What it does

Analyzes a user's withdrawal and sending history against the official MTN and Airtel
Uganda fee tables to recommend smarter transaction amounts that minimize fees.

Example: "You withdrew UGX 24,000 and paid UGX 880 in fees. Withdrawing UGX 30,000
costs the same fee — you left UGX 6,000 on the table."

---

## Data foundation (already built / in progress)

The `transactions` table stores a `fee_and_tax` column (Long?, nullable) populated
by the SMS parser for every withdrawal and send transaction.

This is the raw data the optimizer reads. No extra collection needed.

---

## MTN Uganda fee table (withdrawals)

| Amount range (UGX) | Fee (UGX) |
|--------------------|-----------|
| 500 – 2,500 | 350 |
| 2,501 – 5,000 | 550 |
| 5,001 – 15,000 | 750 |
| 15,001 – 30,000 | 880 |
| 30,001 – 45,000 | 1,100 |
| 45,001 – 60,000 | 1,400 |
| 60,001 – 125,000 | 1,650 |
| 125,001 – 250,000 | 2,200 |
| 250,001 – 500,000 | 3,300 |
| 500,001 – 1,000,000 | 4,950 |
| 1,000,001 – 2,000,000 | 8,250 |
| 2,000,001 – 4,000,000 | 16,500 |

Tax (EFRIS levy) = 15% of fee, added on top.
Total cost = amount + fee + (fee × 0.15)

## Airtel Uganda fee table (withdrawals)

| Amount range (UGX) | Fee (UGX) |
|--------------------|-----------|
| 500 – 2,500 | 350 |
| 2,501 – 5,000 | 550 |
| 5,001 – 15,000 | 750 |
| 15,001 – 30,000 | 880 |
| 30,001 – 45,000 | 1,100 |
| 45,001 – 60,000 | 1,400 |
| 60,001 – 125,000 | 1,650 |
| 125,001 – 250,000 | 2,200 |
| 250,001 – 500,000 | 3,300 |
| 500,001 – 1,000,000 | 4,950 |

Tax = 15% of fee (same structure).

> **Note:** Verify these tables against the latest MTN/Airtel tariff sheets before
> shipping. Fees change occasionally. Store them as constants in a
> `FeeTable.kt` object — never hardcode in the UI.

---

## MTN Uganda fee table (sending / P2P)

| Amount range (UGX) | Fee (UGX) |
|--------------------|-----------|
| 500 – 2,500 | 350 |
| 2,501 – 5,000 | 550 |
| 5,001 – 15,000 | 750 |
| 15,001 – 45,000 | 880 |
| 45,001 – 125,000 | 1,100 |
| 125,001 – 250,000 | 1,650 |
| 250,001 – 500,000 | 2,750 |
| 500,001 – 1,000,000 | 4,400 |
| 1,000,001 – 4,000,000 | 8,250 |

Sending is tax-free (no EFRIS levy on P2P sends as of 2026).

## Airtel Uganda fee table (sending / P2P)

Same bracket structure as MTN sends (verify before shipping).

---

## Recommendation logic

```
fun recommendWithdrawal(desired: Long, sim: SimType): WithdrawalRecommendation {
    val currentFee  = feeForAmount(desired, sim)
    val bracketTop  = bracketUpperBound(desired, sim)
    val extraAmount = bracketTop - desired
    val extraCost   = 0L  // same fee bracket — zero extra cost

    return if (extraAmount in 1..MAX_USEFUL_EXTRA) {
        WithdrawalRecommendation(
            suggestedAmount = bracketTop,
            youSave         = extraAmount,      // extra cash at zero extra fee
            feeEither       = currentFee
        )
    } else {
        WithdrawalRecommendation(suggestedAmount = desired, youSave = 0, feeEither = currentFee)
    }
}
```

`MAX_USEFUL_EXTRA` = 5,000 UGX. Recommendations beyond that feel aggressive.

### Where to show it

- **Withdrawal detail screen** (TypeGroupDetailScreen, WITHDRAWAL filter):
  Banner at top: "Your last withdrawal was at UGX X. Withdrawing UGX Y would
  have cost the same fee and given you UGX Z more cash."

- **Future: inline as user types** (if a manual transaction entry screen is added):
  Real-time suggestion as user types the amount.

---

## Implementation checklist (future sprint)

- [ ] Create `FeeTable.kt` with MTN + Airtel brackets as sealed objects
- [ ] Create `FeeOptimizer.kt` use case: takes `amount + SimType`, returns recommendation
- [ ] Unit test `FeeOptimizer` against bracket boundaries (edge cases: exactly at boundary,
      1 below, 1 above)
- [ ] Add recommendation card to `TypeGroupDetailScreen` (withdrawal view)
- [ ] Verify fee tables against current MTN/Airtel published tariffs before shipping
- [ ] Consider: should `fee_and_tax` data drive a "fees paid this month" stat on dashboard?

---

## Why one column (`fee_and_tax`) not two

The SMS combines fee + tax into a single deduction from balance. Storing them
separately would require verifying the 15% split calculation on every parse, which
introduces rounding risk. The optimizer reconstructs the fee bracket from the
stored amount — it does not need to separate fee from tax.

If the tax rate ever changes (URA policy), only `FeeTable.kt` needs updating.
