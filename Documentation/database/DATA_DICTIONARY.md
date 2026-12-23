# Data dictionary

PostgreSQL 17. Generated from the Liquibase changelog `Backend/src/main/resources/db.changelog-master.yaml` (56 change sets).

PK: primary key, FK: foreign key, UQ: unique constraint.

## warehouses

Warehouses of a company.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| address | varchar(255) | yes | – |
| name | varchar(255) | no | – |
| company_alias | varchar(100) | no | – |

Composite unique constraint: (company_alias, name, address).

## racks

Racks in a warehouse.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| label | varchar(255) | no | – |
| warehouse_id | bigint | no | FK to warehouses |
| company_alias | varchar(100) | no | – |

## shelves

Shelves of a rack.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| capacity | int | no | – |
| label | varchar(255) | no | – |
| status | varchar(255) | no | – |
| rack_id | bigint | no | FK to racks |
| company_alias | varchar(100) | no | – |

## devices

Shelf cameras.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| device_key | varchar(255) | no | UQ |
| last_seen_at | timestamp | yes | – |
| status | varchar(255) | no | – |
| shelf_id | bigint | no | FK to shelves, UQ |
| company_alias | varchar(100) | no | – |

## products

Product catalogue.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| description | varchar(255) | yes | – |
| name | varchar(255) | no | – |
| shelf_life_days | int | yes | – |
| sku | varchar(255) | no | – |
| company_alias | varchar(100) | no | – |

Composite unique constraint: (company_alias, sku).

## shelf_stock

Current quantity of a product on a shelf.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| quantity | int | no | – |
| product_id | bigint | no | FK to products |
| shelf_id | bigint | no | FK to shelves |
| expiration_date | date | no | – |
| status | varchar(255) | no | – |
| company_alias | varchar(100) | no | – |

Composite unique constraint: (shelf_id, product_id).

## image_events

Received photographs and their processing status.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| captured_at | timestamp | no | – |
| image_path | varchar(255) | no | – |
| processing_status | varchar(255) | no | – |
| received_at | timestamp | no | – |
| device_id | bigint | no | FK to devices |
| shelf_id | bigint | no | FK to shelves |
| company_alias | varchar(100) | no | – |

## recognition_results

Counts obtained from photographs.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| confidence | double precision | yes | – |
| detected_quantity | int | yes | – |
| quantity_delta | int | yes | – |
| status | varchar(255) | no | – |
| image_event_id | bigint | no | FK to image_events, UQ |
| product_id | bigint | no | FK to products |
| company_alias | varchar(100) | no | – |

## stock_movements

History of stock changes.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| created_at | timestamp | no | – |
| quantity_delta | int | no | – |
| source | varchar(255) | no | – |
| type | varchar(255) | no | – |
| product_id | bigint | no | FK to products |
| shelf_id | bigint | no | FK to shelves |
| image_event_id | bigint | yes | FK to image_events |
| company_alias | varchar(100) | no | – |

## demand_plans

Known future demand.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| required_date | date | no | – |
| required_quantity | int | no | – |
| product_id | bigint | no | FK to products |
| company_alias | varchar(100) | no | – |

## replenishment_recommendations

Suggested purchases.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| created_at | timestamp | no | – |
| reason | varchar(1000) | no | – |
| recommended_quantity | int | no | – |
| required_by | date | no | – |
| status | varchar(255) | no | – |
| product_id | bigint | no | FK to products |
| order_date | date | yes | – |
| company_alias | varchar(100) | no | – |

## purchase_orders

Internal purchase orders.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| created_at | timestamp | no | – |
| quantity | int | no | – |
| status | varchar(255) | no | – |
| product_id | bigint | no | FK to products |
| recommendation_id | bigint | no | FK to replenishment_recommendations, UQ |
| company_alias | varchar(100) | no | – |

## users

Local user records.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| email | varchar(255) | no | UQ |
| password_hash | varchar(255) | no | – |
| role | varchar(255) | no | – |
| status | varchar(255) | no | – |
| username | varchar(255) | no | UQ |
| company_alias | varchar(100) | no | – |

## demand_plan

Early version of demand_plans, not used.

| Column | Type | Nullable | Key |
|---|---|---|---|
| id | bigint | no | PK |
| created_at | timestamp | no | – |
| quantity | int | no | – |
| required_date | date | no | – |
| product_id | bigint | no | FK to products |
