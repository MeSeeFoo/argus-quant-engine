# 0035. Each model chooses what happens to an output that cannot be published

- **Status:** Accepted
- **Date:** 2026-12-14
- **Issues:** #112, #113, #114, #165
- **Amends:** [0005](0005-the-engine-never-blocks-on-kafka.md), [0018](0018-output-policy-of-the-durable-path.md)

## Context

[0018](0018-output-policy-of-the-durable-path.md) says what goes to each path: every output to Aeron, and to Kafka every alert and the conflated indicator values. It does not say what happens when a publisher cannot take an output: an Aeron publication with no room or no subscriber, or a full ring to the Kafka sender. The evaluator must never wait for it ([0005](0005-the-engine-never-blocks-on-kafka.md)).

Whether a late output is still worth something depends on the model. A mid price from a second ago is worth nothing; an alert usually still is, but not always.

## Decision

- **A publisher never blocks and never throws.** It returns `false` when it could not take the output, and counts and logs the reason itself, since only it knows.
- **Each model declares what the engine does then,** in its `ModelConfiguration`, and alert rules choose like any other model:

  | Policy | What happens to a refused output |
  | :--- | :--- |
  | `DROP` (the default) | It is lost for that publisher |
  | `RETRY_WITH_NEXT_PUBLISHING` | A copy waits, and is tried again the next time the deployment produces an output, before the new one |

- **Each publisher fails on its own.** What one refused waits only for it, and is never published again to the others.
- **Order is kept.** While an older output waits for a publisher, newer ones wait behind it.
- **What waits is bounded.** Each deployment keeps up to `output-retry-buffer-size` copies per publisher (64 by default), allocated at startup. When they are full, the oldest is dropped and counted.

## Consequences

- **Publishing is best effort, alerts included.** This amends 0018, whose "every output" and "every one" say what the engine tries to publish, not what is guaranteed to arrive. Alerts are never conflated, but one can be lost: with `DROP` as soon as a publisher refuses it, and with the retry if the buffer fills up or the engine stops.
- **A full ring no longer always means a lost output.** 0005 drops and counts what does not fit in the ring to the Kafka sender; now a model may have it retried. The rest of 0005 stands: the evaluator never waits, and what waits is bounded.
- An output a publisher can never accept, such as one too large for its transport, would hold back every later one of a deployment that retries, until newer ones push it out. `false` does not tell "not now" from "never", so each adapter must settle it when it is built (#113, #114).
- A rule whose alerts must be auditable has to choose the retry. It matters most with `EDGE` and `HYSTERESIS` ([0033](0033-the-engine-owns-what-a-model-produces.md)): a dropped alert is not raised again until its condition clears and holds again.
- The retry waits for the model's next output, which for an alert rule may take hours. Retrying sooner, on the evaluator's own cycle, is left for #165.
- A lost alert can still be found by replaying the archived ticks: models are deterministic and run on event time ([0017](0017-multi-instrument-models-and-event-time.md)).
- The policy covers what a publisher refuses, not what its transport loses after accepting it. That is the job of each adapter.

## Alternatives considered

- **Alerts always retry.** Closer to what 0018 says, but some alerts are worth nothing late, and only the author of the rule knows which.
- **One policy for the whole engine.** Simpler, but it would be wrong for either the indicators or the alerts.
- **Retry on every cycle of the evaluator from the start.** Alerts would leave as soon as the publisher recovers, but the evaluator would do work of its own when no event arrives, and it needs a rule for how often to try. Left for #165.
- **Wait until the publisher accepts.** It loses nothing, but a slow transport would stop every model, which 0005 rules out.
- **An unbounded queue.** It allocates, and a publisher that stays down would exhaust the memory.
