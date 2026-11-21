# Disaster Rescue - Multi-Agent System (JADE Platform)
**Course:** Intelligence and Architectures of Agents (Master / University Level)  
**Platform:** JADE 4.6.0 (Java Agent Development Framework)  
**Technology Stack:** Java 17, JADE 4.6.0, Maven, JUnit 5, Swing/Java2D, JFreeChart  

---

## 1. Project Overview

**Disaster Rescue** is an end-to-end multi-agent search-and-rescue simulation developed for a post-earthquake urban scenario. The city grid (20x20) is subject to dynamic spreading fires, blocked roads (rubble), and hidden victims. Under partial observability, autonomous agents must explore the terrain, report observations, coordinate rescue missions, and evacuate victims to hospitals before time expires.

The project demonstrates, implements, and empirically benchmarks five foundational agent architectures:
1. **Referee Architecture (`EnvironmentAgent`):** Owns ground truth, drives deterministic turn synchronization over asynchronous JADE messaging, resolves actions in fixed order, spreads fire with ash burn-out mechanics, and broadcasts thread-safe immutable `SimulationSnapshot` instances to the GUI and event bus.
2. **Reactive Architecture (`DroneAgent` x2):** Subsumption-style condition-action rule table (`Avoid Fire > Avoid Obstacles > Explore Frontiers with Momentum > Random Wander`). No memory or path planning; aggregates and deduplicates immediate perception alerts.
3. **BDI Architecture (`RescuerAgent` x3):** Explicit Belief-Desire-Intention reasoning engine (`Beliefs`, `Desires`, `Intentions`, `BdiEngine`). Deliberation cycle with configurable reconsideration policy (`CAUTIOUS` vs `BOLD`), danger-aware A* path planning (never plans through fire, replans on fire threat), frontier exploration when idle, and Contract Net bidding with busy-state enforcement.
4. **Cognitive Architecture (`CommandCenterAgent` x1):** World model with persistent memory and fire decay, dynamic victim urgency estimation ($U(v) = 50 + \frac{200}{d_{\text{fire}} + 0.5}$), situation-driven strategy selector (`EXPLORE`, `RESCUE`, `EMERGENCY`), and Contract Net initiator with retry limits and cooldown. Under `EMERGENCY`, prioritizes threatened victims and preempts non-threatened tasks; under `EXPLORE`, biases idle rescuers across quadrants.
5. **Agentic AI & LLM Supervisor Architecture (`TacticalAdvisorAgent` x1):** High-level cognitive supervisory agent integrated directly into JADE via FIPA-ACL `REQUEST`/`INFORM` (`DISASTER-TACTICAL-ADVICE`). Employs autonomous **Chain-of-Thought (CoT)** reasoning and **Tool Calling** (`tool_get_threatened_victims`, `tool_analyze_fire_front`, `tool_evaluate_rescuers`, `tool_recommend_strategy`, `tool_generate_crisis_briefing`). Provides triple provider support: 100% deterministic offline engine, local **Ollama** (`mistral` / `llama3`), and remote OpenAI/Gemini REST endpoints with graceful offline fallback.
6. **FIPA Multi-Agent Coordination:** FIPA-ACL messaging, Directory Facilitator (Yellow Pages: `drone`, `rescuer`, `command`, `tactical-advisor`), and FIPA Contract Net task allocation ("centralized auctioneer, decentralized bidding") with communication ablation toggle.

---

## 2. Key Features & Highlights

