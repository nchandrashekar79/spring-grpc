package com.example.grpc;

import com.example.grpc.proto.HelloReply;
import com.example.grpc.proto.HelloRequest;
import com.example.grpc.proto.HelloWorldGrpc;
import java.util.Iterator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Calls the gRPC service that this same application exposes, demonstrating the client
 * side. The stub bean is created by {@code @ImportGrpcClients} on {@link GrpcApplication}.
 *
 * <p>
 * Can be disabled with {@code app.grpc.call-on-startup=false}, which is useful when the
 * server binds a random port and the configured channel target therefore does not resolve.
 */
@Component
@ConditionalOnProperty(name = "app.grpc.call-on-startup", havingValue = "true", matchIfMissing = true)
public class GrpcClientRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(GrpcClientRunner.class);

	private final HelloWorldGrpc.HelloWorldBlockingStub helloStub;

	public GrpcClientRunner(HelloWorldGrpc.HelloWorldBlockingStub helloStub) {
		this.helloStub = helloStub;
	}

	@Override
	public void run(ApplicationArguments args) {
		HelloRequest request = HelloRequest.newBuilder().setName("Spring").build();

		HelloReply reply = this.helloStub.sayHello(request);
		log.info("Client received (unary): {}", reply.getMessage());

		Iterator<HelloReply> stream = this.helloStub.streamHello(request);
		while (stream.hasNext()) {
			log.info("Client received (stream): {}", stream.next().getMessage());
		}
	}

}
