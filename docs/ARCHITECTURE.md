# Architecture & Technical Design: Disaster Rescue MAS

This document details the multi-agent system architecture, agent deliberation mechanisms, communication protocols, turn synchronization design, and GUI event decoupling implemented on the **JADE (Java Agent Development Framework)** platform.

---

## 1. Multi-Agent System Overview & Agent Roles

The multi-agent system models an urban search-and-rescue operation following a seismic event. In a grid environment with partial observability, spreading fires, and road blockages, autonomous agents must collaborate under time pressure to rescue hidden survivors.

```mermaid
graph TD
    subgraph Platform["JADE Agent Container"]
        ENV["EnvironmentAgent<br/>(Referee & World Owner)"]
        CC["CommandCenterAgent<br/>(Cognitive Architecture)"]
        D1["DroneAgent-1<br/>(Reactive Architecture)"]
        D2["DroneAgent-2<br/>(Reactive Architecture)"]
        R1["RescuerAgent-1<br/>(BDI Architecture)"]
        R2["RescuerAgent-2<br/>(BDI Architecture)"]
        R3["RescuerAgent-3<br/>(BDI Architecture)"]
        DF["Directory Facilitator<br/>(FIPA Yellow Pages)"]
    end

    subgraph EventDecoupling["Event Bus & GUI (EDT)"]
        SNAP["SimulationSnapshot<br/>(Immutable DTO)"]
        REPLAY["ReplayBuffer<br/>(Turn Ring Buffer)"]
        GUI["Swing / Java2D GUI<br/>(60 FPS Interpolation)"]
    end

    ENV -->|"1. INFORM Perception"| D1
    ENV -->|"1. INFORM Perception"| D2
    ENV -->|"1. INFORM Perception"| R1
    ENV -->|"1. INFORM Perception"| R2
    ENV -->|"1. INFORM Perception"| R3
    ENV -->|"1. INFORM Perception"| CC

    D1 -->|"2. REQUEST Action"| ENV
    D2 -->|"2. REQUEST Action"| ENV
    R1 -->|"2. REQUEST Action"| ENV
    R2 -->|"2. REQUEST Action"| ENV
    R3 -->|"2. REQUEST Action"| ENV
    CC -->|"2. REQUEST Action"| ENV

    D1 -.->|"INFORM Victim/Fire (Deduplicated)"| CC
    D2 -.->|"INFORM Victim/Fire (Deduplicated)"| CC
    CC <==>|"FIPA Contract Net"| R1
    CC <==>|"FIPA Contract Net"| R2
    CC <==>|"FIPA Contract Net"| R3

    ENV ==>|"Publish Snapshot"| SNAP
    SNAP ==> REPLAY
    REPLAY ==> GUI
```

### Agent Architectural Justifications

| Agent | Architecture | Primary Role | Why this Architecture? |
|---|---|---|---|
| **`EnvironmentAgent`** | Referee / Synchronizer | World state owner, fire propagator, referee, turn driver | Needs ground-truth authority to compute individual perceptions, enforce movement rules, resolve conflicts, build immutable snapshots, and guarantee 100% determinism. |
| **`DroneAgent` (x2)** | **Reactive** (Subsumption) | Rapid frontier scouting & alert broadcasting | Drones must be fast, lightweight, and responsive. They have no physical rescue capability, carry no victims, and need no heavy deliberation; immediate condition-action reflexes with momentum maximize exploratory coverage. |
| **`RescuerAgent` (x3)** | **BDI** (Belief-Desire-Intention) | Victim transport, danger evasion, path execution | Complex multi-stage commitments require stateful planning (navigating to victim, pickup, return to hospital). The BDI model allows balancing goal commitment with flexible reconsideration when fires threaten the planned path. |
| **`CommandCenterAgent`** | **Cognitive** (Mental World Model) | Global map synthesis, urgency assessment, task allocation | Aggregates partial perceptions from all agents into a unified mental model with memory decay, estimates risk, selects macro strategies, and allocates rescue tasks via Contract Net. |

