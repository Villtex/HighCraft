---
name: flaky-tests
description: "A game test that fails only sometimes, or only together with others: how to catch it and the causes found so far (clock, neighbours, light, leftovers). Read before running a failed test again."
---

# Tests that fail now and then

Never repeat until it is green. Every one so far had a cause, two of them were faults of the mod.

## Catching it

1. Alone: `-Ptests='highcraft_gametest:<class>_<method>'`, then with its class (`<class>_*`), then all. Fails only together: neighbours or order.
2. Put the state into the message of the assertion (activity, position, inventory, `getOverworldClockTime()`, blocks), then loop:

```bash
f=0; for i in $(seq 1 25); do CI=true ./gradlew runGameTest --rerun -Ptests='highcraft_gametest:plantation_tests_*' > t.log 2>&1
  o=$(grep -E '    - high|error:' t.log | cut -c60-900); [ -n "$o" ] && { echo "$o"; f=$((f+1)); }; [ $f -ge 2 ] && break; done; echo "$f failures in $i runs"
```

   About 20 seconds each. Do not write `grep .. | cut .. && f=..`: `cut` always succeeds.
3. Prove the cause: force it (rain, evening, a neighbour) and see the **same** message, before repairing.
4. After the repair as many runs as it took to fail, times three. 1 failure in 7 needs 20 clean runs.

## Causes found

| Seen | Cause | Instead |
|---|---|---|
| villager does nothing, its activity is `idle` | **the clock runs on while the server waits for the chunks of a batch**, thousands of ticks; the `environment` sets it only before | set it in the test itself: `PlantationTests.morning(helper)` |
| solar panel makes 4 instead of 10, a rack in the open does not dry | it began to rain in the test world, the weather goes on during the same waiting | `environment = "highcraft_gametest:clear_sky"`, 100 ticks more for a shower to pass |
| grower does not bring the harvest home | wants to the field of the test next to it and cannot get there | one environment (batch) per test |
| crops pop off in the dark | light of the last template is still there in the same tick, worked out later | pause of some ticks, wait for the condition |
| a test that waits for light (`darkCask`) runs out of time, once, with a client test running beside it | probably the light of two huge templates in the same batch (not proven; 6 clean runs under load since the villa is placed only once) | place a big template once, check everything in that one test |
| `qualityFollowsConditions` runs out of its 100 ticks, once, in the first run after a fresh compile | probably the same (waits for sky light 0 in a stone box; not proven, 9 clean runs after it) | - |
| villagers of a neighbour are shot | pillagers of a template stay behind | discard them in the same tick (`checkGuards`) |
| old value of the config | `build/run/gameTest/config` stays | delete it after changing a default |
| the order of two listeners | fault of the mod | repair the mod |

Commands as a check: first on a case with a known answer. `execute if predicate` with light and `if biome` in chunks that are not loaded answer "Test failed" in any case; measure in Java instead (`mushroomGrottoIsLit`
measures the inside of the rock as well, which has to be dark).
