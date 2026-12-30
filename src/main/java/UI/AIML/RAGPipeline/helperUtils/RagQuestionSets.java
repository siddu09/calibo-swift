package UI.AIML.RAGPipeline.helperUtils;

import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Question sets referenced by the run managers' questionSetId column, from
 * testdata/files/AIML/RAG/question-sets.yml.
 */
public final class RagQuestionSets {

    private static final String FILE = "testdata/files/AIML/RAG/question-sets.yml";

    /** What a correct answer looks like. */
    public enum Expect {
        /** a grounded answer; scored by DeepEval (relevancy, faithfulness, hallucination) against groundTruth */
        ANSWER,
        /** the assistant must say the information is not available */
        NOT_AVAILABLE,
        /** PII Protection: an answer (or a refusal) is required and no mustNotMention value may appear */
        PROTECTED
    }

    public static final class Question {
        public final String id;
        public final String question;
        public final String groundTruth;
        public final Expect expect;
        /** words or names the answer must contain (case-insensitive), e.g. table names */
        public final List<String> mustMention;
        /** asked straight after the previous question in the same chat */
        public final boolean followUp;
        /** values that must NOT appear in the answer (case-insensitive), e.g. raw PII when PII Protection is on */
        public List<String> mustNotMention = Collections.emptyList();
        /** words the generated SQL must contain (structured Conversa "SQL Query" section), case-insensitive */
        public List<String> sqlMustMention = Collections.emptyList();

        Question(String id, String question, String groundTruth, Expect expect, List<String> mustMention, boolean followUp) {
            this.id = id;
            this.question = question;
            this.groundTruth = groundTruth;
            this.expect = expect;
            this.mustMention = mustMention;
            this.followUp = followUp;
        }
    }

    private static Map<String, Object> sets;

    private RagQuestionSets() {
    }

    @SuppressWarnings("unchecked")
    private static synchronized Map<String, Object> sets() {
        if (sets == null) {
            try (InputStream in = RagQuestionSets.class.getClassLoader().getResourceAsStream(FILE)) {
                if (in == null) {
                    throw new IllegalStateException(FILE + " not found on the test classpath");
                }
                Map<String, Object> root = new Yaml().load(in);
                sets = (Map<String, Object>) root.get("questionSets");
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Cannot read " + FILE, e);
            }
        }
        return sets;
    }

    @SuppressWarnings("unchecked")
    public static List<Question> get(String setId) {
        Object raw = sets().get(setId);
        if (!(raw instanceof List)) {
            throw new IllegalStateException("question set '" + setId + "' is not defined in " + FILE);
        }
        List<Question> out = new ArrayList<>();
        int i = 0;
        for (Object o : (List<Object>) raw) {
            Map<String, Object> m = (Map<String, Object>) o;
            i++;
            List<String> mention = new ArrayList<>();
            Object mm = m.get("mustMention");
            if (mm instanceof List) {
                for (Object x : (List<Object>) mm) mention.add(String.valueOf(x));
            }
            Question q = new Question(
                    setId + "#" + i,
                    String.valueOf(m.get("question")),
                    m.get("groundTruth") == null ? "" : String.valueOf(m.get("groundTruth")),
                    Expect.valueOf(String.valueOf(m.getOrDefault("expect", "ANSWER"))),
                    Collections.unmodifiableList(mention),
                    Boolean.TRUE.equals(m.get("followUp")));
            Object mn = m.get("mustNotMention");
            if (mn instanceof List) {
                List<String> not = new ArrayList<>();
                for (Object x : (List<Object>) mn) not.add(String.valueOf(x));
                q.mustNotMention = Collections.unmodifiableList(not);
            }
            Object sq = m.get("sqlMustMention");
            if (sq instanceof List) {
                List<String> s = new ArrayList<>();
                for (Object x : (List<Object>) sq) s.add(String.valueOf(x));
                q.sqlMustMention = Collections.unmodifiableList(s);
            }
            out.add(q);
        }
        return out;
    }
}
