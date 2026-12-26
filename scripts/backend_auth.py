"""Sign in to the backend for the helper scripts.

The user comes from SW_USERNAME and SW_PASSWORD, as for the shelf agent. The
default is the local ``admin`` user of Backend/keycloak/smart-warehouse-realm.json.
Standard library only.
"""

from __future__ import annotations

import json
import os
from urllib.request import Request, urlopen


def sign_in(base_url: str) -> str:
    credentials = {
        "username": os.environ.get("SW_USERNAME", "admin"),
        "password": os.environ.get("SW_PASSWORD", "admin"),
    }
    request = Request(
        base_url + "/auth/login",
        data=json.dumps(credentials).encode(),
        method="POST",
        headers={"Content-Type": "application/json"},
    )
    with urlopen(request, timeout=30) as response:
        return str(json.load(response)["accessToken"])


def authorized(
    url: str, token: str, method: str = "GET", data: bytes | None = None
) -> Request:
    return Request(
        url,
        data=data,
        method=method,
        headers={
            "Content-Type": "application/json",
            "Authorization": f"Bearer {token}",
        },
    )
