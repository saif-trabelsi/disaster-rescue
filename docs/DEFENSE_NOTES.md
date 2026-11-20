# Notes de Soutenance Orale (FAQ d'Examen - 12 Questions Clés)
**Projet :** Disaster Rescue - Système Multi-Agent JADE (Java 17)  
**Cours :** Intelligence et Architectures d'Agents  

Ce document synthétise les **12 questions d'examen incontournables** posées par le jury ou le professeur, avec des réponses directes, concises, rigoureuses et étayées par nos preuves statistiques ($N = 50$ graines, tests appariés de Student).

---

### Question 1 : Pourquoi avoir implémenté une synchronisation par tours alors que JADE est nativement asynchrone ?
> **Réponse concise :**  
> JADE repose sur la concurrence préemptive des threads de l'OS. Dans une simulation physique discrète (automate cellulaire avec feu et déplacements), l'asynchronisme pur introduit un non-déterminisme d'ordonnancement : la même graine produirait des résultats divergents selon la charge CPU ou le système d'exploitation hôte.  
> Nous avons conçu un protocole synchrone élégant orchestré par `EnvironmentAgent` : au tour $T$, l'arbitre envoie les perceptions (`INFORM`), attend les requêtes d'actions (`REQUEST`), puis résout les actions dans un ordre alphabétique fixe avant de propager l'environnement. Cela préserve la nature distribuée de JADE tout en garantissant un déterminisme scientifique absolu et une reproductibilité parfaite.

---

### Question 2 : En quoi la politique de reconsidération d'intention (Cautious vs Bold) influence-t-elle la survie des sauveteurs ?
> **Réponse concise :**  
> L'architecture BDI impose un compromis formel entre l'obstination (*commitment*) et la réactivité :
> - L'agent **Bold** ne reconsidère son plan que si sa prochaine case immédiate est bloquée. Il économise du temps de calcul mais s'engage dans des ruelles sur le point d'être encerclées par le feu.
> - L'agent **Cautious** inspecte tout son chemin A* restant. Dès qu'un feu apparaît sur la trajectoire ou à distance 1, il rompt son intention et recalcule un contournement sécurisé.
> Nos résultats empiriques sur 50 graines montrent que la politique Cautious réduit les neutralisations par le feu de 31.4% (1.66 vs 2.42 sauveteurs neutralisés, $t = -2.319$, $p_{\text{raw}} = 0.0246$, $d_z = -0.33$). Après correction conservative de Holm-Bonferroni ($p_{\text{adj}} = 0.0984$), cela est documenté comme une tendance marquée en faveur de la sécurité sans altérer le taux de sauvetage (4.44 vs 4.26).

---

### Question 3 : Quelle est la différence fondamentale entre l'architecture réactive des drones et cognitive du poste de commandement ?
> **Réponse concise :**  
> - **Le drone est purement réactif (Subsomption de Brooks) :** Il n'a aucune mémoire de la carte, aucune représentation symbolique du temps ni planificateur de trajectoire. Il applique une table de règles réflexes ordonnée (`Éviter feu > Éviter obstacles > Explorer frontière > Aléatoire`).
> - **Le centre de commandement est cognitif :** Il possède un modèle mental persistant de la ville synthétisant les alertes de tous les agents, un modèle de vieillissement des feux, une heuristique d'urgence mathématique et un sélecteur de stratégie macro (`EXPLORE`, `RESCUE`, `EMERGENCY`). Il raisonne globalement et alloue les tâches par enchères.

---