---

## 2. Synchronous Turn Protocol over Asynchronous JADE

JADE is inherently an asynchronous, message-passing platform based on preemptive multithreading. Left unsynchronized, simulation outcomes would vary based on operating system CPU scheduling, thread contention, and network timing.

To achieve **strict scientific determinism and reproducibility**, the system implements a synchronous turn protocol coordinated by the `EnvironmentAgent`:

```mermaid
sequenceDiagram
    autonumber
    participant ENV as EnvironmentAgent (Referee)
    participant DRONE as DroneAgent (Reactive)
    participant RESC as RescuerAgent (BDI)
    participant CC as CommandCenterAgent (Cognitive)
    participant GUI as Swing EDT (Snapshot Queue)

    Note over ENV: Turn T starts
    ENV->>DRONE: ACL INFORM (PerceptionData for Drone)
    ENV->>RESC: ACL INFORM (PerceptionData for Rescuer)
    ENV->>CC: ACL INFORM (PerceptionData for Command)

    par Parallel Deliberation
        DRONE->>DRONE: Evaluate Subsumption Rules (with Momentum)
        RESC->>RESC: BDI Cycle (Revise, Filter, Plan Step)
        CC->>CC: Update Cognitive Model & Strategy Transitions
    end

    DRONE->>ENV: ACL REQUEST (ActionPayload: MOVE to (x,y))
    RESC->>ENV: ACL REQUEST (ActionPayload: MOVE/PICKUP/DROP)
    CC->>ENV: ACL REQUEST (ActionPayload: IDLE)

    Note over ENV: ENV collects all replies (safety timeout window)
    Note over ENV: 1. Action Resolution in fixed alphabetical order (Drone-1, Drone-2, Rescuer-1...)
    Note over ENV: 2. Fire Spread & Ash burn-out (T % interval == 0)
    Note over ENV: 3. Check victim pickup/drop at Hospital (remove from active list)
    Note over ENV: 4. Check agent fire collision (immobilize for K turns)
    Note over ENV: 5. Build immutable SimulationSnapshot
    ENV->>GUI: Publish Snapshot to ReplayBuffer & EDT via SwingUtilities.invokeLater
```

### Reproducibility Guarantee
- The pseudo-random generators for terrain, victim placement, and fire spread use explicit seeds (`java.util.Random(seed)`).
- Agent actions are received into a turn action buffer and resolved in **fixed alphabetical order** (`Collections.sort(agentNames)`), eliminating thread-order non-determinism.
- Given identical seed and parameters, every execution yields identical turn counts, scores, and casualty metrics.

---

## 3. Reactive Architecture: Subsumption Rule Table with Momentum

The `DroneAgent` implements Rodney Brooks' Subsumption Architecture. Lower-priority behaviors are suppressed or overridden by higher-priority safety conditions. To avoid ping-pong oscillations between two cells, an anti-reversal momentum heuristic penalizes backtracking to the immediate previous position.

```mermaid
graph TD
    P["Perception Window (Radius = 2)"] --> R1{"Rule 1: Avoid Fire?<br/>(Adjacent or candidate cell burning?)"}
    R1 -- "Yes" --> A1["Suppress candidate move.<br/>Flee away from fire."]
    R1 -- "No" --> R2{"Rule 2: Avoid Obstacles?<br/>(Cell is WALL, ASHES if burning, or boundary?)"}
    R2 -- "Yes" --> A2["Suppress candidate move."]
    R2 -- "No" --> R3{"Rule 3: Unexplored Frontier?<br/>(Steer toward least visited perimeter + Momentum)"}
    R3 -- "Yes" --> A3["Select move maximizing frontier coverage<br/>with penalty on immediate backtracking."]
    R3 -- "No" --> R4["Rule 4: Random Safe Wander<br/>(Fallback among traversable cells)"]

    P -.->|"Reflex trigger"| COM["Send deduplicated INFORM<br/>Aggregated FireAlert / VictimAlert"]
```

