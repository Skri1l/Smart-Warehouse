# 0014. Process shelf photographs in the background through Apache Kafka

Status: Accepted
Date: 2026-12-17 (recorded on 2026-12-24, after the implementation was merged)

## Context

In the first version, a device sent a photograph and waited until the backend had received the count from Vision and updated the stock.

- Recognition on a processor without a graphics card takes several seconds, and the connection stayed open for the whole time.
- A short failure of Vision looked to the device like a failed upload, although the photograph had arrived.
- Two photographs of one shelf could be processed in the wrong order, and an older count could replace a newer one.

[RFC-0001](../rfcs/0001-image-ingestion-and-recognition-pipeline.md) proposed asynchronous processing but left the mechanism open.

## Decision

We will separate reception from recognition with the Kafka topic `image-events`.

- The backend stores the file, creates an event with the status `RECEIVED` and answers `202` with the event id. The answer does not wait for recognition; whether the device receives it before the consumer starts is not guaranteed.
- The message is sent after the database transaction has been committed (`@TransactionalEventListener`, `AFTER_COMMIT`), so a consumer never receives an event that does not exist.
- The message holds the event id, the shelf id and the company alias. The photograph stays in file storage.
- The key is the shelf id. The topic has three partitions, so photographs of one shelf are processed in order and different shelves in parallel.
- A repeated message for an event with the status `PROCESSED` is skipped.
- One broker in KRaft mode runs in the same Compose stack, locally and on the server.

## Alternatives considered

- **Thread pool inside the backend:** simpler, but tasks in memory are lost at a restart.
- **Table as a queue:** needs no new component, but ordering by shelf, parallel reading and repeated attempts would have to be programmed.
- **RabbitMQ:** suitable. Kafka was preferred because ordering by key is part of its basic model and the log can be read again.

## Consequences

- The upload time no longer depends on recognition, and a restart does not lose accepted work.
- There is one more component to operate. With 256 MB of heap it shares the 4 GB instance with the other containers.
- The device no longer receives the count or a processing error. The result is read from `GET /image-events/{id}`.
- Sending after the commit is not covered by the transaction: if the broker is unreachable at that moment, the event stays in `RECEIVED`.
- If recognition fails after the repeated attempts of the framework, the event stays in `PROCESSING` and is not marked `FAILED` automatically. The [runbook](../../Backend/runbooks/image-recognition-pipeline-degraded.md) covers both cases.
