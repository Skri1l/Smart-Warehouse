# 0018. Forecast regular sales with the average of the same weekday

Status: Accepted
Date: 2026-12-02 (recorded on 2026-12-24)

## Context

Planning needs the expected sales of future days. There is no real sales history, only the movements collected since the system started. The manager decides on every purchase and has to understand why it is suggested.

## Decision

The forecast of a day is the mean of the sales on the same weekday during the last four weeks, rounded up. Days without sales count as zero. The demand of a day is the sum of known orders and this forecast. The method is behind the interface `ForecastStrategy`.

## Alternatives considered

- **Neural network or seasonal statistical model:** with four weeks of data an advantage could not be shown, and a manager could not verify the result.
- **Known orders only:** ignores regular sales and hides shortages.

## Consequences

- The explanation of a recommendation lists every component, and it can be checked by hand.
- The method does not react to trends, holidays or promotions.
- The error of the forecast was not measured, because there is no real history. When data become available, it should be compared with the last value of the same weekday on a later period.
