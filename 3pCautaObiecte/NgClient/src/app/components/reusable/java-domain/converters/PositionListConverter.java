package domain.converters;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.ArrayList;
import java.util.List;

/**
 * Converts List<int[]> ↔ string in the database.
 *
 * DB column: "1,2;3,4;5,5"
 * Java field: [[1,2], [3,4], [5,5]]
 *
 * Each position is [row, col], separated by semicolons.
 *
 * Use for: ship positions, object positions, trap positions, boat cells,
 * any list of (row, col) coordinates on a grid.
 */
@Converter
public class PositionListConverter implements AttributeConverter<List<int[]>, String> {

    @Override
    public String convertToDatabaseColumn(List<int[]> positions) {
        if (positions == null || positions.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < positions.size(); i++) {
            int[] pos = positions.get(i);
            sb.append(pos[0]).append(",").append(pos[1]);
            if (i < positions.size() - 1) sb.append(";");
        }
        return sb.toString();
    }

    @Override
    public List<int[]> convertToEntityAttribute(String data) {
        if (data == null || data.isBlank()) return new ArrayList<>();
        List<int[]> result = new ArrayList<>();
        for (String pair : data.split(";")) {
            String[] parts = pair.split(",");
            result.add(new int[]{Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())});
        }
        return result;
    }
}
