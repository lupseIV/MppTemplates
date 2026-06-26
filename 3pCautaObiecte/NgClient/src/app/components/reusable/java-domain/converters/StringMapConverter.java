package domain.converters;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.HashMap;
import java.util.Map;

/**
 * Converts Map<String, String> ↔ string in the database.
 *
 * DB column: "ana=1,5,9|ion=2,4,8|vasile=3,6,7"
 * Java field: {ana: "1,5,9", ion: "2,4,8", vasile: "3,6,7"}
 *
 * Use for: per-player configs in 3+ player games (cauta obiecte),
 * player-specific data maps, any key-value pairs.
 */
@Converter
public class StringMapConverter implements AttributeConverter<Map<String, String>, String> {

    @Override
    public String convertToDatabaseColumn(Map<String, String> map) {
        if (map == null || map.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<String, String> entry : map.entrySet()) {
            sb.append(entry.getKey()).append("=").append(entry.getValue());
            if (i < map.size() - 1) sb.append("|");
            i++;
        }
        return sb.toString();
    }

    @Override
    public Map<String, String> convertToEntityAttribute(String data) {
        if (data == null || data.isBlank()) return new HashMap<>();
        Map<String, String> result = new HashMap<>();
        for (String pair : data.split("\\|")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                result.put(kv[0].trim(), kv[1].trim());
            }
        }
        return result;
    }
}
