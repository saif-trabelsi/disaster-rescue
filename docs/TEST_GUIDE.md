# Guide de Test & Démonstration — Disaster Rescue (TP3)

## 1. Prérequis rapides (déjà installés)
- **Java 17** : `C:\Users\Amir\Desktop\Langages\Java17`
- **Maven 3.9.9** : `C:\Users\Amir\Desktop\backend pack\maven`
- **Ollama** : `C:\Users\Amir\Desktop\ML AI & DL\Ollama\app` (`OLLAMA_MODELS` → `...\Ollama\models`, modèles `nomic-embed-text` et `llama3.2:1b`)

*(Si `ollama` n'est pas encore démarré dans la session, lancez `ollama serve` dans un terminal séparé.)*

---

## 2. Tests automatisés (JUnit 5 — 24 tests)
```powershell
cd disaster-rescue
mvn test
```
**Attendu :** `Tests run: 24, Failures: 0, Errors: 0` (inclut `TacticalAdvisorTest` qui vérifie le RAG vectoriel `OLLAMA_EMBED` / fallback TF-IDF et `StrategyDecisionTest`).

---

## 3. Compilation du JAR exécutable
```powershell
cd disaster-rescue
mvn clean package
```
**Attendu :** `target/disaster-rescue-1.0.0.jar` généré.

---

## 4. Scénarios de démonstration (Soutenance)

### A. Démo visuelle avec IA locale + RAG (Ollama)
```powershell
cd disaster-rescue
java -jar target/disaster-rescue-1.0.0.jar --gui --llm-provider OLLAMA --llm-model llama3.2:1b
```
**À vérifier dans la fenêtre Swing :**
1. Cliquer sur **Démarrer** (ou **Mode Démo Guidée**) : les drones explorent, les sauveteurs évacuent vers les 2 hôpitaux et évitent le feu (cendres après 14 tours).
2. Ouvrir l'onglet **🤖 Conseiller IA** → cliquer **⚡ Consulter le Conseiller IA** : vérifiez l'appel à `tool_retrieve_protocol(OLLAMA_EMBED ...)` et le briefing généré par `llama3.2:1b`.

### B. Démo 100 % hors-ligne (sans Ollama ni Internet)
```powershell
java -jar target/disaster-rescue-1.0.0.jar --gui --llm-provider OFFLINE
```

### C. Inspection JADE (RMA & Sniffer FIPA-ACL)
```powershell
java -jar target/disaster-rescue-1.0.0.jar --rma --sniffer
```
**À vérifier :** visibilité des 5 agents (`Environment`, `CommandCenter`, `Rescuer-1..3`, `Drone-1..2`, `TacticalAdvisor`) et des échanges `INFORM`, `CFP`, `PROPOSE`, `ACCEPT_PROPOSAL`, `REQUEST`.

### D. Campagne statistique complète (Exp 1 à Exp 7)
```powershell
java -jar target/disaster-rescue-1.0.0.jar --batch
```
**Attendu :** mise à jour de `experiments/results/*.csv` et des 8 graphiques PNG dans `docs/figures/`.
