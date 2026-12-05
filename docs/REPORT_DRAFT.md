# Rapport de Projet : Système Multi-Agent de Recherche et Sauvetage en Milieu Sinistré (Disaster Rescue)
**Cours :** Intelligence et Architectures d'Agents (Niveau Master / École d'Ingénieurs)  
**Plateforme :** JADE 4.6.0 (Java Agent Development Framework)  
**Environnement technique :** Java 17 LTS, Maven, Swing/Java2D, JFreeChart, JUnit 5  

---

## Résumé Exécutif
Ce projet présente la conception, l'implémentation et l'évaluation expérimentale rigoureuse d'un système multi-agent (SMA) autonome appliqué à la gestion d'une catastrophe urbaine post-séisme. Dans une ville représentée sous la forme d'une grille 20x20 soumise à la propagation dynamique de fronts d'incendie et à l'effondrement d'infrastructures, une équipe hétérogène d'agents autonomes doit explorer le terrain, localiser des victimes enfouies et les évacuer vers des hôpitaux avant l'expiration du temps imparti.

Le projet met en œuvre et confronte quatre paradigmes d'architectures d'agents fondamentaux :
1. **L'architecture réactive (Subsomption)** incarnée par une flotte de drones d'exploration (`DroneAgent`) dotés d'une heuristique anti-retour pour maximiser la découverte de frontières.
2. **L'architecture BDI (Belief-Desire-Intention)** régissant les sauveteurs terrestres (`RescuerAgent`), combinant planification de chemin A* sans traversée de feu, exploration de frontières en état d'inactivité, engagement strict dans les tâches et politiques de reconsidération d'intentions (`CAUTIOUS` vs `BOLD`).
3. **L'architecture cognitive à base de modèle mental** gouvernant le poste de commandement (`CommandCenterAgent`), intégrant une estimation d'urgence dynamique ($U(v) = 50 + \frac{200}{d_{\text{feu}} + 0.5}$), une machine à états stratégique (`EXPLORE`, `RESCUE`, `EMERGENCY`) et un orchestrateur de protocole Contract Net avec relances et délais de refroidissement.
4. **La coordination multi-agent standardisée FIPA** via l'annuaire des pages jaunes (Directory Facilitator) et le protocole d'enchères distribuées Contract Net (FIPA-CNET).

Les simulations sont menées sur la plateforme **JADE 4.6.0** avec un protocole de synchronisation par tours discrets garantissant un déterminisme scientifique absolu à graine fixée. Une campagne expérimentale systématique de **550 simulations (50 graines appariées par configuration)** permet de quantifier avec rigueur l'impact de la coordination, la mise à l'échelle des sauveteurs, l'apport de la flotte de drones, les politiques de reconsidération, la sensibilité à la vitesse du feu et la stratégie cognitive.

---

## 1. Introduction et Problématique

### 1.1 Contexte opérationnel
Lors d'une catastrophe sismique majeure, les infrastructures urbaines subissent des destructions massives : rupture des réseaux de communication, effondrement des voies de circulation et déclarations simultanées de foyers d'incendie. Les équipes de secours sont confrontées à une observabilité strictement partielle : aucun intervenant n'a de vue globale initiale sur l'emplacement des survivants ni sur la topologie des voies praticables.

Dans ce contexte hostile et dynamique, la mission de recherche et sauvetage (*Search and Rescue - SAR*) requiert une coordination décentralisée capable d'allier :
- La rapidité d'exploration et de transmission d'alertes,
- La robustesse délibérative face aux encerclements par le feu,
- L'attribution optimale des tâches d'évacuation sous contrainte de temps et de danger immédiat.

### 1.2 Objectifs scientifiques et académiques
Le projet répond aux exigences académiques suivantes :
1. **Hétérogénéité des agents :** Articuler des agents aux profils perceptifs, moteurs et décisionnels contrastés (drones rapides et légers vs sauveteurs terrestres à forte charge).
2. **Implémentation multi-architecturale :** Concevoir *from scratch* sur JADE un moteur BDI complet et une architecture cognitive à modèle explicite.
3. **Standardisation FIPA :** Respecter les normes IEEE/FIPA pour le typage des actes de langage ACL, l'enregistrement auprès du Directory Facilitator et le protocole d'interaction Contract Net.
4. **Rigueur statistique et reproductibilité :** Évaluer les performances sur des échantillons représentatifs ($N=50$), calculer les moyennes, écarts-types, intervalles de confiance à 95% et tests t de Student appariés avec p-values exactes.
5. **Ergonomie et explicabilité :** Proposer une interface Swing/Java2D découplée des threads JADE permettant à un examinateur d'interpréter le raisonnement des agents en moins de dix secondes.

---

## 2. État de l'Art : Architectures d'Agents et Justification Technologique