### Rule Priority Table

| Priority | Behavior Layer | Trigger Condition | Output Action | Inactivation / Suppression |
|---|---|---|---|---|
| **1 (Highest)** | **Fire Evasion** | Candidate cell is `FIRE` or agent in fire zone | Eliminate burning cells; maximize euclidean distance to fire | Suppresses all lower movement choices |
| **2** | **Obstacle Avoidance** | Candidate cell is `WALL` or grid boundary | Inhibit move into obstacle | Prunes impassable moves from candidate set |
| **3** | **Frontier Exploration** | Candidate cells have open/unexplored perimeter | Select move maximizing frontier coverage; apply `-6.0` momentum penalty to previous cell to avoid backtracking | Active only if safe moves remain |
| **4 (Lowest)** | **Random Wander** | Multiple safe traversable cells exist | Pick random safe neighbour | Suppressed if Rule 3 selects a distinct goal |
| **Reflex** | **Perceptual Broadcast** | Discovered victim or fire in vision radius | Send aggregated, deduplicated `INFORM` ACL message to `CommandCenter` | Independent concurrent reflexive behaviour |

---

## 4. BDI Architecture: RescuerAgent Deliberation Cycle

The `RescuerAgent` architecture is a bespoke implementation of the Belief-Desire-Intention model built directly on JADE's behavior engine.

```mermaid
flowchart TD
    START([Turn Started]) --> PERC["1. Perceive Environment<br/>(PerceptionData from Environment)"]
    PERC --> REV["2. Revise Beliefs<br/>- Update Known Map (Walls, Fire, Ashes, Hospital)<br/>- Update Known Victims & Threatened status<br/>- Clear dropped/rescued victims at hospital<br/>- Update Agent State (Carrying, Disabled)"]
    REV --> REC{"3. Should Reconsider Intention?<br/>- Path blocked by Wall/Fire?<br/>- Cautious: Fire near/on path?<br/>- Carrying victim & goal != Hospital?<br/>- Better task awarded?"}
    
    REC -- "Yes" --> GEN["4. Generate Options (Desires)<br/>- AVOID_DANGER<br/>- RETURN_TO_HOSPITAL<br/>- RESCUE_ASSIGNED_VICTIM<br/>- RESCUE_AUTONOMOUS<br/>- EXPLORE_IDLE (Nearest Frontier)"]
    GEN --> FIL["5. Filter Desires (Priority Hierarchy)<br/>AVOID_DANGER > RETURN_TO_HOSPITAL > ASSIGNED > AUTONOMOUS > EXPLORE_IDLE"]
    FIL --> COM["6. Commit to Intention<br/>Calculate A* Path (Strict Fire Avoidance)"]
    
    REC -- "No" --> STEP["7. Execute Next Plan Step<br/>(Advance current A* step)"]
    COM --> STEP
    STEP --> ACT["8. Emit ActionPayload<br/>(MOVE, PICKUP, DROP, or IDLE)"]
    ACT --> END([Turn Finished])
```

### Intention Reconsideration Policies
The BDI engine supports two configurable reconsideration strategies:
1. **`BOLD` (Blind Commitment):** The agent commits firmly to its intention. It reconsiders **only** when its immediate next step is physically obstructed by an obstacle or fire, or when the goal is achieved.
2. **`CAUTIOUS` (Adaptive Reconsideration):** The agent actively checks whether any active fire has emerged along its remaining trajectory or within a Chebyshev/Manhattan distance $\le 1$ of any step in the plan. If fire approaches, it drops the intention immediately and replans a safer route.

### Idle Exploration & Busy-State Contract Net Bidding
- When a rescuer has no assigned victim and perceives none locally, it generates an `EXPLORE_IDLE` desire directed toward the nearest unexplored frontier tile rather than idling at the hospital.
- When evaluating a Contract Net CFP, if the rescuer is already committed to an assigned victim (`beliefs.getAssignedTaskId() != null`), it immediately refuses the bid, ensuring parallel distribution across the entire rescuer team.

