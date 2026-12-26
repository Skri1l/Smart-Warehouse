# Requirements

Goals, stakeholders, user stories, quality requirements and risks of the project in December 2026. The same tables are used in the explanatory notes of the diploma. If a requirement changes, both places are updated.

## Goals and indicators

| Business goal | Indicator | Target | State |
|---|---|---|
| Exact counts on labelled photographs | 25 of 25 cans, 22 of 22 paper rolls | Achieved on both sets. The settings were chosen on the same photographs |
| Planning examples solved correctly | 20 of 20 | Not evaluated: the module was rewritten after the first measurement, and the 20 examples were not repeated |
| Hands-on time compared with manual registration | At most 70% | Not evaluated: no measurement sessions were held |
| Users completing three tasks without help | At least 4 of 5 | Not evaluated: no sessions with users were held |

The two sets of photographs have different starting points and are not compared with each other. The cans were counted by the original COCO detector. The paper rolls were added in December, when this detector had already been replaced, so their baseline is the setting used for cans. The first planning version (30 October 2026) subtracted orders from the current stock and took into account neither expiration dates nor regular sales.

State in December 2026:

| Indicator | Target | State |
|---|---|---|
| Exact counts on labelled photographs | 47 of 47 | Achieved: 47 of 47. The settings were chosen on the same photographs |
| Planning examples solved correctly | 20 of 20 | Not evaluated: the module was rewritten after the first measurement, and the 20 examples were not repeated |
| Hands-on time compared with manual registration | At most 70% | Not evaluated: no measurement sessions were held |
| Users completing three tasks without help | At least 4 of 5 | Not evaluated: no sessions with users were held |

## Stakeholders

| Stakeholder | Interest | Influence | What the stakeholder needs | How the system responds |
|---|---|---|---|---|
| Warehouse owner | Accurate stock and lower handling costs | High | Reliable quantities for decisions on purchases | Current balance per shelf, complete history of changes, explained recommendations |
| Manager | Resolution of discrepancies, timely purchases | High | The origin of each quantity and a plan for the coming days | Movements linked to photographs, planning from an order file, decision on each recommendation |
| Administrator | Control of access, shelves and devices | High | Management of the members of the company and of the equipment | Assignment of roles, registration of shelves and cameras, isolation of company data |
| Worker | Speed | Medium | To find a product without searching the whole warehouse | Product page with the shelves on which it is stored, interface for a phone |
| Accounting | Evidence for recorded quantities | Medium | Confirmation of when and why a quantity changed | History with time, type, source and photograph |
| Project team and supervisor | A complete and verifiable project | High | Clear scope, testable requirements, documentation | Backlog with priorities, architecture decision records, automated checks |
| Shelf device (technical participant) | Delivery of photographs | Low | A stable interface and an answer without a long wait | The answer does not wait for recognition; photographs are kept in an outbox during a failure of the connection |

The influence is a qualitative assessment by the team and not the result of a survey.

## User stories

The backlog was refined after the business analysis. The original identifiers were kept, so the numbering has gaps.

| ID | User story | Priority | Status |
|---|---|---|---|
| US01 | As a user, I want to sign in securely so that I can use only the functions permitted to me. | Must | Implemented |
| US02 | As an administrator, I want to assign roles to the members of my company so that planning and administration are available only to the right people. | Must | Implemented |
| US03 | As a manager, I want to maintain product details so that stock and planning use consistent product definitions. | Must | Implemented |
| US04 | As an administrator, I want to register shelves and their cameras so that every photograph belongs to a known shelf. | Must | Implemented |
| US05 | As an administrator, I want photographs accepted at once and processed in the background so that a device does not wait for recognition. | Must | Implemented |
| US06 | As a manager, I want counts for configured products so that supported shelf changes can be assessed automatically. | Must | Implemented |
| US07 | As a manager, I want confirmed observations applied as one change so that stock and history can never disagree. | Must | Implemented |
| US08 | As a manager, I want repeated and outdated observations controlled so that retries cannot distort the stock. | Must | Implemented |
| US10 | As a manager, I want traceable corrections and history so that I can explain every discrepancy. | Must | Implemented |
| US11 | As a worker, I want to find product locations so that I pick goods from the correct shelf. | Must | Implemented |
| US13 | As a manager, I want to record dated demand so that future shortages can be calculated. | Must | Implemented |
| US14 | As a manager, I want available stock calculated for the demand date so that a shortage is not hidden. | Must | Implemented |
| US15 | As a manager, I want explained replenishment recommendations so that I can prepare the required stock in time. | Must | Implemented |
| US16 | As a manager, I want to accept, edit or reject recommendations so that purchasing decisions remain accountable. | Must | Implemented |
| US17 | As a manager, I want a baseline demand forecast so that past consumption can support planning when enough data exists. | Should | Implemented |
| US18 | As a user, I want a dashboard for my role so that I can see how fresh the stock data is and what actions are waiting. | Should | Implemented |
| US19 | As a developer of the team, I want documented interfaces so that the application, the device and the recognition service communicate consistently. | Should | Implemented |
| US20 | As a user, I want to work in a browser on a phone, tablet or computer so that I do not have to install an application. | Should | Implemented |

