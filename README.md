# PrimeWorldCombat
Custom combat tag plugin for PRIMEWORLD.

- Target server: Paper 1.16.5
- Build runner: Java 17 (plugin bytecode targets Java 8)
- No CombatLogX or BlueSlimeCore dependency

GitHub Actions builds automatically on push, or manually via Actions -> Build PrimeWorldCombat -> Run workflow.

Download the PrimeWorldCombat artifact from a successful workflow run. Upload PrimeWorldCombat.jar to the server's plugins folder and restart.

Admin command: /pwcombat reload

Default behavior: 30-second combat tag refreshed on player hits, BossBar countdown, ordinary chat and configured private-message commands allowed, ender chests blocked, normal chests and elytra allowed, ender pearls allowed, other teleports blocked, logout during combat causes player death.