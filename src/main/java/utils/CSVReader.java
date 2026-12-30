package utils;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class CSVReader {

    public Object[][] getSheetData(String csvPath) throws IOException {
        List<Object[]> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(csvPath))) {
            String line;
            boolean skipHeader = true;
            while ((line = reader.readLine()) != null) {
                if (skipHeader) {
                    skipHeader = false;
                    continue;
                }
                // blanks and '#' let rows be parked without deleting them - without this
                // they'd split into a single-field row and break the data provider
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] values = line.split(",", -1);

                // a row of nothing but commas ( ,,,,, ) survives the blank check above
                // but carries no data, and its field count rarely matches the test
                // method - TestNG then reports a confusing data-provider mismatch
                if (isAllBlank(values)) {
                    continue;
                }
                rows.add(values);
            }
        }
        return rows.toArray(new Object[0][0]);
    }

    private boolean isAllBlank(String[] values) {
        for (String value : values) {
            if (!value.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