### Question 4 : Pourquoi utiliser le protocole Contract Net (FIPA-CNET) plutôt qu'une affectation centralisée naïve ?
> **Réponse concise :**  
> Une affectation centralisée naïve (ex. affecter arbitrairement la victime au sauveteur le plus proche à vol d'oiseau) ignore l'état interne réel des agents (victime déjà portée, immobilisation) et la topologie du terrain (murs, feux infranchissables).  
> Le modèle retenu est celui d'un **commissaire-priseur centralisé avec enchères décentralisées** (*centralized auctioneer, decentralized bidding*) :
> 1. Le poste de commandement centralise l'ordonnancement des appels d'offres (`CFP`) selon l'urgence.
> 2. Chaque sauveteur calcule localement son offre (`PROPOSE`) basée sur son chemin A* réel et le danger thermique, ou émet un refus (`REFUSE`) s'il est déjà sous contrat (`assignedTaskId != null`), préservant strictement l'encapsulation multi-agent.

---

### Question 5 : Comment le Directory Facilitator (DF) intervient-il dans la découverte dynamique des agents ?
> **Réponse concise :**  
> Le DF joue le rôle de service d'annuaire (pages jaunes) FIPA standard. À l'initialisation (`setup()`), chaque agent s'enregistre auprès du DF avec son type de service (`drone`, `rescuer`, `command`).  
> Lors de l'émission d'un appel d'offres Contract Net, le centre de commandement interroge dynamiquement le DF (`searchService("rescuer")`) pour obtenir la liste des AID des sauveteurs enregistrés. Cela découple totalement les agents : de nouveaux sauveteurs peuvent rejoindre la plateforme à chaud sans modifier le code du centre de commandement.

---

### Question 6 : Comment avez-vous garanti la stricte reproductibilité des simulations ?
> **Réponse concise :**  
> Nous avons verrouillé quatre sources d'aléas :
> 1. Initialisation de générateurs `java.util.Random` avec une graine explicite pour la génération du monde et la propagation du feu.
> 2. Tri déterministe des feux actifs avant propagation.
> 3. Ordre de dépouillement et de résolution des actions d'agents trié par ordre alphabétique strict de leurs noms.
> 4. Test unitaire JUnit `ReproducibilityTest` qui exécute deux simulations complètes avec la même graine et vérifie l'égalité exacte tour par tour du nombre de victimes secourues, du score, des neutralisations et des messages.

---

### Question 7 : Comment l'heuristique d'urgence des victimes est-elle calculée dans le modèle cognitif ?
> **Réponse concise :**  
> Pour chaque victime connue $v$, son score d'urgence est calculé par la formule paramétrable :
> $$U(v) = 50.0 + \frac{200.0}{\text{dist}(v, \text{feu\_le\_plus\_proche}) + 0.5}$$
> Si le feu est à distance $\le 2$, le score d'urgence s'envole, ce qui fait basculer la stratégie du poste de commandement en mode `EMERGENCY` et déclenche immédiatement un Contract Net prioritaire pour sauver cette victime avant qu'elle ne soit incinérée.

---

### Question 8 : Pourquoi JADE plutôt qu'un système basé sur des LLM (LangChain/LangGraph) pour ce problème ?
> **Réponse concise :**  
> Pour un problème spatio-temporel fermé nécessitant de la réactivité temps réel :
> 1. **Latence :** Une simulation de 200 tours sous JADE s'exécute en 25 millisecondes en local, contre plusieurs minutes et des centaines d'appels API payants avec des LLM.
> 2. **Déterminisme et formalisme :** Les LLM souffrent d'hallucinations et de non-déterminisme, violant facilement les règles physiques de déplacement. JADE garantit le respect strict des règles et des standards FIPA.
> 3. **Indépendance :** Le projet tourne 100% hors-ligne, sans dépendance externe ni risque de saturation de quota.

---

### Question 9 : Comment évite-t-on le blocage de l'interface graphique Swing par les threads d'agents JADE ?
> **Réponse concise :**  
> Nous avons séparé les threads JADE et le thread Swing Event Dispatch Thread (EDT) via un modèle de **Snapshot immuable** et un bus d'événements thread-safe `SimulationEventManager`.  
> L'arbitre `EnvironmentAgent` publie à chaque tour un objet `SimulationSnapshot` (contenant l'état complet du monde et des agents sous forme immuable). L'interface Swing consomme ces instantanés via `SwingUtilities.invokeLater()`. Ainsi, même à 60 FPS ou en exécution accélérée, les threads d'agents ne sont jamais ralentis par le rendu graphique. De plus, ces snapshots alimentent le `ReplayBuffer`, permettant un retour en arrière instantané (scrubbing).

