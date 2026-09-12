package com.example.grpc;

import com.example.grpc.proto.HelloReply;
import com.example.grpc.proto.HelloRequest;
import com.example.grpc.proto.HelloWorldGrpc;
import io.grpc.stub.StreamObserver;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.grpc.server.service.GrpcService;

/**
 * gRPC service implementation. Any bean implementing {@code BindableService} is
 * automatically bound to the gRPC server, so a Spring stereotype is all that is needed.
 */
@GrpcService
public class GrpcServerService extends HelloWorldGrpc.HelloWorldImplBase {

	private static final Logger log = LoggerFactory.getLogger(GrpcServerService.class);

	private static final int STREAM_COUNT = 5;

	@Override
	public void sayHello(HelloRequest request, StreamObserver<HelloReply> responseObserver) {
		String name = request.getName();
		log.info("SayHello called with name='{}'", name);
		HelloReply reply = HelloReply.newBuilder().setMessage("Hello '" + name + "'").build();
		responseObserver.onNext(reply);
		responseObserver.onCompleted();
	}

	@Override
	public void streamHello(HelloRequest request, StreamObserver<HelloReply> responseObserver) {
		String name = request.getName();
		log.info("StreamHello called with name='{}'", name);
		try {
			for (int i = 0; i < STREAM_COUNT; i++) {
				HelloReply reply = HelloReply.newBuilder().setMessage("Hello " + i + " '" + name + "'").build();
				responseObserver.onNext(reply);
				Thread.sleep(200L);
			}
			responseObserver.onCompleted();
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			log.warn("StreamHello interrupted for name='{}'", name);
			responseObserver.onError(ex);
		}
	}

}
