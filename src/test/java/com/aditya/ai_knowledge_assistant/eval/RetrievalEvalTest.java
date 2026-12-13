package com.aditya.ai_knowledge_assistant.eval;

import com.aditya.ai_knowledge_assistant.rag.DocumentChunk;
import com.aditya.ai_knowledge_assistant.rag.SimilarityResult;
import com.aditya.ai_knowledge_assistant.service.VectorStoreService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Retrieval eval: scores how well search finds the right chunks, on a fixed question set.
 *
 * Needs Ollama (real embeddings), so it is tagged "eval" and does NOT run in ./gradlew test.
 * Run it with:   ./gradlew eval
 * Report:        printed to the console and written to build/reports/eval/retrieval.md
 *
 * It measures retrieval only (are the right chunks returned?), not the model's answer.
 * There is no pass/fail bar yet: the first runs give us a baseline to choose one.
 */
@Tag("eval")
// Boots the real app (loader, chunker, embeddings) without the web server.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class RetrievalEvalTest {

    // ---- The eval set file (src/test/resources/eval/retrieval-questions.json) ----

    /** Where an answer is written. */
    record Fact(String file, int line) {}

    /** One question; an empty expect list means "the documents can't answer this". */
    record EvalCase(String question, List<Fact> expect) {
        boolean answerable() {
            return !expect.isEmpty();
        }
    }

    record EvalSet(String description, List<EvalCase> questions) {}

    // ---- Results ----

    /** A question with every chunk's score (computed once, replayed for each threshold). */
    record Scored(EvalCase evalCase, List<SimilarityResult> ranking) {}

    /** Aggregate metrics for one threshold. */
    record Metrics(double threshold, double hitRate, double factRecall, double mrr,
                   double rejectionRate, double avgNoise) {}

    @Autowired
    private VectorStoreService vectorStoreService;

    // The same settings production uses (application.properties).
    @Value("${rag.top-k}")
    private int topK;

    @Value("${rag.min-score}")
    private double minScore;

    @Value("${rag.chunk.max-chars}")
    private int maxChars;

    @Value("${rag.chunk.overlap-sentences}")
    private int overlapSentences;

    @Test
    void retrievalEval() throws Exception {
        EvalSet evalSet = loadEvalSet();
        assertThat(evalSet.questions()).as("eval questions").isNotEmpty();

        // 1. Score every chunk for every question once (one embedding call per question).
        List<Scored> scored = new ArrayList<>();
        for (EvalCase c : evalSet.questions()) {
            scored.add(new Scored(c, vectorStoreService.rankAll(c.question())));
        }

        // 2. Metrics at the current threshold, and a sweep over other thresholds.
        Metrics current = measure(scored, minScore);
        List<Metrics> sweep = new ArrayList<>();
        for (int i = 50; i <= 90; i += 5) {
            sweep.add(measure(scored, i / 100.0));
        }

        // 3. Report.
        String report = buildReport(scored, current, sweep);
        System.out.println(report);
        Path out = Path.of("build", "reports", "eval", "retrieval.md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, report);
        System.out.println("Report written to " + out.toAbsolutePath());
    }

    // ---- Measuring ----

    /** What search() would return at this threshold: chunks scoring >= threshold, best K. */
    private List<SimilarityResult> retrieved(List<SimilarityResult> ranking, double threshold) {
        return ranking.stream().filter(r -> r.getScore() >= threshold).limit(topK).toList();
    }

    /** A chunk is relevant to a fact if it's from the same file and its line range covers the fact. */
    private static boolean covers(DocumentChunk chunk, Fact fact) {
        return chunk.file().equals(fact.file())
                && chunk.startLine() <= fact.line() && fact.line() <= chunk.endLine();
    }

    private static boolean relevant(DocumentChunk chunk, EvalCase c) {
        return c.expect().stream().anyMatch(f -> covers(chunk, f));
    }

    private Metrics measure(List<Scored> scored, double threshold) {
        int answerable = 0, hits = 0, unanswerable = 0, rejected = 0;
        int factsTotal = 0, factsCovered = 0, noiseTotal = 0;
        double reciprocalRanks = 0;

        for (Scored s : scored) {
            EvalCase c = s.evalCase();
            List<SimilarityResult> got = retrieved(s.ranking(), threshold);

            if (!c.answerable()) {
                unanswerable++;
                if (got.isEmpty()) {
                    rejected++; // correctly returned nothing
                }
                continue;
            }

            answerable++;
            // Rank of the first relevant chunk (1-based); 0 = none returned.
            int firstRelevant = 0;
            for (int i = 0; i < got.size(); i++) {
                if (relevant(got.get(i).getChunk(), c)) {
                    firstRelevant = i + 1;
                    break;
                }
            }
            if (firstRelevant > 0) {
                hits++;
                reciprocalRanks += 1.0 / firstRelevant; // 1st = 1.0, 2nd = 0.5, 3rd = 0.33
            }
            for (Fact f : c.expect()) {
                factsTotal++;
                if (got.stream().anyMatch(r -> covers(r.getChunk(), f))) {
                    factsCovered++;
                }
            }
            noiseTotal += (int) got.stream().filter(r -> !relevant(r.getChunk(), c)).count();
        }

        return new Metrics(
                threshold,
                ratio(hits, answerable),
                ratio(factsCovered, factsTotal),
                answerable == 0 ? 0 : reciprocalRanks / answerable,
                ratio(rejected, unanswerable),
                answerable == 0 ? 0 : (double) noiseTotal / answerable);
    }

    private static double ratio(int part, int whole) {
        return whole == 0 ? 0 : (double) part / whole;
    }

    // ---- Report ----

    private String buildReport(List<Scored> scored, Metrics current, List<Metrics> sweep) {
        StringBuilder r = new StringBuilder();
        r.append("# Retrieval eval\n\n");
        r.append(f("Settings: top-k=%d, min-score=%.2f, chunk max-chars=%d, overlap-sentences=%d%n",
                topK, minScore, maxChars, overlapSentences));
        long answerable = scored.stream().filter(s -> s.evalCase().answerable()).count();
        r.append(f("Questions: %d (%d answerable, %d unanswerable)%n%n",
                scored.size(), answerable, scored.size() - answerable));

        r.append("## Summary at current settings\n\n");
        r.append("| Metric | Value | Meaning |\n|---|---|---|\n");
        r.append(f("| Hit rate | %.2f | answerable questions with at least 1 relevant chunk |%n", current.hitRate()));
        r.append(f("| Fact recall | %.2f | expected facts covered by the returned chunks |%n", current.factRecall()));
        r.append(f("| MRR | %.2f | rank of first relevant chunk (1st = 1.0, 2nd = 0.5) |%n", current.mrr()));
        r.append(f("| Rejection rate | %.2f | unanswerable questions that returned nothing |%n", current.rejectionRate()));
        r.append(f("| Noise | %.2f | irrelevant chunks returned per answerable question |%n%n", current.avgNoise()));

        r.append("## Threshold sweep\n\n");
        r.append("| min-score | hit rate | fact recall | MRR | rejection | noise |\n|---|---|---|---|---|---|\n");
        for (Metrics m : sweep) {
            String marker = Math.abs(m.threshold() - minScore) < 1e-9 ? " (current)" : "";
            r.append(f("| %.2f%s | %.2f | %.2f | %.2f | %.2f | %.2f |%n", m.threshold(), marker,
                    m.hitRate(), m.factRecall(), m.mrr(), m.rejectionRate(), m.avgNoise()));
        }

        // Score gap: a clean threshold exists if every correct chunk scores above
        // every chunk an unanswerable question pulls in.
        double lowestCorrect = scored.stream().filter(s -> s.evalCase().answerable())
                .mapToDouble(s -> bestRelevantScore(s)).min().orElse(Double.NaN);
        double highestWrong = scored.stream().filter(s -> !s.evalCase().answerable())
                .mapToDouble(s -> s.ranking().isEmpty() ? 0 : s.ranking().get(0).getScore())
                .max().orElse(Double.NaN);
        r.append("\n## Score gap\n\n");
        r.append(f("- Lowest score of the best correct chunk (answerable questions): **%.3f**%n", lowestCorrect));
        r.append(f("- Highest top score on an unanswerable question: **%.3f**%n", highestWrong));
        r.append(lowestCorrect > highestWrong
                ? f("- A clean threshold exists between %.3f and %.3f.%n", highestWrong, lowestCorrect)
                : "- No clean threshold: some unanswerable question scores higher than some correct chunk.\n");

        r.append(f("%n## Per question (min-score %.2f)%n%n", minScore));
        r.append("| Question | Result | Top score | Correct rank | Returned |\n|---|---|---|---|---|\n");
        for (Scored s : scored) {
            r.append(questionRow(s));
        }
        return r.toString();
    }

    /** Score of the best-ranked relevant chunk in the full ranking (ignores K and threshold). */
    private static double bestRelevantScore(Scored s) {
        return s.ranking().stream().filter(x -> relevant(x.getChunk(), s.evalCase()))
                .mapToDouble(SimilarityResult::getScore).max().orElse(0);
    }

    private String questionRow(Scored s) {
        EvalCase c = s.evalCase();
        List<SimilarityResult> got = retrieved(s.ranking(), minScore);
        double top = s.ranking().isEmpty() ? 0 : s.ranking().get(0).getScore();

        // Rank of the first relevant chunk in the FULL ranking: shows how far a miss was.
        int correctRank = 0;
        for (int i = 0; i < s.ranking().size(); i++) {
            if (relevant(s.ranking().get(i).getChunk(), c)) {
                correctRank = i + 1;
                break;
            }
        }

        String result;
        if (c.answerable()) {
            result = got.stream().anyMatch(x -> relevant(x.getChunk(), c)) ? "HIT" : "**MISS**";
        } else {
            result = got.isEmpty() ? "REJECTED" : "**FALSE MATCH**";
        }

        StringBuilder returned = new StringBuilder();
        for (SimilarityResult x : got) {
            if (!returned.isEmpty()) {
                returned.append(", ");
            }
            DocumentChunk ch = x.getChunk();
            returned.append(f("%s %d-%d (%.2f)%s", ch.file(), ch.startLine(), ch.endLine(), x.getScore(),
                    c.answerable() && !relevant(ch, c) ? " x" : ""));
        }

        return f("| %s | %s | %.3f | %s | %s |%n", c.question(), result, top,
                c.answerable() ? String.valueOf(correctRank) : "-",
                returned.isEmpty() ? "nothing" : returned.toString());
    }

    // ---- Helpers ----

    private static EvalSet loadEvalSet() throws Exception {
        try (InputStream in = RetrievalEvalTest.class.getResourceAsStream("/eval/retrieval-questions.json")) {
            assertThat(in).as("eval/retrieval-questions.json on the test classpath").isNotNull();
            return new ObjectMapper().readValue(in, EvalSet.class);
        }
    }

    /** String.format with a fixed locale, so decimals always use a dot. */
    private static String f(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }
}