---

### Question 10 : Que révèlent les résultats de l'étude d'ablation sans communication (Exp 1 & Exp 1b) ?
> **Réponse concise :**  
> L'étude d'ablation sur la grille 20x20 standard montre une **équivalence statistique** entre le mode avec communication et le mode sans communication (4.44 vs 4.48 victimes secourues, $\Delta = -0.04$, $t = -0.222$, $p_{\text{adj}} = 0.8256$, $d_z = -0.03$).  
> - **Cause fondamentale :** Dans une grille 20x20 avec 2 hôpitaux d'angle, des agents BDI explorant localement les frontières (`EXPLORE_IDLE`) découvrent les victimes sur leur passage et les sauvent immédiatement. La coordination centralisée subit une latence découverte-départ plus élevée (9.56 tours vs 7.28 tours) car les sauveteurs doivent traverser la carte pour honorer les contrats décernés, et reçoivent de nombreux refus (`REFUSE`) lorsque la flotte est occupée.
> - **Benchmark sous rareté d'information (Exp 1b : 30x30, rayon $r=1$, 2 sauveteurs) :** Lorsque la perception est restreinte et la carte agrandie, la communication montre un avantage numérique net (+0.16 victime, +90 points de score, délai d'évacuation ramené de 90.1 à 64.4 tours). À $N=50$, cette différence reste une tendance positive ($p_{\text{adj}} = 0.543$). La communication devient donc d'autant plus bénéfique que l'information spatiale est rare.

---

### Question 11 : Pourquoi l'Expérience 2 (taille de l'équipe de sauveteurs 2 vs 3 vs 4) affichait-elle initialement des résultats identiques et comment l'avez-vous résolu ?
> **Réponse concise :**  
> L'investigation a révélé deux anomalies majeures dans le code initial :
> 1. **Absence de vérification d'assignation active dans `computeBid` :** Un sauveteur déjà en route vers une victime ne refusait pas les nouveaux appels d'offres (`CFP`). Le même sauveteur remportait donc continuellement toutes les enchères, écrasant sa tâche précédente, tandis que les autres sauveteurs restaient inoccupés.
> 2. **Persistance des victimes après dépôt :** Lorsqu'un sauveteur déposait une victime à l'hôpital, celle-ci n'était pas retirée de sa base de croyances `knownVictims`. Le sauveteur retournait donc immédiatement à l'ancienne position de la victime secourue pour tenter de la "re-sauver" indéfiniment.
> 
> **La correction :**
> - Nous avons conditionné l'éligibilité d'une offre au fait que le sauveteur ne soit ni immobilisé, ni porteur, ni déjà sous contrat (`beliefs.getAssignedTaskId() == null`).
> - Nous avons nettoyé les croyances lors du `DROP` à l'hôpital.
> - **Preuve empirique ($N = 50$, graines 1001..1050) :** Le nombre de victimes secourues passe de **3.88** (2 sauveteurs) à **4.44** (3 sauveteurs, $+0.56$, $p_{\text{adj}} = 0.0201$, $d_z = 0.43$) puis **5.02** (4 sauveteurs, $+1.14$, $p_{\text{adj}} < 10^{-6}$, $d_z = 0.97$). La mise à l'échelle est confirmée avec un effet large et statistiquement indiscutable.

---

### Question 12 : Pourquoi avoir introduit la notion de "Cendres" (Ashes) dans le modèle de feu et comment cela transforme-t-il la dynamique du problème ?
> **Réponse concise :**  
> Dans le modèle initial sans extinction, le feu s'accumulait indéfiniment : vers le tour 50, la moitié de la carte était calcinée, coupant définitivement l'accès aux victimes restantes et bloquant les sauveteurs dans des culs-de-sac permanents.  
> L'introduction des `ASHES` (après une durée de combustion de 14 tours) transforme le feu en un **front d'avancée dynamique** :
> 1. Les cases consumées deviennent des cendres ininflammables mais **praticables et sûres** pour les sauveteurs.
> 2. Cela permet aux agents de contourner le front de flammes par l'arrière et de secourir des zones précédemment inaccessibles.
> 3. Couplé à notre paramétrage calibré sur 30 graines (intervalle de propagation = 5 tours, probabilité = 0.45, 4 feux initiaux), le taux moyen de sauvetage se situe exactement dans la fourchette cible requise de **3 à 6 victimes sur 9** (moyenne : 4.44/9.0), offrant une dynamique équilibrée entre tragédie et réussite de sauvetage.

