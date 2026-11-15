# Pre-Registered Statistical Analysis Plan: Disaster Rescue MAS

**Course:** Intelligence and Architectures of Agents  
**Date of Pre-Registration:** November 15, 2026  
**Status:** Pre-registered prior to Phase 1-3 hypothesis verification and re-experimentation.

---

## 1. Study Objectives & Methodology

The goal of this benchmarking suite is to evaluate the causal impact of agent architectures (Reactive, BDI, Cognitive) and coordination mechanisms (FIPA Contract Net, communication ablation, team scaling, reconsideration policies, environmental fire dynamics, cognitive strategy modes) on search-and-rescue efficiency.

### Experimental Protocol
- **Sample Size:** $N = 50$ paired seeds per experiment ($START\_SEED = 1001L$, evaluating seeds 1001 to 1050).
- **Determinism:** Fixed pseudo-random seeds guarantee that both conditions in each comparison face identical terrain, initial fires, wall rubble distributions, and victim spawn locations.
- **Hypothesis Testing:** Two-tailed Paired Student's $t$-test on difference $\Delta = X_A - X_B$ with degrees of freedom $df = N - 1 = 49$.
- **Family-Wise Error Rate (FWER) Control:** **Holm-Bonferroni correction** applied across all primary confirmatory comparisons to maintain $\alpha_{\text{FWER}} \le 0.05$.
- **Effect Size Metric:** **Cohen's $d_z$** for paired samples:
  $$d_z = \frac{\bar{D}}{s_D} = \frac{\mu_{\Delta}}{\sigma_{\Delta}}$$

---

## 2. Pre-Registered Confirmatory Comparisons

The benchmark suite defines the following primary confirmatory hypotheses:

| Index | Experiment ID | Condition A | Condition B | Primary Metric | Planned Hypothesis / Direction | Test Used |
|---|---|---|---|---|---|---|
| **C1** | **Exp 1: Coordination Ablation** | With FIPA Comms (CNP) | No Comms (Decentralized) | Victims Rescued | Two-tailed (evaluating coordination benefit vs decentralized autonomy) | Paired $t$-test + Holm-Bonferroni |
| **C2** | **Exp 1b: Information Scarcity** | With Comms (30x30, $r=1$, 12 victims, 2 rescuers) | No Comms (30x30, $r=1$, 12 victims, 2 rescuers) | Victims Rescued | Directional: Coordination pays off under severe information scarcity | Paired $t$-test + Holm-Bonferroni |
| **C3** | **Exp 2a: Rescuer Scaling (4 vs 2)** | 4 Rescuers | 2 Rescuers | Victims Rescued | Directional: 4 Rescuers > 2 Rescuers | Paired $t$-test + Holm-Bonferroni |
| **C4** | **Exp 2b: Rescuer Scaling (3 vs 2)** | 3 Rescuers | 2 Rescuers | Victims Rescued | Directional: 3 Rescuers > 2 Rescuers | Paired $t$-test + Holm-Bonferroni |
| **C5** | **Exp 3: Drone Fleet Contribution** | With Drones (2 Drones) | Without Drones (0 Drones) | Map Explored (%) | Directional: Exploration coverage with Drones > without Drones | Paired $t$-test + Holm-Bonferroni |
| **C6** | **Exp 4: BDI Reconsideration Policy** | Cautious BDI | Bold BDI | Rescuer Disabling Episodes | Directional: Cautious < Bold (fewer fire incidents) | Paired $t$-test + Holm-Bonferroni |
| **C7** | **Exp 5: Fire Speed Sensitivity** | Slow Fire (Interval 12) | Fast Fire (Interval 5) | Victims Rescued | Directional: Slow Fire > Fast Fire | Paired $t$-test + Holm-Bonferroni |
| **C8** | **Exp 6: Cognitive Strategy Selector** | Dynamic Strategy (Urgency + Emergency preemption) | Fixed RESCUE Strategy | Victims Rescued | Directional: Dynamic Strategy $\ge$ Fixed RESCUE | Paired $t$-test + Holm-Bonferroni |

---

## 3. Multiple Testing Correction Procedure (Holm-Bonferroni)

To prevent Type I error inflation across the $K = 8$ pre-registered confirmatory tests:
1. Sort raw two-tailed $p$-values in ascending order: $p_{(1)} \le p_{(2)} \le \dots \le p_{(K)}$.
2. For rank $i \in \{1, \dots, K\}$, compare $p_{(i)}$ to the adjusted alpha threshold:
   $$\alpha_{(i)} = \frac{\alpha}{K - i + 1}, \quad \text{with } \alpha = 0.05$$
3. Adjusted $p$-value:
   $$p_{\text{adj},(i)} = \min\left(1.0, \max\left(p_{\text{adj},(i-1)}, (K - i + 1) \cdot p_{(i)}\right)\right)$$
4. A comparison is declared statistically significant if and only if $p_{\text{adj}} < 0.05$.

---

## 4. Secondary & Exploratory Metrics (Labelled Non-Confirmatory)

The following secondary metrics are collected for qualitative diagnosis and mechanistic insight, but are strictly labelled as exploratory:
- **Exp 1 & 1b Exploratory:**
  - Time from first discovery of victim to rescuer departure (latency)
  - Time from discovery to Contract Net award
  - Idle rescuer-turns
  - Duplicate pursuits (two rescuers pursuing the same victim)
  - CFP rounds, REFUSE count, and task failures/abandonments
- **Exp 3 Exploratory:**
  - Victims rescued (with vs without drones)
  - Time-to-first-discovery per victim (turns)
- **Exp 4 Exploratory:**
  - Victims rescued under Cautious vs Bold policy
  - Final game score
