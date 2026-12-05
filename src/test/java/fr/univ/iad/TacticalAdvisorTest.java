package fr.univ.iad;

import fr.univ.iad.agentic.LlmAgenticEngine;
import fr.univ.iad.agentic.TacticalAdvicePayload;
import fr.univ.iad.agentic.TacticalAdviceRequest;
import fr.univ.iad.agentic.VectorRagStore;
import fr.univ.iad.core.Position;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class TacticalAdvisorTest {

    @Test
    public void testOfflineAgenticReasoningProducesValidPayload() {
        LlmAgenticEngine engine = LlmAgenticEngine.createOffline();

        List<TacticalAdviceRequest.VictimSummary> victims = new ArrayList<>();
        // Victim #1 is threatened by fire at (5,5)
        victims.add(new TacticalAdviceRequest.VictimSummary(1, new Position(5, 6), "UNASSIGNED", 180.0, true, null));
        // Victim #2 is safe
        victims.add(new TacticalAdviceRequest.VictimSummary(2, new Position(18, 18), "UNASSIGNED", 55.0, false, null));

        List<Position> fires = List.of(new Position(5, 5), new Position(4, 5));
        Map<String, String> rescuers = new HashMap<>();
        rescuers.put("Rescuer-1", "IDLE");
        rescuers.put("Rescuer-2", "BUSY");
        rescuers.put("Rescuer-3", "IDLE");

        TacticalAdviceRequest request = new TacticalAdviceRequest(
                15, 20, 20, 1, 0, 8, "RESCUE",
                victims, fires, rescuers
        );

        TacticalAdvicePayload payload = engine.analyze(request);

        assertNotNull(payload, "Payload should not be null");
        assertEquals("EMERGENCY", payload.getRecommendedStrategy(), "Should recommend EMERGENCY due to threatened victim");
        assertTrue(payload.getChainOfThought().contains("CHAIN-OF-THOUGHT"), "Should contain Chain-of-Thought reasoning");
        assertTrue(payload.getToolsInvoked().stream().anyMatch(t -> t.contains("tool_get_threatened_victims")), "Should invoke tool_get_threatened_victims");
        assertTrue(payload.getToolsInvoked().stream().anyMatch(t -> t.contains("tool_retrieve_protocol")), "Should invoke RAG tool_retrieve_protocol");
        assertTrue(payload.getToolsInvoked().stream().anyMatch(t -> t.contains("tool_recommend_strategy")), "Should invoke tool_recommend_strategy");
        assertEquals(1, payload.getPriorityVictimId(), "Should prioritize threatened victim #1");
        assertNotNull(payload.getNaturalLanguageBriefing(), "Briefing should not be null");
        assertTrue(payload.getNaturalLanguageBriefing().contains("ALERTE URGENCE CRITIQUE"), "Briefing should report critical alert");
    }

    @Test
    public void testStrategyExplorationWhenNoVictimsPending() {
        LlmAgenticEngine engine = LlmAgenticEngine.createOffline();

        TacticalAdviceRequest request = new TacticalAdviceRequest(
                5, 20, 20, 0, 0, 9, "EXPLORE",
                List.of(), List.of(new Position(10, 10)), Map.of("Rescuer-1", "IDLE")
        );

        TacticalAdvicePayload payload = engine.analyze(request);

        assertNotNull(payload);
        assertEquals("EXPLORE", payload.getRecommendedStrategy(), "Should recommend EXPLORE when no unassigned victims exist");
        assertTrue(payload.getNaturalLanguageBriefing().contains("RECONNAISSANCE ACTIVE"));
    }

    @Test
    public void testGracefulFallbackWhenRemoteFails() {
        // Configure unreachable Ollama endpoint
        LlmAgenticEngine engine = new LlmAgenticEngine(
                LlmAgenticEngine.Provider.OLLAMA,
                "mistral",
                "http://localhost:65534/invalid",
                null
        );

        TacticalAdviceRequest request = new TacticalAdviceRequest(
                10, 20, 20, 0, 0, 9, "EXPLORE",
                List.of(), List.of(), Map.of()
        );

        // Must not throw an exception, but gracefully fall back to offline reasoning
        TacticalAdvicePayload payload = assertDoesNotThrow(() -> engine.analyze(request));

        assertNotNull(payload);
        assertTrue(payload.getChainOfThought().contains("Fallback"), "Should indicate fallback in Chain-of-Thought");
        assertEquals("EXPLORE", payload.getRecommendedStrategy());
    }

    @Test
    public void testOpenRouterConfigurationAndFallback() {
        LlmAgenticEngine engine = new LlmAgenticEngine(
                LlmAgenticEngine.Provider.OPENROUTER,
                null,
                "http://localhost:65534/api/v1/chat/completions",
                "test-key"
        );

        TacticalAdviceRequest request = new TacticalAdviceRequest(
                7, 20, 20, 0, 0, 9, "EXPLORE",
                List.of(), List.of(), Map.of()
        );

        TacticalAdvicePayload payload = assertDoesNotThrow(() -> engine.analyze(request));

        assertEquals(LlmAgenticEngine.Provider.OPENROUTER, engine.getProvider());
        assertEquals(LlmAgenticEngine.DEFAULT_OPENROUTER_MODEL, engine.getModelName());
        assertNotNull(payload);
        assertTrue(payload.getChainOfThought().contains("OpenRouter"),
                "Should identify the OpenRouter fallback");
    }

    @Test
    public void testGeminiPrimaryWithCascadingFallback() {
        // Create engine configured with Gemini as primary and the user's key
        LlmAgenticEngine engine = LlmAgenticEngine.createDefault();
        assertEquals(LlmAgenticEngine.Provider.GEMINI, engine.getProvider());

        TacticalAdviceRequest request = new TacticalAdviceRequest(
                12, 20, 20, 2, 1, 6, "RESCUE",
                List.of(new TacticalAdviceRequest.VictimSummary(3, new Position(8, 8), "UNASSIGNED", 95.0, false, null)),
                List.of(new Position(14, 14)),
                Map.of("Rescuer-1", "IDLE", "Rescuer-2", "IDLE")
        );

        TacticalAdvicePayload payload = assertDoesNotThrow(() -> engine.analyze(request));

        assertNotNull(payload, "Payload must never be null under cascading fallback");
        assertNotNull(payload.getRecommendedStrategy(), "Strategy should be set");
        assertNotNull(payload.getNaturalLanguageBriefing(), "Briefing should be set");
        assertTrue(payload.getToolsInvoked().size() >= 3, "Tools must be invoked");
        System.out.println("Gemini/Fallback Execution Result: " + payload.getProvider() + " -> " + payload.getNaturalLanguageBriefing());
    }

    @Test
    public void testVectorRagStoreRetrievesRelevantProtocol() {
        VectorRagStore rag = new VectorRagStore();
        assertEquals(6, rag.getChunkCount(), "Crisis playbook should contain 6 operational doctrine chunks");

        List<VectorRagStore.RetrievalHit> hits = rag.retrieve("thermal threat emergency preemption threatened victim near fire", 2);
        assertEquals(2, hits.size(), "Should return top 2 RAG hits");
        assertTrue(hits.get(0).title.contains("DOC-1"), "Top hit for thermal threat should be DOC-1, got: " + hits.get(0).title);
        assertTrue(hits.get(0).score > 0.0, "Cosine similarity score should be positive");
        System.out.println("VectorRAG backend=" + hits.get(0).backend + ", topHit=" + hits.get(0).title + ", cos=" + hits.get(0).score);
    }
}
