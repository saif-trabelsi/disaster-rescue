# Crisis Playbook — Search & Rescue Operational Doctrines (SAR)

## [DOC-1] Thermal Threat & Emergency Preemption
When one or more unrescued victims are within Manhattan distance <= 2 of an active fire cell, thermal danger is imminent. The Command Center must switch immediately to EMERGENCY strategy, raise victim urgency, and prioritize threatened victims over safe targets. Idle or non-carrying rescuers should be redirected to the closest threatened victim.

## [DOC-2] Fire Wavefront & Ash Corridor Dynamics
Active fire cells spread probabilistically every 5 turns and burn out completely after 14 turns into traversable, non-reigniting ASHES. Rescuers must never plan paths through active FIRE tiles, but can safely traverse ASHES tiles once burned out to reach previously blocked sectors.

## [DOC-3] Contract Net Congestion & Busy-State Discipline
Centralized FIPA Contract Net auctions can suffer transit latency and high REFUSE rates when all rescuers are committed. Rescuers already carrying a victim or assigned to an active mission must strictly refuse new CFPs so auction awards match true availability and avoid duplicate pursuits.

## [DOC-4] Quadrant Dispersion During Exploration
When no unassigned victims are known (EXPLORE strategy), idle rescuers and reactive drones must disperse toward unexplored map quadrants and frontier boundaries rather than clustering around hospitals. Rapid frontier discovery reduces time-to-first-rescue in sparse environments.

## [DOC-5] Intention Reconsideration & Path Safety
Under the CAUTIOUS BDI policy, rescuers reconsider and recompute their A* path whenever new fire appears on or adjacent to their planned route, reducing fire neutralization penalties compared to BOLD persistence. Rescuers disabled by fire drop carried victims and remain immobilized for 4 turns.

## [DOC-6] Hospital Drop-Off & Evacuation Priority
Rescuers carry at most one victim at a time and must evacuate directly to the nearest reachable hospital (corners (0,0) or (19,19), immune to fire). Clearing delivered tasks immediately restores rescuer capacity for the next Contract Net round.
