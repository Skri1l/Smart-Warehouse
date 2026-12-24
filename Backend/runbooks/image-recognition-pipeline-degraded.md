# Runbook: Image recognition pipeline stuck or failing

## Symptom

Photographs are accepted (`202`), but the stock does not change. Image events stay in `RECEIVED` or `PROCESSING` and do not reach `PROCESSED`.

## Impact

Changes on camera shelves do not appear. Stock that is already confirmed is not damaged: the balance, the movement and the status are saved in one transaction. Reading and manual stock changes still work.

## Diagnosis

The container names below are those of the local stack. On the server use `sudo docker compose -f /opt/smart-warehouse/repo/deploy/docker-compose.prod.yml` in a Session Manager shell, or the CloudWatch log group `/smart-warehouse/prod`.

1. See which status the events have. Through the API (`GET /image-events/status/RECEIVED`, `GET /image-events/status/PROCESSING`) or in the database:
   ```sql
   select id, company_alias, shelf_id, device_id, processing_status, received_at
   from image_events
   where processing_status in ('RECEIVED', 'PROCESSING')
     and received_at < now() - interval '10 minutes'
   order by received_at;
   ```
2. Check the containers and the backend log:
   ```bash
   docker compose ps
   docker compose logs --tail 200 backend
   ```
3. Compare the status and the message:

| Status | Message in the log | Cause |
|---|---|---|
| `RECEIVED` | `Failed to send image event` | Kafka was unreachable when the photograph arrived |
| `RECEIVED` | no message about this event | The consumer is not running or is still busy with earlier photographs |
| `PROCESSING` | `Vision service request failed` | Vision is stopped, still loading the model or out of memory |
| `PROCESSING` | `Device is inactive` | The device was deactivated |
| `PROCESSING` | `Camera processing requires exactly one stock record on the shelf` | The shelf has no stock record or several |
| `PROCESSING` | `An image with the same or a later capture time was already processed` | Late or repeated photograph; nothing to fix |

4. Check how far the consumer is behind:
   ```bash
   docker compose exec kafka /opt/kafka/bin/kafka-consumer-groups.sh \
     --bootstrap-server kafka:29092 --describe --group smart-warehouse-backend
   ```
   On the server the address is `kafka:9092`. A growing `LAG` means that photographs arrive faster than Vision counts them.

## Mitigation

1. **Kafka is down:** `docker compose up -d kafka`, wait until it is healthy. Events that stayed in `RECEIVED` were never sent, so take a new photograph of the shelf.
2. **Vision is down:** `docker compose restart vision`, wait until it is healthy, take a new photograph.
3. **Wrong shelf setup:** activate the device or leave exactly one stock record on the shelf, then take a new photograph.
4. **Stock is needed at once:** correct it by hand (`PUT /shelf-stock/{id}` and `POST /stock-movements`).

There is no automatic replay. A new photograph is enough, because the count sets the balance and does not depend on the photographs that were lost. Old events can stay in the database: they do not affect later ones.

## Escalation

Two-person team: message the other developer with the affected shelves, the result of step 1 and the text from the log.

## Related

- [ADR-0014: Process shelf photographs in the background through Apache Kafka](../../Documentation/adr/0014-background-processing-with-kafka.md)
- [RFC-0001: Image ingestion and recognition pipeline](../../Documentation/rfcs/0001-image-ingestion-and-recognition-pipeline.md)
- NFR03 (integrity) in [REQUIREMENTS.md](../../Documentation/REQUIREMENTS.md#non-functional-requirements)
