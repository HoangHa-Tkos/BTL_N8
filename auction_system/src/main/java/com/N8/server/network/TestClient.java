package com.N8.server.network;

import java.io.*;
import java.net.Socket;
import java.util.Scanner;

public class TestClient {

    public static void main(String[] args) {

        try (
                Socket socket = new Socket("localhost", 8080)
        ) {

            ObjectOutputStream output =
                    new ObjectOutputStream(
                            socket.getOutputStream()
                    );

            output.flush();

            ObjectInputStream input =
                    new ObjectInputStream(
                            socket.getInputStream()
                    );

            Scanner scanner = new Scanner(System.in);

            while (true) {

                System.out.print("Enter message: ");

                String message = scanner.nextLine();

                String action = message.equalsIgnoreCase("exit")
                        ? "DISCONNECT"
                        : "ECHO";

                NetworkRequest request =
                        new NetworkRequest(action, message);

                // Gửi yêu cầu
                output.writeObject(request);
                output.flush();
                output.reset();

                // Nhận phản hồi
                NetworkResult response =
                        (NetworkResult) input.readObject();

                System.out.println(
                        "Server: " + response.getMessage()
                );

                if ("DISCONNECT".equals(action)) {
                    break;
                }
            }

        } catch (Exception e) {
            System.err.println(
                    "Client error: " + e.getMessage()
            );
        }
    }
}