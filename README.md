# RaindanceMC/endcycle

- **`endcycle-module`**: Rain's Flexible Modules, End Cycle. Once a month the End starts over: the main island is rebuilt from the world's seed (end gateway frames kept), every dragon egg from the month before vanishes wherever it is, and the dragon returns with its respawn sequence and lays a new egg.
- **`endcycle-standalone`**: Rain's End Cycle as a plugin of its own.

Default: first Saturday of the month, 18:00 German time, island radius 160. `/endcycle` shows the next date, `/endcycle reset confirm` starts it by hand.

Part of [RaindanceMC](https://github.com/RaindanceMC); built on RainsCore and the shared parent in `framework`.

## Build

```
mvn clean install
```

Needs Java 25 and read access to `packages.tstieh.de`. The real-server check is `EndCycleScenarioTest` in `RaindanceMC/e2e`.
