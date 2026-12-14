# argus-model-engine

Runs model deployments on live market data and publishes their outputs on the fast path (Aeron) and the durable path (Kafka) ([ADR 0014](../../docs/adr/0014-one-model-engine-for-alert-rules-and-indicators.md)).

It is being built in story [2.3](https://github.com/MeSeeFoo/argus-quant-engine/issues/104), following the [design](#design) below. The reader agent subscribes to the gateway's Aeron stream, and the reader's checks, the Disruptor ring, the windows and the evaluator are wired behind it. The engine runs no deployment yet, so the market data it reads reaches no model.

## Structure

Ports and adapters as laid out in [ADR 0009](../../docs/adr/0009-hexagonal-architecture-enforced-with-archunit.md), checked by [`ArchitectureTest`](src/test/java/com/argus/modelengine/ArchitectureTest.java):

```text
com.argus.modelengine
├── domain                   One package per concept, plain Java:
│   ├── instrument           Instrument, Instruments (found from the wire's bytes without allocating)
│   ├── marketdata           MarketEvent, Trade, BestBidAsk (read-only views), MutableTrade, MutableBestBidAsk (their reused objects), AggressorSide, MarketEventType
│   ├── feed                 Deduplicator, SequenceGapDetector: the reader's checks, which decide and leave the counting to the application
│   ├── window               EventWindow (SlidingWindow, TumblingWindow), Window (the view models read), WindowDefinition
│   └── model                Model (Indicator, AlertRule), ModelOutput (IndicatorOutput and Alert: what they produce), OutputCopies (the only way to copy outputs, for the retry policy), AlertArming, configuration (ModelConfiguration and its InputDefinitions, OutputDefinitions and ParameterDefinitions: what a model declares), ModelInputs (what it reads) and MutableModelInputs, ModelParameters (a deployment's values), ModelCatalog (the models a deployment can name), DeploymentId (which deployment), DeploymentDefinition (what it runs, as plain data), DeployedModel and DeployedInput (a model bound to instruments and parameters)
├── application              MarketDataService and MarketDataEventChecker (the reader's use case), MarketDataSlot, BackpressureStrategy and RingOverflowMechanism (a full ring), Deployer (from deployment definitions to deployed models), Evaluator (the evaluator agent), PublisherService (owner of the publishers: publishes the outputs and retries what fails), MarketDataCounters and PublisherCounters (what the metrics read)
│   ├── runner               ModelRunner (IndicatorRunner, AlertRuleRunner): how the evaluator runs each deployed model and gets its output; RunnerCounters (what evaluating counts)
│   ├── port.in              IngestMarketData (what the inbound adapter hands over)
│   └── port.out             ModelOutputPublisher, with IndicatorPublisher and AlertPublisher (where outputs leave, with their OutputSource)
├── adapter
│   ├── in.aeron             AeronMarketDataSource (decodes the gateway's SBE stream, and its reader agent), AeronInputConfiguration and AeronInputProperties (the subscription)
│   │   └── decoder          DecodedTrade, DecodedBestBidAsk: read-only views over the SBE decoders
│   └── out.<technology>     Outbound adapters, each with its configuration (none so far)
├── config                   The instruments, the reader's use case, the ring and the evaluator agent, and the JVM's Media Driver and Aeron client
└── utils                    CircularBuffer: generic, pure-Java building blocks any layer may use; not an ADR 0009 layer
```

Spring builds the objects and starts the two agents, each on its own thread, through [`argus-agent-lifecycle`](../../libs/agent-lifecycle/README.md): `config` starts the evaluator, and the Aeron adapter's own configuration starts the reader. Spring is never on the path of a message ([ADR 0010](../../docs/adr/0010-spring-confined-to-the-edges-of-the-engine.md)).

**Why the reader agent belongs to the adapter.** Polling Aeron is the adapter's own business, like the gateway's Kafka sender agent: the application only sees what the adapter hands over, through `IngestMarketData`. A `MarketDataSource` port that the application polled would only add an indirection, since nothing in the application decides when or how much to read.

**Why the Aeron driver and client are in `config`.** There is one embedded Media Driver per JVM ([ADR 0021](../../docs/adr/0021-run-everything-on-fargate-with-aeron-over-udp.md)), and the engine uses Aeron in both directions: market data comes in and outputs go out. Adapters never depend on each other, so neither can own what both need. Each adapter will own its channels and streams, and only inject the client. The driver's threads back off when idle instead of spinning, as in the gateway.

## Design

The design of story 2.3, written before the code and refined as it is built. The reader agent on Aeron, its checks, the hand-off, the windows and the evaluator exist (#111), and so do the model outputs and the deployments from configuration (#112); the publishers do not yet, and the only models are the [test models](#with-the-test-models). The decisions and the alternatives discarded are in [ADR 0029](../../docs/adr/0029-models-declare-their-windows-and-the-engine-keeps-what-they-need.md), for the agents and the windows, and [ADR 0033](../../docs/adr/0033-the-engine-owns-what-a-model-produces.md), for what a model produces.

Each model declares the windows it wants: over which instrument, which kind of event, and how many events. From that the engine works out at startup what to keep, and wakes each model when one of its windows fires.

```text
reader thread                   Disruptor          evaluator thread
─────────────                   ─────────          ────────────────
Aeron ─▶ decode ─▶ checks ─▶ ring of slots ─▶ windows ─▶ models ─▶ outputs
                                               of the event's        Aeron, and a ring
                                               instrument and kind   to the Kafka sender
```

### Reader thread

An agent that polls the gateway's Aeron stream, up to 256 messages per duty cycle, like the evaluator, and decodes `Trade`, `BestBidAsk` and `Heartbeat` with SBE flyweights. It subscribes to `argus.model-engine.aeron.channel`, which registers with the gateway's control endpoint, and `stream-id`, the gateway's shard.

- **Old events.** A trade whose `tradeId`, or a top-of-book update whose `bookUpdateId`, is not newer than the last one of its instrument is dropped and counted ([ADR 0022](../../docs/adr/0022-feed-gateway-shards-with-an-active-and-a-passive.md)).
- **Gaps.** Jumps in `sequence` are counted. A publisher that restarts is a new session, not a gap. The engine never looks for gaps in a venue's own ids, such as Binance's consecutive `tradeId`: that would couple it to each venue, so it is the job of that venue's adapter in the gateway ([ADR 0031](../../docs/adr/0031-the-engine-detects-lost-market-data-from-the-gateways-sequence-only.md)).
- **Never waits.** Data in Aeron that the reader does not take is the reader waiting, even with its thread free. So the reader always drains Aeron, and a full ring drops data with a [backpressure strategy](#backpressure).

### The Disruptor

One ring of reused slots, with one producer and one consumer, carries trades and top-of-book updates in arrival order. It is only the hand-off between the two threads: a slot can be overwritten as soon as the evaluator has passed it, so nothing keeps a reference to one.

The ring creates each slot once and only overwrites it, so a slot cannot change class. Trades and top-of-book updates arrive mixed, so each [`MarketDataSlot`](src/main/java/com/argus/modelengine/application/MarketDataSlot.java) holds one `MutableTrade` and one `MutableBestBidAsk`, and its `kind` says which one is current.

#### Backpressure

When the evaluator falls behind, the ring fills, and the engine has to lose data: the ring is its only buffer, so `ring-size` is the setting that matters. [`BackpressureStrategy`](src/main/java/com/argus/modelengine/application/BackpressureStrategy.java), set with `argus.model-engine.backpressure`, says what is lost, and [`RingOverflowMechanism`](src/main/java/com/argus/modelengine/application/RingOverflowMechanism.java) applies it and counts the losses in [`MarketDataCounters`](src/main/java/com/argus/modelengine/application/MarketDataCounters.java). Both strategies allocate nothing.

- **`drop-newest`.** The event that does not fit is dropped and counted; the ring keeps what it holds. Simple and entirely on the reader's side, but while the overload lasts the evaluator works on older data and the fresh data is thrown away.
- **`drop-oldest`** (the default). The reader cannot overwrite the oldest slots: the evaluator has not read them and may be reading one right now. So the reader drops the event that does not fit, counts it and raises a flag. At the start of its next duty cycle the evaluator moves its sequence to the ring's cursor, skipping the whole backlog without evaluating it, and counts it. That is safe because the evaluator does it on its own thread, between two polls. The ring is empty again and fresh data flows at once; only the few newest events that arrive before the evaluator reacts are lost.

A drop breaks the windows it falls into: a tumbling window of 100 then spans events that are not consecutive. For now the counters show it; telling the models comes later.

### Evaluator thread

An agent that drains the ring through the Disruptor's `EventPoller`, so Spring starts it like any other agent. The windows and the models are used only on this thread, so they need no locks.

For each event it polls, the evaluator first appends it to every window of the event's instrument and kind. [`EventWindow.append`](src/main/java/com/argus/modelengine/domain/window/EventWindow.java) returns the window's view when it fires, and `null` otherwise. Only once every window has the event does the evaluator run the models whose windows fired, in deployment order, and each one's windows in the order it declared them: so what a model sees and produces never depends on the other deployments. For each one, it updates its inputs with the view (`ModelRunner.update`: the inputs find which of them it is), runs the model, and hands what it produced to the [`PublisherService`](src/main/java/com/argus/modelengine/application/PublisherService.java), which owns the publishers.

At startup the [`Evaluator`](src/main/java/com/argus/modelengine/application/Evaluator.java) takes the deployed models: each a `DeployedModel`, the model and its inputs joined with the instruments the deployment chose. The windows live in one table, indexed by `MarketEventType.index()` and then by instrument id, so routing an event is two array lookups, and a new kind of event needs no new table. Each cell holds its windows, and its subscriptions: which model reads which window, in the order they run. For each input of each deployment, the evaluator looks in its cell for a window with the same `WindowDefinition`, and creates one only if there is none: **deployments that declare the same window on the same instrument share it** ([ADR 0034](../../docs/adr/0034-deployments-share-identical-windows.md)), so an event is copied once per distinct window, not once per model. Each deployment still has a `MutableModelInputs` of its own, with the views of its windows under its model's input names: a `Window` has no name, since two models may call the same one differently. A deployment cannot declare the same window twice, on the same instrument and kind: the model could not tell which of the two fired.

In short:

1. **At startup**, for every input of every deployment, the evaluator looks in the input's cell for a window with the same `WindowDefinition`: it reuses it if there is one, and otherwise adds a new `EventWindow`. It then takes the view of each of the model's windows, creates the deployment's `MutableModelInputs` with the model's input names and its `ModelRunner`, and adds a `Subscription` of the runner to each window the model uses, in the order the model declared them.
2. **When an event arrives**, the evaluator goes from the ring to the cell of the event's kind and instrument, and appends the event to each of its windows, which keep whether they fired. It then goes through the cell's subscriptions, and for each one whose window fired: `update(window, event)` lets the `MutableModelInputs` find, by identity, which input fired, and `evaluate()` runs the model, which reads its inputs, and returns its `ModelOutput`. A model that throws is counted in `RunnerCounters` and produces nothing, so `evaluate()` never throws. If the output has something to publish, the evaluator hands it to the `PublisherService` before running the next model, since each output is reused at its next evaluation.

At startup, once, on Spring's thread:

```mermaid
sequenceDiagram
    autonumber
    participant Config as ModelEngineConfiguration
    participant Deployer
    participant Evaluator
    participant Table as table[type][instrument]
    participant EventWindow
    participant Inputs as MutableModelInputs
    participant Runner as ModelRunner
    participant Publishing as PublisherService

    Config->>Deployer: deploy(deployment definitions)
    Note over Deployer: creates each model from the ModelCatalog<br/>and deploys it; any invalid one fails the startup
    Deployer-->>Config: deployedModels
    Config->>Evaluator: new Evaluator(..., deployedModels, publisherService, runnerCounters)
    loop every DeployedModel, in deployment order
        loop every DeployedInput of the model
            Evaluator->>Table: find(cell, WindowDefinition)
            alt the cell has no window with that definition
                Evaluator->>EventWindow: EventWindow.of(eventType, definition)
                Evaluator->>Table: add the window to the cell
            else another deployment declared it
                Table-->>Evaluator: its window, shared
            end
            Evaluator->>EventWindow: view()
            EventWindow-->>Evaluator: its Window, always the same object
        end
        Evaluator->>Inputs: new MutableModelInputs(input names, views)
        Evaluator->>Runner: ModelRunner.of(deployed, inputs, runnerCounters)
        Note over Runner: an IndicatorRunner or an AlertRuleRunner,<br/>by the kind of model
        loop every window the model uses, in declaration order
            Evaluator->>Table: add Subscription(window, runner) to its cell
        end
    end
    loop every DeployedModel
        Evaluator->>Publishing: register(deployed)
        Note over Publishing: builds its OutputSource (id and instruments),<br/>keeps the model's OutputPublishFailPolicy;<br/>under RETRY only, one CircularBuffer of copies<br/>per publisher of its kind, allocated now
    end
```

For each event, on the evaluator thread, allocation-free:

```mermaid
sequenceDiagram
    autonumber
    participant Ring as Disruptor ring
    participant Evaluator
    participant Table as table[type][instrument]
    participant EventWindow
    participant Runner as ModelRunner
    participant Inputs as MutableModelInputs
    participant Model
    participant Counters as RunnerCounters
    participant Publishing as PublisherService
    participant Publisher as IndicatorPublisher / AlertPublisher

    Ring->>Evaluator: onEventHandler(slot)
    Evaluator->>Table: cell of the event's kind and instrument id
    loop every window of the cell
        Evaluator->>EventWindow: append(event)
        Note over EventWindow: copies the event into its own objects<br/>and, if it fires, refills its Window
        EventWindow-->>Evaluator: its Window if it fires, or null
    end
    loop every Subscription of the cell whose window fired, in deployment order
        Evaluator->>Runner: update(window, event)
        Runner->>Inputs: fired(window, sequence, exchangeTimestamp)
        Note over Inputs: finds the input whose view<br/>is that window, by identity,<br/>and records the event as the trigger
        Evaluator->>Runner: evaluate(), which never throws
        Note over Runner: try { evaluateModel() }
        Note over Runner: the output is reset and stamped<br/>with the trigger before the model runs
        Runner->>Model: evaluate(inputs), through AlertArming for an alert rule
        Model->>Inputs: trades("…"), bestBidAsks("…"), fired()
        alt the model throws
            Runner->>Counters: countFailedEvaluation()
            Note over Runner: logged at most once per interval
            Runner-->>Evaluator: null
        else it returns
            Model-->>Runner: IndicatorOutput or Alert, or null
            Runner-->>Evaluator: the ModelOutput, or null
        end
        opt the output is not null and hasValue()
            Evaluator->>Publishing: publish(output)
            Note over Publishing: finds the deployment, its source, its policy<br/>and its CircularBuffers, by the output's identity
            loop every publisher of its kind
                alt DROP
                    Publishing->>Publisher: publish(source, output)
                    Note over Publishing: if refused, it is lost:<br/>the adapter counted it
                else RETRY_WITH_NEXT_PUBLISHING
                    loop while outputs wait, oldest first
                        Publishing->>Publisher: publish(source, oldest)
                        Note over Publishing: removed if published;<br/>if refused, it and the rest wait
                    end
                    opt nothing waits any more
                        Publishing->>Publisher: publish(source, output)
                    end
                    opt not published, or not tried since older ones wait
                        Note over Publishing: a copy waits behind the others;<br/>if full, the oldest is dropped and logged
                    end
                end
            end
        end
    end
```

Nothing a model throws leaves its runner: `ModelRunner.evaluate` catches it, counts it in `RunnerCounters`, logs it and returns `null`, so nothing is published. Each runner has its own rate-limited log, so one failing deployment never hides another's. Publishing, and what happens when a publisher refuses or throws, is the `PublisherService`'s job: the evaluator only hands it each output with something to publish.

**Publishing.** The [`PublisherService`](src/main/java/com/argus/modelengine/application/PublisherService.java) owns the publishers, the adapters behind the `IndicatorPublisher` and `AlertPublisher` ports (#113, #114). A publisher never blocks and never throws: it returns `false` when it could not publish, whatever the reason, and counts and logs why itself, since only it knows. The service then follows the model's `OutputPublishFailPolicy` ([ADR 0035](../../docs/adr/0035-each-model-chooses-what-happens-to-an-output-that-cannot-be-published.md)), which an alert rule chooses like any other model, so an alert can be lost too:

- **The policy is the model's.** At startup the evaluator registers every deployment, and the service keeps its model's policy; `publish` follows it for each publisher.
- **`DROP`** keeps nothing: the output is published once to each publisher, and what one refuses is lost. Its adapter has counted it. These deployments have no buffer.
- **`RETRY_WITH_NEXT_PUBLISHING`** keeps, per deployment and publisher, a [`CircularBuffer`](src/main/java/com/argus/modelengine/utils/CircularBuffer.java) of up to `argus.model-engine.output-retry-buffer-size` (64) copies. On each new output, the publisher is first given what waits for it, oldest first, until it refuses one; only if nothing is left waiting is the new one tried. A new output never overtakes an older one: while one waits, the new one waits behind it without being tried, so a publisher always receives them oldest to newest. When the buffer is full, the oldest is dropped, and the service logs it. What waits is only tried again when the model produces another output; [#165](https://github.com/MeSeeFoo/argus-quant-engine/issues/165) will retry sooner.
- **Each publisher fails on its own.** Every publisher has its own queue, so an output one publisher published is never published to it again because another refused it.
- **Copies, not references.** An output is one reused object per deployment, overwritten at its next evaluation, so what waits is a copy. `CircularBuffer` is one array of slots allocated at startup and two indices, the oldest and how many there are: adding copies into the slot after the newest, or over the oldest when full, so slots are reused in place. Queues from libraries keep references and drop the evicted one, so they could not reuse it without allocating. The buffer is generic and lives in `utils`; [`OutputCopies`](src/main/java/com/argus/modelengine/domain/model/OutputCopies.java), in `domain.model`, builds it with the output's own copy function, since only the engine copies outputs: `emptyCopy` and `copyFrom` are package-private there.
- **Allocation-free.** The service finds a deployment by the identity of its output, in an `IdentityHashMap`, which allocates nothing; keeping and publishing copies only moves and overwrites objects allocated at startup.

**Each window keeps its own copies.** The event it is given is a ring slot, which the ring overwrites as soon as the evaluator moves on, so a window copies it into objects it allocated once, when it was created. A window never grows, and never overwrites an event its model can still read:

| Window | Copies it keeps | Fires |
| :--- | :--- | :--- |
| Sliding, last N events | N, in a circular array: each new event overwrites the oldest | once full, then every `slide` events (every event by default) |
| Tumbling, slices of N events | 2N, in two halves: the last closed slice stays readable while the next one fills, then they swap | when a slice closes |

| Deployment | Windows |
| :--- | :--- |
| Model Z: tumbling window of 100 on A's top of book | one tumbling window of 100, with 200 copies |
| Model Y: every update of B | two sliding windows of 1, on B's trades and on B's top of book |
| Model Y deployed again on B | no new window: it shares the two of the first deployment |
| Nobody uses A's trades | no window: A's trades are not kept |

**What models receive.** A [`Window`](src/main/java/com/argus/modelengine/domain/window/Window.java): a very simple class with record-style accessors, `events()`, the array of events oldest first, and `now()`. A window fires only once it is full, so the array always has the window's count of events; before its first firing it is empty. Each window creates its `Window` once and refills it when it fires, so firing allocates nothing. It is a class rather than a record because a record is immutable: a new one per firing would allocate. A model with several inputs may keep the `Window` of each and read the others when one fires. Each event is a mutable class (`MutableTrade`, `MutableBestBidAsk`) seen through a read-only interface (`Trade`, `BestBidAsk`). Both are reused, so they are valid only during the evaluation that received them. A model that needs a value later copies the value.

**Prices and quantities** are exact `Decimal64` mantissas (a `long` at a scale of 10⁻⁸), as on the wire: `priceMantissa()`, `bidPriceMantissa()` and so on. A `BigDecimal` would allocate on every read and every operation, and a `double` is not exact. Python models will get them as Python `decimal.Decimal` values, built by the SDK from the mantissa, which reaches Python as an exact `int` (ADR 0029).

**What a model declares.** A [`ModelConfiguration`](src/main/java/com/argus/modelengine/domain/model/configuration/ModelConfiguration.java), immutable and built with a builder, lists its inputs. Each input has a name, a kind of event and a window. The name is also the slot a deployment fills with an instrument: a model is a template, and its instruments are chosen when it is deployed ([ADR 0014](../../docs/adr/0014-one-model-engine-for-alert-rules-and-indicators.md)). Model Z of the example:

```java
IndicatorConfiguration.builder()
    .input("quotes", MarketEventType.BEST_BID_ASK, WindowDefinition.tumbling(100))
    .integerParameter("levels", 1, 10, 1)
    .output("mid", "Mid price of the last update of each slice")
    .build();
```

And a deployment of it, in the engine's configuration until the UI can create them:

```yaml
argus:
  model-engine:
    deployments:
      - id: 1                 # never used before, not even by a deployment already removed
        model: model-z
        version: 1.0.0        # the exact version: there is no "latest"
        instruments:
          quotes: EUREX:SAN   # input name -> instrument
        parameters:
          levels: 3           # parameter name -> value; one left out takes its default
```

Quote a decimal parameter (`limit: "100.25"`): YAML reads an unquoted one as a `double`, which loses digits beyond the 15th or so.

**From configuration to deployed models.** At startup the [`Deployer`](src/main/java/com/argus/modelengine/application/Deployer.java) creates each deployment's model from the [`ModelCatalog`](src/main/java/com/argus/modelengine/domain/model/ModelCatalog.java), by name and exact version, a new object each time, and deploys it. Every `Supplier<Model>` bean adds a model to the catalogue, and several versions of one can be there at once. If any deployment is invalid the engine does not start, and the message lists them all:

```text
invalid deployments: 2
  deployment 2: model 'model-z' has no version '1.3.0'; available: [1.0.0, 1.1.0]
  deployment 5: parameter 'levels' is 50, outside 1..10
```

**Deployment identity.** A deployment never changes: another version, instrument or parameter value is another deployment, with another id ([ADR 0032](../../docs/adr/0032-a-deployment-never-changes.md)). So its [`DeploymentId`](src/main/java/com/argus/modelengine/domain/model/DeploymentId.java), which every output carries as the contracts' `deploymentId`, is enough to trace an output to the code and parameters that produced it; it is also the Kafka key of the outputs. Ids start at 1, two deployments with the same id fail at startup, and every message about a deployment names it. The engine only sees the current configuration, so it cannot notice an edited deployment that kept its id: that is up to whoever edits it, until the BFF creates them.

**Model version.** Every model has a name and a version, `MAJOR.MINOR.PATCH` ([`Model.version()`](src/main/java/com/argus/modelengine/domain/model/Model.java)): MAJOR for a change that breaks its deployments or the consumers of its outputs, MINOR for an addition they can ignore, PATCH for a fix that changes nothing the model declares. The catalogue rejects any other format, and two models with the same name and version, at startup.

**What an output's message is built from.** Besides its values or its alert, `IndicatorValue` and `Alert` carry the trigger, the deployment and its instruments; the publisher adds its own `sequence` and `emitTimestamp`.

- **The trigger travels inside the output.** When a window fires, the evaluator records the event that fired it in the model's inputs (`triggerSequence()` and `triggerExchangeTimestamp()`, which a model may read too), and the parent class stamps it on the output before the model runs. A copy kept to be published again keeps its own trigger, so a retried output always says which event produced it.
- **The deployment and its instruments are built once.** An [`OutputSource`](src/main/java/com/argus/modelengine/domain/model/OutputSource.java) holds the `DeploymentId` and the instruments the outputs refer to: the distinct instruments of the deployment's inputs, in the order of the first input that reads each. A model on the trades and top of book of one instrument refers to it once; a spread to its two legs, in order. The `PublisherService` builds it when the deployment is registered, and hands the same object to the publishers with every output: `publish(source, output)`.

Two inputs on the same instrument, such as a model's trades and top of book, are each bound to it.

**Parameters.** A model also declares its parameters: numbers each deployment may set, within the range the model allows, such as an alert's price limit. A window's size cannot be one yet, such as an SMA's period: [#105](https://github.com/MeSeeFoo/argus-quant-engine/issues/105) has to settle it ([ADR 0014](../../docs/adr/0014-one-model-engine-for-alert-rules-and-indicators.md), [ADR 0025](../../docs/adr/0025-model-promotion-across-environments.md)).

```java
AlertRuleConfiguration.builder()
    .input("trades", MarketEventType.TRADE, WindowDefinition.sliding(1))
    .integerParameter("trades_above", 1, 1_000, 20)                             // min, max, default
    .decimalParameter("limit", BigDecimal.ZERO, new BigDecimal("1000000"), new BigDecimal("100"))
    .alert("above_limit", "Several trades in a row above the limit", AlertMode.EDGE)
    .build();
```

- **Two types.** `INTEGER` holds a whole number; `DECIMAL` an exact `Decimal64` mantissa, like the outputs: a value with more than 8 decimals is refused, never rounded.
- **Checked when the model is deployed.** [`DeployedModel.deploy`](src/main/java/com/argus/modelengine/domain/model/DeployedModel.java) takes the deployment's values by name; one left out takes its default. An unknown name, a value left blank, one of the wrong type or one outside its range fails at startup with a message such as `parameter 'trades_above' is 5000, outside 1..1000`, so a model never sees a value it does not allow.
- **Read once.** The engine then calls the model's `configure(ModelParameters)`, before any evaluation. A model with parameters overrides it and keeps what it needs in its own fields, so evaluating never looks a parameter up by name; the default does nothing. `DeployedModel` keeps the resolved [`ModelParameters`](src/main/java/com/argus/modelengine/domain/model/ModelParameters.java), which print as `trades_above=20, limit=100` for the logs.
- **Fixed for the life of the deployment.** Other values are another deployment ([ADR 0032](../../docs/adr/0032-a-deployment-never-changes.md)).

**Windows.** A model declares them, per instrument and kind of event, by number of events.

- **Sliding:** the last N events. It fires once full, then every `slide` events: `sliding(100)` on every event, `sliding(100, 10)` every 10 events, on the last 100. Between firings its view still holds the last N events in order, so a model reading it when another of its inputs fires never sees a mix.
- **Tumbling:** slices of N events that do not overlap. The model reads the last closed slice, and the window fires when a slice closes.
- Windows by time are left for when a model needs them.
- A window's "now" is the latest `exchangeTimestamp` of its input, never the system clock, and never goes backwards. Events are never reordered, so a replay gives the same result as the original run.
- Bars are something a model may build from a window if it wants them. Another model can work on every tick instead, such as a mid price on each top-of-book update: a sliding window of one event.

**Evaluation.** A deployment runs when one of its windows fires, on the evaluator thread: the evaluator records which input fired and calls `Model.evaluate(ModelInputs)`, where the model reads each input with `get(name)`, `trades(name)` or `bestBidAsks(name)`. A model that throws is counted and the evaluator carries on. In the example, model Z runs every 100 top-of-book updates of A, and model Y on every trade and top-of-book update of B. A deployment on several instruments reads its other inputs as they are at that moment, and is told how old each one is ([ADR 0017](../../docs/adr/0017-multi-instrument-models-and-event-time.md)). The built-in models take microseconds; Python models, which may be slow or hang, will get an agent of their own in Phase 3 (see the ADR).

**Outputs.** Every `IndicatorValue` goes out on Aeron. For Kafka, the evaluator copies it into a ring drained by a separate sender, which conflates per deployment and instrument on a monotonic clock, as it only limits how often the topic is written ([ADR 0018](../../docs/adr/0018-output-policy-of-the-durable-path.md)). Kafka never delays the evaluator ([ADR 0005](../../docs/adr/0005-the-engine-never-blocks-on-kafka.md)).

### Order of work

| Task | What it builds |
| :--- | :--- |
| [#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111) | The reader, the Disruptor hand-off, the windows, and the evaluator that runs each model when one of its windows fires |
| [#112](https://github.com/MeSeeFoo/argus-quant-engine/issues/112) | The model contract with its outputs and parameters, deployments from configuration, and a test model |
| [#113](https://github.com/MeSeeFoo/argus-quant-engine/issues/113) | Outputs on Aeron |
| [#114](https://github.com/MeSeeFoo/argus-quant-engine/issues/114) | Conflated outputs to Kafka |

## Metrics

At `/actuator/metrics`, all of them counts since the engine started:

| Metric | Tag | Meaning |
| :--- | :--- | :--- |
| `argus.engine.publisher.sessions` | | Gateway sessions that started sending, or took over |
| `argus.engine.messages.missed` | | Messages lost before the engine read them, found from jumps in `sequence` |
| `argus.engine.messages.rejected` | `reason`: `unknown_instrument`, `malformed`, `unsupported` | Messages the Aeron adapter read but did not hand over as events |
| `argus.engine.events.duplicated` | `type`: `trade`, `best_bid_ask` | Events ignored because they were not newer than the last one of their instrument |
| `argus.engine.events.dropped` | `reason`: `ring_full` (by the reader), `backlog_skipped` (by the evaluator, only with `drop-oldest`) | Events no model saw because the evaluator was behind |
| `argus.engine.evaluations.failed` | | Evaluations that threw, of every deployment |
| `argus.engine.outputs.produced` | `type`: `indicator`, `alert` | Outputs the models handed over to publish, each counted once whatever the number of publishers |
| `argus.engine.outputs.dropped` | `reason`: `retry_buffer_full` | Outputs lost because too many were waiting to be retried, counted once for each publisher that loses them |
| `argus.engine.publishers.failed` | | Times a publisher threw instead of returning `false`: a bug in its adapter |

What each transport publishes or refuses, and why, is counted by its adapter (#113, #114).

The threads of the hot path only add to the counters; Micrometer reads them when someone asks. Which deployment failed is in the [logs](#logs).

## Logs

Nothing is logged per event: a log call with parameters allocates and may write to disk, so on the hot path it would break the zero-allocation rule. The counters are the signal; the logs are for what someone has to react to. A problem that repeats is logged with [`argus-rate-limited-log`](../../libs/rate-limited-log/README.md): at most one line every 10 seconds, with the count so far, and nothing allocated while a line is skipped.

| What | Level | Thread | When |
| :--- | :--- | :--- | :--- |
| Instruments, ring size and backpressure strategy, the Aeron channel and stream, deployed models and windows | INFO | Spring's, at startup | Once |
| A gateway session that connects, or leaves | INFO, WARN | The Aeron client's conductor | Each time: with an active and a passive gateway, this is how a failover shows |
| Events the ring lost, dropped by the reader or skipped by the evaluator | WARN | Evaluator | At most once per interval, so the reader never logs them |
| A model that throws, with its exception | ERROR | Evaluator | At most once per interval for each deployment, so one broken model never hides another, and with that deployment's count |
| An output dropped because too many were waiting to be retried | WARN | Evaluator | The same, for each deployment |
| A publisher that throws instead of returning `false`, with its exception | ERROR | Evaluator | The same, for each deployment |
| A gap in `sequence`; a message of an unknown instrument, with an invalid side, or of another schema or template | WARN | Reader | At most once per interval for each kind |

Duplicate and old trades are only counted: they are expected while a passive gateway takes over.

## Running it next to the gateway

Start the [feed gateway](../feed-gateway/README.md#running-it) as its README says, then, in a second terminal:

```bash
./mvnw -pl services/model-engine -am install -DskipTests
./mvnw -pl services/model-engine spring-boot:run
```

Actuator listens on port **8082** (8080 is Apicurio in the [local environment](../../README.md#-local-environment) and 8081 the gateway): `http://localhost:8082/actuator/health`. Each JVM embeds its own driver in a generated directory of its own, so both run on one machine without sharing anything. Setting `-Daeron.dir` replaces that generated name: never give both JVMs the same value, because each driver deletes the directory on start.

### With the test models

The engine has no models of its own until the built-in ones of story 2.4, so it starts with nothing to run. [`TestModelEngineApplication`](src/test/java/com/argus/modelengine/TestModelEngineApplication.java) starts the same engine with two test models, deployed on `BINANCE:BTCUSDT` by [`application-test-models.yml`](src/test/resources/application-test-models.yml):

```bash
./mvnw -pl services/model-engine -am install -DskipTests
./mvnw -pl services/model-engine spring-boot:test-run
```

| Model | Runs | Outputs | Parameter |
| :--- | :--- | :--- | :--- |
| [`mid-price`](src/test/java/com/argus/modelengine/testmodel/MidPrice.java) | on every top-of-book update | `mid`, `spread` | `max_spread`: nothing is published above it |
| [`slice-volume`](src/test/java/com/argus/modelengine/testmodel/SliceVolume.java) | once every 5 trades | `volume`, and `duration` in seconds of event time | |

They live in `src/test`, so they are never in the engine's jar. [`TestModelsEndToEndTest`](src/test/java/com/argus/modelengine/testmodel/TestModelsEndToEndTest.java) runs them from a deployment's definition to what a publisher receives.

### JVM flags

Agrona needs `--add-exports java.base/jdk.internal.misc=ALL-UNNAMED` on Java 25:

- `spring-boot:run` passes it (`agrona.jvm.args` in the parent POM).
- `java -jar target/argus-model-engine-*.jar` needs nothing: the jar's manifest declares `Add-Exports: java.base/jdk.internal.misc`.
- Any other launch (an IDE run configuration, a container entry point) must pass the flag itself.
