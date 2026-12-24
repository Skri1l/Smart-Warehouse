# 0017. Count goods with an open-vocabulary detector instead of training a model

Status: Accepted
Date: 2026-10-14, extended to a second product on 2026-12-20 (recorded on 2026-12-24)

## Context

The system has to count units on a shelf photograph. The team has no labelled collection sufficient for training, and the assortment of a customer is not known in advance. A detector trained on the COCO dataset has no class for a can and counted 1 of 25 photographs correctly.

## Decision

We will use the pretrained model YOLO-World (`yolov8x-worldv2`). A product is described by a text prompt, at present `soda can` and `toilet paper roll`.

- Each photograph is analysed at 640 and 1280 pixels, and the boxes are merged by non-maximum suppression with a threshold of 0.5.
- A box that covers most of two or more other boxes is treated as a group and removed.
- The count is the number of remaining boxes. A shelf holds one product, so the product is known from its stock record.

## Alternatives considered

- **Training a detector on our own images:** may be more accurate, but every new product needs labelling and training.
- **Dedicated models for dense shelves:** have the same requirement.
- **One image size:** 1280 pixels alone counted 2 of 22 photographs of paper rolls, 640 pixels alone 42 of all 47.

## Consequences

- A product is added with a prompt, but every prompt has to be checked on its own photographs.
- Exact counts on 47 of 47 labelled photographs. The settings were chosen on the same photographs, so this shows feasibility and not the accuracy in a real warehouse.
- Two passes double the processing time.
- The model misses covered goods and does not report it ([VISION_CONFIDENCE.md](../analysis/VISION_CONFIDENCE.md)).
- The library Ultralytics is distributed under AGPL-3.0 or a commercial licence, which conflicts with the proprietary licence of [ADR-0004](0004-proprietary-license.md). Before commercial distribution the team has to open the relevant code, buy a licence or replace the detector.
