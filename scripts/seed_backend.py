"""Create what the emulator scenarios need in a fresh backend database.

The scenarios expect shelves 2 and 4 (scenarios/demo: Coca-Cola and toilet
paper photos) and 3 (scenarios/webcam, toilet paper), each with exactly one
ShelfStock record; shelf 1 is kept for the physical device. Safe to run
again: existing rows are reused, never duplicated. Signs in as SW_USERNAME /
SW_PASSWORD (default: the local admin). Standard library only.

    python3 scripts/seed_backend.py [--base-url http://127.0.0.1:8080]
"""

from __future__ import annotations

import argparse
import json
import sys
from typing import Any
from urllib.error import HTTPError
from urllib.request import urlopen

from backend_auth import authorized, sign_in

SHELF_COUNT = 4
PRODUCTS = {
    "COCA-COLA": "Coca-Cola can 0.33 l",
    "TOILET-PAPER": "Toilet paper roll",
}
# shelf id -> SKU stocked on it
STOCKED_SHELVES = {2: "COCA-COLA", 3: "TOILET-PAPER", 4: "TOILET-PAPER"}


class Backend:
    def __init__(self, base_url: str) -> None:
        self.base_url = base_url
        self.token = sign_in(base_url)


def call(backend: Backend, method: str, path: str, body: object = None) -> Any:
    data = None if body is None else json.dumps(body).encode()
    request = authorized(backend.base_url + path, backend.token, method, data)
    with urlopen(request, timeout=30) as response:
        raw = response.read()
    return json.loads(raw) if raw else None


def created_id(response: Any) -> int:
    """The backend answers a create with the id, bare or as ``{"id": ...}``."""
    return int(response["id"] if isinstance(response, dict) else response)


def product_id(backend: Backend, sku: str, name: str) -> int:
    try:
        return call(backend, "GET", f"/products/sku/{sku}")["id"]
    except HTTPError as exc:
        if exc.code != 404:
            raise
    created = created_id(call(backend, "POST", "/products", {"sku": sku, "name": name}))
    print(f"created product {created} ({sku})")
    return created


def seed(backend: Backend) -> None:
    warehouses = call(backend, "GET", "/warehouses")
    if warehouses:
        warehouse_id = warehouses[0]["id"]
    else:
        warehouse_id = created_id(
            call(
                backend,
                "POST",
                "/warehouses",
                {"name": "Main warehouse", "address": "Minsk"},
            )
        )
        print(f"created warehouse {warehouse_id}")

    racks = call(backend, "GET", "/racks")
    if racks:
        rack_id = racks[0]["id"]
    else:
        rack_id = created_id(
            call(
                backend,
                "POST",
                f"/racks/warehouse/{warehouse_id}",
                {"label": "A", "warehouseId": warehouse_id},
            )
        )
        print(f"created rack {rack_id}")

    shelf_ids = {shelf["id"] for shelf in call(backend, "GET", "/shelves")}
    while len(shelf_ids) < SHELF_COUNT:
        label = f"A-{len(shelf_ids) + 1}"
        shelf_id = created_id(
            call(
                backend,
                "POST",
                "/shelves",
                {"label": label, "capacity": 50, "rackId": rack_id},
            )
        )
        shelf_ids.add(shelf_id)
        print(f"created shelf {shelf_id} ({label})")
    stocked = {
        shelf: sku for shelf, sku in STOCKED_SHELVES.items() if shelf in shelf_ids
    }
    missing = sorted(set(STOCKED_SHELVES) - set(stocked))
    if missing:
        print(
            f"warning: shelves {missing} are not in this database "
            f"(it has {sorted(shelf_ids)}) and are skipped; to use them, set shelf_id "
            "in the scenarios or reset the database"
        )

    product_ids = {
        sku: product_id(backend, sku, name) for sku, name in PRODUCTS.items()
    }

    for shelf_id, sku in stocked.items():
        stock = call(backend, "GET", f"/shelf-stock/shelf/{shelf_id}")
        if stock:
            continue
        stock_id = created_id(
            call(
                backend,
                "POST",
                "/shelf-stock",
                {
                    "shelfId": shelf_id,
                    "productId": product_ids[sku],
                    "quantity": 1,
                    "expirationDate": "2030-12-31",
                },
            )
        )
        print(f"created shelf stock {stock_id} ({sku}) on shelf {shelf_id}")

    print(
        f"ready: warehouse {warehouse_id}, rack {rack_id}, shelves {sorted(shelf_ids)}, "
        f"stock on shelves {stocked}"
    )


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    args = parser.parse_args()
    try:
        seed(Backend(args.base_url.rstrip("/")))
    except HTTPError as exc:
        sys.exit(f"{exc.code} {exc.reason}: {exc.read().decode(errors='replace')}")


if __name__ == "__main__":
    main()
