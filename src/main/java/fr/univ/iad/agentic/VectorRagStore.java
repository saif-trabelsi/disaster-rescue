package fr.univ.iad.agentic;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * Lightweight Vector RAG Store for Crisis Playbook retrieval.
 * Primary: Dense vector embeddings via local Ollama (/api/embeddings, model: nomic-embed-text) + Cosine Similarity.
 * Fallback: Sparse TF-IDF vector cosine similarity in pure Java when Ollama is unavailable.
 */
public class VectorRagStore {

    public static class RetrievalHit {
        public final String title;
        public final String content;
        public final double score;
        public final String backend; // OLLAMA_EMBED or TFIDF_FALLBACK

        public RetrievalHit(String title, String content, double score, String backend) {
            this.title = title;
            this.content = content;
            this.score = score;
            this.backend = backend;
        }
    }

    private static class DocumentChunk {
        final String title;
        final String content;
        double[] denseEmbedding;
        Map<String, Double> tfidfVector;

        DocumentChunk(String title, String content) {
            this.title = title;
            this.content = content;
        }
    }

    private static final String DEFAULT_PLAYBOOK_RESOURCE = "/knowledge/crisis_playbook.md";
    private static final String DEFAULT_EMBED_URL = "http://localhost:11434/api/embeddings";
    private static final String DEFAULT_EMBED_MODEL = "nomic-embed-text";

    private final List<DocumentChunk> chunks = new ArrayList<>();
    private final Map<String, Double> idfWeights = new HashMap<>();
    private final HttpClient httpClient;
    private final String embedUrl;
    private final String embedModel;
    private boolean ollamaEmbeddingsAvailable = false;
    private boolean denseIndexBuilt = false;

    public VectorRagStore() {
        this(DEFAULT_EMBED_URL, DEFAULT_EMBED_MODEL);
    }