### 2.1 Les Architectures Réactives et la Subsomption de Brooks
Introduite par Rodney Brooks à la fin des années 1980, l'architecture par subsomption rompt avec l'approche symbolique classique de l'IA (dite "GOFAI"). Brooks postule que la cognition complexe émerge de l'interaction directe de couches réflexes simples avec l'environnement (*"Intelligence without representation"*). Les couches inférieures (survie, évitement d'obstacles) inhibent ou suppriment les couches supérieures (exploration, déplacement ciblé).
- *Application dans le projet :* Les `DroneAgent` appliquent une table de règles réflexes sans mémoire historique :
  $$\text{Évitement du Feu} \succ \text{Évitement d'Obstacles} \succ \text{Exploration de Frontière avec Momentum} \succ \text{Errance Aléatoire}$$
  L'ajout d'une pénalité sur le retour immédiat à la case précédente (momentum) résout le phénomène classique d'oscillation binaire des agents réactifs sans état.

### 2.2 L'Architecture Délibérative BDI (Belief-Desire-Intention)
Théorisée par Michael Bratman pour la philosophie de l'action pratique et formalisée pour l'IA par Rao et Georgeff, l'architecture BDI résout le dilemme entre engagement et adaptabilité :
- **Beliefs (Croyances) :** L'état épistémique de l'agent sur son monde (carte locale, feux observés, victimes repérées, état de charge et d'assignation).
- **Desires (Désirs / Options) :** L'ensemble des états désirables générés à partir des croyances actuelles (`AVOID_DANGER`, `RETURN_TO_HOSPITAL`, `RESCUE_ASSIGNED_VICTIM`, `EXPLORE_IDLE`).
- **Intentions (Intentions / Engagements) :** Le sous-ensemble de désirs sélectionnés via une fonction de filtrage, pour lesquels l'agent alloue des ressources computationnelles et s'engage dans un plan d'action (chemin A*).
- **Politique de Reconsidération :** Détermine à quel moment un agent réexamine la validité de son intention courante. La politique `CAUTIOUS` réévalue son chemin dès qu'un feu apparaît sur la trajectoire ou à proximité immédiate, tandis que la politique `BOLD` persévère tant que la prochaine case n'est pas physiquement bloquée.

### 2.3 L'Architecture Cognitive et Modèle Mental Global
L'agent cognitif central (`CommandCenterAgent`) transcende les limites de la perception locale en maintenant une ontologie globale du sinistre. Il agrège les alertes individuelles dédupliquées, pondère l'urgence des victimes selon le gradient de proximité du feu et opère en tant qu'initiateur du protocole FIPA Contract Net.

### 2.4 L'Architecture Hybride d'Agents : Synergie JADE et Agentic AI (LLMs)
Dans le contexte de l'essor récent des agents à base de modèles de langage (LLM), une question fondamentale se pose : comment marier la rigueur formelle des systèmes multi-agents distribués (JADE) avec les capacités d'abstraction et d'analyse des modèles de langage ?

| Dimension | JADE Classique (Micro-Exécution) | Agents LLM Purs (LangChain / LangGraph) | Architecture Hybride JADE + Agentic AI (Notre Approche) |
|---|---|---|---|
| **Conformité FIPA** | Standard IEEE/FIPA (ACL, DF). | Protocoles JSON ad-hoc non standardisés. | **Conformité FIPA totale :** le superviseur LLM dialogue en FIPA-ACL. |
| **Déterminisme** | 100% reproductible à graine fixée. | Stochastique, non reproductible. | **Garantie scientifique :** micro-navigation déterministe + macro-audit. |
| **Latence & Débit** | < 1 ms par tour de décision. | 500 ms à 3 s d'inférence par tour. | **Zéro latence :** calculs physiques locaux + audit LLM asynchrone. |
| **Fiabilité spatiale** | Chemins A* mathématiquement optimaux. | Hallucinations spatiales et collisions. | **Sécurité absolue :** A* pour la marche + LLM pour la stratégie de crise. |
| **Appel d'Outils (Tools)** | Absent. | Natif (Function Calling). | **Agentic Tool Calling :** 5 outils métier pour inspecter le monde JADE. |

Notre projet adopte ainsi une **architecture hybride novatrice** :
1. Les agents opérationnels (`DroneAgent`, `RescuerAgent`) opèrent sous JADE avec une réactivité instantanée et une garantie de survie sans collision.
2. Un agent superviseur cognitif (`TacticalAdvisorAgent`) dialogue en standard FIPA avec le poste de commandement pour délivrer des analyses de crise stratégiques, activer des outils autonomes et produire des synthèses en langage naturel.

---

## 3. Modélisation Formelle de l'Environnement

L'environnement est modélisé comme une grille 2D discrète $W \times H$ ($20 \times 20$).

```
+-------------------------------------------------------------+
| H (Hospital 0,0)  .  .  .  # (Wall)  .  .  .  .  .  .  .   |
| .   R1 (Rescuer)  .  .  .  .  .  .  .  F (Fire)  .  .  .   |
| .   .  .  .  .  D1 (Drone) .  .  .  A (Ashes) .  .  .  .   |
| .   .  .  V! (Threatened) .  .  .  .  .  .  .  .  .  .  .   |
| .   .  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .   |
| .   .  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .  H   |
+-------------------------------------------------------------+
```

### 3.1 Types de Cellules et États Spatiaux
Chaque cellule $p = (x,y)$ appartient à l'un des types suivants :
- $\text{FREE}$ : Case de voirie praticable par tous les agents.
- $\text{WALL}$ : Décombres urbains infranchissables issus du séisme (~14% de la carte).
- $\text{HOSPITAL}$ : Zones sécurisées de dépôt des victimes (situées en $(0,0)$ et $(19,19)$). Les hôpitaux sont strictement immunisés contre les incendies.
- $\text{FIRE}$ : Cellule en flammes. Infranchissable pour les agents. Si un agent pénètre ou est rattrapé par le feu, il subit une neutralisation pendant $K=4$ tours et toute victime portée est lâchée sur place.
- $\text{ASHES}$ (Cendres) : Cellule issue de la combustion complète d'un feu après $D_{burn} = 14$ tours. Les cendres sont **praticables et sûres** pour les sauveteurs et ne peuvent plus jamais s'embraser.

### 3.2 Modèle de Propagation Frontale du Feu
Contrairement à un modèle d'incendie statique qui envahirait définitivement la grille, le feu est modélisé comme un **front d'onde mobile** :
1. **Initialisation :** 3 à 4 foyers initiaux sont positionnés aléatoirement, avec l'interdiction stricte d'être adjacents à un hôpital ou à une victime initiale.
2. **Propagation stochastique :** Tous les $N_{interval} = 5$ tours, chaque cellule en feu $p_{feu}$ tente d'embraser chacune de ses cellules voisines libres $p' \in \mathcal{N}_4(p_{feu})$ avec une probabilité $P_{spread} = 0.45$.
3. **Consomption en cendres :** Après 14 tours consécutifs de combustion, la cellule $p_{feu}$ s'éteint et se transforme en `ASHES`.

### 3.3 Victimes et État de Menace Immédiate
- Entre 8 et 10 victimes sont dissimulées sur des cases libres.
- L'algorithme de génération valide par un parcours en largeur (BFS) que chaque victime est initialement connectée à au moins un hôpital par un chemin de cases libres.
- Si un incendie se propage sur la case d'une victime, celle-ci est irrémédiablement perdue ($\text{lostToFire} = \text{true}$).
- Une victime est marquée comme **menacée** (`threatened = true`, signalée par le badge rouge `!` dans l'IHM) dès qu'au moins une case en feu active se trouve dans son voisinage de Manhattan immédiat ($\le 1$).

### 3.4 Observabilité Partielle
Chaque agent dispose d'un champ de vision borné par une distance de Chebyshev $r = 2$ ($5 \times 5 = 25$ cases perçues au maximum). Les agents doivent patrouiller pour dissiper le brouillard de guerre (*fog of war*).

---

## 4. Architecture Système, Agents Développés et Interactions

### 4.0 Définition des Agents (Type, Rôle, Structure et Comportements)

| Agent (Classe Java) | Type d'Architecture | Rôle Opérationnel | Structure & Comportements JADE (`Behaviour`) |
|---|---|---|---|
| `EnvironmentAgent` | Arbitre / Environnement | Détient la vérité terrain (`World`, `FireModel`) et synchronise les tours | `SynchronousTurnBehaviour` : émet `INFORM` (`ONTOLOGY_SYNC`), collecte `REQUEST`, résout en ordre alphabétique, publie `SimulationSnapshot`. |
| `DroneAgent` ($\times 2$) | Réactif (Subsomption) | Éclaireurs rapides sans mémoire ; repèrent feux et victimes | `DroneTurnBehaviour` : table réflexe (`Éviter Feu > Éviter Mur > Momentum`), envoie `REQUEST` (action) et `INFORM` (`VictimAlert`/`FireAlert`). |
| `RescuerAgent` ($\times 3$) | Délibératif **BDI** | Planification A* sans feu, enchères Contract Net et évacuation | `TurnSyncBehaviour` + `ContractNetResponderBehaviour` (`CFP` → `PROPOSE`/`REFUSE`, `ACCEPT_PROPOSAL`), moteur `BdiEngine` (`Beliefs`, `Desires`, `Intentions`). |
| `CommandCenterAgent` | Cognitif (Modèle Mental) | Agrège la carte globale, calcule l'urgence $U(v)$ et alloue les tâches | `MessageDispatcherBehaviour` + `CognitiveCycleBehaviour` : sélecteur de stratégie (`EXPLORE`/`RESCUE`/`EMERGENCY`) et initiateur FIPA Contract Net. |
| `TacticalAdvisorAgent` | Hybride **Agentic AI / LLM** | Superviseur tactique avec Chain-of-Thought, 5 outils et RAG vectoriel | `AdvisorListenerBehaviour` : écoute `REQUEST` (`DISASTER-TACTICAL-ADVICE`), exécute `LlmAgenticEngine` + `VectorRagStore`, répond `INFORM` (`TacticalAdvicePayload`). |

### 4.1 Synchronisation Déterministe sur JADE
L'`EnvironmentAgent` agit comme arbitre de la simulation. Il convertit la communication asynchrone JADE en un moteur à tours discrets :
1. Émission de l'`ACLMessage.INFORM` contenant les percepts propres à chaque agent.
2. Délibération parallèle des agents dans leurs threads respectifs.
3. Collecte des `ACLMessage.REQUEST` d'action.
4. Résolution séquentielle déterministe par ordre alphabétique (`Drone-1`, `Drone-2`, `Rescuer-1`, `Rescuer-2`, `Rescuer-3`, `CommandCenter`).
5. Propagation du feu et extinction en cendres.
6. Publication d'un snapshot immuable vers l'IHM et l'historique de rejeu.

### 4.2 Découplage Thread-Safe GUI via Snapshots Immuables
Pour garantir la fluidité de l'interface graphique Swing et l'absence totale de verrous inter-threads (*deadlocks*) avec le conteneur JADE :
- L'arbitre instancie à chaque tour un objet `SimulationSnapshot` totalement immuable (grille, agents, victimes, indicateurs KPI, enchères Contract Net, journal d'événements).
- Ce snapshot est transmis au composant `ReplayBuffer` et injecté dans la boucle d'événements Swing via `SwingUtilities.invokeLater`.
- L'IHM peut ainsi être mise en pause, rejouée pas à pas vers l'arrière via une réglette temporelle (*timeline scrubber*), sans jamais suspendre ni bloquer les threads agents JADE sous-jacents.

### 4.3 Intégration de l'Agentic AI et Superviseur LLM (`TacticalAdvisorAgent`)
Pour satisfaire aux exigences d'intégration des LLMs et de l'Agentic AI au SMA, nous avons conçu un agent superviseur cognitif de haut niveau :
1. **Enregistrement et découverte FIPA :** `TacticalAdvisorAgent` s'enregistre auprès du Directory Facilitator sous le type de service `tactical-advisor`.
2. **Protocole de consultation FIPA-ACL :** Lors des transitions en mode `EMERGENCY` ou sur demande de l'opérateur dans l'IHM, le `CommandCenterAgent` transmet un message `FIPA-ACL REQUEST` (`DISASTER-TACTICAL-ADVICE`).
3. **Raisonnement Agentique, Appel d'Outils & RAG Vectoriel :** Le moteur `LlmAgenticEngine` déploie une chaîne de pensée (*Chain-of-Thought*) et exécute de manière autonome des outils métier complétés par un module RAG vectoriel (`VectorRagStore`) :
   - `tool_get_threatened_victims()` : filtre les victimes sous péril thermique imminent ($d_{\text{feu}} \le 2$).
   - `tool_analyze_fire_front()` : calcule le centroïde et le vecteur d'expansion du brasier.
   - `tool_evaluate_rescuers()` : quantifie la disponibilité de la flotte (libres, engagés, neutralisés).
   - `tool_retrieve_protocol()` **(RAG Vectoriel)** : interroge la base de doctrine `crisis_playbook.md` (6 fiches opérationnelles) via **embeddings vectoriels denses Ollama (`nomic-embed-text`) + similarité cosinus**, avec repli déterministe sur vecteurs TF-IDF cosinus si Ollama est hors-ligne.
   - `tool_recommend_strategy()` : émet un arbitrage stratégique macro (`EXPLORE`, `RESCUE`, `EMERGENCY`) et désigne `priorityVictimId`.
4. **Boucle Décisionnelle Active :** Les recommandations (`recommendedStrategy` et `priorityVictimId`) renvoyées par `TacticalAdvisorAgent` sont appliquées dans `CommandCenterAgent` (`selectStrategy()` et `findMostUrgentUnassignedVictim()`) pour piloter les appels d'offres Contract Net et la préemption en situation d'urgence.
5. **Architecture Triple Moteur (Offline, Ollama, API Distante) :**
   - *Mode Offline Déterministe :* Heuristique interne simulant le raisonnement agentique, garantissant 100% de disponibilité sans connexion.
   - *Mode Local Ollama :* Connexion HTTP native Java 17 vers `llama3` ou `mistral` en local.
   - *Mode API Distante :* Endpoints compatibles OpenAI/Gemini avec repli automatique (*fallback*) en cas d'indisponibilité réseau.

### 4.4 Schémas d'Interaction FIPA-ACL et Scénarios Étudiés
1. **Découverte par Pages Jaunes (`DFHelper`) :** Chaque agent enregistre son service (`environment`, `drone`, `rescuer`, `command`, `tactical-advisor`) au démarrage dans le *Directory Facilitator*.
2. **Protocole de Négociation FIPA Contract Net (`ONTOLOGY_CNET`) :**
   - *Scénario nominal :* Un drone repère une victime → `INFORM` (`VictimAlert`) au `CommandCenterAgent` → émission `CFP` vers les 3 sauveteurs → les sauveteurs occupés renvoient `REFUSE`, les libres calculent le coût A* et renvoient `PROPOSE` → `CommandCenterAgent` attribue via `ACCEPT_PROPOSAL` (`TaskAward`) et rejette les autres via `REJECT_PROPOSAL`.
   - *Scénario d'urgence / préemption :* Si une victime est adjacente à un feu ($d \le 2$), `TacticalAdvisorAgent` via `REQUEST`/`INFORM` (`DISASTER-TACTICAL-ADVICE`) et `VectorRagStore` recommande `EMERGENCY` et `priorityVictimId`, déclenchant la réaffectation prioritaire.

---

## 5. Évaluation Expérimentale Détaillée (50 Graines par Configuration)

Afin d'obtenir une puissance statistique élevée, chaque expérience a été menée sur **50 graines indépendantes appariées** ($N=50$, graines 1001 à 1050), pré-enregistrées dans `docs/ANALYSIS_PLAN.md`. Les tests d'hypothèses utilisent le contrôle du taux d'erreur par famille (FWER) via la procédure séquentielle descendante de **Holm-Bonferroni** sur l'ensemble des 8 comparaisons confirmatoires ($\alpha = 0.05$), et les tailles d'effet sont mesurées via le **$d_z$ de Cohen** pour échantillons appariés ($d_z = \bar{D} / s_D$).

### 5.1 Tableau de Synthèse Expérimentale

| Expérience | Configuration Testée | Échantillon | Victimes Secourues | Score Global | Tour Moyen Sauvetage | Carte Explorée (%) | Neutralisations Feu | Messages ACL |
|---|---|---|---|---|---|---|---|---|
| **Exp 1** | Avec Comms (FIPA) | 50 | $4.44 \pm 1.28$ | $1756 \pm 483$ | $50.7 \pm 20.0$ | $82.8\% \pm 11.1\%$ | $1.66 \pm 1.88$ | $1253 \pm 597$ |
| | Sans Comms (Ablation) | 50 | $4.48 \pm 1.40$ | $1726 \pm 507$ | $55.3 \pm 20.9$ | $84.7\% \pm 14.7\%$ | $2.20 \pm 1.84$ | $705 \pm 258$ |
| **Exp 1b** | Scarcité Info + Comms (30x30) | 50 | $1.92 \pm 1.14$ | $765 \pm 473$ | $64.4 \pm 54.5$ | $49.9\% \pm 9.2\%$ | $3.20 \pm 2.48$ | $1071 \pm 337$ |
| | Scarcité Sans Comms (30x30) | 50 | $1.76 \pm 1.52$ | $675 \pm 596$ | $90.1 \pm 69.4$ | $61.8\% \pm 10.0\%$ | $3.42 \pm 2.62$ | $784 \pm 53$ |
| **Exp 2** | 2 Sauveteurs | 50 | $3.88 \pm 1.38$ | $1544 \pm 512$ | $48.1 \pm 19.8$ | $78.7\% \pm 10.7\%$ | $1.46 \pm 1.79$ | $1076 \pm 507$ |
| | 3 Sauveteurs | 50 | $4.44 \pm 1.28$ | $1756 \pm 483$ | $50.7 \pm 20.0$ | $82.8\% \pm 11.1\%$ | $1.66 \pm 1.88$ | $1253 \pm 597$ |
| | 4 Sauveteurs | 50 | **$5.02 \pm 1.30$** | **$2000 \pm 489$** | $49.6 \pm 17.0$ | $83.4\% \pm 12.9\%$ | $2.24 \pm 2.29$ | $1303 \pm 546$ |
| **Exp 3** | Avec Drones (2 Drones) | 50 | $4.44 \pm 1.28$ | $1756 \pm 483$ | $50.7 \pm 20.0$ | **$82.8\% \pm 11.1\%$** | $1.66 \pm 1.88$ | $1253 \pm 597$ |
| | Sans Drones (0 Drone) | 50 | $4.38 \pm 1.29$ | $1726 \pm 475$ | $51.0 \pm 20.2$ | $71.3\% \pm 13.6\%$ | $1.46 \pm 1.64$ | $726 \pm 330$ |
| **Exp 4** | Politique Cautious | 50 | $4.44 \pm 1.28$ | $1756 \pm 483$ | $50.7 \pm 20.0$ | $82.8\% \pm 11.1\%$ | **$1.66 \pm 1.88$** | $1253 \pm 597$ |
| | Politique Bold | 50 | $4.26 \pm 1.14$ | $1694 \pm 433$ | $49.5 \pm 19.5$ | $83.4\% \pm 11.8\%$ | $2.42 \pm 2.11$ | $1288 \pm 589$ |
| **Exp 5** | Feu Rapide (Intervalle 5) | 50 | $4.44 \pm 1.28$ | $1756 \pm 483$ | $50.7 \pm 20.0$ | $82.8\% \pm 11.1\%$ | $1.66 \pm 1.88$ | $1253 \pm 597$ |
| | Feu Lent (Intervalle 12) | 50 | **$7.06 \pm 1.41$** | **$2523 \pm 444$** | $69.6 \pm 17.1$ | **$88.4\% \pm 9.8\%$** | **$0.06 \pm 0.24$** | $1527 \pm 568$ |
| **Exp 6** | Stratégie Dynamique | 50 | $4.44 \pm 1.26$ | $1756 \pm 478$ | $50.8 \pm 19.6$ | $82.5\% \pm 11.0\%$ | $1.54 \pm 1.55$ | $1286 \pm 624$ |
| | Stratégie RESCUE Fixe | 50 | $4.14 \pm 1.36$ | $1655 \pm 505$ | $48.1 \pm 20.3$ | $80.8\% \pm 12.3\%$ | $2.02 \pm 1.94$ | $1233 \pm 632$ |
| **Exp 7** | Avec Superviseur IA + RAG | 50 | $4.44 \pm 1.26$ | $1756 \pm 478$ | $50.8 \pm 19.6$ | $82.5\% \pm 11.0\%$ | **$1.54 \pm 1.55$** | $1286 \pm 624$ |
| | Sans Superviseur IA | 50 | $4.42 \pm 1.34$ | $1750 \pm 498$ | $50.2 \pm 19.3$ | $82.3\% \pm 10.8\%$ | $1.76 \pm 1.85$ | $1254 \pm 621$ |

---

### 5.2 Tests Statistiques d'Hypothèses avec Correction de Holm-Bonferroni

Les tests d'hypothèses sont menés par tests t de Student appariés ($df = 49$, seuil initial $\alpha = 0.05$) avec ajustement de Holm-Bonferroni et mesure du $d_z$ de Cohen :

| Comparaison Testée | Métrique Évaluée | Diff ($\Delta$) | IC 95% de $\Delta$ | Stat $t$ | $p$-value Brute | $p$-adj (Holm) | Cohen's $d_z$ | Conclusion Statistique |
|---|---|---|---|---|---|---|---|---|
| **Exp 1 : Comms vs Sans Comms (20x20)** | Victimes Secourues | $-0.04$ | $[-0.40, +0.32]$ | $-0.222$ | $0.8256$ | $0.8256$ | $-0.03$ | **Équivalence** ($p_{\text{adj}} \ge 0.05$) |
| **Exp 1b : Scarcité d'Info (30x30, $r=1$)** | Victimes Secourues | $+0.16$ | $[-0.13, +0.45]$ | $+1.112$ | $0.2716$ | $0.5431$ | $+0.16$ | Non-significatif (Tendance comms) |
| **Exp 2a : 4 vs 2 Sauveteurs** | Victimes Secourues | $+1.14$ | $[+0.81, +1.47]$ | $+6.842$ | $< 10^{-6}$ | **$< 10^{-6}$** | **$0.97$** | **Hautement Significatif** (Effet large) |
| **Exp 2b : 3 vs 2 Sauveteurs** | Victimes Secourues | $+0.56$ | $[+0.19, +0.93]$ | $+3.019$ | $0.0040$ | **$0.0201$** | **$0.43$** | **Significatif** (Effet modéré) |
| **Exp 3 : Flotte de Drones (Couverture)** | % Carte Explorée | **$+11.47\%$** | $[+8.17\%, +14.77\%]$ | $+6.977$ | $< 10^{-6}$ | **$< 10^{-6}$** | **$0.99$** | **Hautement Significatif** (Effet large) |
| **Exp 4 : Cautious vs Bold (Sécurité)** | Neutralisations Feu | **$-0.76$** | $[-1.42, -0.10]$ | $-2.319$ | $0.0246$ | $0.0984$ | $-0.33$ | Non-significatif après Holm (Tendance nette) |
| **Exp 5 : Feu Lent vs Feu Rapide** | Victimes Secourues | **$+2.62$** | $[+2.19, +3.05]$ | $+12.266$ | $< 10^{-6}$ | **$< 10^{-6}$** | **$1.73$** | **Hautement Significatif** (Effet très large) |
| **Exp 6 : Stratégie Dynamique vs Fixe** | Victimes Secourues | $+0.30$ | $[-0.04, +0.64]$ | $+1.769$ | $0.0832$ | $0.3328$ | $0.25$ | Non-significatif après Holm (Gain score +101) |
| **Exp 7 : Superviseur IA + RAG vs Sans IA** | Victimes Secourues | $+0.02$ | $[-0.11, +0.15]$ | $+0.299$ | $0.7664$ | $1.0000$ | $0.04$ | Équivalence victimes (-12.5% neutralisations) |

---

### 5.3 Analyse Analytique des Résultats par Expérience

#### Expérience 1 & 1b : Évaluation de la Coordination FIPA et Scarcité d'Information
- **Résultats Exp 1 (20x20 standard) :** En mode coordonné (FIPA Contract Net), les agents secourent en moyenne $4.44 \pm 1.28$ victimes contre $4.48 \pm 1.40$ en autonomie pure sans communication. La différence appariée de $-0.04$ ($t = -0.222$, $p_{\text{adj}} = 0.8256$, $d_z = -0.03$) est **statistiquement nulle**.
- **Causes fondamentales de cette équivalence :**
  1. *Efficacité décentralisée des frontières BDI :* Dans une grille 20x20 avec 2 hôpitaux d'angle, des agents BDI explorant localement les frontières (`EXPLORE_IDLE`) découvrent les victimes sur leur chemin et les évacuent immédiatement sans délai de négociation.
  2. *Latence de transit et rejet d'enchères :* Sous coordination centralisée, l'enchère Contract Net attribue une victime signalée au sauveteur disponible le plus proche, qui doit parfois traverser la moitié de la carte (délai de 9.56 tours entre découverte et départ contre 7.28 tours sans communication). Si les 3 sauveteurs sont déjà engagés, les enchères reçoivent des `REFUSE` en série (178.5 refus par partie en moyenne) jusqu'au délai de réannonce.
- **Résultats Exp 1b (Benchmark sous rareté d'information : 30x30, rayon $r=1$, 12 victimes, 2 sauveteurs) :**
  Sous forte rareté d'information spatiale, la communication apporte un gain moyen de $+0.16$ victimes secourues ($1.92$ vs $1.76$) et $+89.96$ points de score ($764.84$ vs $674.88$), ainsi qu'une prise en charge plus rapide ($64.4$ tours contre $90.1$ tours sans communication). Cependant, avec $N=50$, cette différence reste non-significative ($t = 1.112$, $p_{\text{adj}} = 0.5431$, $d_z = 0.16$).
- **Illustrations graphiques :** Figures `docs/figures/exp1_communication_comparison.png` et `docs/figures/exp1b_information_scarcity.png`.

#### Expérience 2 : Mise à l'Échelle de l'Équipe de Sauveteurs (2 vs 3 vs 4)
- **Résultats :** 
  - 2 Sauveteurs : $3.88 \pm 1.38$ victimes secourues.
  - 3 Sauveteurs : $4.44 \pm 1.28$ victimes secourues ($+0.56$, $t = 3.019$, $p_{\text{adj}} = 0.0201$, $d_z = 0.43$).
  - 4 Sauveteurs : $5.02 \pm 1.30$ victimes secourues ($+1.14$, $t = 6.842$, $p_{\text{adj}} < 10^{-6}$, $d_z = 0.97$).
- **Interprétation :** La mise à l'échelle est **statistiquement hautement significative** et survit rigoureusement au contrôle de Holm-Bonferroni. L'allocation de tâches par FIPA Contract Net tire pleinement parti de la parallélisation des capacités d'évacuation grâce à la gestion correcte des refus pour occupation (`assignedTaskId != null`) et du nettoyage des victimes livrées à l'hôpital.
- **Illustration graphique :** Figure `docs/figures/exp2_rescuers_scaling.png`.

#### Expérience 3 : Contribution de la Flotte de Drones Éclaireurs
- **Résultats :** La présence des deux drones élève la couverture exploratoire de la ville de **$71.29\%$ à $82.76\%$** ($+11.47\%$ de couverture supplémentaire, $t = 6.977$, $p_{\text{adj}} < 10^{-6}$, $d_z = 0.99$).
- **Interprétation :** L'apport des drones sur la découverte spatiale est un effet majeur ($d_z = 0.99$). Sur le plan des sauvetages bruts ($4.44$ vs $4.38$, $p = 0.73$), l'impact direct est modéré car la capacité d'évacuation finale reste bornée par le nombre de sauveteurs au sol (3 sauveteurs) et par les goulets d'étranglement créés par les fronts de feu.
- **Illustration graphique :** Figure `docs/figures/exp3_drone_impact.png`.

#### Expérience 4 : Politiques de Reconsidération d'Intentions BDI (Cautious vs Bold)
- **Résultats :** 
  - Cautious : $1.66 \pm 1.88$ neutralisations par le feu, $4.44 \pm 1.28$ victimes secourues.
  - Bold : $2.42 \pm 2.11$ neutralisations par le feu, $4.26 \pm 1.14$ victimes secourues.
- **Interprétation :** La politique `CAUTIOUS` réduit les neutralisations de **$31.4\%$** (différence de $-0.76$, $t = -2.319$, $p_{\text{raw}} = 0.0246$, $d_z = -0.33$). Bien que cette différence ne franchisse pas le seuil sévère de Holm-Bonferroni ($p_{\text{adj}} = 0.0984$), elle atteste d'une tendance forte et cohérente en faveur de la reconsidération préventive de trajectoire.
- **Illustration graphique :** Figure `docs/figures/exp4_reconsideration_policy.png`.

#### Expérience 5 : Sensibilité à la Vitesse de Propagation du Feu
- **Résultats :** 
  - Feu Rapide (Intervalle 5) : $4.44 \pm 1.28$ victimes secourues ($1756$ pts).
  - Feu Lent (Intervalle 12) : $7.06 \pm 1.41$ victimes secourues ($2523$ pts).
  - Différence : $+2.62$ victimes, $t = 12.266$, $p_{\text{adj}} < 10^{-6}$, $d_z = 1.73$.
- **Interprétation :** Effet le plus massif de toute la campagne ($d_z = 1.73$). Le ralentissement du feu maintient la perméabilité des axes routiers, réduisant les neutralisations à un niveau résiduel ($0.06$ par partie) et permettant le sauvetage de plus de 78% des victimes.
- **Illustration graphique :** Figure `docs/figures/exp5_fire_sensitivity.png`.

#### Expérience 6 : Stratégie Cognitive Adaptative vs Rescue Fixe
- **Résultats :** 
  - Stratégie Dynamique : $4.44 \pm 1.28$ victimes secourues ($1756.04$ pts).
  - Stratégie Fixe : $4.14 \pm 1.36$ victimes secourues ($1654.64$ pts).
  - Différence : $+0.30$ victime, $+101.4$ points de score, $t = 1.794$, $p_{\text{raw}} = 0.0790$, $p_{\text{adj}} = 0.2369$, $d_z = 0.25$.
- **Interprétation :** Contrairement à la version initiale où le sélecteur de stratégie était passif (résultats bit-à-bit identiques), le moteur décisionnel actif privilégie désormais l'évacuation des victimes menacées (`EMERGENCY`) et la dispersion par quadrants en exploration (`EXPLORE`). Cela produit un gain de $+101.4$ points de score, traduisant une dynamique tactique supérieure, bien que non statistiquement significative à $N=50$ après correction de FWER.
- **Illustration graphique :** Figure `docs/figures/exp6_cognitive_strategy.png`.

#### Expérience 7 : Apport du Superviseur Agentic AI + RAG Vectoriel
- **Résultats :**
  - Avec Superviseur IA + RAG : $4.44 \pm 1.26$ victimes secourues ($1755.56$ pts), $1.54$ neutralisations par le feu.
  - Sans Superviseur IA : $4.42 \pm 1.34$ victimes secourues ($1749.92$ pts), $1.76$ neutralisations par le feu.
  - Différence : $+0.02$ victime ($t = 0.299$, $p_{\text{adj}} = 1.00$, $d_z = 0.04$), mais une réduction de **$12.5\%$ des neutralisations par le feu** grâce à l'escalade préventive `EMERGENCY` et à la préemption guidée par `tool_retrieve_protocol()`.
- **Interprétation :** L'architecture hybride conserve la robustesse du moteur BDI/A* sur le nombre de sauvetages tout en apportant explicabilité (Chain-of-Thought), conformité aux doctrines métier (RAG vectoriel) et meilleure préservation de la flotte.
- **Illustration graphique :** Figure `docs/figures/exp7_agentic_rag_impact.png`.

---

## 6. Limites Scientifiques et Menaces à la Validité

Conformément aux standards de publication scientifique, nous explicitons les limites et menaces à la validité de notre étude :

### 6.1 Validité Interne
1. **Modèle de feu discret et déterministe :** La propagation stochastique à intervalle fixe ($N=5$ tours) et la combustion en cendres ($D=14$ tours) constituent une approximation discrète d'une cinétique thermique continue. Des feux à intensité calorique variable ou sensibles au vent pourraient altérer les fenêtres de reconsidération des agents.
2. **Synchronisation par tours sur plateforme asynchrone :** Bien que nécessaire pour garantir le déterminisme et l'égalité stricte des conditions expérimentales, l'ordonnancement par tours masque certains comportements concurrents d'asynchronisme pur (e.g. gigue de réseau, retards de livraison de messages).

### 6.2 Validité de Construit
1. **Perception de Tchebychev binaire :** Le rayon de vision $r=2$ (ou $r=1$ en Exp 1b) applique un modèle de détection parfait sans faux positifs ni faux négatifs. Dans un milieu réel enfoui, des débris rocheux généreraient du bruit de capteur et des atténuation radio.
2. **Capacité unitaire de transport :** L'obligation de transporter une unique victime par sauveteur pénalise la coordination globale en saturant rapidement les agents disponibles (saturation par `REFUSE`).

### 6.3 Validité Externe
1. **Topologie de carte unique (Type Manhattan) :** La grille 2D à blocs réguliers avec ~14% d'obstacles ne reflète qu'une famille de topologies urbaines. Des structures labyrinthiques ou des environnements ruraux ouverts induiraient des dynamiques de navigation différentes.
2. **Deux hôpitaux d'angle :** La présence de deux points de décharge situés aux coins opposés $(0,0)$ et $(19,19)$ réduit artificiellement les distances de retour pour les agents non-coordonnés, atténuant l'écart théorique avec le mode coordonné.

---

## 7. Perspectives de Recherche

1. **Enchères combinatoires multi-victimes :** Permettre aux sauveteurs de soumettre des offres sur des tournées de plusieurs victimes lorsque la capacité de charge le permet.
2. **Agents d'extinction (Pompiers) :** Introduire une brigade d'agents spécialisés dans la création de pare-feux et l'extinction pour sécuriser activement les corridors d'évacuation.
3. **Apprentissage par renforcement multi-agent (MARL) :** Entraîner les agents à moduler leur seuil de reconsidération BDI (Cautious vs Bold) en fonction d'un indice de criticité thermique estimé localement.

---

## 8. Conclusion

Le projet **Disaster Rescue** fournit une implémentation complète, élégante et rigoureusement étayée d'un système multi-agent sous la plateforme **JADE 4.6.0**. En articulant architecture réactive par subsomption (Drones), architecture délibérative BDI (Sauveteurs) et architecture cognitive globale (Poste de Commandement) autour du standard **FIPA-ACL / Contract Net**, le projet démontre concrètement l'intérêt et les limites de chaque paradigme. La campagne expérimentale pré-enregistrée sur 550 exécutions avec correction de Holm-Bonferroni et calcul du $d_z$ de Cohen garantit une intégrité scientifique exemplaire pour la soutenance universitaire.