---

## 5. Cognitive Architecture & FIPA Contract Net Protocol

The `CommandCenterAgent` acts as an operational intelligence hub. It maintains a global map synthesis with memory decay, assesses victim urgency, selects the macro-level operational strategy, and coordinates rescuer assignments via the **FIPA Contract Net Protocol**.

### Victim Urgency Heuristic
For each discovered, unrescued victim $v$, urgency $U(v)$ is computed as:
$$U(v) = 50.0 + \frac{200.0}{\text{dist}(v, \text{nearest\_fire}) + 0.5}$$
When fire approaches within 2 cells of a victim, urgency surges exponentially, triggering the `EMERGENCY` macro strategy.

### Strategy State Machine
- **`EXPLORE`:** Active when no unassigned victims are known. Command Center relies on Drones and idle Rescuers to expand map coverage. Under `DYNAMIC` mode, assigns spatial quadrant biases (`frontierBias`) to idle rescuers to scatter exploration across the grid and eliminate redundant clustering.
- **`RESCUE`:** Triggered as soon as at least one discovered victim is awaiting assignment. Command Center initiates Contract Net CFPs, ordering tasks nearest-first to minimize travel latency.
- **`EMERGENCY`:** Triggered whenever any unrescued victim has an active fire within Manhattan distance $\le 2$. Bids for threatened victims are prioritized at the head of the CFP queue, and non-carrying rescuers engaged in low-urgency tasks can be preempted to save threatened victims before incineration.

### Multi-Agent Task Allocation: Centralized Auctioneer, Decentralized Bidding
The task allocation model is strictly **centralized auctioneer, decentralized bidding** via the FIPA Contract Net protocol:
- **Centralized Auctioneer (`CommandCenterAgent`):** Owns the global list of discovered victims, calculates urgency scores, determines when to issue `CFP`s, and awards tasks to the lowest bidder.
- **Decentralized Bidding (`RescuerAgent`):** Each rescuer maintains private local state (energy, disabled status, active commitment). Rescuers compute bids locally based on true A* path length and fire risk, or issue a `REFUSE` if committed (`assignedTaskId != null`), preserving agent encapsulation.

### Contract Net Sequence Diagram with Re-announcement & Cooldown

```mermaid
sequenceDiagram
    autonumber
    participant CC as CommandCenterAgent (Initiator)
    participant R1 as Rescuer-1 (Idle Responder)
    participant R2 as Rescuer-2 (Busy Responder)
    participant R3 as Rescuer-3 (Idle Responder)

    Note over CC: Urgency estimation triggers CFP for Victim #V
    CC->>R1: FIPA-CFP (RescueTaskCfp: victimPos, urgency)
    CC->>R2: FIPA-CFP (RescueTaskCfp: victimPos, urgency)
    CC->>R3: FIPA-CFP (RescueTaskCfp: victimPos, urgency)

    par Rescuer Bid Computation
        R1->>R1: Idle: Bid = PathLength(R1 -> V) + FireRisk
        R2->>R2: Busy with assignedTaskId != null -> REFUSE
        R3->>R3: Idle: Bid = PathLength(R3 -> V) + FireRisk
    end

    R1->>CC: FIPA-PROPOSE (BidProposal: cost=8.0)
    R2->>CC: FIPA-REFUSE (Infeasible: busy)
    R3->>CC: FIPA-PROPOSE (BidProposal: cost=14.5)

    Note over CC: Contract Net Window closes.<br/>Evaluate bids: R1 is lowest cost (8.0 < 14.5).
    CC->>R1: FIPA-ACCEPT_PROPOSAL (TaskAward: victimPos)
    CC->>R3: FIPA-REJECT_PROPOSAL (TaskRejected)

    Note over R1: R1 sets assignedTaskId and commits to RESCUE_ASSIGNED_VICTIM

    alt Task Fails or Rescuer Disabled
        R1-->>CC: ACL FAILURE or Timeout
        Note over CC: Retry counter incremented.<br/>Cooldown applied (cooldownUntilTurn = T + 3).<br/>Re-announce CFP once cooldown expires.
    end
```

