import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/** REST API on 127.0.0.1. Demo only: no authentication. */
public class Server {
    static final Ledger ledger = new Ledger();

    public static void main(String[] args) throws IOException {
        start(8080);
        System.out.println("Open http://127.0.0.1:8080");
    }

    static HttpServer start(int port) throws IOException {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        s.createContext("/", x -> {
            if (x.getRequestURI().getPath().equals("/")) send(x, 200, "text/html", Files.readString(Path.of("web/index.html")));
            else send(x, 404, "application/json", "{\"error\":\"not found\"}");
        });
        s.createContext("/api/", Server::api);
        s.start();
        return s;
    }

    static void api(HttpExchange x) throws IOException {
        String route = x.getRequestMethod() + " " + x.getRequestURI().getPath();
        int code = 200;
        String out;
        try {
            Map<String, String> f = form(new String(x.getRequestBody().readNBytes(4096), StandardCharsets.UTF_8));
            switch (route) {
                case "POST /api/accounts" -> { ledger.open(f.get("name"), number(f, "amount")); code = 201; out = "{\"ok\":true}"; }
                case "POST /api/transfers" -> { out = json(ledger.transfer(f.get("key"), f.get("from"), f.get("to"), number(f, "amount"))); code = 201; }
                case "GET /api/accounts" -> out = ledger.balances().entrySet().stream()
                        .map(e -> "{\"name\":\"" + e.getKey() + "\",\"balance\":" + e.getValue() + "}")
                        .collect(Collectors.joining(",", "[", "]"));
                case "GET /api/transfers" -> out = ledger.history().stream().map(Server::json)
                        .collect(Collectors.joining(",", "[", "]"));
                default -> { code = 404; out = "{\"error\":\"not found\"}"; }
            }
        } catch (IllegalArgumentException e) {
            code = 400; out = "{\"error\":\"bad request\"}";
        } catch (IllegalStateException | ArithmeticException e) {
            code = 409; out = "{\"error\":\"transfer refused\"}";
        }
        send(x, code, "application/json", out);
    }

    static String json(Ledger.Transfer t) {
        return "{\"id\":%d,\"from\":\"%s\",\"to\":\"%s\",\"amount\":%d,\"flagged\":%b}"
                .formatted(t.id(), t.from(), t.to(), t.amount(), t.flagged());
    }

    static long number(Map<String, String> f, String k) { return Long.parseLong(f.getOrDefault(k, "")); }

    static Map<String, String> form(String body) {
        Map<String, String> m = new HashMap<>();
        for (String pair : body.split("&")) {
            String[] p = pair.split("=", 2);
            if (p.length == 2) m.put(p[0], URLDecoder.decode(p[1], StandardCharsets.UTF_8));
        }
        return m;
    }

    static void send(HttpExchange x, int code, String type, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        x.sendResponseHeaders(code, b.length);
        try (var o = x.getResponseBody()) { o.write(b); }
    }
}
