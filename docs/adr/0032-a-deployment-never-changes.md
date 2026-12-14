# 0032. A deployment never changes

- **Status:** Accepted
- **Date:** 2026-12-14
- **Issues:** #112
- **Amends:** [0014](0014-one-model-engine-for-alert-rules-and-indicators.md), [0018](0018-output-policy-of-the-durable-path.md)

## Context

[0014](0014-one-model-engine-for-alert-rules-and-indicators.md) let a deployment change: its model version or its parameters could be replaced while its id stayed, and a **revision** went up with every change. Outputs carried both the id and the revision, so that each one could be traced to what produced it.

That gives every deployment two identities to understand. It also depends on someone raising the revision: with deployments written in a configuration file, the engine only sees the current file and cannot notice a change made without it, which would silently break the traceability it is there for.

No service publishes `IndicatorValue` or `Alert` yet, and until the first version is released the contracts may change in place ([0030](0030-model-outputs-are-exact-decimal64-mantissas.md)).

## Decision

- **A deployment never changes.** It binds one exact version of a model to its instruments and to one value per parameter. Changing any of them is another deployment, with another id, which replaces the old one.
- **An id is never reused,** not even after its deployment is removed.
- **There is no revision.** The id alone traces an output to the code, the instruments and the parameters that produced it.
- **A deployment names the exact version of its model,** `MAJOR.MINOR.PATCH`. There is no "latest": it would change what a deployment runs without changing the deployment.
- **The contracts drop it:** id 6, `deploymentRevision` in SBE and `deployment_revision` in Protobuf, is removed from `IndicatorValue` and `Alert`, and retired. `IndicatorValue` keeps its SBE block of 44 bytes, the last 4 as padding, so its mantissas stay 8-byte aligned.

## Consequences

- One number identifies a deployment everywhere: configuration, logs, messages and Kafka keys.
- Any value can still be recomputed from the archived ticks and the deployment id ([0018](0018-output-policy-of-the-durable-path.md)), as long as the definitions of removed deployments are kept.
- Applying a parameter calibrated in the quant lab means replacing the deployment, so its windows fill up again and its consumers must follow the new id. If users need one continuous series across changes, the UI can group deployments under a name of their own.
- With deployments in a configuration file, the engine cannot detect an edited deployment or a reused id: it is a rule for whoever edits the file. The BFF will enforce it when it creates them.

## Alternatives considered

- **Keep the revision.** Consumers follow one id across changes, but there are two numbers to understand, and one of them is raised by hand for now.
- **The engine computes the revision,** for example as a hash of the definition. Nothing to raise by hand, but it is a second identity all the same, and one that nobody can read.
