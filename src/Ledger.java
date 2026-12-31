import java.util.*;

/** In-memory payments ledger. Money is stored in paise (long), never floating point. */
public class Ledger {
    public record Transfer(long id, String from, String to, long amount, boolean flagged) {}

    private final Map<String, Long> balances = new LinkedHashMap<>();
    private final List<Transfer> history = new ArrayList<>();
    private final Map<String, Transfer> byKey = new HashMap<>();
    private static final long LARGE = 5_000_000; // 50,000 rupees

    public synchronized void open(String name, long opening) {
        if (name == null || !name.matches("[A-Za-z0-9_]{1,20}")) throw new IllegalArgumentException("invalid name");
        if (opening < 0) throw new IllegalArgumentException("negative balance");
        if (balances.putIfAbsent(name, opening) != null) throw new IllegalArgumentException("account exists");
    }

    /** A repeated idempotency key returns the first result, so retries never pay twice. */
    public synchronized Transfer transfer(String key, String from, String to, long amount) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("missing key");
        Transfer old = byKey.get(key);
        if (old != null) {
            if (!old.from().equals(from) || !old.to().equals(to) || old.amount() != amount)
                throw new IllegalArgumentException("key reused with different request");
            return old;
        }
        if (amount <= 0) throw new IllegalArgumentException("amount must be positive");
        if (!balances.containsKey(from) || !balances.containsKey(to)) throw new IllegalArgumentException("unknown account");
        if (from.equals(to)) throw new IllegalArgumentException("same account");
        if (balances.get(from) < amount) throw new IllegalStateException("insufficient funds");
        long credited = Math.addExact(balances.get(to), amount); // check overflow before changing anything
        balances.put(from, balances.get(from) - amount);
        balances.put(to, credited);
        Transfer t = new Transfer(history.size() + 1, from, to, amount, isSuspicious(from, amount));
        history.add(t);
        byKey.put(key, t);
        return t;
    }

    /** Review rules: a large amount, or a 4th or later payment among the last 10 transfers. */
    private boolean isSuspicious(String from, long amount) {
        long recent = history.subList(Math.max(0, history.size() - 10), history.size())
                .stream().filter(t -> t.from().equals(from)).count();
        return amount >= LARGE || recent >= 3;
    }

    public synchronized Map<String, Long> balances() { return new LinkedHashMap<>(balances); }
    public synchronized List<Transfer> history() { return List.copyOf(history); }
}
