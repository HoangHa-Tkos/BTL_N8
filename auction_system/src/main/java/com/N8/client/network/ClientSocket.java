
package com.N8.client.network;

import com.N8.domain.enums.RequestType;
import com.N8.domain.event.ServerEvent;
import com.N8.domain.request.AuctionRequest;
import com.N8.domain.result.AuctionResult;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class ClientSocket {

    private static final String DEFAULT_HOST = "localhost";
    private static final int DEFAULT_PORT = 8080;
    private static final long RESPONSE_TIMEOUT = 10;

    private Socket socket;
    private ObjectOutputStream output;
    private ObjectInputStream input;

    private final BlockingQueue<AuctionResult> responseQueue = new LinkedBlockingQueue<>();
    private final CopyOnWriteArrayList<Consumer<ServerEvent>> eventListeners = new CopyOnWriteArrayList<>();
    private Thread listenerThread;
    private volatile boolean connected = false;


    public void connect() throws IOException {
        connect(DEFAULT_HOST, DEFAULT_PORT);
    }
    public synchronized void connect(String host, int port) throws IOException {
        if (isConnected()) {
            return;
        }
        closeConnection();

        try {
            socket = new Socket(host, port);
            output = new ObjectOutputStream(socket.getOutputStream());
            output.flush();
            input = new ObjectInputStream(socket.getInputStream());
            connected = true;
            startListenerThread();
            System.out.println("Connected to Auction Server successfully!");

        } catch (IOException e) {
            closeConnection();
            throw e;
        }
    }

    private void ensureConnected() throws IOException {
        if (!isConnected()) {
            connect();
        }
    }

    public boolean isConnected() {
        return connected && socket != null && socket.isConnected() && !socket.isClosed();
    }


    // Gửi Request và chờ Response
    public synchronized AuctionResult sendRequestAndWait(AuctionRequest request) throws IOException {
        validateRequest(request);
        ensureConnected();
        responseQueue.clear();

        output.writeObject(request);
        output.flush();
        output.reset();
        return readResponse();

    }

    // Gửi Request không chờ Response
    public synchronized void sendRequest(AuctionRequest request) throws IOException {
        validateRequest(request);
        ensureConnected();

        output.writeObject(request);
        output.flush();
        output.reset();

    }

    private void validateRequest(AuctionRequest request) {
        if (request == null || request.getType() == null) {
            throw new IllegalArgumentException("Invalid request");
        }
    }


    private AuctionResult readResponse() throws IOException {
        try {
            AuctionResult result = responseQueue.poll(RESPONSE_TIMEOUT, TimeUnit.SECONDS);
            if (result == null) {
                throw new IOException("Server response timeout");
            }
            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Waiting for response was interrupted", e);
        }
    }

    private void startListenerThread() {
        if (listenerThread != null && listenerThread.isAlive()) {
            return;
        }

        Socket currentSocket = socket;
        ObjectInputStream currentInput = input;

        listenerThread = new Thread(() -> listenToServer(currentSocket, currentInput), "ClientSocket-Listener");

        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    private void listenToServer(Socket currentSocket, ObjectInputStream currentInput) {
        try {
            while (connected && !currentSocket.isClosed()) {
                Object object = currentInput.readObject();

                // Phân loại Event
                if (object instanceof ServerEvent) {
                    ServerEvent event = (ServerEvent) object;
                    notifyEventListeners(event);
                }

                // Phân loại Response
                else if (object instanceof AuctionResult) {
                    AuctionResult result = (AuctionResult) object;
                    responseQueue.offer(result);
                }
            }

        } catch (EOFException e) {
            System.out.println("Server closed the connection.");
        } catch (IOException | ClassNotFoundException e) {
            if (connected) {
                System.err.println("Error receiving data: " + e.getMessage());
            }
        } finally {
            if (socket == currentSocket) {
                closeConnection();
            }
        }
    }

    public void addEventListener(Consumer<ServerEvent> listener) {
        if (listener != null) {
            eventListeners.addIfAbsent(listener);
        }
    }

    public void removeEventListener(Consumer<ServerEvent> listener) {
        eventListeners.remove(listener);
    }

    private void notifyEventListeners(ServerEvent event) {
        for (Consumer<ServerEvent> listener : eventListeners) {
            try {
                listener.accept(event);
            } catch (RuntimeException e) {
                System.err.println("Event listener error: " + e.getMessage());
            }
        }
    }

    // Gửi yêu cầu ...



    public void disconnect() {
        try {
            if (isConnected()) {
                sendRequest(new AuctionRequest(RequestType.DISCONNECT, null));
            }
        } catch (IOException e) {
            System.err.println("Cannot send disconnect request: " + e.getMessage());
        } finally {
            closeConnection();
        }
    }

    public synchronized void closeConnection() {
        connected = false;
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            System.err.println("Error closing socket: " + e.getMessage());
        }

        socket = null;
        input = null;
        output = null;
        listenerThread = null;

        responseQueue.clear();
    }
}