### Removed or changed stories

| Story | Priority | Decision and reason |
|---|---|---|
| US09. Review of doubtful counts | Must | Removed. The experiment showed that the quality rule finds 72% of wrong counts but almost none caused by covered goods. A review would add work without making the count reliable. A wrong count is corrected afterwards with the help of the history |
| US12. Shelf suggestion for incoming goods | Should | Removed. The story was on the agreed list of functions to drop first if time ran short |
| US20. Packaged desktop application | Should | Changed. The system became a hosted service, so a browser application replaced the installer |
| US21. Requests sent to a supplier | Won’t | Removed. It was planned for a future release from the beginning |
| US22. Notifications about shortages | Could | Removed. It was the first function on the list to drop |

## Non-functional requirements

| ID | Quality | Requirement | Verification | State |
|---|---|---|---|---|
| NFR01 | Performance | At least 95% of read requests are completed within two seconds | 500 read requests, of which at least 475 must meet the limit | Not measured |
| NFR02 | Performance | The answer to an upload does not wait for recognition | Controller test: answer 202 with the identifier of the event; recognition runs in a separate consumer | Met |
| NFR03 | Integrity | Repeated, outdated and interrupted uploads do not create duplicate movements or partial changes | Tests of background processing and of the stock update; the update is one transaction | Met |
| NFR04 | Security | All remote connections use TLS 1.2 or later | Configuration of the proxy; HTTP is redirected to HTTPS | Met by configuration |
| NFR05 | Security | Permissions are checked on the server | `AuthIntegrationTest` | Met for planning, users and company members; ordinary operations are open to all roles |
| NFR06 | Security | A company cannot read or change data of another company | `TenantIsolationIntegrationTest` | Met |
| NFR07 | Availability | At least 99% of checks succeed during a 72-hour test | One check per minute: at least 4,277 of 4,320 must succeed | Not measured |
| NFR08 | Recoverability | A backup of the databases and photographs is made once a day | Scheduled job, storage in Amazon S3 for 14 days | Implemented |
| NFR09 | Traceability | Every automatic change can be followed back to its photograph | The movement refers to the image event; tests of the stock update | Met |
| NFR10 | Usability | The interface works from a width of 360 pixels | Layout tests of eight screens in seven sizes, the smallest is 360 pixels wide | Met |
| NFR11 | Usability | At least four of five users complete the key tasks without help | Session with test users | Not measured |
| NFR12 | Maintainability | All interfaces are described with OpenAPI | The pipeline rebuilds the description and fails if the stored file is out of date | Met |
| NFR13 | Maintainability | Line coverage of the server code is at least 90% | JaCoCo in the build: 99.80% in the last recorded run | Met |
| NFR14 | Privacy | Cameras are directed at goods; photographs are available only to signed-in members of the company | Placement rules for the customer; access rules of the server | Access rules met; placement depends on the customer |

Requirements that are not measured have target values only. They are acceptance criteria for the final evaluation and not results.

## Risk register

| Risk | Probability | Impact | Response |
|---|---|---|---|
| Wrong counts caused by covered goods or unfamiliar images | High | High | Restrict shelf configuration, take a new photograph, keep the history with photographs |
| Redesign of the waiting upload into background processing | High | High | Deliver in steps and preserve the transactional update |
| Interfaces drift between components | High | Medium | Fix message formats, check the interface description in the pipeline |
| Scope exceeds the capacity of two people | Medium | High | Build the Must chain first, apply the agreed order of reduction |
| Not enough history for forecasting | High | Medium | Keep explicit demand, mark synthetic data |
| Cloud hosting or hardware unavailable | Medium | Medium | Keep the emulator and a local installation |
| Open endpoints or exposed credentials | Medium | High | Enforce roles, store secrets outside the repository |
| Licence terms of the detector | Medium | High | Publish the code, obtain a licence or replace the detector before distribution |
| No baseline or no participants for measurements | Medium | Medium | Schedule sessions early and report limits openly |

## Personal data

- The system stores the name, e-mail address and role of a user.
- A person may appear in a photograph by accident, so cameras are directed at goods, and photographs are available only to signed-in members of the company.
- Sound is not recorded.
- Before real use, the customer company documents the purpose and the lawful basis of processing.
- The prototype works only with test accounts and photographs of goods.
