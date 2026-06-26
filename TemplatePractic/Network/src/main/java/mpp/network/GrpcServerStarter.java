package mpp.network;

import io.grpc.BindableService;
import io.grpc.Server;
import io.grpc.ServerBuilder;

import java.io.IOException;

/**
 * Utility for starting and managing a gRPC server.
 * Usage:
 *   GrpcServerStarter grpc = new GrpcServerStarter(6565, myServiceImpl);
 *   grpc.start();
 *   grpc.blockUntilShutdown();
 */
public class GrpcServerStarter {

    private final int port;
    private final BindableService[] services;
    private Server server;

    public GrpcServerStarter(int port, BindableService... services) {
        this.port = port;
        this.services = services;
    }

    public void start() throws IOException {
        ServerBuilder<?> builder = ServerBuilder.forPort(port);
        for (BindableService service : services) {
            builder.addService(service);
        }
        server = builder.build().start();
        System.out.println("[gRPC] Server started on port " + port);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("[gRPC] Shutting down...");
            GrpcServerStarter.this.stop();
        }));
    }

    public void stop() {
        if (server != null) {
            server.shutdown();
        }
    }

    /** Blocks the calling thread until the server shuts down. Call from main(). */
    public void blockUntilShutdown() throws InterruptedException {
        if (server != null) {
            server.awaitTermination();
        }
    }
}
