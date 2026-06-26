package mpp.server.service.utils;

import java.util.HashMap;
import java.util.Map;

public class GridUtils {

    private GridUtils() {
    }

    // =========================================================================
    // STRATEGY 1: DENSE MATRIX FLATTENING (e.g., "1,2,3|4,5,6|7,8,9")
    // =========================================================================

    /**
     * Converts a 2D integer matrix into a flattened string representation.
     * Example: [[1, 2], [3, 4]] -> "1,2|3,4"
     */
    public static String serializeDenseGrid(int[][] grid) {
        if (grid == null || grid.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < grid.length; i++) {
            for (int j = 0; j < grid[i].length; j++) {
                sb.append(grid[i][j]);
                if (j < grid[i].length - 1) {
                    sb.append(",");
                }
            }
            if (i < grid.length - 1) {
                sb.append("|");
            }
        }
        return sb.toString();
    }

    /**
     * Parses a flattened string back into a 2D integer matrix.
     * Example: "1,2|3,4" -> [[1, 2], [3, 4]]
     */
    public static int[][] deserializeDenseGrid(String contentValue) {
        if (contentValue == null || contentValue.trim().isEmpty()) {
            return new int[0][0];
        }

        try {
            String[] rowsStr = contentValue.split("\\|");
            int numRows = rowsStr.length;
            int numCols = rowsStr[0].split(",").length;

            int[][] grid = new int[numRows][numCols];

            for (int i = 0; i < numRows; i++) {
                String[] colsStr = rowsStr[i].split(",");
                for (int j = 0; j < numCols; j++) {
                    grid[i][j] = Integer.parseInt(colsStr[j].trim());
                }
            }
            return grid;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid dense grid configuration string format", e);
        }
    }
}