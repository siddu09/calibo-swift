package utils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Semantic-query questions from a text file, one per line. Blank lines and '#' ignored.
 *
 * Not CSV cells: CSVReader is a plain split(",") so a question with a comma breaks
 * the row, and the same questions get reused across every model/mode combination.
 */
public final class QuestionFileReader {

    private static final String QUESTIONS_DIR =
            "src/test/resources/testdata/files/AIML/CSL/semanticQueries/";

    private QuestionFileReader() {
    }

    /**
     * @param fileNameOrPath bare name (resolved under semanticQueries/) or a path
     *                       relative to the project root
     */
    public static List<String> read(String fileNameOrPath) throws IOException {
        Path path = resolve(fileNameOrPath);

        if (!Files.exists(path)) {
            throw new IOException("Question file not found: " + path.toAbsolutePath()
                    + " (from CSV value '" + fileNameOrPath + "')");
        }

        List<String> questions = new ArrayList<>();
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                questions.add(trimmed);
            }
        }

        if (questions.isEmpty()) {
            throw new IOException("Question file has no questions (only blanks/comments): " + path);
        }

        LoggerUtil.LOGGER.info("[QUESTIONS] Loaded {} question(s) from {}", questions.size(), path);
        return questions;
    }

    private static Path resolve(String fileNameOrPath) {
        Path asGiven = Paths.get(fileNameOrPath);
        if (asGiven.isAbsolute() || fileNameOrPath.contains("/") || fileNameOrPath.contains("\\")) {
            return asGiven;
        }
        return Paths.get(QUESTIONS_DIR + fileNameOrPath);
    }
}
