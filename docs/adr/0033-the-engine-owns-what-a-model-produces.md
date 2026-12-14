# 0033. The engine owns what a model produces

- **Status:** Accepted
- **Date:** 2026-12-14
- **Issues:** #112
- **Amends:** [0014](0014-one-model-engine-for-alert-rules-and-indicators.md)

## Context

[0014](0014-one-model-engine-for-alert-rules-and-indicators.md) defines two kinds of model, `Indicator` and `AlertRule`, and what each declares. It leaves open how a model hands over what it produces, who remembers that an alert was already raised, and how it receives its parameters.

Evaluating must allocate nothing, so outputs are reused objects, and a reused object is easy to misuse: a model could keep one, return another deployment's, or forget to clear it. Models will be written by users, in Python too, so whatever the engine can get right for them should not be left to each model.

## Decision

### Outputs

- **A model extends `Indicator` or `AlertRule`.** The parent class holds the one output the engine allocated for the deployment, and the model reaches it with `output()` or `alert()`. A model can neither create an output nor return another one.
- **The engine resets it before each evaluation.** The model sets what it has and returns it, or returns `null`; if there is nothing to publish, nothing is.
- **The output carries its trigger:** the `sequence` and `exchangeTimestamp` of the event that made the window fire. The engine stamps it before the model runs, so a copy kept for later still says which event produced it.
- **Its instruments are the distinct instruments of the deployment's inputs, in the order of the first input that reads each.** This is what the contracts call "slot order": in 0014 a slot was an instrument, and now each input is a slot, so two inputs may share one. A model on the trades and the top of book of BTCUSDT refers to it once; a spread, to its two legs in order.

### One model object per deployment

A model object holds its deployment's output and whatever state it needs, such as the last value of an EMA. So each deployment gets a new object, from the `ModelCatalog`, and the engine refuses to deploy one twice.

### Alerts

- An `AlertRule` declares exactly one alert. On each evaluation **it only says whether its condition holds now;** the engine decides whether that raises the alert, with the mode the rule declares:

  | Mode | Raises | Again |
  | :--- | :--- | :--- |
  | `LEVEL` | While the condition holds | On every evaluation where it holds |
  | `EDGE` | When the condition starts to hold | After an evaluation where it does not |
  | `HYSTERESIS` | When the condition starts to hold | After the rule says it is cleared, a separate and stricter condition |

- A rule that returns its alert without raising it says the same as one that returns `null`: its condition does not hold.
- The engine keeps that state per deployment, so every rule behaves the same way and a replay raises the same alerts.

### Parameters

- A model declares each parameter with its range and its default, as one of two types: **integer**, or **decimal**, an exact `Decimal64` mantissa like the outputs ([0030](0030-model-outputs-are-exact-decimal64-mantissas.md)). A value with more than 8 decimals is refused, never rounded.
- The engine checks a deployment's values at startup. An unknown name, a value left blank, one of the wrong type or one outside its range stops it from starting; only a parameter left out takes its default.
- The model reads them **once**, in `configure`, before its first evaluation, and keeps them in fields of its own. They never change afterwards ([0032](0032-a-deployment-never-changes.md)).

## Consequences

- A model is little more than its calculation, and the common mistakes with reused objects are errors the engine reports.
- Models depend on a parent class and not only on an interface, so a model cannot extend another class of its own. The Python SDK needs the same two parents.
- An output is valid only until the next evaluation, so whoever keeps it must copy it. Only the engine does ([0035](0035-each-model-chooses-what-happens-to-an-output-that-cannot-be-published.md)).
- A model declares its windows before it receives its parameters, so a window's size cannot be a parameter yet. Story 2.4 (#105) needs that for the period of an SMA, and has to settle it.
- A rule that needs two alerts is two rules.

## Alternatives considered

- **Pass the outputs to the model,** `evaluate(inputs, outputs)`, with the interface the model sees and a mutable class behind it. It was the first design of #112. A model would depend only on interfaces, but each kind of output would need both types, and nothing would tie an output to its deployment.
- **Return a new output per evaluation.** The simplest to write and impossible to misuse, but it allocates on every evaluation.
- **One model object for all its deployments.** Fewer objects, but every model would have to keep its state per deployment, and a mistake would mix them.
- **Let each rule remember what it has raised.** More freedom, but each rule would solve it again, and differently.
- **Parameters read by name on each evaluation.** No `configure`, but a lookup on the hot path for a value that never changes.
