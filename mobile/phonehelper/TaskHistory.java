import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;

/** History for completed work intervals. Waiting for the next quota is not an interval. */
final class TaskHistory {
    private static final Path FILE = Paths.get("/data/local/tmp/codex-dual/task-history.json");
    private static final int MAX_RECORDS = 100;
    private static final int MAX_BYTES = 90 * 1024;
    private static final Pattern DELETE = Pattern.compile(
        "DELETE_[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
    );

    private TaskHistory() {}

    /** Keeps history persistence failures from replacing the collection result. */
    static final class Status {
        private boolean writeFailed;
        private final Map<Integer, Long> visits = new TreeMap<>();
        private final Map<String, Integer> retries = new TreeMap<>();
        private int retryCount;

        void visit(int user, long millis) {
            visits.merge(user, Math.max(0L, millis), Long::sum);
        }

        void retry(String reason) {
            retryCount++;
            String key = label(reason, 40);
            if (retries.size() < 4 || retries.containsKey(key)) retries.merge(key, 1, Integer::sum);
        }

        void resetRound() {
            visits.clear();
            retries.clear();
            retryCount = 0;
        }

        void record(long started, long end, long elapsed, String mode, String reason, int gained) {
            record(started, end, elapsed, mode, reason, gained, Collections.emptyMap(), Collections.emptyMap());
        }

        void record(long started, long end, long elapsed, String mode, String reason, int gained,
                    Map<Integer, Integer> first, Map<Integer, Integer> latest) {
            try {
                JSONArray accounts = new JSONArray();
                for (Map.Entry<Integer, Long> visit : visits.entrySet()) {
                    int user = visit.getKey();
                    JSONObject account = new JSONObject().put("user", user).put("elapsed", visit.getValue());
                    if (first.containsKey(user) && latest.containsKey(user)) {
                        account.put("gained", Math.max(0, latest.get(user) - first.get(user)));
                    }
                    accounts.put(account);
                }
                JSONObject stats = new JSONObject().put("accounts", accounts).put("retryCount", retryCount)
                    .put("retries", new JSONObject(retries));
                TaskHistory.add(started, end, elapsed, mode, reason, gained, stats);
            } catch (IOException | JSONException error) {
                writeFailed = true;
                System.out.println("DUAL_DIAG HISTORY_WRITE_FAILED");
            } finally {
                resetRound();
            }
        }

        String withWarning(String detail) {
            return writeFailed ? detail + "（有耗时记录未保存）" : detail;
        }
    }

    static boolean supports(String command) {
        return "HISTORY".equals(command) || "CLEAR_HISTORY".equals(command) ||
            (command != null && DELETE.matcher(command).matches());
    }

    private static synchronized void add(long started, long end, long elapsed, String mode, String reason,
                                         int gained, JSONObject stats) throws IOException {
        if (started <= 0 || end <= 0 || elapsed < 0 || gained < 0) {
            throw new IOException("记录的时间或计数无效");
        }
        try {
            JSONObject record = new JSONObject()
                .put("id", UUID.randomUUID().toString()).put("started", started).put("end", end)
                .put("elapsed", elapsed).put("mode", label(mode, 32)).put("reason", label(reason, 100))
                .put("gained", gained).put("stats", stats);
            JSONArray previous = read();
            JSONArray next = new JSONArray().put(record);
            int size = next.toString().getBytes(StandardCharsets.UTF_8).length;
            for (int i = 0; i < previous.length() && next.length() < MAX_RECORDS; i++) {
                JSONObject old = previous.getJSONObject(i);
                size += 1 + old.toString().getBytes(StandardCharsets.UTF_8).length;
                if (size > MAX_BYTES) break;
                next.put(old);
            }
            write(next);
        } catch (JSONException invalid) {
            throw new IOException("无法写入领取记录", invalid);
        }
    }

    static synchronized String rpc(String command) throws IOException {
        if (!supports(command)) throw new IOException("未知记录操作");
        try {
            JSONArray records = read();
            int removed = 0;
            if ("CLEAR_HISTORY".equals(command)) {
                removed = records.length();
                records = new JSONArray();
                write(records);
            } else if (command.startsWith("DELETE_")) {
                String id = command.substring(7);
                JSONArray remaining = new JSONArray();
                for (int i = 0; i < records.length(); i++) {
                    JSONObject row = records.getJSONObject(i);
                    if (id.equals(row.getString("id"))) removed++;
                    else remaining.put(row);
                }
                records = remaining;
                if (removed > 0) write(records);
            }
            return new JSONObject().put("ok", true).put("deleted", removed)
                .put("records", records).toString();
        } catch (JSONException invalid) {
            throw new IOException("领取记录格式无效", invalid);
        }
    }

    private static JSONArray read() throws IOException, JSONException {
        if (Files.notExists(FILE)) return new JSONArray();
        if (Files.size(FILE) > MAX_BYTES) throw new IOException("领取记录文件过大");
        JSONArray array = new JSONArray(new String(Files.readAllBytes(FILE), StandardCharsets.UTF_8));
        if (array.length() > MAX_RECORDS) throw new IOException("领取记录条数无效");
        return array;
    }

    private static void write(JSONArray array) throws IOException {
        byte[] bytes = array.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) throw new IOException("领取记录超出容量");
        Path temp = Files.createTempFile(FILE.getParent(), "history-", ".new");
        try {
            try (FileOutputStream stream = new FileOutputStream(temp.toFile())) {
                stream.write(bytes);
                stream.getFD().sync();
            }
            Files.move(temp, FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static String label(String value, int points) {
        if (value == null) return "";
        String plain = value.replaceAll("[\\p{Cntrl}\\u2028\\u2029]", " ").trim();
        int length = Math.min(plain.codePointCount(0, plain.length()), points);
        return plain.substring(0, plain.offsetByCodePoints(0, length));
    }
}