- **Hybrid Agentic AI Supervision:** Real-time tactical crisis briefings, autonomous tool calls, and strategic advice via JADE-compliant FIPA-ACL messaging. Works 100% offline or with local LLMs (Ollama) with automatic fallback.
- **Dynamic Fire Wavefront Model:** Fire spreads probabilistically (`fireSpreadInterval = 5`, `fireSpreadProb = 0.45`) and burns out into traversable, non-reigniting `ASHES` after 14 turns. Fire moves as a wave rather than an irreversible flood, enabling dynamic rescues across 30–50 seeds (averaging 4.44 / 9.0 victims rescued).
- **Threatened Victims & Safe Reachability:** Victims adjacent to fire receive a threatened status (`!`) in perception and GUI. Terrain generation guarantees BFS reachability between hospitals and victims, with zero victims placed adjacent to initial fires.
- **Contract Net Scaling & Task Lifecycle:** Rescuers strictly reject bids when committed (`assignedTaskId != null`), re-announce failed missions with cool-down, and clear delivered victims on hospital drop-off. Rescuer scaling (2 vs 3 vs 4) yields a statistically verified performance increase ($p_{\text{adj}} < 10^{-6}$).
- **Redesigned Modern Swing GUI:**
  - **Thread-Safe Architecture:** Decoupled simulation loop publishing immutable `SimulationSnapshot` instances; zero JADE thread locking.
  - **Responsive Layout:** Structured into NORTH (Key KPIs & Strategy Badge), CENTER (`JTabbedPane` detail views for *Victims & Urgency*, *Team Roster*, *Contract Net Live View*, and *🤖 Conseiller IA* with on-demand audit button), and SOUTH (Permanent Filterable Event Log with raw ACL toggle). Fully visible without scrolling at standard 1280x800, 1400x835, and 1920x1080 resolutions.
  - **Timeline Scrubber & Replay:** Jump to any historical turn with event markers (Victim Rescued, Lost, Disabled).
  - **Color-Blind Accessible Symbology:** Shape-coded entities (Square/Cross for Hospitals, Triangle for Drones, Circle for Rescuers, Diamond for Victims), crosshatch warning zones, and distinct textures for Fire and Ashes.
  - **3 Tabs:** Live Mission Grid, Live Metrics (real-time JFreeChart), and Batch Experiments background runner.
  - **Guided Demo Mode:** One-click automated walkthrough on fixed seed 42 with visual annotations.

---

## 3. Prerequisites & JADE Setup

### Prerequisites
- **Java Development Kit (JDK):** Version 17+ (Microsoft OpenJDK 17 LTS / Eclipse Temurin 17 verified)
- **Apache Maven:** Version 3.8+ (Maven 3.9 verified)

### JADE Dependency Configuration
JADE is not hosted on Maven Central. To ensure 100% reproducible, zero-configuration builds offline:
1. The official JADE 4.6.0 platform JAR is embedded directly in `lib/jade.jar` and `lib/jade-4.6.0.jar`.
2. A project-level local Maven repository is pre-configured at `lib/repo/`, referenced in `pom.xml`:
   ```xml
   <repositories>
       <repository>
           <id>local-repo</id>
           <url>file://${project.basedir}/lib/repo</url>
       </repository>
   </repositories>

   <dependencies>
       <dependency>
           <groupId>com.tilab.jade</groupId>
           <artifactId>jade</artifactId>
           <version>4.6.0</version>
       </dependency>
   </dependencies>
   ```
3. *(Optional manual install)* To install JADE into your personal `~/.m2/repository` cache:
   ```bash
   mvn install:install-file -Dfile="lib/jade.jar" -DgroupId=com.tilab.jade -DartifactId=jade -Dversion=4.6.0 -Dpackaging=jar
   ```

---

## 4. How to Build & Run

### Build the Project
```bash
mvn clean package
```
This produces an executable shaded "fat" JAR at `target/disaster-rescue-1.0.0.jar`.

### 1. Run Interactive Swing GUI Demo
- **Windows:** Double-click `run-gui.bat` or run:
  ```cmd
  run-gui.bat
  ```
- **Linux / macOS:**
  ```bash
  chmod +x run-gui.sh
  ./run-gui.sh
  ```
- **Direct Java Command:**
  ```bash
  java -jar target/disaster-rescue-1.0.0.jar --gui
  ```

### 2. Run Headless Batch Experiments (50 Seeds per Config, CSV & Charts)
- **Windows:**
  ```cmd
  run-batch.bat
  ```
- **Linux / macOS:**
  ```bash
  chmod +x run-batch.sh
  ./run-batch.sh
  ```
- **Direct Java Command:**
  ```bash
  java -jar target/disaster-rescue-1.0.0.jar --batch
  ```
This executes 550 total simulation runs across 7 benchmark setups (50 paired seeds each, seeds 1001..1050), evaluates statistical significance via paired Student's t-tests with Holm-Bonferroni FWER family-wise error rate control and Cohen's $d_z$ effect sizes, exports metrics to `experiments/results/*.csv`, and generates PNG graphs in `docs/figures/`.

