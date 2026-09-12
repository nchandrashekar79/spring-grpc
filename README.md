# spring-grpc

A working example of **Spring gRPC on Spring Boot 4.1.1 with Java 21**. One Maven module
contains both the gRPC **server** and a gRPC **client** built from the same `.proto` contract,
plus reflection, health, Micrometer observability, and automated tests.

See [`plan.md`](plan.md) for the design decisions and verification record.

## What it does

- `hello.proto` defines a `HelloWorld` service with a unary (`SayHello`) and a
  server-streaming (`StreamHello`) method.
- `GrpcServerService` implements it and is exposed automatically as a gRPC service on port **9090**.
- `GrpcClientRunner` calls it on startup over a real network connection and logs the replies.
- Reflection, health, and actuator metrics are enabled.

## Prerequisites

- **JDK 21** (`JAVA_HOME` must point at it)
- No local Maven needed — the wrapper pins **Maven 3.9.9**. This matters: the
  `protobuf-maven-plugin` used by Boot 4.1 requires Maven 3.9.6+, so a system Maven 3.9.5
  will fail.
- Optional: [`grpcurl`](https://github.com/fullstorydev/grpcurl) for manual poking

## Run

```shell
./mvnw spring-boot:run      # Windows: .\mvnw.cmd spring-boot:run
```

On startup you should see the gRPC server bind and the client's calls being answered:

```
Registered gRPC service: HelloWorld
Registered gRPC service: grpc.reflection.v1.ServerReflection
Registered gRPC service: grpc.health.v1.Health
gRPC Server started, listening on address: [...]:9090, port: 9090
Client received (unary): Hello 'Spring'
Client received (stream): Hello 0 'Spring'
...
Client received (stream): Hello 4 'Spring'
```

Set `app.grpc.call-on-startup=false` to skip the startup client call.

## Test

```shell
./mvnw test
```

- `GrpcApplicationTests` — in-process test transport (`@AutoConfigureTestGrpcTransport`), no port bound.
- `GrpcServerIntegrationTests` — starts the real Netty server on a random port and asserts
  unary calls, the gRPC health check (`SERVING`), and reflection service listing over TCP.

## Ports and endpoints

| Endpoint | Purpose |
| --- | --- |
| `localhost:9090` | gRPC (Netty) |
| `localhost:8080/actuator/health` | Health, `status: UP` |
| `localhost:8080/actuator/metrics` | Micrometer, including `grpc.client*` / `grpc.server*` |

`spring-boot-starter-webmvc` is on the classpath only so the actuator HTTP endpoints are
reachable. The gRPC server is independent of it.

## Manual verification with grpcurl

```shell
grpcurl -plaintext localhost:9090 list
grpcurl -d '{"name":"Spring"}' -plaintext localhost:9090 HelloWorld.SayHello
grpcurl -plaintext localhost:9090 HelloWorld.StreamHello
grpcurl -plaintext localhost:9090 grpc.health.v1.Health/Check
```

## Editing the contract

Change `src/main/proto/hello.proto`, then rebuild. Generated sources appear under
`target/generated-sources/protobuf/com/example/grpc/proto/` and are wired into the build by
`spring-boot-starter-parent`, so no plugin version or `protoc` configuration is needed.

## Things worth knowing

- **No Spring gRPC version is declared.** Spring Boot 4.1 ships its own gRPC starters
  (`spring-boot-starter-grpc-server` / `-client`), so Boot's dependency management supplies
  Spring gRPC and every `io.grpc:*` version. These starters only exist from Boot **4.1.0** —
  Boot 4.0.x would need `org.springframework.grpc:spring-grpc-spring-boot-starter` instead.
- **The client channel property is `spring.grpc.client.channel.<name>.target`** — singular
  `channel`, key `target`, taking a target URI such as `static://localhost:9090`. The older
  `spring.grpc.client.channels.<name>.address` form does not exist in Boot 4.1.
- **Any `BindableService` bean becomes a gRPC service**; `@GrpcService` is just a Spring
  stereotype for the generated `*ImplBase` class.
- Reflection and health require `io.grpc:grpc-services`, which is an optional dependency and
  auto-configured when present.
