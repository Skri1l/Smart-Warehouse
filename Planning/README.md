# Planning service

Plans purchases for the warehouse (FR-12 – FR-15; reasons for the method: [ADR-0018](../Documentation/adr/0018-weekday-average-forecast.md)). It takes an order file, predicts regular
sales for every day, plays stock forward day by day and stores replenishment recommendations in the Backend,
where a manager approves or rejects them.

## How a plan is made

1. **Orders.** The uploaded Excel file lists known orders: order number | SKU | product name | quantity | date of
   need. Planning starts tomorrow; lines dated today or earlier are ignored with a warning.
2. **Data from the Backend** (`GET /planning/snapshot`): stock batches with their expiration dates and the daily
   sales of the last `PLANNING_HISTORY_WEEKS` weeks. Sales are outgoing stock movements, including camera updates,
   except transfers between shelves and write-offs.
3. **Forecast.** For every planned day the expected regular sales are the average of the same weekday in the
   history period, rounded up (`WeekdayAverageForecastStrategy`). Days without sales count as zero.
   The strategy is behind the `ForecastStrategy` interface, so a better model can replace it.
4. **Day by day**, from tomorrow until the last order date (at least `PLANNING_MIN_HORIZON_DAYS` ahead):
   - goods past their expiration date are removed. A batch expiring on the 30th can still be used on the 30th
     and is gone on the 31st;
   - demand = ordered quantity + forecast, taken from the batches that expire first;
   - if stock is not enough, a purchase of the missing units is recommended, to be ordered
     `PLANNING_LEAD_TIME_DAYS` (1) days before the day. Each short day gets its own purchase.
5. **Saving** (`POST /planning/recommendations` on the Backend): new recommendations are created as `NEW`, open
   ones for the same product and day are updated, open ones the run no longer needs are removed. Recommendations
   a manager already approved, rejected or ordered are never changed.

### Example

Today is Monday. Over the last 4 weeks the café sold on average 10 cans of cola on Tuesdays, 30 on Wednesdays and
20 on Thursdays. There are 130 cans in stock and one known order: a banquet on Thursday for 100 cans.

| Day | Stock in the morning | Ordered | Forecast | Missing |
|---|---|---|---|---|
| Tue | 130 | 0 | 10 | 0 |
| Wed | 120 | 0 | 30 | 0 |
| Thu | 90 | 100 | 20 | **30** |

Recommendation: order 30 cans on Wednesday, needed on Thursday, with the explanation
`Short of 30 on 2026-12-10 (Thu): need 120 = ordered 100 [B-17] + forecast 20 (average of the last 4 Thus …)…`.

An example order file for the demo shelves (COCA-COLA and TOILET-PAPER, 11 to 13 January 2027) is [`samples/orders-demo.xlsx`](samples/orders-demo.xlsx).
Move the dates forward when they have passed: past orders are ignored.
Managers upload such a file on the web UI's *Purchasing* page (*Plan purchases*).

## API

`POST /planning` (multipart, part `file`, optional `dryRun=true` to calculate without saving). The response contains
the recommendations, the day-by-day plan of every product, warnings and what the Backend did with the result.
Errors: `400` with every invalid row listed, `401` / `403` if the user may not plan, `502` if the Backend is unavailable.
Swagger UI: `http://localhost:8081/swagger-ui.html`.

## Running

Planning has no account of its own. It takes the token of the user from the `Authorization: Bearer` header or from the
cookie `SW_SESSION` and calls the Backend with it, so the user needs the `MANAGER` or `ADMIN` role and the plan covers
only the company of this user. Without a token the answer is `401`, without the role `403`.

| Variable | Default | Meaning |
|---|---|---|
| `BACKEND_BASE_URL` | `http://localhost:8080` | Backend address |
| `PLANNING_HISTORY_WEEKS` | 4 | Weeks of sales history used by the forecast |
| `PLANNING_LEAD_TIME_DAYS` | 1 | Days from order to delivery |
| `PLANNING_MIN_HORIZON_DAYS` | 7 | Minimum number of days planned |
| `PLANNING_PORT` | 8081 | HTTP port |

Locally: `mvn spring-boot:run` with the variables above, or `docker compose up` from `Backend/`, which starts
Planning next to the Backend.
