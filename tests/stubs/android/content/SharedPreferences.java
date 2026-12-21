package android.content;

import java.util.HashMap;
import java.util.Map;

// In-memory subset used by the desktop preference tests.
public final class SharedPreferences {
    private final Map<String, Object> values = new HashMap<>();

    public Map<String, ?> getAll() {
        return new HashMap<>(values);
    }

    public boolean contains(String key) {
        return values.containsKey(key);
    }

    public boolean getBoolean(String key, boolean fallback) {
        return (Boolean) values.getOrDefault(key, fallback);
    }

    public String getString(String key, String fallback) {
        return (String) values.getOrDefault(key, fallback);
    }

    public int getInt(String key, int fallback) {
        return (Integer) values.getOrDefault(key, fallback);
    }

    public Editor edit() {
        return new Editor();
    }

    public final class Editor {
        private final Map<String, Object> changes = new HashMap<>();

        public Editor putString(String key, String value) {
            changes.put(key, value);
            return this;
        }

        public Editor putBoolean(String key, boolean value) {
            changes.put(key, value);
            return this;
        }

        public Editor putInt(String key, int value) {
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