    public VectorRagStore(String embedUrl, String embedModel) {
        this.embedUrl = embedUrl;
        this.embedModel = embedModel;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(1))
                .build();
        loadPlaybookChunks();
        buildTfIdfIndex();
    }

    private void loadPlaybookChunks() {
        try (InputStream is = VectorRagStore.class.getResourceAsStream(DEFAULT_PLAYBOOK_RESOURCE)) {
            if (is == null) return;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                String currentTitle = null;
                StringBuilder body = new StringBuilder();
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("## ")) {
                        if (currentTitle != null && body.length() > 0) {
                            chunks.add(new DocumentChunk(currentTitle, body.toString().trim()));
                        }
                        currentTitle = line.substring(3).trim();
                        body.setLength(0);
                    } else if (currentTitle != null && !line.isBlank()) {
                        if (body.length() > 0) body.append(' ');
                        body.append(line.trim());
                    }
                }
                if (currentTitle != null && body.length() > 0) {
                    chunks.add(new DocumentChunk(currentTitle, body.toString().trim()));
                }
            }
        } catch (Exception e) {
            System.err.println("[VectorRagStore] Failed to load playbook: " + e.getMessage());
        }
    }

    /**
     * Retrieves the top-K relevant crisis playbook rules using dense Ollama embeddings
     * (when available) or TF-IDF cosine similarity fallback.
     */
    public synchronized List<RetrievalHit> retrieve(String query, int topK) {
        if (chunks.isEmpty() || query == null || query.isBlank()) {
            return Collections.emptyList();
        }

        // Try dense Ollama embeddings first
        if (!denseIndexBuilt) {
            tryBuildDenseIndex();
        }

        if (ollamaEmbeddingsAvailable) {
            double[] queryVec = fetchOllamaEmbedding(query);
            if (queryVec != null) {
                List<RetrievalHit> hits = new ArrayList<>();
                for (DocumentChunk chunk : chunks) {
                    if (chunk.denseEmbedding != null) {
                        double sim = cosineSimilarity(queryVec, chunk.denseEmbedding);
                        hits.add(new RetrievalHit(chunk.title, chunk.content, sim, "OLLAMA_EMBED (" + embedModel + ")"));
                    }
                }
                if (!hits.isEmpty()) {
                    hits.sort((a, b) -> Double.compare(b.score, a.score));
                    return hits.subList(0, Math.min(topK, hits.size()));
                }
            }
        }

        // Fallback: Sparse TF-IDF vector cosine similarity
        return retrieveTfIdf(query, topK);
    }

    private void tryBuildDenseIndex() {
        denseIndexBuilt = true;
        for (DocumentChunk chunk : chunks) {
            double[] vec = fetchOllamaEmbedding(chunk.title + "\n" + chunk.content);
            if (vec == null) {
                ollamaEmbeddingsAvailable = false;
                return;
            }
            chunk.denseEmbedding = vec;
        }
        ollamaEmbeddingsAvailable = true;
    }

    private double[] fetchOllamaEmbedding(String text) {
        try {
            String escaped = text.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "");
            String payload = "{\"model\":\"" + embedModel + "\",\"prompt\":\"" + escaped + "\"}";

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(embedUrl))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return null;
            return parseEmbeddingArray(resp.body());
        } catch (Exception e) {
            return null;
        }
    }

    private double[] parseEmbeddingArray(String json) {
        int keyIdx = json.indexOf("\"embedding\"");
        if (keyIdx == -1) return null;
        int start = json.indexOf('[', keyIdx);
        int end = json.indexOf(']', start);
        if (start == -1 || end <= start) return null;

        String[] parts = json.substring(start + 1, end).split(",");
        double[] vec = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vec[i] = Double.parseDouble(parts[i].trim());
        }
        return vec;
    }

    private void buildTfIdfIndex() {
        Map<String, Integer> docFreq = new HashMap<>();
        List<Map<String, Integer>> termFreqs = new ArrayList<>();

        for (DocumentChunk chunk : chunks) {
            Map<String, Integer> tf = countTokens(chunk.title + " " + chunk.content);
            termFreqs.add(tf);
            for (String term : tf.keySet()) {
                docFreq.put(term, docFreq.getOrDefault(term, 0) + 1);
            }
        }

        int n = Math.max(1, chunks.size());
        for (Map.Entry<String, Integer> e : docFreq.entrySet()) {
            idfWeights.put(e.getKey(), Math.log((n + 1.0) / (e.getValue() + 1.0)) + 1.0);
        }

        for (int i = 0; i < chunks.size(); i++) {
            Map<String, Double> vec = new HashMap<>();
            for (Map.Entry<String, Integer> tf : termFreqs.get(i).entrySet()) {
                double idf = idfWeights.getOrDefault(tf.getKey(), 1.0);
                vec.put(tf.getKey(), tf.getValue() * idf);
            }
            chunks.get(i).tfidfVector = vec;
        }
    }

    private List<RetrievalHit> retrieveTfIdf(String query, int topK) {
        Map<String, Integer> qTokens = countTokens(query);
        Map<String, Double> qVec = new HashMap<>();
        for (Map.Entry<String, Integer> e : qTokens.entrySet()) {
            qVec.put(e.getKey(), e.getValue() * idfWeights.getOrDefault(e.getKey(), 1.0));
        }

        List<RetrievalHit> hits = new ArrayList<>();
        for (DocumentChunk chunk : chunks) {
            double sim = cosineSimilaritySparse(qVec, chunk.tfidfVector);
            hits.add(new RetrievalHit(chunk.title, chunk.content, sim, "TFIDF_VECTOR_FALLBACK"));
        }
        hits.sort((a, b) -> Double.compare(b.score, a.score));
        return hits.subList(0, Math.min(topK, hits.size()));
    }

    private Map<String, Integer> countTokens(String text) {
        Map<String, Integer> counts = new HashMap<>();
        String[] raw = text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        for (String tok : raw) {
            if (tok.length() >= 2) {
                counts.put(tok, counts.getOrDefault(tok, 0) + 1);
            }
        }
        return counts;
    }

    private double cosineSimilarity(double[] a, double[] b) {
        int len = Math.min(a.length, b.length);
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < len; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        return (normA == 0 || normB == 0) ? 0.0 : dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private double cosineSimilaritySparse(Map<String, Double> a, Map<String, Double> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        double dot = 0, normA = 0, normB = 0;
        for (double v : a.values()) normA += v * v;
        for (double v : b.values()) normB += v * v;
        for (Map.Entry<String, Double> e : a.entrySet()) {
            Double bv = b.get(e.getKey());
            if (bv != null) dot += e.getValue() * bv;
        }
        return (normA == 0 || normB == 0) ? 0.0 : dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    public int getChunkCount() {
        return chunks.size();
    }
}

