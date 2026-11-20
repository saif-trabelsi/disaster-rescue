# Guide d'Interprétation Rapide de l'Interface Graphique (GUI Guide)
**Projet :** Disaster Rescue - Système Multi-Agent JADE (Java 17)

Ce guide permet à tout examinateur ou utilisateur de comprendre l'intégralité de la simulation en **moins de 10 secondes** lors d'une démonstration en direct.

---

## 1. Vue d'Ensemble en 10 Secondes

L'interface se divise en trois zones fondamentales :
1. **La Barre de Contrôle Supérieure (Nord) :** Commandes de lecture (Play/Pause, Pas à pas, Vitesse, Replay temporel, Graines, Brouillard de guerre, Thème Sombre/Clair, Démo Guidée).
2. **La Grille Dynamique 20x20 (Centre) :** Rendu Java2D à 60 FPS avec interpolation fluide des mouvements, feux animés, cendres et chemins prévisionnels A*.
3. **Le Panneau d'Inspection Latéral Réactif (Est) :** Agencé de façon optimisée pour toutes les résolutions (1280x800, 1400x835 et 1920x1080) sans défilement vertical :
   - **Haut (Nord) :** KPIs de mission permanents (Sauvés/Perdus, Score, % Exploré cumulé) et Badge de Stratégie Cognitive (`EXPLORE`, `RESCUE`, `EMERGENCY`).
   - **Centre :** Onglets de détails (`JTabbedPane`) alternant entre :
     1. *Victimes & Urgence* (table dynamique cliquable avec distance feu et priorité),
     2. *Roster Équipe* (Poste de commandement avec stratégie active, Sauveteurs BDI affichant leur tâche exacte ex. *"Moving to rescue Victim #3"*, Drones),
     3. *Contract Net Live* (dernière enchère complétée ou en cours avec offres des sauveteurs),
     4. *🤖 Conseiller IA (Agentic Copilot)* (superviseur agentique affichant le Chain-of-Thought, les outils appelés et un bouton d'audit interactif).
   - **Bas (Sud) :** Journal d'Événements Permanent et Messages FIPA-ACL avec puces de filtrage (Tous, Alertes, Enchères, Déplacements) et bascule vers les trames ACL brutes.

```
+-------------------------------------------------------------------------------------------------------+
|  [▶️ Play/Pause] [⏮️/⏭️ Pas] [Curseur Vitesse] [Graine] [Brouillard] [A* Overlay] [Démo] [❓ Guide]  |
+-------------------------------------------------------------------+-----------------------------------+
|                                                                   | 1. KPIs & Stratégie Cognitive     |
|                                                                   |    [STRATÉGIE: RESCUE / EMERGENCY]|
|                                                                   | +-------------------------------+ |
|                   GRILLE DE VILLE 20x20                           | | Onglets : Victimes | Roster   | |
|             (Rendu Java2D 60 FPS & Animations)                    | |           | Contract Net Live | |
|                                                                   | +-------------------------------+ |
|                                                                   | 2. JOURNAL FIPA-ACL PERMANENT     |
|                                                                   |    [Filtres] [x] ACL Brutes       |
+-------------------------------------------------------------------+-----------------------------------+
|  [=== Curseur Chronologique Scrubber (Replay) ===] | Statut: Tour T/Max | Sauvés X/9 | Score Z | ...  |
|  LÉGENDE COMPACTE 2 LIGNES : H1/H2 Hôpital | Murs | Feu | Cendres | Alerte Propagation | Victimes...  |
+-------------------------------------------------------------------------------------------------------+
```

---

## 2. Guide Visuel des Entités et Symboles (Légende Accessible)

La simulation utilise des **formes et symboles distincts** (indépendants des couleurs pour les personnes daltoniennes) :

| Entité | Symbole Visuel | Rôle et Comportement |
| :--- | :--- | :--- |
| **Hôpital (H1, H2)** | Case verte avec **croix blanche** et mention `H1` (haut-gauche) ou `H2` (bas-droite) | Point de départ des agents et zone de dépôt sécurisée pour sauver les victimes. |
| **Gravats / Mur** | Case sombre texturée avec **hachures diagonales** | Obstacle infranchissable causé par le séisme. Contourné par A*. |
| **Feu Actif** | Case rouge-orangée avec **animation de flamme vacillante** | Danger mortel : immobilise les sauveteurs pendant 4 tours (fait chuter la victime portée) et incinère les victimes. |
| **Cendres (Ashes)** | Case gris-brun avec **points de suie** | Terrain consumé après 14 tours de feu. **Non-inflammable et totalement praticable** (crée un front d'avancée réaliste). |
| **Hachure d'Alerte** | Bordure orange pointillée avec diagonale d'alerte | Indique que le feu va se propager sur cette case au tour suivant. |
| **Victime Découverte** | Disque jaune avec **silhouette humaine** | Blessé repéré attendant les secours. Entouré d'un cercle de couleur lors de son assignation. |
| **Victime Menacée** | Disque jaune avec **halo rouge clignotant** et badge **"!"** | Victime ayant un feu à distance $\le 1$. Priorité absolue d'évacuation ! |
| **Victime Secourue** | Coche verte brillante | Déposée avec succès à l'hôpital (+100 pts + bonus de vitesse). |
| **Victime Perdue** | **Croix rouge sombre "X"** | Victime atteinte par le feu avant l'arrivée des secours. |
| **Sauveteur (BDI)** | Véhicule de secours avec **couleur propre** (`R1` Bleu, `R2` Violet, `R3` Sarcelle, `R4` Orange) | Agent BDI autonome calculant des chemins de moindre risque A* et participant aux enchères. |
| **Drone (Réactif)** | Quadricoptère avec **croix rotative** (`D1`, `D2`) | Agent réactif rapide survolant la ville pour localiser blessés et feux. |

### Badges d'État des Sauveteurs
Au-dessus de chaque camion de secours apparaît un badge lettré indiquant son intention BDI actuelle :
- `[E]` : **Exploring** (Sauveteur inoccupé explorant une zone frontière).
- `[M]` : **Moving** (En route vers la victime assignée).
- `[P]` : **Picking up** (En train de charger la victime à bord).
- `[C]` : **Carrying** (Transport de la victime vers l'hôpital le plus proche).
- `[D3]` : **Disabled** (Immobilisé par le feu, avec décompte des tours restants).

---

## 3. Comment Observer le Raisonnement des Agents

### A. L'Architecture Cognitive du Poste de Commandement
Regardez le badge de stratégie dans la carte 2 du panneau latéral :
- **`[EXPLORE]` (Bleu) :** Aucune victime non assignée n'est connue. Les drones et sauveteurs inoccupés quadrillent le terrain.
- **`[RESCUE]` (Orange) :** Au moins une victime a été découverte et attend d'être secourue. Des appels d'offres Contract Net sont lancés.
- **`[EMERGENCY]` (Rouge Clignotant) :** Le feu est à moins de 2 cases d'une victime non secourue. L'urgence s'envole mathématiquement :
  $$U(v) = 50.0 + \frac{200.0}{\text{dist}(v, \text{feu}) + 0.5}$$
  Une réaffectation d'urgence est déclenchée.

### B. Le Protocole Contract Net (FIPA-CNET) en Direct
Dans la carte 5 ("Contract Net Live Auction") :
1. Le centre émet un appel d'offres `CFP` pour une victime $v$.
2. Chaque sauveteur calcule son chemin A*, évalue le surcoût de danger lié au feu et répond par `PROPOSE` (avec son coût estimé) ou `REFUSE` (s'il est déjà occupé ou bloqué).
3. Le centre sélectionne l'offre la plus rapide et décerne la tâche par `ACCEPT_PROPOSAL`. Les autres reçoivent `REJECT_PROPOSAL`.
4. Le gagnant s'engage dans son intention et sa trajectoire A* en pointillés apparaît sur la grille.

### C. La Reconsidération d'Intention BDI (Cautious vs Bold)
- En mode **Cautious**, si le feu se propage sur ou à proximité immédiate de la trajectoire prévue d'un sauveteur, vous verrez sa ligne en pointillés **se recalculer instantanément** pour contourner le brasier.
- En mode **Bold**, le sauveteur ne dévie que si la case immédiatement devant lui est devenue physiquement bloquée.

### D. Le Conseiller IA et Superviseur Agentique en Direct
Dans le 4ème onglet (« 🤖 Conseiller IA ») :
1. **Compte-Rendu Opérationnel en Langage Naturel :** Synthétise en temps réel la gravité de la crise (ex: alertes feux, victimes sous menace thermique, recommandations d'action).
2. **Raisonnement Agentique & Outils Appelés (Chain-of-Thought) :** Visualiseur console affichant en vert émeraude le cheminement de pensée étape par étape et les appels d'outils autonomes (`tool_get_threatened_victims()`, `tool_analyze_fire_front()`, `tool_evaluate_rescuers()`, `tool_recommend_strategy()`).
3. **Bouton d'Audit Interactif (« ⚡ Consulter le Conseiller IA ») :** À tout moment (en cours de jeu ou en pause), cliquez sur ce bouton pour déclencher une consultation agentique en direct sur l'état instantané de la ville !

---

## 4. Fonctionnalités Interactives Clés

1. **Replay Temporel Instantané (Timeline Scrubber) :**  
   Faites glisser le curseur en bas de l'écran pour remonter dans le temps tour par tour. L'état exact du monde, des agents et des scores est restitué grâce aux `SimulationSnapshot` immuables.
2. **Trois Modes de Brouillard de Guerre :**  
   - *Ground Truth* : Tout le terrain est visible (idéal pour l'évaluation globale).
   - *Command Center* : Affiche uniquement les cases explorées et mémorisées par le poste de commandement.
   - *Selected Agent* : Révèle uniquement le cône de vision (rayon 2) de l'agent sélectionné.
3. **Survol et Inspection (Hover Tooltip) :**  
   Passez votre souris sur n'importe quelle case pour inspecter ses coordonnées, son type, l'âge du feu, les victimes présentes et les agents qui l'observent.
4. **Démo Guidée Automatique :**  
   Cliquez sur le bouton **"🎬 Guided Demo"** pour lancer un scénario prédéfini (graine 1001) avec auto-pause sur les moments architecturaux critiques.
5. **Raccourcis Clavier :**  
   - `Espace` : Pause / Reprise.
   - `Flèche Droite` / `Flèche Gauche` : Pas en avant / Pas en arrière (Replay).
   - `F` : Basculer le mode de brouillard de guerre.
   - `T` : Basculer entre Thème Sombre et Thème Clair.
   - `R` : Redémarrer la graine actuelle.
   - `H` : Ouvrir la boîte d'aide rapide.
