package mpp.fxclient;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import mpp.network.proto.AppServiceGrpc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.TimeUnit;

/**
 * Singleton gRPC connection manager.
 * Holds the ManagedChannel and the async stub used for all server calls.
 *
 * HOW TO USE:
 *
 * 1. Connect once at startup (in MainApp.start()):
 *    GrpcClientConnection.getInstance().connect("localhost", 6565);
 *
 * 2. Get the stub anywhere in a controller:
 *    GrpcClientConnection.getInstance().getStub()
 *        .subscribe(loginRequest, new MyStreamObserver());
 *
 * 3. Disconnect on app close (wired in MainApp.setOnCloseRequest):
 *    GrpcClientConnection.getInstance().disconnect();
 */
public class GrpcClientConnection {

    private static final Logger log = LoggerFactory.getLogger(GrpcClientConnection.class);

    private static final GrpcClientConnection INSTANCE = new GrpcClientConnection();

    private ManagedChannel channel;

    // Async stub — required for server-streaming (subscribe RPC)
    private AppServiceGrpc.AppServiceStub stub;

    private GrpcClientConnection() {}

    public static GrpcClientConnection getInstance() {
        return INSTANCE;
    }

    /**
     * Open the gRPC channel and create the stub.
     * Call once before any RPC is made, typically in MainApp.start().
     */
    public void connect(String host, int port) {
        log.info("Connecting to gRPC server at {}:{}", host, port);
        channel = ManagedChannelBuilder
                .forAddress(host, port)
                .usePlaintext()  // no TLS — fine for exam/local use
                .build();
        stub = AppServiceGrpc.newStub(channel);
        log.info("gRPC connection established");
    }

    /**
     * Returns the async stub for making RPC calls.
     * Throws if connect() was not called first.
     */
    public AppServiceGrpc.AppServiceStub getStub() {
        if (stub == null) {
            throw new IllegalStateException(
                    "GrpcClientConnection not connected. Call connect(host, port) first.");
        }
        return stub;
    }

    /**
     * Gracefully shut down the channel.
     * Called automatically on window close via MainApp.setOnCloseRequest.
     */
    public void disconnect() {
        if (channel != null && !channel.isShutdown()) {
            try {
                channel.shutdown().awaitTermination(3, TimeUnit.SECONDS);
                log.info("gRPC channel shut down");
            } catch (InterruptedException e) {
                channel.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