---

## 6. Agentic AI & LLM Supervisor Architecture (`TacticalAdvisorAgent`)

The project implements a **Hybrid Agentic Architecture** separating **high-level macro-cognition** (strategic crisis triage, tool use, natural language synthesis) from **low-level micro-execution** (deterministic A* pathfinding, reactive obstacle avoidance, millisecond-latency FIPA-ACL negotiation).

```mermaid
sequenceDiagram
    autonumber
    participant CC as CommandCenterAgent (JADE)
    participant TA as TacticalAdvisorAgent (Agentic Supervisor)
    participant LLM as LlmAgenticEngine (CoT + Tools)

    Note over CC: Phase transition (EMERGENCY) or periodic audit
    CC->>TA: FIPA-ACL REQUEST (Ontology: DISASTER-TACTICAL-ADVICE, TacticalAdviceRequest)
    Note over TA: Parse crisis state (Victims, Fires, Rescuers)
    TA->>LLM: analyze(request)

    rect rgb(240, 248, 255)
        Note over LLM: Agentic Reasoning Cycle (Chain-of-Thought)
        LLM->>LLM: Tool 1: tool_get_threatened_victims()
        LLM->>LLM: Tool 2: tool_analyze_fire_front()
        LLM->>LLM: Tool 3: tool_evaluate_rescuers()
        LLM->>LLM: Tool 4: tool_recommend_strategy(EMERGENCY)
        LLM->>LLM: Synthesis: tool_generate_crisis_briefing()
    end

    LLM-->>TA: TacticalAdvicePayload (CoT, Tools, Strategy, Briefing, Latency)
    TA->>CC: FIPA-ACL INFORM (TacticalAdvicePayload)
    TA->>CC: Broadcast TACTICAL_ADVICE_ISSUED to SimulationEventManager (Swing GUI)
    Note over CC: Prioritizes threatened rescues based on advisor recommendations
```

### Autonomous Tool Calling Specifications

The Agentic AI supervisor is equipped with five autonomous tools that directly inspect the JADE environment:
1. `tool_get_threatened_victims()`: Identifies unrescued survivors with fire distance $d \le 2$ or explicit threat badges.
2. `tool_analyze_fire_front()`: Calculates the thermal wavefront centroid and expansion vector (e.g. "Sud-Ouest (14 cellules en combustion)").
3. `tool_evaluate_rescuers()`: Audits fleet availability (`IDLE`, `BUSY`, `DISABLED`).
4. `tool_recommend_strategy(mode)`: Directs macro-strategy adaptation (`EXPLORE`, `RESCUE`, `EMERGENCY`).
5. `tool_generate_crisis_briefing()`: Produces structured natural language operational situation reports.

---

## 7. Comprehensive Class Architecture

