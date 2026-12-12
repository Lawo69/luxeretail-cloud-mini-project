# LuxeRetail deployment handover

## Deployment readiness

The Java implementation is ready for a controlled non-production deployment. The application does not create AWS resources. Mendis must apply the API Gateway, Lambda, DynamoDB, SQS, EventBridge (if selected), IAM, and monitoring configuration described here.

Deployment region: Asia Pacific (Singapore), `ap-southeast-1`. All referenced AWS resources must be created or configured in that region.

One external value remains to be confirmed before deployment: the security team must provide the exact non-production SSM SecureString parameter path for `DEMO_SECURE_PARAMETER_NAME` and, if a customer-managed KMS key is used, its key ARN. Do not put the decrypted parameter value in an environment variable, response, or log.

## Runtime, handlers, and artifacts

- Runtime: Java 21 (`java21`), x86_64 or arm64 consistently across build and Lambda.
- Inventory handler: `lk.ousl.group29.inventory.handler.InventoryLambdaHandler::handleRequest`
- Order handler: `lk.ousl.group29.order.handler.OrderLambdaHandler::handleRequest`
- SQS worker handler: `lk.ousl.group29.worker.handler.OrderWorkerHandler::handleRequest`
- Optional dispatch-recovery handler: `lk.ousl.group29.order.handler.OrderRecoveryHandler::handleRequest` (uses the order-service artifact)
- Inventory artifact: `inventory-service/target/inventory-service-1.0.0-SNAPSHOT-aws.jar`
- Order artifact: `order-service/target/order-service-1.0.0-SNAPSHOT-aws.jar`
- Worker artifact: `order-worker/target/order-worker-1.0.0-SNAPSHOT-aws.jar`

The `*-aws.jar` files are the shaded Lambda artifacts. Do not deploy the Spring Boot executable JAR without the `-aws` classifier.

## Environment variables

Do not configure `AWS_REGION`; Lambda supplies `ap-southeast-1` when each function is deployed in Singapore. Application configuration uses that runtime value first and falls back to `ap-southeast-1` for non-Lambda execution.

Inventory function:

- `SPRING_PROFILES_ACTIVE=aws`
- `INVENTORY_TABLE_NAME`
- `DEMO_SECURE_PARAMETER_NAME`: exact non-production SecureString path confirmed by the security team

Order and optional recovery functions:

- `SPRING_PROFILES_ACTIVE=aws`
- `INVENTORY_TABLE_NAME`
- `ORDERS_TABLE_NAME`
- `ORDER_QUEUE_URL`

Worker function:

- `ORDERS_TABLE_NAME`

## IAM permissions

All functions need the standard CloudWatch Logs permissions. Scope resource ARNs to this environment's tables, queue, parameter, key, log groups, and API.

Inventory function:

- DynamoDB `Scan`, `GetItem`, and `PutItem` on the inventory table.
- SSM `GetParameter` on the exact demonstration parameter.
- KMS `Decrypt` on the parameter's customer-managed key only when such a key is used.

Order function:

- DynamoDB `GetItem`, `PutItem`, `UpdateItem`, `Scan`, and `TransactWriteItems` as required on the inventory and orders tables.
- SQS `SendMessage` on the order queue.

Worker function:

- DynamoDB `GetItem` and `UpdateItem` on the orders table.
- SQS `ReceiveMessage`, `DeleteMessage`, and `GetQueueAttributes` on the order queue (normally added with the event source mapping role policy).
- KMS decrypt permissions if the queue or table uses a customer-managed key.

Optional recovery function:

- DynamoDB `Scan`, `GetItem`, and `UpdateItem` on the orders table.
- SQS `SendMessage` on the order queue.

## DynamoDB schemas

Inventory table:

- Partition key: `productId` (String).
- Attributes: `productName` (String), `price` (Number), `availableStock` (Number).
- Stock reservation is a conditional update inside the same DynamoDB transaction that creates the order. The condition prevents stock dropping below the requested quantity under concurrent requests.

Orders table:

- Partition key: `orderId` (String).
- Attributes: `productId` (String), `quantity` (Number), `unitPrice` (Number), `totalPrice` (Number), `status` (String), `dispatchStatus` (String), `createdAt` (String), and `updatedAt` (String).
- The order put is conditional on the order ID not already existing. Price is read from the inventory record and the unit and total prices are persisted in the transaction.

No sort keys or secondary indexes are required by the current implementation. Recovery currently scans for `dispatchStatus=PENDING`; this is suitable only for the project scale. Add a dispatch-status index or an outbox design before high-volume production use.

## SQS contract and event source mapping

Order message JSON:

```json
{
  "orderId": "uuid",
  "productId": "product-id",
  "quantity": 1
}
```

