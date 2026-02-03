# RestClient + Service Discovery

How do you use Spring's `RestClient` which takes a base URL upfront with service discovery, 
where the actual host isn't known until runtime?

You declare a `@LoadBalanced RestClient.Builder` bean, then use the logical service name 
(e.g. `http://order-service`) as the base URL. Spring Cloud's load-balancer interceptor 
resolves it via Eureka at request time.

This project is a runnable multi-module demo of that pattern.

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    Eureka Server :8761                      │
│                   (service-registry)                        │
└──────────────▲──────────────────────▲───────────────────────┘
               │ register             │ register
               │ + heartbeat          │ + heartbeat
               │                      │
┌──────────────┴──────────┐ ┌─────────┴───────────────────────┐
│   order-service :8081   │ │      order-client :8082         │
│                         │ │                                 │
│  GET /api/orders        │ │  GET /api/client/orders         │
│  → returns sample data  │ │  → delegates to OrderClient     │
│                         │ │                                 │
└─────────────────────────┘ │  OrderClient:                   │
         ▲                  │    RestClient                   │
         │                  │      .baseUrl("http://order-    │
         │  HTTP call       │           service")             │
         │  (resolved       │      .build()                   │
         │   via Eureka)    │                                 │
         └──────────────────┴─────────────────────────────────┘
```

1. Both services register with Eureka on startup.
2. `order-client` builds a `RestClient` with the logical name `http://order-service` as the base URL.
3. On each request, the `@LoadBalanced` interceptor looks up the service name in the locally cached registry (fetched from Eureka on startup and refreshed every 30s) and rewrites the URL to the real host:port.

## Tech Stack

| Technology | Version |
|---|---|
| Java | 25 |
| Spring Boot | 4.0.2 |
| Spring Cloud | 2025.1.0 (Oakwood) |
| Maven | 3.9+ |

## Project Structure

```
rest-client-service-discovery/
├── pom.xml                        ← parent POM
├── service-registry/              ← Eureka Server (port 8761)
├── order-service/                 ← provider  (port 8081)
└── order-client/                  ← consumer  (port 8082) ★
```

## Quick Start

Build:

```bash
mvn clean package -DskipTests
```

Start all three services (each in its own terminal):

```bash
java -jar service-registry/target/service-registry-0.0.1-SNAPSHOT.jar
java -jar order-service/target/order-service-0.0.1-SNAPSHOT.jar
java -jar order-client/target/order-client-0.0.1-SNAPSHOT.jar
```

Wait ~30 seconds for Eureka registration, then test:

```bash
# Direct call to the provider
curl http://localhost:8081/api/orders

# Through RestClient + service discovery
curl http://localhost:8082/api/client/orders
```

Both return:

```json
[{"id":1,"product":"Laptop","quantity":1},{"id":2,"product":"Mouse","quantity":2},{"id":3,"product":"Keyboard","quantity":1}]
```

The second call proves the full flow: `order-client` resolved `http://order-service` through Eureka, discovered the instance at `localhost:8081`, and forwarded the request.

## The Key Code

### RestClientConfig — two builder beans

```java
@Configuration
public class RestClientConfig {

    @Bean
    @LoadBalanced                        // ← wired with load-balancer interceptor
    RestClient.Builder loadBalanced() {
        return RestClient.builder();
    }

    @Bean
    @Primary                             // ← plain builder (used by Eureka internals)
    RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}
```

Why two beans? Eureka's own HTTP client also needs a `RestClient.Builder`. If it picks up the `@LoadBalanced` one, you get a circular dependency (the load balancer needs Eureka, which needs the load balancer). The `@Primary` plain builder prevents that.

### OrderClient — logical service name as base URL

```java
@Service
public class OrderClient {

    private final RestClient restClient;

    public OrderClient(@LoadBalanced RestClient.Builder builder) {
        this.restClient = builder
                .baseUrl("http://order-service")   // ← logical name, not a real host
                .build();
    }

    public List<Order> getOrders() {
        return restClient.get()
                .uri("/api/orders")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }
}
```

`http://order-service` matches the `spring.application.name` that the provider registered with in Eureka. The `@LoadBalanced` interceptor swaps it for the real `host:port` before the HTTP call goes out.
