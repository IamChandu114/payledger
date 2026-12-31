import java.net.URI;
import java.net.http.*;
import java.util.concurrent.*;

public class LedgerTest {
    static int passed;
    static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        passed++;
    }
    static boolean fails(Runnable r) {
        try { r.run(); return false; } catch (RuntimeException e) { return true; }
    }
    static Ledger fresh() { Ledger l = new Ledger(); l.open("a", 1000); l.open("b", 0); return l; }

    public static void main(String[] args) throws Exception {
        Ledger l = fresh();
        var first = l.transfer("k1", "a", "b", 400);
        check(l.transfer("k1", "a", "b", 400).equals(first) && l.balances().get("a") == 600, "retry pays once");
        check(fails(() -> l.transfer("k1", "a", "b", 500)), "key reuse refused");
        check(fails(() -> l.transfer("k2", "a", "b", 601)), "no overdraft");
        check(fails(() -> l.transfer("k3", "a", "b", -1)), "no negative amount");
        check(fails(() -> l.transfer("k4", "a", "a", 1)), "no self transfer");

        Ledger c = fresh();
        var pool = Executors.newFixedThreadPool(16);
        for (int i = 0; i < 500; i++) {
            String key = "c" + i;
            pool.submit(() -> c.transfer(key, "a", "b", 10));
        }
        pool.shutdown();
        check(pool.awaitTermination(10, TimeUnit.SECONDS), "finished");
        check(c.balances().get("a") == 0 && c.balances().get("b") == 1000 && c.history().size() == 100, "concurrent safety");
        check(c.history().get(3).flagged() && !c.history().get(0).flagged(), "velocity rule");

        var server = Server.start(0);
        var http = HttpClient.newHttpClient();
        var base = "http://127.0.0.1:" + server.getAddress().getPort() + "/api/accounts";
        var post = HttpRequest.newBuilder(URI.create(base)).POST(HttpRequest.BodyPublishers.ofString("name=x&amount=5")).build();
        var bad = HttpRequest.newBuilder(URI.create(base)).POST(HttpRequest.BodyPublishers.ofString("name=%3Cb%3E&amount=5")).build();
        check(http.send(post, HttpResponse.BodyHandlers.ofString()).statusCode() == 201, "API creates");
        check(http.send(bad, HttpResponse.BodyHandlers.ofString()).statusCode() == 400, "API validates");
        server.stop(0);
        System.out.println(passed + " checks passed");
    }
}
