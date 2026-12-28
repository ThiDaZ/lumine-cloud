# ☁️ Lumine Cloud - Microservices E-Commerce Platform

**Lumine Cloud** is an event-driven e-commerce backend built with **Spring Boot** and **Spring Cloud**. It is a learning project: a small set of microservices that shows service discovery, a secured gateway, messaging, circuit breaking and observability, packaged with **Docker** and run on **Kubernetes (K8s)**.

![Architecture Status](https://img.shields.io/badge/Architecture-Microservices-blue)
![Kubernetes](https://img.shields.io/badge/Orchestration-Kubernetes-326ce5)
![Java](https://img.shields.io/badge/Language-Java_21-orange)
![Spring Boot](https://img.shields.io/badge/Framework-Spring_Boot_3-green)

---

## Architecture

Services communicate synchronously via REST (order-service reserves stock in inventory-service) and asynchronously via Kafka (order-service announces placed orders to notification-service).

The diagram shows the target design. The payment service, config server, Redis cache and object storage in it are not built yet.

![Lumine Cloud Architecture](./assets/architecture-diagram.png)
[![View on eraserio](https://img.shields.io/badge/Eraser-EC2C40?logo=eraser&logoColor=fff&style=for-the-badge)](https://app.eraser.io/workspace/hP5qlh6SqUOsJlcXHgdV?origin=share)
### Core Services
| Service                  | Tech Stack | Description |
|:-------------------------| :--- | :--- |
| **API Gateway**          | Spring Cloud Gateway | Entry point, routing, and resource server (OAuth2). |
| **User Service**         | Keycloak | IAM, OIDC authentication, and user management. |
| **Product Service**      | MongoDB | Manages product catalog (NoSQL storage). |
| **Order Service**        | PostgreSQL | Handles order placement and transaction logic. |
| **Inventory Service**    | PostgreSQL | Tracks stock levels and reserves stock for orders. |
| **Notification Service** | Kafka Consumer | Listens for order events and logs them. It does not send emails. |
| **Discovery Service**    | Netflix Eureka | Service registry and client-side load balancing. |

### Infrastructure & Observability
* **Orchestration:** Kubernetes (Deployments, Services, ConfigMaps, PersistentVolumeClaims).
* **Messaging:** Apache Kafka (Event-driven communication).
* **Containerization:** Jib (Daemonless container building).
* **Tracing:** Zipkin (Distributed tracing).
* **Metrics:** Prometheus (Scraping) & Grafana (Visualization).
* **Logging:** Loki & Promtail (Centralized log aggregation).
* **CI:** GitHub Actions runs the tests, then pushes the images to Docker Hub from `main`.

---

## Getting Started

### Prerequisites
* Java 21 (JDK)
* Docker Desktop (with Kubernetes enabled)
* Maven
* Postman (for API testing)

### Installation & Deployment

1.  **Clone the Repository**
    ```bash
    git clone https://github.com/ThiDaZ/lumine-cloud.git
    cd lumine-cloud
    ```

2.  **Build Docker Images**
    We use **Jib** to build optimized images directly to your local Docker daemon.
    ```bash
    # run this in the root folder (or individual service folders)
    mvn compile jib:dockerBuild
    ```

3.  **Deploy to Kubernetes**
    Apply every manifest in the `K8s/` directory.
    ```bash
    kubectl apply -f K8s/
    ```
    Some pods restart a few times until the databases, Kafka and Eureka are ready.

    If you deployed an older version, the Postgres volume already exists and the `keycloak` database is not created automatically. Create it once:
    ```bash
    kubectl exec deploy/postgres -- psql -U admin -d lumine_db -c "CREATE DATABASE keycloak;"
    ```

4.  **Verify Deployment**
    ```bash
    kubectl get pods
    # wait until all pods status is 'Running' (1/1)
    ```

---

## Access Points

| Component | URL | Credentials (Default) |
| :--- | :--- | :--- |
| **API Gateway** | `http://localhost:8080` | (Requires JWT Token) |
| **Keycloak (Auth)** | `http://localhost:8181` | `admin` / `admin` |
| **Eureka Dashboard** | `http://localhost:8761` | N/A |
| **Zipkin (Tracing)** | `http://localhost:9411` | N/A |
| **Grafana (Metrics)** | `http://localhost:3000` | `admin` / `admin` |
| **Prometheus** | `http://localhost:9090` | N/A |

---

## Testing the Flow

The realm, a public client (`lumine-client`) and a demo user (`demo` / `demo`) are imported when Keycloak starts. All credentials in this repository are for local development only.

1.  **Login:** Get a JWT token from Keycloak (`lumine-realm`).
    ```bash
    TOKEN=$(curl -s http://localhost:8181/realms/lumine-realm/protocol/openid-connect/token \
      -d grant_type=password -d client_id=lumine-client \
      -d username=demo -d password=demo | sed -E 's/.*"access_token":"([^"]+)".*/\1/')
    ```
2.  **Place an order:** `iphone_15` starts with 100 in stock and `galaxy_s24` with 0.
    ```bash
    curl -i http://localhost:8080/order-service/api/orders \
      -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
      -d '{"orderLineItemsDtoList":[{"skuCode":"iphone_15","price":1200,"quantity":1}]}'
    ```

    | Response | Meaning |
    | :--- | :--- |
    | `201` | Stock was reserved, the order was saved and an event was sent to `notificationTopic`. |
    | `400` | The order is empty or a quantity is not positive. |
    | `409` | Not enough stock, or the product is unknown. Nothing is saved. |
    | `503` | Inventory is unavailable and the circuit breaker fallback answered. |

3.  **Check the notification:** `kubectl logs deploy/notification-service` shows the order number.
4.  **Trace and logs:** Find the request in Zipkin. For logs, add a Loki data source with the URL `http://loki:3100` in Grafana.

Run the automated tests with `mvn clean verify`. The product-service tests need Docker, because they start MongoDB with Testcontainers.

### Known Limitations
* Reserving stock and saving the order are separate transactions. If order-service fails between them, the stock stays reserved.
* If Kafka is down after an order is saved, the notification is lost. An outbox table would fix this.
* Only the gateway checks tokens. The services trust any caller inside the cluster.

---

## Future Improvements (Roadmap)
* [x] **CI Pipeline** (GitHub Actions).
* [ ] **Redis Caching:** Implement caching for Product Service to improve read performance.
* [ ] **Helm Charts** for simplified deployment.
* [ ] React/Next.js Frontend.
* [ ] Cloud Deployment (AWS EKS / GKE).