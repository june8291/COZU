package com.cozu;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

public class SmtpMailer {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@<>]+@[^\\s@<>]+\\.[^\\s@<>]+$");

    public void sendContactMessage(String recipient, String name, String companyName,
                                   String email, String contactNo, String mobileNo,
                                   String message) throws IOException {
        String body = "Name: " + name + "\r\n"
                + "Company: " + companyName + "\r\n"
                + "Email: " + email + "\r\n"
                + "Contact number: " + contactNo + "\r\n"
                + "Mobile number: " + mobileNo + "\r\n\r\n"
                + "Message:\r\n" + message;
        sendEmail(recipient, email, "COZU contact message", body);
    }

    public void sendAdminContactMessages(String recipient, String body) throws IOException {
        sendEmail(recipient, null, "COZU contact messages", body);
    }

    public void sendPasswordReset(String recipient, String temporaryPassword) throws IOException {
        String body = "A password reset was requested for your COZU account.\r\n\r\n"
                + "Your temporary password is: " + temporaryPassword + "\r\n\r\n"
                + "Sign in with this temporary password. You will be asked to choose a new password before continuing.\r\n"
                + "If you did not request this reset, contact the COZU administrator.";
        sendEmail(recipient, null, "COZU temporary password", body);
    }

    private void sendEmail(String recipient, String replyTo, String subject, String body) throws IOException {
        String host = requiredEnv("COZU_SMTP_HOST");
        int port = Integer.parseInt(requiredEnv("COZU_SMTP_PORT"));
        String username = requiredEnv("COZU_SMTP_USERNAME");
        String password = requiredEnv("COZU_SMTP_PASSWORD");
        String from = requiredEnv("COZU_SMTP_FROM");
        validateEmail(recipient);
        if (replyTo != null) validateEmail(replyTo);
        validateEmail(from);

        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), 15000);
        socket.setSoTimeout(15000);
        BufferedReader reader = reader(socket);
        BufferedWriter writer = writer(socket);
        try {
            expect(readResponse(reader), 220);
            command(reader, writer, "EHLO cozu.local", 250);
            command(reader, writer, "STARTTLS", 220);

            SSLSocketFactory sslSocketFactory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            SSLSocket secureSocket = (SSLSocket) sslSocketFactory.createSocket(socket, host, port, true);
            secureSocket.startHandshake();
            reader = reader(secureSocket);
            writer = writer(secureSocket);

            command(reader, writer, "EHLO cozu.local", 250);
            command(reader, writer, "AUTH LOGIN", 334);
            command(reader, writer, Base64.getEncoder().encodeToString(username.getBytes(StandardCharsets.UTF_8)), 334);
            command(reader, writer, Base64.getEncoder().encodeToString(password.getBytes(StandardCharsets.UTF_8)), 235);
            command(reader, writer, "MAIL FROM:<" + from + ">", 250);
            command(reader, writer, "RCPT TO:<" + recipient + ">", 250, 251);
            command(reader, writer, "DATA", 354);

            String encodedBody = Base64.getMimeEncoder(76, "\r\n".getBytes(StandardCharsets.US_ASCII))
                    .encodeToString(body.getBytes(StandardCharsets.UTF_8));
            writer.write("From: <" + from + ">\r\n");
            writer.write("To: <" + recipient + ">\r\n");
            if (replyTo != null) writer.write("Reply-To: <" + replyTo + ">\r\n");
            writer.write("Subject: " + mimeHeader(subject) + "\r\n");
            writer.write("MIME-Version: 1.0\r\n");
            writer.write("Content-Type: text/plain; charset=UTF-8\r\n");
            writer.write("Content-Transfer-Encoding: base64\r\n\r\n");
            writer.write(encodedBody + "\r\n.\r\n");
            writer.flush();
            expect(readResponse(reader), 250);
            command(reader, writer, "QUIT", 221);
        } finally {
            socket.close();
        }
    }

    private String requiredEnv(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required environment variable: " + key);
        }
        return value.trim();
    }

    private void validateEmail(String email) {
        if (email == null || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("Invalid email address");
        }
    }

    private String mimeHeader(String value) {
        return "=?UTF-8?B?" + Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8)) + "?=";
    }

    private BufferedReader reader(Socket socket) throws IOException {
        return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
    }

    private BufferedWriter writer(Socket socket) throws IOException {
        return new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII));
    }

    private void command(BufferedReader reader, BufferedWriter writer, String command,
                         int... expectedCodes) throws IOException {
        writer.write(command + "\r\n");
        writer.flush();
        expect(readResponse(reader), expectedCodes);
    }

    private String readResponse(BufferedReader reader) throws IOException {
        StringBuilder response = new StringBuilder();
        String line;
        do {
            line = reader.readLine();
            if (line == null) {
                throw new IOException("SMTP server closed the connection");
            }
            response.append(line).append('\n');
        } while (line.length() >= 4 && line.charAt(3) == '-');
        return response.toString();
    }

    private void expect(String response, int... expectedCodes) throws IOException {
        int code;
        try {
            code = Integer.parseInt(response.substring(0, 3));
        } catch (RuntimeException e) {
            throw new IOException("Invalid SMTP response: " + response, e);
        }
        for (int expected : expectedCodes) {
            if (code == expected) return;
        }
        throw new IOException("SMTP server returned " + response.trim());
    }
}