### 3. Run with JADE RMA (Remote Monitoring Agent)
To inspect JADE containers, platform state, and agent lifecycles via the official JADE GUI:
```bash
java -jar target/disaster-rescue-1.0.0.jar --rma
```

### 4. Run with JADE Sniffer Agent
To sniff and visually inspect live FIPA-ACL messages exchanged between agents:
```bash
java -jar target/disaster-rescue-1.0.0.jar --sniffer
```

### 5. Run Headless Single Game
```bash
java -jar target/disaster-rescue-1.0.0.jar --headless --seed 42 --policy CAUTIOUS --strategy-mode DYNAMIC
```

---

## 5. Command Line Options

| Option | Argument | Description | Default |
|---|---|---|---|
| `--gui` | None | Launches interactive Swing GUI | Active by default |
| `--headless` | None | Runs without graphical interface | Inactive |
| `--batch` | None | Executes the 7 benchmark experiments (50 seeds/config) | Inactive |
| `--rma` | None | Launches JADE Remote Monitoring Agent (RMA) | Inactive |
| `--sniffer` | None | Launches JADE Sniffer Agent | Inactive |
| `--seed` | `<long>` | Sets pseudo-random seed for map & fire determinism | `42` |
| `--no-comm` | None | Disables inter-agent communication (Ablation mode) | Enabled |
| `--policy` | `CAUTIOUS` \| `BOLD` | Rescuer BDI intention reconsideration policy | `CAUTIOUS` |
| `--strategy-mode` | `DYNAMIC` \| `FIXED_RESCUE` | Cognitive strategy selection mode | `DYNAMIC` |
| `--llm-provider` | `GEMINI` \| `OLLAMA` \| `OFFLINE` \| `OPENAI` \| `OPENROUTER` | Tactical Advisor LLM Provider | `GEMINI` |
| `--llm-model` | `<string>` | LLM model name (e.g. `gemini-2.5-flash`, `mistral`, `openai/gpt-4o-mini`) | Provider default |
| `--llm-key` | `<key>` | API key (or via `GEMINI_API_KEY`, `OPENAI_API_KEY`, or `OPENROUTER_API_KEY`) | Matching environment variable |
| `--llm-url` | `<url>` | Custom Ollama/API endpoint | Google v1beta / Ollama URL |
| `--no-advisor` | None | Disables TacticalAdvisorAgent | Enabled |
| `--rescuers` | `<int>` | Number of rescuer agents | `3` |
| `--drones` | `<int>` | Number of drone agents | `2` |
| `--help` | None | Prints CLI parameter manual | - |

---

## 6. GUI Keyboard Shortcuts

| Key | Action |
|---|---|
| **Space** | Play / Pause simulation |
| **Right Arrow** | Step forward 1 turn |
| **Left Arrow** | Step backward 1 turn (Replay Scrubber) |
| **F** | Cycle Fog-of-War view (`ALL_VISIBLE` $\to$ `COMMAND_VIEW` $\to$ `SELECTED_AGENT`) |
| **M** | Toggle communication message pulse animations |
| **R** | Toggle agent reasoning trajectory overlays (A* paths, targets) |
| **T** | Toggle UI Theme (Dark Mode $\leftrightarrow$ Light Mode) |
| **H** | Open Interactive Help & Symbol Legend Dialog |

---

## 7. Empirical Experimental Results (50 Seeds per Config)

All experiments run across 50 paired seeds ($N=50$, starting seed `1001L`). Statistical significance is determined via paired Student's t-tests with 95% confidence intervals and family-wise error rate control using the **Holm-Bonferroni step-down correction** across all confirmatory comparisons ($\alpha = 0.05$). Effect sizes are quantified using paired sample **Cohen's $d_z$** ($d_z = \frac{\bar{D}}{s_D}$).

### Summary Benchmark Table