---

### Question 13 : Comment qualifiez-vous l'architecture d'allocation des tâches : centralisée, décentralisée ou hybride ?
> **Réponse concise :**  
> Il s'agit d'une architecture **hybride à commissaire-priseur centralisé et enchères décentralisées** (*centralized auctioneer, decentralized bidding*).  
> Le poste de commandement joue le rôle d'arbitre et de commissaire-priseur FIPA Contract Net (évaluation des urgences globales, émission des appels d'offres `CFP`, attribution finale `ACCEPT_PROPOSAL`), tandis que chaque sauveteur résout de façon autonome et décentralisée l'évaluation de son coût réel via son propre planificateur A* sous contrainte de feu et de charge.

---

### Question 14 : Pourquoi avoir appliqué la correction de Holm-Bonferroni et qu'apporte-t-elle à la validité scientifique du projet ?
> **Réponse concise :**  
> Lorsque l'on effectue 8 tests statistiques simultanés au seuil nominal $\alpha = 0.05$, la probabilité d'au moins un faux positif (taux d'erreur par famille, FWER) s'élève à $1 - (1 - 0.05)^8 \approx 33.7\%$.  
> La méthode séquentielle descendante de **Holm-Bonferroni** contrôle rigoureusement le FWER sans la sur-pénalisation excessive de Bonferroni classique.  
> Elle sépare les effets indiscutables (mise à l'échelle des sauveteurs $p_{\text{adj}} < 10^{-6}$, apport exploratoire des drones $p_{\text{adj}} < 10^{-6}$, sensibilité au feu $p_{\text{adj}} < 10^{-6}$) des simples tendances observationnelles (politique Cautious $p_{\text{raw}} = 0.025 \to p_{\text{adj}} = 0.098$, stratégie cognitive $p_{\text{raw}} = 0.079 \to p_{\text{adj}} = 0.237$), garantissant une honnêteté intellectuelle et méthodologique absolue.

---

### Question 15 : Comment avez-vous intégré les LLMs et l'Agentic AI dans JADE et quel est l'apport concret de cette intégration ?
> **Réponse concise :**  
> Nous avons conçu une **architecture hybride d'agents** distinguant deux niveaux d'abstraction :
> 1. **Niveau opérationnel / Micro-exécution (JADE pur) :** Les drones réactifs et les sauveteurs BDI résolvent les déplacements, l'évitement d'obstacles et le chemin A* en moins d'une milliseconde avec un déterminisme mathématique strict.
> 2. **Niveau cognitif supérieur / Superviseur Agentique (`TacticalAdvisorAgent`) :** Un agent JADE enregistré auprès du Directory Facilitator communique par messages `FIPA-ACL REQUEST`/`INFORM` avec le poste de commandement. Il intègre un moteur agentique (`LlmAgenticEngine`) doté d'une chaîne de pensée (*Chain-of-Thought*) et de cinq outils autonomes (*Tool Calling* : calcul du front de flammes, détection des victimes en péril thermique, audit de disponibilité de la flotte).
> 
> **L'apport fondamental :** Le LLM n'est pas utilisé là où il est mauvais (calcul de coordonnées ou boucles à 60 FPS), mais là où il excelle : **l'arbitrage tactique de crise et la synthèse en langage naturel**. De plus, le système supporte une triple exécution (moteur déterministe hors-ligne pour la soutenance sans Wi-Fi, serveur local Ollama libre, ou API distante avec repli automatique en cas de panne réseau).