Recommended event source mapping:

- Batch size: 10.
- Enable `ReportBatchItemFailures`.
- Start with a short batching window (0-5 seconds).
- Queue visibility timeout: at least six times the Lambda timeout, plus any batching window.
- Configure a redrive policy and DLQ; start with `maxReceiveCount` of 5 and alarm on DLQ messages.
- Reserve enough worker concurrency for expected traffic and protect DynamoDB with Lambda concurrency limits when necessary.

The worker conditionally changes an order from `PENDING` to `CONFIRMED`. A redelivered message for an already confirmed order succeeds without applying the transition twice. Invalid or transiently failed records are returned in the partial batch failure response.

## API Gateway routes and authorization

Use REST API Lambda proxy integrations and map routes as follows:

| Method and path | Function |
| --- | --- |
| `GET /api/products` | Inventory |
| `GET /api/products/{id}` | Inventory |
| `POST /api/products` | Inventory |
| `GET /api/inventory/health` | Inventory |
| `POST /api/orders` | Order |
| `GET /api/orders/{id}` | Order |
| `GET /api/orders/health` | Order |

The controllers retain the legacy `/api/health` alias for local compatibility, but API Gateway must expose only the service-specific health paths to avoid a route collision.

No application-level authentication library is included. Mendis must attach the agreed API Gateway JWT/Cognito/Lambda authorizer before exposure. At minimum, protect product mutation, order creation, and order lookup; apply least-privilege scopes, throttling, request-size limits, TLS, and access logging. Health endpoints should return only liveness data and can be separately restricted or used by monitoring.

## Order publication and recovery

The order service atomically reserves inventory and inserts a `PENDING` order, then publishes to SQS with bounded retries. A successful send is followed by marking dispatch as `DISPATCHED`. There is no background scheduler in the AWS profile (or in the application): Lambda execution environments can freeze and are not a reliable scheduler.

If publication fails, the API returns HTTP 503 with the reserved `orderId` and leaves `dispatchStatus=PENDING`. A client must retain that ID and poll `GET /api/orders/{id}` or present it to support. It must not blindly submit a new order, because inventory has already been reserved.

Controlled recovery options:

1. Invoke `OrderRecoveryHandler` manually with `{}` after the queue/IAM fault is corrected. It scans only persisted pending dispatches, republishes them, and never reserves stock again.
2. If continuous recovery is required, Mendis can create an EventBridge Scheduler/rule that invokes the same handler (for example every minute), with a narrowly scoped Lambda invoke permission, retry policy, and DLQ. This project does not create that rule.

Recovery and ordinary dispatch can race, and SQS delivery is at least once. A message can also be sent successfully before the dispatch-marker write fails. The worker's conditional/idempotent processing makes duplicate messages safe for the current status transition.

## Secure Parameter Store demonstration

In the `aws` profile, the inventory service uses AWS SDK v2 `SsmClient`, the Lambda runtime region, and the default execution-role credentials. It requests the configured parameter with decryption enabled. Startup verifies that a nonblank value can be retrieved, but never logs the name or decrypted value and never exposes it through an API.

Local tests mock the SSM client and require no AWS credentials. Leave `DEMO_SECURE_PARAMETER_NAME` unset outside the AWS demonstration. Before deployment, the security team must confirm the actual path and KMS key policy.

## Known limitations

- The API applications have cold-start overhead from Spring Boot and shaded artifacts; provisioned concurrency is an operational option if latency requires it.
- Recovery uses a table scan and is not a production-scale outbox implementation.
- The send-then-marker sequence cannot be atomic across DynamoDB and SQS, so duplicate delivery remains possible and is handled by the worker.
- The current order API does not expose `dispatchStatus` in its public order model; clients recover by retaining the order ID and polling the order resource, while operators inspect dispatch state and recovery metrics.
- API authorization and AWS resources are deployment responsibilities and are not implemented in this repository.
- The demonstration SecureString path is pending security-team confirmation.

## Verified build results (2026-12-12)

Command: `mvn clean verify` from the reactor root, with tests enabled.

- Inventory Service: 9 tests, 0 failures, 0 errors, 0 skipped (the original 7 plus 2 Lambda/SSM verification tests).
- Order Service: 13 tests, 0 failures, 0 errors, 0 skipped (the original 12 plus API Gateway handler verification).
- Order Worker: 10 tests, 0 failures, 0 errors, 0 skipped.
- Total: 32 tests, all passed.

Representative API Gateway REST events were passed through both real Spring Lambda handlers. A representative SQS batch was passed through the real worker handler using local repository test doubles, including partial batch failure behavior. The shaded JAR audit found the expected handler classes, Spring metadata and service descriptors, no legacy `javax.servlet` classes, and no retained JAR signature files.
