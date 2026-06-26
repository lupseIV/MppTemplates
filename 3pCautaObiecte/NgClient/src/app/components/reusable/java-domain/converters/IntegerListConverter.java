package domain.converters;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.ArrayList;
import java.util.List;

/**
 * Converts List<Integer> ↔ CSV string in the database.
 *
 * DB column: "7,3,10,5"
 * Java field: [7, 3, 10, 5]
 *
 * Use for: card number values, scores list, position indices (flat),
 * any list of integers.
 */
@Converter
public class IntegerListConverter implements AttributeConverter<List<Integer>, String> {

    @Override
    public String convertToDatabaseColumn(List<Integer> list) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            sb.append(list.get(i));
            if (i < list.size() - 1) sb.append(",");
        }
        return sb.toString();
    }

    @Override
    public List<Integer> convertToEntityAttribute(String csv) {
        if (csv == null || csv.isBlank()) return new ArrayList<>();
        List<Integer> result = new ArrayList<>();
        for (String s : csv.split(",")) {
            result.add(Integer.parseInt(s.trim()));
        }
        return result;
    }
}
