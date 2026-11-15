# Disaster Rescue - Multi-Agent System (JADE Platform)
**Course:** Intelligence and Architectures of Agents (Master / University Level)  
**Platform:** JADE 4.6.0 (Java Agent Development Framework)  
**Technology Stack:** Java 17, JADE 4.6.0, Maven, JUnit 5, Swing/Java2D, JFreeChart  

---

## 1. Project Overview

**Disaster Rescue** is an end-to-end multi-agent search-and-rescue simulation developed for a post-earthquake urban scenario. The city grid (20x20) is subject to dynamic spreading fires, blocked roads (rubble), and hidden victims. Under partial observability, autonomous agents must explore the terrain, report observations, coordinate rescue missions, and evacuate victims to hospitals before time expires.

The project demonstrates, implements, and empirically benchmarks four foundational agent architectures:
1. **Referee Architecture (`EnvironmentAgent`):** Owns ground truth, drives deterministic turn synchronization over asynchronous JADE messaging, resolves actions in fixed order, spreads fire with ash burn-out mechanics, and broadcasts thread-safe immutable `SimulationSnapshot` instances to the GUI and event bus.
2. **Reactive Architecture (`DroneAgent` x2):** Subsumption-style condition-action rule table (`Avoid Fire > Avoid Obstacles > Explore Frontiers with Momentum > Random Wander`). No memory or path planning; aggregates and deduplicates immediate perception alerts.
3. **BDI Architecture (`RescuerAgent` x3):** Explicit Belief-Desire-Intention reasoning engine (`Beliefs`, `Desires`, `Intentions`, `BdiEngine`). Deliberation cycle with configurable reconsideration policy (`CAUTIOUS` vs `BOLD`), danger-aware A* path planning (never plans through fire, replans on fire threat), frontier exploration when idle, and Contract Net bidding with busy-state enforcement.
4. **Cognitive Architecture (`CommandCenterAgent` x1):** World model with persistent memory and fire decay, dynamic victim urgency estimation ($U(v) = 50 + \frac{200}{d_{\text{fire}} + 0.5}$), situation-driven strategy selector (`EXPLORE`, `RESCUE`, `EMERGENCY`), and Contract Net initiator with retry limits and cooldown.
5. **FIPA Multi-Agent Coordination:** FIPA-ACL messaging, Directory Facilitator (Yellow Pages: `drone`, `rescuer`, `command`), and FIPA Contract Net task allocation with communication ablation toggle.

---

## 2. Key Features & Highlights