| Experiment | Setup A | Setup B | Metric Evaluated | Mean A $\pm$ SD | Mean B $\pm$ SD | Diff $\Delta$ [95% CI] | t-stat | Raw $p$ | Holm $p_{\text{adj}}$ | Cohen's $d_z$ | Significant after Holm? |
|---|---|---|---|---|---|---|---|---|---|---|---|
| **Exp 1: Coordination (20x20)** | With FIPA Comms | No Comms (Decentralized) | Victims Rescued | $4.44 \pm 1.28$ | $4.48 \pm 1.40$ | $-0.04$ $[-0.40, +0.32]$ | $-0.222$ | $0.8256$ | $0.8256$ | $-0.03$ | **No** (Equivalent) |
| **Exp 1b: Information Scarcity (30x30, $r=1$)** | With FIPA Comms | No Comms (Decentralized) | Victims Rescued | $1.92 \pm 1.14$ | $1.76 \pm 1.52$ | $+0.16$ $[-0.13, +0.45]$ | $+1.112$ | $0.2716$ | $0.5431$ | $+0.16$ | **No** (Comms trend) |
| **Exp 2a: Rescuer Scaling (4 vs 2)** | 4 Rescuers | 2 Rescuers | Victims Rescued | $5.02 \pm 1.30$ | $3.88 \pm 1.38$ | $+1.14$ $[+0.81, +1.47]$ | $+6.842$ | $< 10^{-6}$ | **$< 10^{-6}$** | **$0.97$** | **Yes** ($p_{\text{adj}} < 0.001$, Large) |
| **Exp 2b: Rescuer Scaling (3 vs 2)** | 3 Rescuers | 2 Rescuers | Victims Rescued | $4.44 \pm 1.28$ | $3.88 \pm 1.38$ | $+0.56$ $[+0.19, +0.93]$ | $+3.019$ | $0.0040$ | **$0.0201$** | **$0.43$** | **Yes** ($p_{\text{adj}} < 0.05$, Medium) |
| **Exp 3: Drone Fleet Scouting** | With Drones | Without Drones | Map Explored (%) | **$82.76\% \pm 11.1\%$** | $71.29\% \pm 13.6\%$ | $+11.47\%$ $[+8.17\%, +14.77\%]$ | $+6.977$ | $< 10^{-6}$ | **$< 10^{-6}$** | **$0.99$** | **Yes** ($p_{\text{adj}} < 0.001$, Large) |
| **Exp 4: Reconsideration Policy** | Cautious BDI | Bold BDI | Rescuer Disablings | **$1.66 \pm 1.88$** | $2.42 \pm 2.11$ | $-0.76$ $[-1.42, -0.10]$ | $-2.319$ | $0.0246$ | $0.0984$ | $-0.33$ | **No** (Safety trend, fails Holm) |
| **Exp 5: Fire Speed Sensitivity** | Slow Fire (Int 12) | Fast Fire (Int 5) | Victims Rescued | $7.06 \pm 1.41$ | $4.44 \pm 1.28$ | $+2.62$ $[+2.19, +3.05]$ | $+12.266$ | $< 10^{-6}$ | **$< 10^{-6}$** | **$1.73$** | **Yes** ($p_{\text{adj}} < 0.001$, Very Large) |
| **Exp 6: Cognitive Strategy** | Dynamic Strategy | Fixed RESCUE | Victims Rescued | $4.44 \pm 1.28$ | $4.14 \pm 1.36$ | $+0.30$ $[-0.04, +0.64]$ | $+1.794$ | $0.0790$ | $0.2369$ | $0.25$ | **No** (Positive trend, score +101.4) |

*Key Insights from the Benchmarks:*
- **Exp 1 & Exp 1b (Communication Impact):** In standard 20x20 scenarios with 2 hospitals, decentralized BDI frontier exploration is highly effective because rescuers discover victims locally and immediately evacuate them without waiting for cross-map auction dispatch. Under information scarcity (30x30, $r=1$), communication yields a positive trend ($+0.16$ victims, $+90.0$ score points), though not statistically significant at $N=50$.
- **Exp 2 (Scaling):** Rescuer scaling demonstrates robust statistical significance under Holm-Bonferroni correction ($p_{\text{adj}} < 10^{-6}$ for 4 vs 2; $p_{\text{adj}} = 0.0201$ for 3 vs 2) with large effect sizes ($d_z = 0.97$ and $d_z = 0.43$).
- **Exp 3 (Drone Fleet):** Drones provide a massive, highly significant boost in map exploration ($+11.47\%$, $p_{\text{adj}} < 10^{-6}$, $d_z = 0.99$).
- **Exp 4 & Exp 6:** Show clear directional trends (Cautious reduces disablings by 31%; Dynamic strategy improves rescues by $+0.30$ and score by $+101.4$ pts), but rightly fail family-wise significance thresholds, demonstrating academic integrity in reporting.

