package com.example.grpc;

import com.example.grpc.proto.HelloReply;
import com.example.grpc.proto.HelloRequest;
import com.example.grpc.proto.HelloWorldGrpc;
import io.grpc.ManagedChannel;
import io.grpc.health.v1.HealthCheckRequest;
import io.grpc.health.v1.HealthCheckResponse;
import io.grpc.health.v1.HealthGrpc;
import io.grpc.netty.NettyChannelBuilder;
import io.grpc.reflection.v1.ServerReflectionGrpc;
import io.grpc.reflection.v1.ServerReflectionRequest;
import io.grpc.reflection.v1.ServerReflectionResponse;
import io.grpc.stub.StreamObserver;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.boot.grpc.test.autoconfigure.LocalGrpcServerPort;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts the real Netty server on a random port and talks to it over TCP. This is the
 * network-level counterpart to {@link GrpcApplicationTests} (which uses the in-process
 * test transport) and replaces manual {@code grpcurl} checks.
 *
 * <p>
 * {@code app.grpc.call-on-startup=false} stops the startup runner from calling the
 * configured {@code static://localhost:9090} target, which is not listening here.
 */
@SpringBootTest(properties = { "spring.grpc.server.port=0", "app.grpc.call-on-startup=false" })
class GrpcServerIntegrationTests {

	@LocalGrpcServerPort
	private int port;

	private ManagedChannel channel;

	@BeforeEach
	void openChannel() {
		this.channel = NettyChannelBuilder.forAddress("localhost", this.port).usePlaintext().build();
	}

	@AfterEach
	void closeChannel() {
		this.channel.shutdownNow();
	}

	@Test
	void sayHelloOverTheNetwork() {
		HelloWorldGrpc.HelloWorldBlockingStub stub = HelloWorldGrpc.newBlockingStub(this.channel);

		HelloReply reply = stub.sayHello(HelloRequest.newBuilder().setName("Network").build());

		assertThat(reply.getMessage()).isEqualTo("Hello 'Network'");
	}

	@Test
	void healthCheckReportsServing() {
		HealthGrpc.HealthBlockingStub health = HealthGrpc.newBlockingStub(this.channel);

		HealthCheckResponse response = health.check(HealthCheckRequest.getDefaultInstance());

		assertThat(response.getStatus()).isEqualTo(HealthCheckResponse.ServingStatus.SERVING);
	}

	@Test
	void reflectionListsRegisteredServices() throws InterruptedException {
		ServerReflectionGrpc.ServerReflectionStub reflection = ServerReflectionGrpc.newStub(this.channel);
		List<String> services = new ArrayList<>();
		CountDownLatch done = new CountDownLatch(1);

		StreamObserver<ServerReflectionRequest> requests = reflection
			.serverReflectionInfo(new StreamObserver<>() {
				@Override
				public void onNext(ServerReflectionResponse response) {
					response.getListServicesResponse()
						.getServiceList()
						.forEach((service) -> services.add(service.getName()));
				}

				@Override
				public void onError(Throwable throwable) {
					done.countDown();
				}

				@Override
				public void onCompleted() {
					done.countDown();
				}
			});

		requests.onNext(ServerReflectionRequest.newBuilder().setListServices("*").build());
		requests.onCompleted();

		assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
		assertThat(services).contains("HelloWorld", "grpc.health.v1.Health");
	}

}
