package com.example.website;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

public class Main {
    private static final Path WEB_ROOT = Path.of("src", "main", "resources", "static");

    public static void main(String[] args) throws Exception {
        System.out.println("Hello");
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/contact", Main::handleContact);
        server.createContext("/", Main::handleStaticFiles);
        server.setExecutor(Executors.newFixedThreadPool(10));
        server.start();

        System.out.println("Simple Java Website is running at http://localhost:" + port);
        System.out.println("Press Ctrl+C to stop.");
    }

    private static void handleContact(HttpExchange exchange) throws IOException {
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> form = parseForm(body);
            String name = escapeHtml(form.getOrDefault("name", "").trim());
            String email = escapeHtml(form.getOrDefault("email", "").trim());
            String message = escapeHtml(form.getOrDefault("message", "").trim());

            if (name.isBlank() || email.isBlank() || message.isBlank()) {
                sendHtml(exchange, 400, page("Please complete the form",
                    "<section class='narrow'><h1>Missing information</h1><p>Please fill in your name, email and message.</p><a class='button' href='/contact'>Back to contact</a></section>"));
                return;
            }

            String content = "<section class='narrow success'><div class='check'>✓</div>"
                + "<h1>Thanks, " + name + "!</h1>"
                + "<p>Your message has been received by this demo website.</p>"
                + "<div class='message-preview'><strong>Your email</strong><p>" + email + "</p>"
                + "<strong>Your message</strong><p>" + message + "</p></div>"
                + "<a class='button' href='/'>Back to home</a></section>";
            sendHtml(exchange, 200, page("Message received", content));
            return;
        }

        if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            serveFile(exchange, "contact.html");
        } else {
            exchange.getResponseHeaders().set("Allow", "GET, POST");
            sendText(exchange, 405, "Method not allowed");
        }
    }

    private static void handleStaticFiles(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Allow", "GET");
            sendText(exchange, 405, "Method not allowed");
            return;
        }

        String path = exchange.getRequestURI().getPath();
        System.out.println("XX path isss " + path);
        String file;
        if (path.equals("/") || path.equals("/index.html")) {
            file = "index.html";
        } else if (path.equals("/about") || path.equals("/about/")) {
            file = "about.html";
        } else if (path.equals("/product") || path.equals("/product/")) {
            file = "product.html";
        } else if (path.equals("/register") || path.equals("/register/")) {
            file = "register.html";
        } else if (path.equals("/contact") || path.equals("/contact/")) {
            file = "contact.html";
        } else if (path.equals("/login") || path.equals("/login/")) {
            file = "login.html";
        } else if (path.equals("/styles.css")) {
            file = "styles.css";
        } else if (path.equals("/favicon.ico")) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        } else {
            sendHtml(exchange, 404, page("Page not found",
                "<section class='narrow'><h1>404 — Page not found</h1><p>We couldn't find that page.</p><a class='button' href='/'>Go home</a></section>"));
            return;
        }
        serveFile(exchange, file);
    }

    private static void serveFile(HttpExchange exchange, String file) throws IOException {
        Path target = WEB_ROOT.resolve(file).normalize();
        if (!target.startsWith(WEB_ROOT) || !Files.exists(target)) {
            sendText(exchange, 404, "Not found");
            return;
        }
        String type = file.endsWith(".css") ? "text/css; charset=UTF-8" : "text/html; charset=UTF-8";
        byte[] bytes = Files.readAllBytes(target);
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static Map<String, String> parseForm(String body) {
        Map<String, String> values = new HashMap<>();
        for (String pair : body.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
            String value = parts.length > 1 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "";
            values.put(key, value);
        }
        return values;
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;")
            .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String page(String title, String content) {
        return "<!doctype html><html lang='en'><head><meta charset='UTF-8'>"
            + "<meta name='viewport' content='width=device-width, initial-scale=1'>"
            + "<title>" + title + " | SimpleSite</title><link rel='stylesheet' href='/styles.css'></head>"
            + "<body>" + header() + "<main>" + content + "</main>" + footer() + "</body></html>";
    }

    private static String header() {
        return "<header class='site-header'><div class='nav-wrap'><a class='brand' href='/'>"
            + "<span class='brand-mark'>S</span> SimpleSite</a><nav>"
            + "<a href='/'>Home</a><a href='/about'>About Us</a><a href='/contact'>Contact</a>"
            + "</nav></div></header>";
    }

    private static String footer() {
        return "<footer><div class='footer-inner'><span>© 2026 SimpleSite</span>"
            + "<span>Made with Java</span></div></footer>";
    }

    private static void sendHtml(HttpExchange exchange, int status, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static void sendText(HttpExchange exchange, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