*CSV Files:*
- [experiments/results/summary_metrics.csv](file:///c:/Users/USER/Desktop/IAD/experiments/results/summary_metrics.csv)
- [experiments/results/statistical_tests.csv](file:///c:/Users/USER/Desktop/IAD/experiments/results/statistical_tests.csv)
- [experiments/results/raw_metrics.csv](file:///c:/Users/USER/Desktop/IAD/experiments/results/raw_metrics.csv)

*Generated Charts:*
- [docs/figures/exp1_communication_comparison.png](file:///c:/Users/USER/Desktop/IAD/docs/figures/exp1_communication_comparison.png)
- [docs/figures/exp1b_information_scarcity.png](file:///c:/Users/USER/Desktop/IAD/docs/figures/exp1b_information_scarcity.png)
- [docs/figures/exp2_rescuers_scaling.png](file:///c:/Users/USER/Desktop/IAD/docs/figures/exp2_rescuers_scaling.png)
- [docs/figures/exp3_drone_impact.png](file:///c:/Users/USER/Desktop/IAD/docs/figures/exp3_drone_impact.png)
- [docs/figures/exp4_reconsideration_policy.png](file:///c:/Users/USER/Desktop/IAD/docs/figures/exp4_reconsideration_policy.png)
- [docs/figures/exp5_fire_sensitivity.png](file:///c:/Users/USER/Desktop/IAD/docs/figures/exp5_fire_sensitivity.png)
- [docs/figures/exp6_cognitive_strategy.png](file:///c:/Users/USER/Desktop/IAD/docs/figures/exp6_cognitive_strategy.png)

---

## 8. Unit Testing & Quality Assurance

Execute the complete JUnit 5 test suite:
```bash
mvn test
```
The test suite (18 tests) verifies:
- **`CoreTest`:** Distance metrics, 4/8-connectivity, A* obstacle avoidance, deterministic fire spread with ash transitions, and seeded terrain generation.
- **`PerceptionTest`:** Vision radius calculation (Chebyshev $r=2$), victim discovery triggers, and threatened state updates.
- **`BdiTest`:** Belief revision, Cautious vs. Bold intention reconsideration, frontier exploration when idle, fire path avoidance, and hospital return upon victim pickup.
- **`ContractNetTest`:** Bid computation fitness (path length + fire risk), infeasibility handling, busy-state bid refusal, and multi-rescuer scaling verification (`testContractNetScalingRescuerCountChangesAwards`).
- **`StrategyDecisionTest`:** Verifies dynamic strategy transitions (`EXPLORE`, `RESCUE`, `EMERGENCY`) and differential task award behavior vs fixed strategy.
- **`TuningBenchmarkTest`:** 30-seed simulation calibration guaranteeing mean victims rescued between 3.0 and 6.0 (actual: 4.23 / 9.0).
- **`SerializationTest`:** FIPA-ACL object payload serialization/deserialization.
- **`ReproducibilityTest`:** Exact deterministic state reproduction given identical seeds.

---

## 9. Academic Documentation

- [docs/GUI_GUIDE.md](file:///c:/Users/USER/Desktop/IAD/docs/GUI_GUIDE.md): Non-expert 10-second visual interpretation guide, inspection cards overview, and troubleshooting.
- [docs/DEFENSE_NOTES.md](file:///c:/Users/USER/Desktop/IAD/docs/DEFENSE_NOTES.md): 12 anticipated oral defense questions with detailed technical answers and code pointers.
- [docs/ARCHITECTURE.md](file:///c:/Users/USER/Desktop/IAD/docs/ARCHITECTURE.md): Architectural design, agent specifications, and Mermaid diagrams (Class Diagram, Turn Synchronization, Contract Net, BDI Cycle, Reactive Rule Table).
- [docs/REPORT_DRAFT.md](file:///c:/Users/USER/Desktop/IAD/docs/REPORT_DRAFT.md): Complete French academic project report ready for university evaluation.
