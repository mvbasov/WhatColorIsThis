package android.content;

import java.util.HashMap;
import java.util.Map;

// In-memory subset used by the desktop history tests.
public final class SharedPreferences {
    private final Map<String, Object> values = new HashMap<>();

    public Map<String, ?> getAll() {
        return new HashMap<>(values);
    }

    public Editor edit() {
        return new Editor();
    }

    public final class Editor {
        private final Map<String, String> changes = new HashMap<>();

        public Editor putString(String key, String value) {
            changes.put(key, value);
            return this;
        }

        public Editor remove(String key) {
            return putString(key, null);
        }

        public void apply() {
            changes.forEach((key, value) -> {
                if (value == null) values.remove(key);
                else values.put(key, value);
            });
        }
    }
}