```mermaid
classDiagram
    class TacticalAdvisorAgent {
        -LlmAgenticEngine engine
        +consult(TacticalAdviceRequest) TacticalAdvicePayload
    }

    class LlmAgenticEngine {
        -Provider provider
        -String modelName
        +analyze(TacticalAdviceRequest) TacticalAdvicePayload
    }

    class TacticalAdviceRequest {
        -int turn
        -List~VictimSummary~ victims
        -List~Position~ firePositions
        +fromSnapshot(SimulationSnapshot) TacticalAdviceRequest
    }

    class TacticalAdvicePayload {
        -String provider
        -String chainOfThought
        -List~String~ toolsInvoked
        -String recommendedStrategy
        -String naturalLanguageBriefing
        -long latencyMs
    }
    class Position {
        -int x
        -int y
        +manhattanDistance(Position) int
        +euclideanDistance(Position) double
        +getNeighbours4(int, int) List~Position~
    }

    class Cell {
        -Position position
        -CellType type
    }

    class CellType {
        <<enumeration>>
        FREE
        WALL
        FIRE
        ASHES
        HOSPITAL
        UNKNOWN
        +isTraversable() boolean
        +isSafe() boolean
    }

    class Victim {
        -int id
        -Position position
        -boolean discovered
        -boolean carried
        -boolean rescued
        -boolean lostToFire
        -boolean threatened
    }

    class FireModel {
        -Set~Position~ activeFires
        -Set~Position~ ashes
        -Map~Position, Integer~ fireBurnTurns
        +spread(int, int, Cell[][], int) List~Position~
    }

    class World {
        -Cell[][] grid
        -List~Victim~ victims
        -FireModel fireModel
        -Map~String, Position~ agentPositions
        +computePerception(String) PerceptionData
        +executeAgentAction(String, String, Position) boolean
        +advanceTurn() List~Position~
    }

    class SimulationSnapshot {
        <<immutable DTO>>
        +int turn
        +int score
        +int victimsRescued
        +int victimsRemaining
        +double mapExploredPercent
        +CellType[][] grid
        +List~AgentInfo~ agents
        +List~VictimInfo~ victims
        +Set~Position~ warningTiles
        +Strategy strategy
        +String strategyReason
    }

    class ReplayBuffer {
        -List~SimulationSnapshot~ snapshots
        -List~TimelineMarker~ markers
        +addSnapshot(SimulationSnapshot)
        +getSnapshot(int) SimulationSnapshot
        +getMarkers() List~TimelineMarker~
    }

    class EnvironmentAgent {
        -World world
        -GameConfig config
        -ReplayBuffer replayBuffer
        +setup()
        +broadcastPerception()
        +resolveTurnActions()
        +publishSnapshot()
    }

    class DroneAgent {
        -Position lastPosition
        -Set~Position~ reportedFires
        -Set~Integer~ reportedVictims
        -selectReactiveMove(PerceptionData) Position
        -reportPerception(PerceptionData)
    }

    class RescuerAgent {
        -BdiEngine bdiEngine
        -TurnSyncBehaviour turnSync
        -ContractNetResponderBehaviour cnet
    }

    class BdiEngine {
        -Beliefs beliefs
        -Intention currentIntention
        -ReconsiderationPolicy policy
        -Position frontierBias
        +setFrontierBias(Position)
        +step(PerceptionData) ActionPayload
        +computeBid(RescueTaskCfp) BidProposal
        +shouldReconsiderIntention() boolean
    }

    class CommandCenterAgent {
        -Map~Position, CellType~ exploredMap
        -Map~Integer, KnownVictim~ knownVictims
        -Strategy currentStrategy
        -StrategyMode strategyMode
        +updateUrgencyScores()
        +initiateContractNet(KnownVictim)
        +finalizeContractNet()
    }

    class StatsHelper {
        +mean(List~Double~) double
        +std(List~Double~) double
        +ci95Margin(List~Double~) double
        +pairedTTest(List~Double~, List~Double~) PairedResult
        +cohensD(List~Double~, List~Double~) double
        +holmAdjustedPValue(double, int, int) double
        +applyHolmBonferroni(List~PairedResult~, double)
    }

    Cell --> Position
    Cell --> CellType
    World --> Cell
    World --> Victim
    World --> FireModel
    EnvironmentAgent --> World
    EnvironmentAgent --> SimulationSnapshot
    EnvironmentAgent --> ReplayBuffer
    RescuerAgent --> BdiEngine
    BdiEngine --> Position
    TacticalAdvisorAgent --> LlmAgenticEngine
    TacticalAdvisorAgent ..> TacticalAdvicePayload
    TacticalAdvisorAgent ..> TacticalAdviceRequest
    CommandCenterAgent ..> TacticalAdviceRequest
    CommandCenterAgent ..> TacticalAdvicePayload
```