- **Dynamic Fire Wavefront Model:** Fire spreads probabilistically (`fireSpreadInterval = 5`, `fireSpreadProb = 0.45`) and burns out into traversable, non-reigniting `ASHES` after 14 turns. Fire moves as a wave rather than an irreversible flood, enabling dynamic rescues across 30–50 seeds (averaging 4.14 / 9.0 victims rescued).
- **Threatened Victims & Safe Reachability:** Victims adjacent to fire receive a threatened status (`!`) in perception and GUI. Terrain generation guarantees BFS reachability between hospitals and victims, with zero victims placed adjacent to initial fires.
- **Contract Net Scaling & Task Lifecycle:** Rescuers strictly reject bids when committed (`assignedTaskId != null`), re-announce failed missions with cool-down, and clear delivered victims on hospital drop-off. Rescuer scaling (2 vs 3 vs 4) yields a statistically verified performance increase ($p = 0.000023$).
- **Redesigned Modern Swing GUI:**
  - **Thread-Safe Architecture:** Decoupled simulation loop publishing immutable `SimulationSnapshot` objects; zero JADE thread locking.
  - **Timeline Scrubber & Replay:** Jump to any historical turn with event markers (Victim Rescued, Lost, Disabled).
  - **Color-Blind Accessible Symbology:** Shape-coded entities (Square/Cross for Hospitals, Triangle for Drones, Circle for Rescuers, Diamond for Victims), crosshatch warning zones, and distinct textures for Fire and Ashes.
  - **6 Collapsible Inspection Cards:** Mission KPIs, Cognitive Strategy with logged reasons, Team Roster with battery and intentions, Victims Table with click-to-locate, Contract Net Live View, and Filterable Event Log with raw ACL toggle.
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
This executes 550 total simulation runs across 6 experimental setups (50 seeds each, starting at seed 1001), exports metrics to `experiments/results/*.csv`, and generates PNG graphs in `docs/figures/`.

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
java -jar target/disaster-rescue-1.0.0.jar --headless --seed 42 --policy CAUTIOUS
```

---

## 5. Command Line Options

| Option | Argument | Description | Default |
|---|---|---|---|
| `--gui` | None | Launches interactive Swing GUI | Active by default |
| `--headless` | None | Runs without graphical interface | Inactive |
| `--batch` | None | Executes the 6 benchmark experiments (50 seeds/config) | Inactive |
| `--rma` | None | Launches JADE Remote Monitoring Agent (RMA) | Inactive |
| `--sniffer` | None | Launches JADE Sniffer Agent | Inactive |
| `--seed` | `<long>` | Sets pseudo-random seed for map & fire determinism | `42` |
| `--no-comm` | None | Disables inter-agent communication (Ablation mode) | Enabled |
| `--policy` | `CAUTIOUS` \| `BOLD` | Rescuer BDI intention reconsideration policy | `CAUTIOUS` |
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

All experiments run across 50 paired seeds ($N=50$, starting seed `1001L`). Statistical significance is determined via paired Student's t-tests with 95% confidence intervals ($p < 0.05$).

### Summary Benchmark Table

| Experiment | Setup A | Setup B | Metric Evaluated | Mean A $\pm$ SD | Mean B $\pm$ SD | Difference [95% CI] | t-stat | p-value | Significant? |
|---|---|---|---|---|---|---|---|---|---|
| **Exp 1: Communication Ablation** | With FIPA Comms | No Comms (Decentralized) | Victims Rescued | $4.14 \pm 1.36$ | $4.48 \pm 1.40$ | $-0.34$ $[-0.65, -0.03]$ | $-2.22$ | $0.0307$ | **Yes** ($p < 0.05$) |
| **Exp 2: Rescuer Scaling (4 vs 2)** | 4 Rescuers | 2 Rescuers | Victims Rescued | $4.58 \pm 1.39$ | $3.76 \pm 1.22$ | $+0.82$ $[+0.47, +1.17]$ | $+4.67$ | **$0.000023$** | **Yes** ($p < 0.001$) |
| **Exp 2: Rescuer Scaling (3 vs 2)** | 3 Rescuers | 2 Rescuers | Victims Rescued | $4.14 \pm 1.36$ | $3.76 \pm 1.22$ | $+0.38$ $[+0.08, +0.68]$ | $+2.56$ | $0.0134$ | **Yes** ($p < 0.05$) |
| **Exp 3: Drone Scouting Fleet** | With Drones | Without Drones | Map Explored (%) | **$80.83\% \pm 12.3\%$** | $72.67\% \pm 16.2\%$ | $+8.16\%$ $[+3.8\%, +12.5\%]$ | $+3.71$ | **$0.00052$** | **Yes** ($p < 0.001$) |
| **Exp 4: Reconsideration Policy** | Cautious BDI | Bold BDI | Agent Disablings | **$2.02 \pm 1.94$** | $2.48 \pm 2.18$ | $-0.46$ $[-1.02, +0.10]$ | $-1.65$ | $0.104$ | Trend ($p \approx 0.10$) |
| **Exp 5: Fire Speed Sensitivity** | Slow Fire (Int 12) | Fast Fire (Int 5) | Victims Rescued | $6.90 \pm 1.37$ | $4.14 \pm 1.36$ | $+2.76$ $[+2.30, +3.22]$ | $+12.12$ | **$< 10^{-6}$** | **Yes** ($p < 0.001$) |
| **Exp 6: Cognitive Strategy** | Dynamic Urgency | Fixed RESCUE | Victims Rescued | $4.14 \pm 1.36$ | $4.14 \pm 1.36$ | $0.00$ $[0.00, 0.00]$ | $0.00$ | $1.000$ | Equivalent |

*CSV Files:*
- [experiments/results/summary_metrics.csv](file:///c:/Users/USER/Desktop/IAD/experiments/results/summary_metrics.csv)
- [experiments/results/statistical_tests.csv](file:///c:/Users/USER/Desktop/IAD/experiments/results/statistical_tests.csv)
- [experiments/results/raw_metrics.csv](file:///c:/Users/USER/Desktop/IAD/experiments/results/raw_metrics.csv)

*Generated Charts:*
- [docs/figures/exp1_communication_comparison.png](file:///c:/Users/USER/Desktop/IAD/docs/figures/exp1_communication_comparison.png)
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
The test suite (16 tests) verifies:
- **`CoreTest`:** Distance metrics, 4/8-connectivity, A* obstacle avoidance, deterministic fire spread with ash transitions, and seeded terrain generation.
- **`PerceptionTest`:** Vision radius calculation (Chebyshev $r=2$), victim discovery triggers, and threatened state updates.
- **`BdiTest`:** Belief revision, Cautious vs. Bold intention reconsideration, frontier exploration when idle, fire path avoidance, and hospital return upon victim pickup.
- **`ContractNetTest`:** Bid computation fitness (path length + fire risk), infeasibility handling, busy-state bid refusal, and multi-rescuer scaling verification (`testContractNetScalingRescuerCountChangesAwards`).
- **`TuningBenchmarkTest`:** 30-seed simulation calibration guaranteeing mean victims rescued between 3.0 and 6.0 (actual: 4.23 / 9.0).
- **`SerializationTest`:** FIPA-ACL object payload serialization/deserialization.
- **`ReproducibilityTest`:** Exact deterministic state reproduction given identical seeds.

---

## 9. Academic Documentation

- [docs/GUI_GUIDE.md](file:///c:/Users/USER/Desktop/IAD/docs/GUI_GUIDE.md): Non-expert 10-second visual interpretation guide, inspection cards overview, and troubleshooting.
- [docs/DEFENSE_NOTES.md](file:///c:/Users/USER/Desktop/IAD/docs/DEFENSE_NOTES.md): 12 anticipated oral defense questions with detailed technical answers and code pointers.
- [docs/ARCHITECTURE.md](file:///c:/Users/USER/Desktop/IAD/docs/ARCHITECTURE.md): Architectural design, agent specifications, and Mermaid diagrams (Class Diagram, Turn Synchronization, Contract Net, BDI Cycle, Reactive Rule Table).
- [docs/REPORT_DRAFT.md](file:///c:/Users/USER/Desktop/IAD/docs/REPORT_DRAFT.md): Complete French academic project report ready for university evaluation.
