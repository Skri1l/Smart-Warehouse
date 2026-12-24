# Third-Party Notices

The "Smart Warehouse" software includes the third-party components listed
below. Each component is licensed under its own terms. The proprietary license
in `LICENSE` applies only to the portions of the software authored by its
copyright holders and does not restrict any rights granted by the licenses
below.

The lists contain direct dependencies. Update them together with the manifest
of the component. A new dependency under GPL or AGPL is not accepted
([ADR-0004](Documentation/adr/0004-proprietary-license.md)); the only exception
is the detector of the Vision service, see below.

## Known conflict: Ultralytics (AGPL-3.0)

The Vision service uses the library Ultralytics, which is distributed under
AGPL-3.0 or a commercial licence. AGPL-3.0 is not compatible with a proprietary
product offered over a network. The project is used for the diploma only. Before
commercial distribution the team has to open the relevant source code, obtain a
commercial licence or replace the detector
([ADR-0017](Documentation/adr/0017-open-vocabulary-counting.md)).

## Web UI (`Frontend/package.json`)

| Component | Version | License | Source |
|---|---|---|---|
| React, React DOM | 18.3.1 | MIT | https://github.com/facebook/react |
| React Router | 6.28.0 | MIT | https://github.com/remix-run/react-router |
| Chart.js | 4.4.6 | MIT | https://github.com/chartjs/Chart.js |
| react-chartjs-2 | 5.2.0 | MIT | https://github.com/reactchartjs/react-chartjs-2 |

`npm run licenses` fails in CI if a runtime dependency, including transitive
ones, has a license outside the permissive list.

## Backend and Planning (`Backend/pom.xml`, `Planning/pom.xml`)

Versions without a number are managed by Spring Boot.

| Component | Version | License | Source |
|---|---|---|---|
| Spring Boot, Spring Framework, Spring Data JPA, Spring Security, Spring for Apache Kafka | 4.1.1 (Spring Boot) | Apache-2.0 | https://github.com/spring-projects |
| Hibernate ORM | managed | Apache-2.0 or LGPL-2.1, depending on the version | https://github.com/hibernate/hibernate-orm |
| Liquibase | managed | Apache-2.0 up to 4.x, Functional Source License from 5.0 | https://github.com/liquibase/liquibase |
| PostgreSQL JDBC Driver | managed | BSD-2-Clause | https://github.com/pgjdbc/pgjdbc |
| Apache Kafka Clients | managed | Apache-2.0 | https://github.com/apache/kafka |
| springdoc-openapi | 3.1.1 | Apache-2.0 | https://github.com/springdoc/springdoc-openapi |
| Apache POI (Planning) | see `Planning/pom.xml` | Apache-2.0 | https://github.com/apache/poi |
| Lombok (build time) | managed | MIT | https://github.com/projectlombok/lombok |

## Vision (`Vision/requirements-docker.txt`)

| Component | License | Source |
|---|---|---|
| Ultralytics and the YOLO-World weights it downloads | AGPL-3.0 or commercial | https://github.com/ultralytics/ultralytics |
| CLIP (fork of Ultralytics) | MIT | https://github.com/ultralytics/CLIP |
| PyTorch, torchvision | BSD-3-Clause | https://github.com/pytorch/pytorch |
| OpenCV (`opencv-python`) | Apache-2.0 (OpenCV), MIT (packaging) | https://github.com/opencv/opencv-python |
| NumPy | BSD-3-Clause | https://github.com/numpy/numpy |
| FastAPI | MIT | https://github.com/fastapi/fastapi |
| Uvicorn | BSD-3-Clause | https://github.com/encode/uvicorn |
| python-multipart | Apache-2.0 | https://github.com/Kludex/python-multipart |

## Device (shelf agent / emulator)

### httpx — version 0.28.1

- License: BSD 3-Clause (`licenses/httpx-BSD-3-Clause.txt`)
- Copyright: 2019, Encode OSS Ltd.
- Source code: https://github.com/encode/httpx

### picamera2 and gpiozero (Raspberry Pi only, not bundled)

- picamera2 — BSD 2-Clause, Copyright Raspberry Pi Ltd —
  https://github.com/raspberrypi/picamera2
- gpiozero — BSD 3-Clause, Copyright Ben Nuttall and contributors —
  https://github.com/gpiozero/gpiozero

These are installed on the shelf controller from Raspberry Pi OS packages
(`apt install python3-picamera2 python3-gpiozero`). They are not
redistributed with this software and are not in `Device/requirements.txt`
(see [ADR-0008](Documentation/adr/0008-shelf-agent-shared-core.md)).

### opencv-python — version 4.10.0.84 (PC webcam emulation only, optional)

- License: Apache License 2.0 (OpenCV) and MIT (the `opencv-python` wheel
  packaging) — https://github.com/opencv/opencv-python
- Copyright: OpenCV team and contributors
- Installed only from `Device/requirements-webcam.txt` to let the emulator use
  a PC webcam; not needed on the shelf controller. Pulls in `numpy`
  (BSD 3-Clause).

## Server images

These programs run in their own containers and are not modified.

| Component | Version | License |
|---|---|---|
| Apache Kafka | 3.9.0 | Apache-2.0 |
| Keycloak | 26.8.2 | Apache-2.0 |
| PostgreSQL (local stack; Amazon RDS on the server) | 17 | PostgreSQL License |
| Caddy | see `deploy/web/Dockerfile` | Apache-2.0 |
