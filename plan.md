# Implementation Plan & Record — Spring gRPC example (Java 21 + Spring Boot 4.1.1)

Status: **implemented and verified** (build, tests, and runtime checks all pass).

## Goal

A minimal but complete Maven example of Spring gRPC on Spring Boot 4.1.1 with Java 21: a
single Boot application that both **serves** a `HelloWorld` gRPC service and **calls** it as a
client, with reflection, health, observability, and automated tests.

## Decisions

| Area | Decision | Rationale |
| --- | --- | --- |
| Build tool | Maven | `spring-boot-starter-parent` manages the protobuf plugin and `protoc` version for us |
| Scope | Single module: server + client | Simplest thing that demonstrates both sides over one contract |
| Spring Boot | 4.1.1 (GA) | First Boot line that ships its own gRPC starters |
| Java | 21 | Requested; Boot 4.1 baseline is 17 and Spring gRPC supports 17–25 |
| Excluded | TLS/mTLS, auth, servlet-transport gRPC, native image, multi-module split | Out of scope for a starter example |

### Key facts discovered during research

- **Spring Boot 4.1 ships first-class gRPC support.** The starters are
  `org.springframework.boot:spring-boot-starter-grpc-server` / `-client` (plus
  `-grpc-client-test` / `-grpc-server-test`), available from Boot **4.1.0** onward. Earlier
  Boot 4.0.x has no such starters and would require `org.springframework.grpc:*` instead.
- Because the starters are Boot modules, **no explicit Spring gRPC version is declared** —
  Boot's dependency management supplies Spring gRPC 1.1.x and all `io.grpc:*` versions
  (grpc-java 1.83.1, protobuf 4.35.1 in this build).
- Maven code generation uses **`io.github.ascopes:protobuf-maven-plugin`** (5.1.8 here), *not*
  the older `org.xolstice.maven.plugins` plugin. `spring-boot-starter-parent` provides the
  plugin version, the `protoc` version, and the `generate` goal execution.
- Generated sources land in a **flat** tree: `target/generated-sources/protobuf/com/example/grpc/proto/`
  (the `.../java` + `.../grpc-java` sub-directories seen in older Spring gRPC docs do not apply
  to this plugin).
- The client channel property is **`spring.grpc.client.channel.<name>.target`** — singular
  `channel`, key `target` (a gRPC target URI). Confirmed by `javap` on
  `org.springframework.boot.grpc.client.autoconfigure.GrpcClientProperties$Channel`, which has
  `getTarget()` and **no** `address` property. The older
  `spring.grpc.client.channels.<name>.address` form does not exist in Boot 4.1.
- `spring.grpc.client.observation.enabled` and `spring.grpc.server.observation.enabled` both
  exist and default to enabled; gRPC meters surface as `grpc.client*` / `grpc.server*`.
- Boot 4 renamed the MVC starter to **`spring-boot-starter-webmvc`**.

## Deviations from the original plan

1. **Added a Maven wrapper pinned to Maven 3.9.9.** The local Maven is 3.9.5, but
   `protobuf-maven-plugin` 5.1.8 requires Maven **3.9.6+** and fails the build otherwise.
   The wrapper makes the build reproducible regardless of the installed Maven.
2. **Added `GrpcServerIntegrationTests`.** The planned manual `grpcurl` checks could not be
   automated because `grpcurl` is not installed, so reflection and health are asserted over a
   real TCP connection instead. This is stronger than a manual check.
3. **Added the `app.grpc.call-on-startup` switch** on `GrpcClientRunner`. With
   `spring.grpc.server.port=0` the server binds a random port, so the configured
   `static://localhost:9090` target would not resolve and the runner would fail the context.
4. **Used `spring-boot-starter-webmvc`** (the Boot 4 name) rather than `spring-boot-starter-web`.

## Delivered files

```
pom.xml
mvnw / mvnw.cmd / .mvn/wrapper/maven-wrapper.properties   (Maven 3.9.9)
plan.md
README.md
.gitignore
src/main/proto/hello.proto
src/main/java/com/example/grpc/GrpcApplication.java
src/main/java/com/example/grpc/GrpcServerService.java
src/main/java/com/example/grpc/GrpcClientRunner.java
src/main/resources/application.properties
src/test/java/com/example/grpc/GrpcApplicationTests.java
src/test/java/com/example/grpc/GrpcServerIntegrationTests.java
```

## Verification results

| # | Check | Result |
| --- | --- | --- |
| 1 | `mvnw clean package` | ✅ BUILD SUCCESS |
| 2 | Generated sources | ✅ `HelloWorldGrpc`, `Hello`, `HelloRequest`, `HelloReply`, `*OrBuilder` under `target/generated-sources/protobuf/com/example/grpc/proto/` |
| 3 | `mvnw test` | ✅ 5/5 tests pass (2 in-process, 3 network) |
| 4 | Channel property key | ✅ Confirmed `spring.grpc.client.channel.hello.target` from shipped metadata + `javap` |
| 5 | `mvnw spring-boot:run` | ✅ Tomcat on 8080, gRPC (Netty) on 9090; runner logged `Hello 'Spring'` + 5 streamed replies |
| 6 | Services registered | ✅ `HelloWorld`, `grpc.reflection.v1.ServerReflection`, `grpc.health.v1.Health` |
| 7 | Reflection over TCP | ✅ Case-sensitive test: `list_services` contains `HelloWorld` and `grpc.health.v1.Health` |
| 8 | Health over TCP | ✅ `Health/Check` returns `SERVING` |
| 9 | Actuator HTTP | ✅ `/actuator/health` → `status: UP`; `/actuator/metrics` lists `grpc.client*`, `grpc.server*`, JVM meters |

Manual `grpcurl` equivalents (optional — `grpcurl` is not installed):

```shell
grpcurl -plaintext localhost:9090 list
grpcurl -d '{"name":"Spring"}' -plaintext localhost:9090 HelloWorld.SayHello
grpcurl -plaintext localhost:9090 HelloWorld.StreamHello
grpcurl -plaintext localhost:9090 grpc.health.v1.Health/Check
```

## Possible next steps

- Add `spring-boot-starter-security` and secure the service with `@PreAuthorize` /
  `AuthenticationProcessInterceptor`.
- Configure TLS or mTLS via an SSL bundle (`spring.grpc.server.ssl.bundle`).
- Add `io.grpc:grpc-inprocess` for a permanent in-process server in addition to Netty.
- Build a GraalVM native image (`native-maven-plugin`), which Spring gRPC supports.
- Switch to the netty-shaded transport if Netty versions clash with other libraries.
