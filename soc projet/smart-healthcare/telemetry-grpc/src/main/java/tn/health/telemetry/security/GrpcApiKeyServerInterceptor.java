package tn.health.telemetry.security;

import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import net.devh.boot.grpc.server.interceptor.GrpcGlobalServerInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
@GrpcGlobalServerInterceptor
public class GrpcApiKeyServerInterceptor implements ServerInterceptor {

    private static final Metadata.Key<String> API_KEY =
            Metadata.Key.of("x-api-key", Metadata.ASCII_STRING_MARSHALLER);
    private final String expectedKey;

    public GrpcApiKeyServerInterceptor(@Value("${grpc.auth.api-key:}") String expectedKey) {
        this.expectedKey = expectedKey;
    }

    @Override
    public <RequestT, ResponseT> ServerCall.Listener<RequestT> interceptCall(
            ServerCall<RequestT, ResponseT> call,
            Metadata headers,
            ServerCallHandler<RequestT, ResponseT> next) {
        String supplied = headers.get(API_KEY);
        boolean valid = !expectedKey.isBlank() && supplied != null
                && MessageDigest.isEqual(expectedKey.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
        if (!valid) {
            call.close(Status.UNAUTHENTICATED.withDescription("Unauthorized"), new Metadata());
            return new ServerCall.Listener<>() {};
        }
        return next.startCall(call, headers);
    }
}
