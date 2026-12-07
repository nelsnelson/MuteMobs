package dev.mutemobs;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

final class RuleBackup {
    static final int MAX_BYTES = 1024 * 1024;
    private static final int MAX_RULES = 10000;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    enum Mode { REPLACE, MERGE_REPLACE, MERGE_KEEP }

    private RuleBackup() {}

    static byte[] encode(Rules rules) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        root.addProperty("enabled", rules.enabled);
        JsonArray individuals = new JsonArray();
        rules.individuals.forEach((id, label) -> {
            JsonObject item = new JsonObject();
            item.addProperty("id", id.toString());
            item.addProperty("label", label);
            item.addProperty("volume", rules.individualVolume(id));
            individuals.add(item);
        });
        root.add("individuals", individuals);
        JsonArray names = new JsonArray();
        for (Rules.Named rule : rules.names) {
            JsonObject item = new JsonObject();
            item.addProperty("type", rule.type());
            item.addProperty("name", rule.name());
            item.addProperty("volume", rules.nameVolume(rule));
            names.add(item);
        }
        root.add("names", names);
        JsonArray types = new JsonArray();
        for (String type : rules.types) {
            JsonObject item = new JsonObject();
            item.addProperty("type", type);
            item.addProperty("volume", rules.typeVolume(type));
            types.add(item);
        }
        root.add("types", types);
        String json = GSON.toJson(root) + "\n";
        StringBuilder ascii = new StringBuilder();
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c > 127) ascii.append(String.format("\\u%04x", (int) c));
            else ascii.append(c);
        }
        byte[] bytes = ascii.toString().getBytes(StandardCharsets.US_ASCII);
        if (bytes.length > MAX_BYTES) throw new IOException("Settings exceed the 1 MiB backup limit");
        return bytes;
    }

    static byte[] read(InputStream input) throws IOException {
        byte[] bytes = input.readNBytes(MAX_BYTES + 1);
        if (bytes.length > MAX_BYTES) throw new IOException("File exceeds the 1 MiB limit");
        return bytes;
    }

    static Rules decode(byte[] bytes) throws IOException {
        if (bytes.length > MAX_BYTES) throw new IOException("File exceeds the 1 MiB limit");
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
            // Check duplicate keys and nesting before constructing the tree.
            try (var reader = new com.google.gson.stream.JsonReader(new java.io.StringReader(text))) {
                validateJson(reader, 0);
                if (reader.peek() != com.google.gson.stream.JsonToken.END_DOCUMENT) throw new IOException("Trailing JSON data");
            }
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            fields(root, Set.of("version", "enabled", "individuals", "names", "types"));
            if (integer(root, "version", 1, 1) != 1) throw new IOException("Unsupported backup version");
            JsonElement enabled = root.get("enabled");
            if (!enabled.isJsonPrimitive() || !enabled.getAsJsonPrimitive().isBoolean()) throw new IOException("Invalid enabled value");
            Rules rules = new Rules();
            rules.enabled = enabled.getAsBoolean();
            JsonArray individuals = array(root, "individuals"), names = array(root, "names"), types = array(root, "types");
            if ((long) individuals.size() + names.size() + types.size() > MAX_RULES) throw new IOException("Too many rules");
            for (JsonElement element : individuals) {
                JsonObject item = element.getAsJsonObject();
                fields(item, Set.of("id", "label", "volume"));
                String idString = string(item, "id", 36);
                UUID id = UUID.fromString(idString);
                if (!id.toString().equals(idString)) throw new IOException("Invalid individual identifier");
                if (rules.individuals.putIfAbsent(id, string(item, "label", 32767)) != null) throw new IOException("Duplicate individual rule");
                rules.individualVolumes.put(id, integer(item, "volume", 0, 100));
            }
            for (JsonElement element : names) {
                JsonObject item = element.getAsJsonObject();
                fields(item, Set.of("type", "name", "volume"));
                Rules.Named rule = new Rules.Named(type(item), string(item, "name", 32767));
                if (rules.nameVolumes.containsKey(rule)) throw new IOException("Duplicate name rule");
                rules.names.add(rule);
                rules.nameVolumes.put(rule, integer(item, "volume", 0, 100));
            }
            for (JsonElement element : types) {
                JsonObject item = element.getAsJsonObject();
                fields(item, Set.of("type", "volume"));
                String type = type(item);
                if (!rules.types.add(type)) throw new IOException("Duplicate type rule");
                rules.typeVolumes.put(type, integer(item, "volume", 0, 100));
            }
            return rules;
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Invalid backup JSON", e);
        }
    }

    private static void validateJson(com.google.gson.stream.JsonReader in, int depth) throws IOException {
        if (depth > 8) throw new IOException("JSON nesting too deep");
        switch (in.peek()) {
            case BEGIN_OBJECT -> {
                Set<String> keys = new java.util.HashSet<>();
                in.beginObject();
                while (in.hasNext()) {
                    if (!keys.add(in.nextName())) throw new IOException("Duplicate JSON field");
                    validateJson(in, depth + 1);
                }
                in.endObject();
            }
            case BEGIN_ARRAY -> {
                in.beginArray();
                while (in.hasNext()) validateJson(in, depth + 1);
                in.endArray();
            }
            case STRING, NUMBER -> in.nextString();
            case BOOLEAN -> in.nextBoolean();
            case NULL -> in.nextNull();
            default -> throw new IOException("Invalid JSON");
        }
    }

    private static void fields(JsonObject object, Set<String> keys) throws IOException {
        if (!object.keySet().equals(keys)) throw new IOException("Missing or unknown JSON fields");
    }

    private static JsonArray array(JsonObject object, String key) throws IOException {
        if (!object.get(key).isJsonArray()) throw new IOException("Invalid " + key);
        return object.getAsJsonArray(key);
    }

    private static String string(JsonObject object, String key, int max) throws IOException {
        JsonElement value = object.get(key);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IOException("Invalid " + key);
        String result = value.getAsString();
        if ((result.isEmpty() && !key.equals("label")) || result.length() > max) throw new IOException("Invalid " + key);
        return result;
    }

    private static String type(JsonObject object) throws IOException {
        String value = string(object, "type", 256);
        if (!value.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")) throw new IOException("Invalid mob type");
        return value;
    }

    private static int integer(JsonObject object, String key, int min, int max) throws IOException {
        JsonElement value = object.get(key);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()
            || !value.getAsString().matches("0|[1-9][0-9]*")) throw new IOException("Invalid " + key);
        try {
            int result = Integer.parseInt(value.getAsString());
            if (result < min || result > max) throw new IOException("Invalid " + key);
            return result;
        } catch (NumberFormatException e) { throw new IOException("Invalid " + key, e); }
    }

    static Rules combine(Rules current, Rules imported, Mode mode) {
        if (mode == Mode.REPLACE) return imported;
        Rules result = new Rules();
        result.enabled = current.enabled;
        copyInto(result, current, true);
        copyInto(result, imported, mode == Mode.MERGE_REPLACE);
        return result;
    }

    private static void copyInto(Rules target, Rules source, boolean replace) {
        source.individuals.forEach((id, label) -> {
            if (replace || !target.individuals.containsKey(id)) {
                target.individuals.put(id, label);
                target.individualVolumes.put(id, source.individualVolume(id));
            }
        });
        for (Rules.Named rule : source.names) {
            if (!target.names.contains(rule)) target.names.add(rule);
            else if (!replace) continue;
            target.nameVolumes.put(rule, source.nameVolume(rule));
        }
        for (String type : source.types) {
            if (target.types.add(type) || replace) target.typeVolumes.put(type, source.typeVolume(type));
        }
    }
}
