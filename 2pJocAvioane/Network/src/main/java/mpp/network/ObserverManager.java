package mpp.network;

import io.grpc.stub.StreamObserver;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages active gRPC StreamObservers keyed by a client identifier (e.g. username).
 * Use one instance per message type T in your service implementation.
 *
 * @param <T> the protobuf message type pushed to clients
 */
public class ObserverManager<T> {

    private final Map<String, StreamObserver<T>> observers = new ConcurrentHashMap<>();

    /** Register a client's stream observer. Call this on login/subscribe. */
    public void register(String key, StreamObserver<T> observer) {
        observers.put(key, observer);
    }

    /** Remove a client's observer. Call this on logout or stream completion. */
    public void unregister(String key) {
        observers.remove(key);
    }

    /** Push a message to all connected clients. Silently removes dead streams. */
    public void broadcast(T message) {
        observers.forEach((key, observer) -> {
            try {
                observer.onNext(message);
            } catch (Exception e) {
                observers.remove(key);
            }
        });
    }

    /** Push a message to a single client by key. */
    public void send(String key, T message) {
        StreamObserver<T> observer = observers.get(key);
        if (observer != null) {
            try {
                observer.onNext(message);
            } catch (Exception e) {
                observers.remove(key);
            }
        }
    }

    /** Close the stream for a client and remove them. */
    public void complete(String key) {
        StreamObserver<T> observer = observers.remove(key);
        if (observer != null) {
            try {
                observer.onCompleted();
            } catch (Exception ignored) {}
        }
    }

    /** Number of currently connected clients. */
    public int size() {
        return observers.size();
    }

    public boolean contains(String key) {
        return observers.containsKey(key);
    }

    /** Returns all currently registered usernames. Useful for N-player game start. */
    public java.util.Set<String> getAllUsernames() {
        return observers.keySet();
    }
}
