from __future__ import annotations

from detect_yolo_tiled import coverage, merge_scales, remove_group_boxes


def box(x1, y1, x2, y2, confidence=0.5):
    return {"bbox": (x1, y1, x2, y2), "class_name": "soda can", "confidence": confidence}


def test_coverage_of_box_inside_another_is_full():
    assert coverage((2, 2, 4, 4), (0, 0, 10, 10)) == 1.0


def test_coverage_of_disjoint_boxes_is_zero():
    assert coverage((0, 0, 1, 1), (5, 5, 6, 6)) == 0.0


def test_box_spanning_two_cans_is_removed():
    left, right = box(0, 0, 10, 20), box(10, 0, 20, 20)
    group = box(0, 0, 20, 20)

    assert remove_group_boxes([left, right, group]) == [left, right]


def test_overlapping_neighbours_are_kept():
    front, behind = box(0, 10, 10, 30), box(2, 0, 12, 20)

    assert remove_group_boxes([front, behind]) == [front, behind]


def test_product_found_at_both_sizes_is_counted_once():
    small_size, large_size = box(0, 0, 10, 10, 0.4), box(1, 1, 10, 11, 0.8)

    assert merge_scales([small_size, large_size]) == [large_size]


def test_separate_products_survive_merging():
    left, right = box(0, 0, 10, 10), box(12, 0, 22, 10)

    assert merge_scales([left, right]) == [left, right]


def test_merging_nothing_gives_nothing():
    assert merge_scales([]) == []
