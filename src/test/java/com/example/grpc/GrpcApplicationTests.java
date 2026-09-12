package com.example.grpc;

import com.example.grpc.proto.HelloReply;
import com.example.grpc.proto.HelloRequest;
import com.example.grpc.proto.HelloWorldGrpc;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.grpc.test.autoconfigure.AutoConfigureTestGrpcTransport;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.grpc.client.ImportGrpcClients;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Uses the in-process test transport, so no network port is bound.
 */
@SpringBootTest
@AutoConfigureTestGrpcTransport
@ImportGrpcClients(types = HelloWorldGrpc.HelloWorldBlockingStub.class)
class GrpcApplicationTests {

	@Autowired
	private HelloWorldGrpc.HelloWorldBlockingStub helloStub;

	@Test
	void sayHelloReturnsGreeting() {
		HelloRequest request = HelloRequest.newBuilder().setName("Spring").build();

		assertThat(this.helloStub.sayHello(request).getMessage()).isEqualTo("Hello 'Spring'");
	}

	@Test
	void streamHelloReturnsMultipleGreetings() {
		HelloRequest request = HelloRequest.newBuilder().setName("Spring").build();

		List<HelloReply> replies = new ArrayList<>();
		this.helloStub.streamHello(request).forEachRemaining(replies::add);

		assertThat(replies).extracting(HelloReply::getMessage)
			.containsExactly("Hello 0 'Spring'", "Hello 1 'Spring'", "Hello 2 'Spring'", "Hello 3 'Spring'",
					"Hello 4 'Spring'");
	}

}
