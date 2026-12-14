# 0034. Deployments share identical windows

- **Status:** Accepted
- **Date:** 2026-12-14
- **Issues:** #112
- **Amends:** [0029](0029-models-declare-their-windows-and-the-engine-keeps-what-they-need.md)

## Context

[0029](0029-models-declare-their-windows-and-the-engine-keeps-what-they-need.md) gives every window its own copies of its events, even when two deployments declare the same window on the same instrument and kind of event. It accepted the cost because it was only memory, and only for large windows declared more than once.

Once deployments are written in configuration, that case is the normal one: the same model deployed twice with different parameters, or several models on the last trades of one instrument. Each copy also costs time, since every event is copied into every window, on the hot path.

## Decision

- **Deployments that declare the same window on the same instrument and kind of event share it.** The same window means an equal `WindowDefinition`: the same type, size and slide.
- The evaluator finds them at startup: for each input of each deployment it reuses the window if there is one, and creates it otherwise.
- When a shared window fires, its deployments run one after the other, in the order in which they are configured, on the evaluator thread.
- **Only identical windows are shared.** A window of 100 events and one of 20 on the same trades keep their own copies, as 0029 says.

## Consequences

- An event is copied once per distinct window, whatever the number of deployments that read it.
- Windows stay independent of each other, which is what 0029 wanted from not sharing: none depends on the size of another, or on a common store.
- Deployments now see the same objects, so one that changed them would change them for the others. The events are read-only interfaces, but the array that holds them is a plain Java array: built-in models, which are our own code, must not write to it. Python models will not receive it, since each evaluation request carries its own copy of the window (0029).
- A deployment added while the engine runs (Phase 3) may join a window that is already full, and fire at once. A window can be dropped only when its last deployment goes.

## Alternatives considered

- **A window per deployment,** as 0029 decided. Nothing is shared, but each event is copied again for every deployment, on the hot path, for data that is identical.
- **One store per instrument and kind, with windows as positions over it.** It would share every event, but 0029 discarded it because every window would depend on the store and on the others, and that has not changed.
