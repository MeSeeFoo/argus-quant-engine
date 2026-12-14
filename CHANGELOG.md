# Changelog

## [0.3.0](https://github.com/MeSeeFoo/argus-quant-engine/compare/v0.2.0...v0.3.0) (2026-12-14)


### Features

* **contracts:** carry model outputs as Decimal64 mantissas ([#143](https://github.com/MeSeeFoo/argus-quant-engine/issues/143)) ([62908c6](https://github.com/MeSeeFoo/argus-quant-engine/commit/62908c666ceecaf7b86b31d7837de2e6f2da365b))
* **feed-gateway:** conflate the top of book on Kafka ([#109](https://github.com/MeSeeFoo/argus-quant-engine/issues/109)) ([602c6a1](https://github.com/MeSeeFoo/argus-quant-engine/commit/602c6a1295576ad91800558e2dc1dbb87672bdc6))
* **feed-gateway:** conflate the top of book on Kafka ([#109](https://github.com/MeSeeFoo/argus-quant-engine/issues/109)) ([7a48f83](https://github.com/MeSeeFoo/argus-quant-engine/commit/7a48f832945e191185422532a5a90f4aaa1a9522))
* **feed-gateway:** connect to Binance's SBE market data stream ([#70](https://github.com/MeSeeFoo/argus-quant-engine/issues/70)) ([f80fc03](https://github.com/MeSeeFoo/argus-quant-engine/commit/f80fc03ed11a7d4007d2dc4320ecae0a158a87ee))
* **feed-gateway:** publish every trade to Kafka ([#108](https://github.com/MeSeeFoo/argus-quant-engine/issues/108)) ([cf363c1](https://github.com/MeSeeFoo/argus-quant-engine/commit/cf363c1f7f7bdd7877556fbe7baa5184215df1b3))
* **feed-gateway:** publish every trade to Kafka ([#108](https://github.com/MeSeeFoo/argus-quant-engine/issues/108)) ([599414b](https://github.com/MeSeeFoo/argus-quant-engine/commit/599414b8c9628478df9041cf9c0146e50f1bab50))
* **libs:** extract the rate-limited log into its own library ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([538eb5a](https://github.com/MeSeeFoo/argus-quant-engine/commit/538eb5a106cfe52efcea3722fefa57c3115e64c4))
* **model-engine:** add the event stores and windows ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([9e435fa](https://github.com/MeSeeFoo/argus-quant-engine/commit/9e435fa01f357ea8f3a13d49d5971b4e9dc79376))
* **model-engine:** add the model configuration and its inputs ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([50ac1a6](https://github.com/MeSeeFoo/argus-quant-engine/commit/50ac1a61fa7b4b2099624defb98a111fe959b3b0))
* **model-engine:** declare model parameters with ranges and check them at deployment ([#112](https://github.com/MeSeeFoo/argus-quant-engine/issues/112)) ([952d0c8](https://github.com/MeSeeFoo/argus-quant-engine/commit/952d0c8a7ddb852246e8c21ceb6e5739d9f63ab8))
* **model-engine:** define the indicator and alert rule contract with their outputs ([#112](https://github.com/MeSeeFoo/argus-quant-engine/issues/112)) ([368b839](https://github.com/MeSeeFoo/argus-quant-engine/commit/368b839b5a157f49e61f9cc4a9a3a364546b17f2))
* **model-engine:** expose the engine's counters as metrics ([#112](https://github.com/MeSeeFoo/argus-quant-engine/issues/112)) ([cd7e15f](https://github.com/MeSeeFoo/argus-quant-engine/commit/cd7e15f2e118eb57d0a0206b61dee89e2fbe242a))
* **model-engine:** identify every deployment by its id and revision ([#112](https://github.com/MeSeeFoo/argus-quant-engine/issues/112)) ([ed8691c](https://github.com/MeSeeFoo/argus-quant-engine/commit/ed8691ccb846005374273c1319dd02e58e73a532))
* **model-engine:** let a sliding window fire every slide events ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([b1ba0f6](https://github.com/MeSeeFoo/argus-quant-engine/commit/b1ba0f64bc1482dce5bcf3ebc45313115bf2fc44))
* **model-engine:** publish every output with its trigger, deployment and instruments ([#112](https://github.com/MeSeeFoo/argus-quant-engine/issues/112)) ([9c05e43](https://github.com/MeSeeFoo/argus-quant-engine/commit/9c05e43a2cb910f6dfc2734ce210ad9a85dd1c1b))
* **model-engine:** read market data from Aeron ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([e1db97e](https://github.com/MeSeeFoo/argus-quant-engine/commit/e1db97e86341b0d30ee42369047120ee5368d3fe))
* **model-engine:** read the gateway's stream, keep each model's windows and run the models ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([9cc6419](https://github.com/MeSeeFoo/argus-quant-engine/commit/9cc64195d1e3da6d89648b108f152475a9fd8ede))
* **model-engine:** run deployments through runners and publish their outputs with a fail policy ([#112](https://github.com/MeSeeFoo/argus-quant-engine/issues/112)) ([4c8cf62](https://github.com/MeSeeFoo/argus-quant-engine/commit/4c8cf6262f4e8c1f7580a3a5474786f33c9a5595))
* **model-engine:** run the deployments written in configuration, identified only by their id ([#112](https://github.com/MeSeeFoo/argus-quant-engine/issues/112)) ([6b7e86c](https://github.com/MeSeeFoo/argus-quant-engine/commit/6b7e86c8de352275067dab0bd76b1411bcebb362))
* **model-engine:** scaffold the service ([#110](https://github.com/MeSeeFoo/argus-quant-engine/issues/110)) ([b315056](https://github.com/MeSeeFoo/argus-quant-engine/commit/b3150568601ca31a44f444c94a2ff1e7517e0b0b))


### Bug fixes

* **build:** override org.json to a version without GHSA-ghc9-756g-vrcv ([#140](https://github.com/MeSeeFoo/argus-quant-engine/issues/140)) ([3f0172b](https://github.com/MeSeeFoo/argus-quant-engine/commit/3f0172bd639893ab431f67c02ed3c3c89bdc8c32))
* **build:** upgrade dependencies with known vulnerabilities ([#130](https://github.com/MeSeeFoo/argus-quant-engine/issues/130)) ([4d1f95c](https://github.com/MeSeeFoo/argus-quant-engine/commit/4d1f95c6bdb7e478ac02b7460190c94e539dda0a))
* **model-engine:** keep each deployment's results independent and its alerts raised ([#112](https://github.com/MeSeeFoo/argus-quant-engine/issues/112)) ([73b37c2](https://github.com/MeSeeFoo/argus-quant-engine/commit/73b37c2594355ba5a7dfba554c88727ca7ba966b))


### Refactoring

* **feed-gateway:** extract the Kafka producer listener into its own class ([#145](https://github.com/MeSeeFoo/argus-quant-engine/issues/145)) ([271c5cd](https://github.com/MeSeeFoo/argus-quant-engine/commit/271c5cd4ccd77b8a83b67287af71705b42f9f638))
* **feed-gateway:** move the queue's layout into TradeSlot and BidAskSlot ([#108](https://github.com/MeSeeFoo/argus-quant-engine/issues/108)) ([6c8db9f](https://github.com/MeSeeFoo/argus-quant-engine/commit/6c8db9f4051d3f2ac7e13e1361b2dd7b00ba34ee))
* **feed-gateway:** prepare the relay for several transports ([#108](https://github.com/MeSeeFoo/argus-quant-engine/issues/108)) ([f038d8f](https://github.com/MeSeeFoo/argus-quant-engine/commit/f038d8f11dfde03b41515777cfad411f7e3d1e76))
* **feed-gateway:** queue market data in the application ([#82](https://github.com/MeSeeFoo/argus-quant-engine/issues/82)) ([b0d7a44](https://github.com/MeSeeFoo/argus-quant-engine/commit/b0d7a444b93a0c7360eaf76df4fe30d6001f15ad))
* **feed-gateway:** rename the Kafka slots to codecs and move the mappers ([#145](https://github.com/MeSeeFoo/argus-quant-engine/issues/145)) ([4badc8d](https://github.com/MeSeeFoo/argus-quant-engine/commit/4badc8d4d030522a5884be2e928f6813ca435622))
* **feed-gateway:** split the Kafka sender agent out of the publisher ([#145](https://github.com/MeSeeFoo/argus-quant-engine/issues/145)) ([7bf7af5](https://github.com/MeSeeFoo/argus-quant-engine/commit/7bf7af5ced5910993db0293e7744b6df8a2aa58f))
* **model-engine:** fix store sizes and keep only count windows ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([ae60aa0](https://github.com/MeSeeFoo/argus-quant-engine/commit/ae60aa06e0045948443ba4ab50a48df767667a8e))
* **model-engine:** make each input's name its instrument slot ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([c3e8310](https://github.com/MeSeeFoo/argus-quant-engine/commit/c3e8310deaba27675d3b28aed1dfdf4a24d0068f))
* **model-engine:** split the domain into packages by concept ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([401cc59](https://github.com/MeSeeFoo/argus-quant-engine/commit/401cc59aed5d6d36dbd6cb7ff86b26ad92f72fc5))
* move AgentLifecycle to a library of its own ([#135](https://github.com/MeSeeFoo/argus-quant-engine/issues/135)) ([87da3c7](https://github.com/MeSeeFoo/argus-quant-engine/commit/87da3c7e0c3840c2d4158a9efb8aaf303a905008))


### Documentation

* **adr:** conflate the top of book on a monotonic clock ([#109](https://github.com/MeSeeFoo/argus-quant-engine/issues/109)) ([952295a](https://github.com/MeSeeFoo/argus-quant-engine/commit/952295ac64ff5f33317d4ae223cd2171cdb723df))
* **adr:** conflate the top of book on event time ([#109](https://github.com/MeSeeFoo/argus-quant-engine/issues/109)) ([2301f48](https://github.com/MeSeeFoo/argus-quant-engine/commit/2301f486fdd018d3a064e93e0c010a02908d2743))
* **adr:** publish market data to Kafka from the feed gateway ([#97](https://github.com/MeSeeFoo/argus-quant-engine/issues/97)) ([c43248d](https://github.com/MeSeeFoo/argus-quant-engine/commit/c43248d065b1edf1e6f6f8c6c8af76a39db67e45))
* **adr:** publish market data to Kafka from the feed gateway ([#97](https://github.com/MeSeeFoo/argus-quant-engine/issues/97)) ([23415d3](https://github.com/MeSeeFoo/argus-quant-engine/commit/23415d3fefa6e42946871d7b8dac1618120b9b21))
* **adr:** record and replay sessions in the feed player ([#99](https://github.com/MeSeeFoo/argus-quant-engine/issues/99)) ([a4dc3ea](https://github.com/MeSeeFoo/argus-quant-engine/commit/a4dc3eae751f99ceeb63814e8bf9af25da25e304))
* **adr:** record and replay sessions in the feed player ([#99](https://github.com/MeSeeFoo/argus-quant-engine/issues/99)) ([121ea6a](https://github.com/MeSeeFoo/argus-quant-engine/commit/121ea6a515de6a1c204d1439991c5990e94696f6))
* **adr:** record how models produce outputs, share windows and fail to publish ([#112](https://github.com/MeSeeFoo/argus-quant-engine/issues/112)) ([23c6643](https://github.com/MeSeeFoo/argus-quant-engine/commit/23c6643fee89245a6d4322d28e758bcdbde1e32e))
* backfill code comments, comments only ([#133](https://github.com/MeSeeFoo/argus-quant-engine/issues/133)) ([ed0e26f](https://github.com/MeSeeFoo/argus-quant-engine/commit/ed0e26f2b295a62e0c153abffa582f9d959c574c))
* correct comments found in review ([#133](https://github.com/MeSeeFoo/argus-quant-engine/issues/133)) ([37c4cee](https://github.com/MeSeeFoo/argus-quant-engine/commit/37c4ceedb23653385240586b46ab1d8c42c0408c))
* correct what the READMEs say after the review ([#110](https://github.com/MeSeeFoo/argus-quant-engine/issues/110)) ([0bf2faa](https://github.com/MeSeeFoo/argus-quant-engine/commit/0bf2faa79d769f7f68ad9588e6d4e374599d3a1b))
* define what code comments must say ([#133](https://github.com/MeSeeFoo/argus-quant-engine/issues/133)) ([a7498c7](https://github.com/MeSeeFoo/argus-quant-engine/commit/a7498c7d14dbfe5980ac86073d09481091519072))
* design the model engine's stores and windows ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([018bfcb](https://github.com/MeSeeFoo/argus-quant-engine/commit/018bfcb380438cdc34b513ac1d3e27252b0f15ff))
* detect lost market data in the engine from the gateway's sequence only ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([78b25a6](https://github.com/MeSeeFoo/argus-quant-engine/commit/78b25a669ea8079434c64c0899c83857c888d263))
* **feed-gateway:** explain why AgentLifecycle is synchronized ([#82](https://github.com/MeSeeFoo/argus-quant-engine/issues/82)) ([7769fc9](https://github.com/MeSeeFoo/argus-quant-engine/commit/7769fc9db1f96b4e81ad5bf50dc9677869be740d))
* **feed-gateway:** link AgentLifecycle in its utils package ([#108](https://github.com/MeSeeFoo/argus-quant-engine/issues/108)) ([9459601](https://github.com/MeSeeFoo/argus-quant-engine/commit/94596012252a5a00c9ccb140e4d65ed736142995))
* flag wrong or stale comments in the reviewer agent ([#133](https://github.com/MeSeeFoo/argus-quant-engine/issues/133)) ([0172e8f](https://github.com/MeSeeFoo/argus-quant-engine/commit/0172e8f4a5cfaec6983066be42ac350cc0d02a5c))
* let contracts change in place until the first release ([#143](https://github.com/MeSeeFoo/argus-quant-engine/issues/143)) ([73fc3d0](https://github.com/MeSeeFoo/argus-quant-engine/commit/73fc3d07cf066c624d3c096487852b6a3635f6f6))
* refine ADR 0029 with per-window copies, the evaluator and backpressure ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([589fcfb](https://github.com/MeSeeFoo/argus-quant-engine/commit/589fcfbb6720c22719ea09069adc227094298050))
* size the model engine's stores from the models' windows ([#111](https://github.com/MeSeeFoo/argus-quant-engine/issues/111)) ([23617d3](https://github.com/MeSeeFoo/argus-quant-engine/commit/23617d35c2546c46fcb254d9939f3a1e69c8bc79))
* state who uses the agent lifecycle library today ([#135](https://github.com/MeSeeFoo/argus-quant-engine/issues/135)) ([14a2eb2](https://github.com/MeSeeFoo/argus-quant-engine/commit/14a2eb2f8284cf427c3b150429b63cdfd09831c8))


### Build

* **deps:** bump grafana/otel-lgtm ([a47b44f](https://github.com/MeSeeFoo/argus-quant-engine/commit/a47b44fdfdd7617669ec73c09b762b15c2d2417d))
* **deps:** bump grafana/otel-lgtm from 0.36.0 to 0.37.0 in /infra/docker in the images-minor-and-patch group ([5b416bf](https://github.com/MeSeeFoo/argus-quant-engine/commit/5b416bf4434dfa5d0b5eb419f6c1959495650143))
* **deps:** bump org.xerial.snappy:snappy-java ([a8420b7](https://github.com/MeSeeFoo/argus-quant-engine/commit/a8420b7be630e246ca638e33e182c87e48c12ed7))
* **deps:** bump org.xerial.snappy:snappy-java from 1.1.10.9 to 1.1.10.12 ([8623bef](https://github.com/MeSeeFoo/argus-quant-engine/commit/8623bef902bc3364f41fa54ab6fad280ab829516))
* **deps:** bump the images-minor-and-patch group ([c9da917](https://github.com/MeSeeFoo/argus-quant-engine/commit/c9da9176d676bbd0a40d0c3a1236fd90904d4591))
* **deps:** bump the images-minor-and-patch group across 1 directory with 2 updates ([ef4292f](https://github.com/MeSeeFoo/argus-quant-engine/commit/ef4292fbf28631334ae89af0a6bc4e71b61e00e6))
* **deps:** bump the images-minor-and-patch group across 1 directory with 3 updates ([fac8be2](https://github.com/MeSeeFoo/argus-quant-engine/commit/fac8be2699853d2591044ce4d0438c7b734d50d8))
* **deps:** bump the images-minor-and-patch group in /infra/docker with 2 updates ([7c31837](https://github.com/MeSeeFoo/argus-quant-engine/commit/7c318373b53170a79e24a7db6092faf91d015557))
* **deps:** bump the maven-minor-and-patch group across 1 directory with 17 updates ([c1303c5](https://github.com/MeSeeFoo/argus-quant-engine/commit/c1303c56e35675287da9f451a688aba308697400))
* **deps:** bump the maven-minor-and-patch group across 1 directory with 7 updates ([0ba8a6b](https://github.com/MeSeeFoo/argus-quant-engine/commit/0ba8a6bbc3620f572576136f1285d8a51f3edbe3))
* **deps:** bump the maven-minor-and-patch group across 1 directory with 9 updates ([a36a4ca](https://github.com/MeSeeFoo/argus-quant-engine/commit/a36a4ca0d54b17d92ca537540b5b393f2827e145))
* **deps:** bump the maven-minor-and-patch group across 1 directory with 9 updates ([f34fc32](https://github.com/MeSeeFoo/argus-quant-engine/commit/f34fc32a058a1ece9fcb8d010908a9d8b79f5611))
* **deps:** bump the maven-minor-and-patch group with 4 updates ([997cdf1](https://github.com/MeSeeFoo/argus-quant-engine/commit/997cdf1c12aa550c86ae943174296122f5b940f2))
* **deps:** run the same Apicurio version as its library, 3.3.6 ([#164](https://github.com/MeSeeFoo/argus-quant-engine/issues/164)) ([d064932](https://github.com/MeSeeFoo/argus-quant-engine/commit/d0649321bda1a8c4f076193ef46ec7130678211a))
* **deps:** store mvnw.cmd with LF line endings again ([#164](https://github.com/MeSeeFoo/argus-quant-engine/issues/164)) ([3cccfd5](https://github.com/MeSeeFoo/argus-quant-engine/commit/3cccfd5847ac8daf33d79b977dfc21e2dae2ab57))
* enforce code comments with Checkstyle and doclint ([#133](https://github.com/MeSeeFoo/argus-quant-engine/issues/133)) ([5ddfe24](https://github.com/MeSeeFoo/argus-quant-engine/commit/5ddfe2407b50f5cae54027099791fdd440f319c4))
* report deprecated API use so -Werror fails on it ([#108](https://github.com/MeSeeFoo/argus-quant-engine/issues/108)) ([3cd66a6](https://github.com/MeSeeFoo/argus-quant-engine/commit/3cd66a6e449c1574191065626a7363553070c29e))


### Continuous integration

* **deps:** bump the actions-minor-and-patch group across 1 directory with 4 updates ([fe3ae8f](https://github.com/MeSeeFoo/argus-quant-engine/commit/fe3ae8f46b959af425f2c454774aee3ad0ee11b4))
* **deps:** bump the actions-minor-and-patch group across 1 directory with 5 updates ([93f30aa](https://github.com/MeSeeFoo/argus-quant-engine/commit/93f30aa2fde2a5cd05434e31a431d0d83c459aaa))
* **deps:** bump the actions-minor-and-patch group with 2 updates ([0cd5fbf](https://github.com/MeSeeFoo/argus-quant-engine/commit/0cd5fbfc6b812b62d322804ee924bedcc2a81096))
* **deps:** bump zizmorcore/zizmor-action ([8ccac3e](https://github.com/MeSeeFoo/argus-quant-engine/commit/8ccac3ebf07eb1f0dee208943f61a4a3ebe6765f))
* **deps:** bump zizmorcore/zizmor-action from 0.7.1 to 0.8.0 in the actions-minor-and-patch group ([c50f13a](https://github.com/MeSeeFoo/argus-quant-engine/commit/c50f13aae5fda381e548bed894d49282d84d11d2))

## [0.2.0](https://github.com/MeSeeFoo/argus-quant-engine/compare/v0.1.0...v0.2.0) (2026-10-28)


### ⚠ BREAKING CHANGES

* **contracts:** the Signal message (SBE template 10, topic argus.signals.v1) and the Direction enum are removed. No consumer used them yet.

### Features

* add the architecture reviewer subagent ([#52](https://github.com/MeSeeFoo/argus-quant-engine/issues/52)) ([207ae8a](https://github.com/MeSeeFoo/argus-quant-engine/commit/207ae8a57e42254a83180c798f7986b8ad74da71))
* add the architecture reviewer subagent ([#52](https://github.com/MeSeeFoo/argus-quant-engine/issues/52)) ([408fa33](https://github.com/MeSeeFoo/argus-quant-engine/commit/408fa337addaf0468ebca828526a7f48687c8755))
* **contracts:** replace Signal with IndicatorValue and Alert ([#45](https://github.com/MeSeeFoo/argus-quant-engine/issues/45)) ([ed079ca](https://github.com/MeSeeFoo/argus-quant-engine/commit/ed079ca0c2d24d8032000399e105d937ad284d10))
* **feed-gateway:** map Binance market data to canonical values ([#68](https://github.com/MeSeeFoo/argus-quant-engine/issues/68)) ([f8ff0ce](https://github.com/MeSeeFoo/argus-quant-engine/commit/f8ff0ce859f7ab03dc73484aa9dae7a2184de95b))
* **feed-gateway:** map Binance market data to canonical values ([#68](https://github.com/MeSeeFoo/argus-quant-engine/issues/68)) ([cef0ad9](https://github.com/MeSeeFoo/argus-quant-engine/commit/cef0ad919d2329d86f72c78b22d9f864b2fd18b5))
* **feed-gateway:** publish canonical market data over Aeron ([#69](https://github.com/MeSeeFoo/argus-quant-engine/issues/69)) ([c2571f6](https://github.com/MeSeeFoo/argus-quant-engine/commit/c2571f6f304384aec161ccac42b1ca2e6610353c))
* **feed-gateway:** publish canonical market data over Aeron ([#69](https://github.com/MeSeeFoo/argus-quant-engine/issues/69)) ([9c8f7f8](https://github.com/MeSeeFoo/argus-quant-engine/commit/9c8f7f8c9f613e21e3227c08a8e049d43e883d9d))
* **feed-gateway:** scaffold the feed gateway service ([#67](https://github.com/MeSeeFoo/argus-quant-engine/issues/67)) ([370b25b](https://github.com/MeSeeFoo/argus-quant-engine/commit/370b25b1b8f46bd76b26fa1b7ecbebd6e18c2d9c))
* **feed-gateway:** scaffold the feed gateway service ([#67](https://github.com/MeSeeFoo/argus-quant-engine/issues/67)) ([0fd6581](https://github.com/MeSeeFoo/argus-quant-engine/commit/0fd65819e29b964069e391951304dfb61f622540))
* **infra:** provision the Kafka topics of the revised architecture ([#46](https://github.com/MeSeeFoo/argus-quant-engine/issues/46)) ([ef787bd](https://github.com/MeSeeFoo/argus-quant-engine/commit/ef787bd30e4d808aa0134a6f93768a24f6cd6787))


### Bug fixes

* **build:** override snappy-java to a version without known vulnerabilities ([#85](https://github.com/MeSeeFoo/argus-quant-engine/issues/85)) ([66c7b6c](https://github.com/MeSeeFoo/argus-quant-engine/commit/66c7b6c7cc873d5d79d4a13dd976fd235a9b3d0e))
* **build:** upgrade Spring Boot to 4.1.2 for Tomcat and Jackson fixes ([#85](https://github.com/MeSeeFoo/argus-quant-engine/issues/85)) ([1c496db](https://github.com/MeSeeFoo/argus-quant-engine/commit/1c496db4eaa5c8a1b118b8ac372bfa3c40e9e41f))
* **ci:** scan every module for vulnerabilities and fix the findings ([#85](https://github.com/MeSeeFoo/argus-quant-engine/issues/85)) ([f79b6c3](https://github.com/MeSeeFoo/argus-quant-engine/commit/f79b6c3844236eb674a2721843b91d06f695be1d))
* **feed-gateway:** check Binance frame lengths before decoding ([#68](https://github.com/MeSeeFoo/argus-quant-engine/issues/68)) ([1c5aafd](https://github.com/MeSeeFoo/argus-quant-engine/commit/1c5aafd122eb61d9efff9be1334417eb4a4fae38))
* **feed-gateway:** retry term rotations and schedule heartbeats on a monotonic clock ([#69](https://github.com/MeSeeFoo/argus-quant-engine/issues/69)) ([23d6d81](https://github.com/MeSeeFoo/argus-quant-engine/commit/23d6d81ceca84e0cb1318c019758bd3c7fe04965))


### Documentation

* add a story issue template ([#63](https://github.com/MeSeeFoo/argus-quant-engine/issues/63)) ([964de1a](https://github.com/MeSeeFoo/argus-quant-engine/commit/964de1ac53eed61c05a98e636bf1dba1253adea7))
* add issue and pull request templates ([#10](https://github.com/MeSeeFoo/argus-quant-engine/issues/10)) ([e1f3578](https://github.com/MeSeeFoo/argus-quant-engine/commit/e1f35782614718eab8aee904dd84be368c66ecc8))
* add project instructions for Claude Code ([#49](https://github.com/MeSeeFoo/argus-quant-engine/issues/49)) ([7861f65](https://github.com/MeSeeFoo/argus-quant-engine/commit/7861f6537e8ca047ddd985f2bcf4ea897c185914))
* add project instructions for Claude Code ([#49](https://github.com/MeSeeFoo/argus-quant-engine/issues/49)) ([dc437f9](https://github.com/MeSeeFoo/argus-quant-engine/commit/dc437f9fc1476bf72908caac662ac24c057bb1da))
* add repository conventions, templates and contributing guide ([#10](https://github.com/MeSeeFoo/argus-quant-engine/issues/10)) ([a512b41](https://github.com/MeSeeFoo/argus-quant-engine/commit/a512b412f4141ed093f056a1e602b93a40cbc116))
* add the contributing guide and explain the trunk-based branching model ([#10](https://github.com/MeSeeFoo/argus-quant-engine/issues/10)) ([29c9a67](https://github.com/MeSeeFoo/argus-quant-engine/commit/29c9a67dea13ae2613654cc37ada6825490a2b5e))
* **adr:** add the ADR template, index and process ([#11](https://github.com/MeSeeFoo/argus-quant-engine/issues/11)) ([77f5954](https://github.com/MeSeeFoo/argus-quant-engine/commit/77f59546874825254f0f5ec78d44fe956411e5d3))
* **adr:** avoid a placeholder link in the ADR template ([#11](https://github.com/MeSeeFoo/argus-quant-engine/issues/11)) ([28c6729](https://github.com/MeSeeFoo/argus-quant-engine/commit/28c67292ecdf6be7c0daa708a3b9436656e99d8b))
* **adr:** document model promotion and the MiFID II regulatory archive ([#44](https://github.com/MeSeeFoo/argus-quant-engine/issues/44)) ([c6f4525](https://github.com/MeSeeFoo/argus-quant-engine/commit/c6f45250c337d280fab21c4d5199bf56813bee7a))
* **adr:** record the decisions taken before the architecture review ([#11](https://github.com/MeSeeFoo/argus-quant-engine/issues/11)) ([3c46591](https://github.com/MeSeeFoo/argus-quant-engine/commit/3c46591139d80b75089017a190c8377a77dc3dac))
* **adr:** record the market data and platform decisions of the architecture review ([#43](https://github.com/MeSeeFoo/argus-quant-engine/issues/43)) ([f71f47f](https://github.com/MeSeeFoo/argus-quant-engine/commit/f71f47f58b6ead6db672fd47256ae4ccefc991ed))
* **adr:** record the model engine decisions of the architecture review ([#42](https://github.com/MeSeeFoo/argus-quant-engine/issues/42)) ([45a028c](https://github.com/MeSeeFoo/argus-quant-engine/commit/45a028c16bd55b52f3d40f4ea7b37a037d674528))
* **ci:** document how nightly failures become issues ([#87](https://github.com/MeSeeFoo/argus-quant-engine/issues/87)) ([c626903](https://github.com/MeSeeFoo/argus-quant-engine/commit/c626903a5c177fb32cd7ef4e47344745552329a4))
* **contracts:** define a heartbeat sequence of 0 ([#69](https://github.com/MeSeeFoo/argus-quant-engine/issues/69)) ([25d4224](https://github.com/MeSeeFoo/argus-quant-engine/commit/25d4224ea8819d8d4c5732483c1f5db7a4d87e69))
* **contracts:** describe IndicatorValue, Alert and how to retire a message ([#45](https://github.com/MeSeeFoo/argus-quant-engine/issues/45)) ([297d2e3](https://github.com/MeSeeFoo/argus-quant-engine/commit/297d2e3cea0e0e07a3a677c7b6ee2af56413e27c))
* describe how to invoke the reviewer agent ([#52](https://github.com/MeSeeFoo/argus-quant-engine/issues/52)) ([9b7bfd1](https://github.com/MeSeeFoo/argus-quant-engine/commit/9b7bfd192a06f9dc220d3d2726cdb45769430359))
* describe the Claude Code settings and hooks ([#50](https://github.com/MeSeeFoo/argus-quant-engine/issues/50)) ([3d5d56c](https://github.com/MeSeeFoo/argus-quant-engine/commit/3d5d56c08926c06114d9d8808b99a689daae72d8))
* describe the revised architecture in the README and the roadmap ([#41](https://github.com/MeSeeFoo/argus-quant-engine/issues/41)) ([dac1d7f](https://github.com/MeSeeFoo/argus-quant-engine/commit/dac1d7fa154606b5fb97783452f95d9d7f059f3f))
* link the ADRs from the contributing guide and check docs/adr links again ([#11](https://github.com/MeSeeFoo/argus-quant-engine/issues/11)) ([0d3f18f](https://github.com/MeSeeFoo/argus-quant-engine/commit/0d3f18fff26f0715d5a562c140e99896d052a8c4))
* link the contributing guide from the README ([#10](https://github.com/MeSeeFoo/argus-quant-engine/issues/10)) ([1e10458](https://github.com/MeSeeFoo/argus-quant-engine/commit/1e10458277ad5bc8154ef07d304b30c4606822ce))
* list the feed gateway among the existing modules ([#67](https://github.com/MeSeeFoo/argus-quant-engine/issues/67)) ([9250df1](https://github.com/MeSeeFoo/argus-quant-engine/commit/9250df14a266301b773ef265b4d8913487f3eb80))
* record the architecture decisions and close the architecture review ([#11](https://github.com/MeSeeFoo/argus-quant-engine/issues/11)) ([ed05db3](https://github.com/MeSeeFoo/argus-quant-engine/commit/ed05db3127b5076a5491a6995e7c1010b5fed90d))
* tick phase 0 in the README roadmap ([#49](https://github.com/MeSeeFoo/argus-quant-engine/issues/49)) ([59453e1](https://github.com/MeSeeFoo/argus-quant-engine/commit/59453e106e02fb9806bdbc81190e9abb145db8c0))
* track work as epics, stories and tasks ([#63](https://github.com/MeSeeFoo/argus-quant-engine/issues/63)) ([cf9934b](https://github.com/MeSeeFoo/argus-quant-engine/commit/cf9934bd182971bc6da0795c65291058a534b1fc))
* track work as epics, stories and tasks ([#63](https://github.com/MeSeeFoo/argus-quant-engine/issues/63)) ([3c2b5d9](https://github.com/MeSeeFoo/argus-quant-engine/commit/3c2b5d96892fba84c38634c4db0fb1b4cb7de7aa))


### Build

* **deps:** bump sbe-tool to 1.41.0 ([#68](https://github.com/MeSeeFoo/argus-quant-engine/issues/68)) ([b82b44a](https://github.com/MeSeeFoo/argus-quant-engine/commit/b82b44a12bfe033259dabefe31baf1fea7bc4240))
* **deps:** bump the maven-minor-and-patch group across 1 directory with 2 updates ([e62cd3b](https://github.com/MeSeeFoo/argus-quant-engine/commit/e62cd3b3fe455ea2a958f5f572f01f71b409ed07))
* **deps:** bump the maven-minor-and-patch group across 1 directory with 2 updates ([256b569](https://github.com/MeSeeFoo/argus-quant-engine/commit/256b56913405e5f9ccb6b57337128d094cf53889))
* **feed-gateway:** generate Binance's SBE stream codecs ([#68](https://github.com/MeSeeFoo/argus-quant-engine/issues/68)) ([d410547](https://github.com/MeSeeFoo/argus-quant-engine/commit/d410547487ae939f062e291d115d979d7351956d))
* manage the argus-contracts version ([#69](https://github.com/MeSeeFoo/argus-quant-engine/issues/69)) ([e40e95d](https://github.com/MeSeeFoo/argus-quant-engine/commit/e40e95dd91cc862ab78c9a8e90ba8f965ee6e0fd))
* manage the maven-jar-plugin version ([#67](https://github.com/MeSeeFoo/argus-quant-engine/issues/67)) ([8dd3b9b](https://github.com/MeSeeFoo/argus-quant-engine/commit/8dd3b9b16f9e4faf23d00853077796e3a98ea4ab))
* store mvnw.cmd with LF line endings again ([#32](https://github.com/MeSeeFoo/argus-quant-engine/issues/32)) ([489baca](https://github.com/MeSeeFoo/argus-quant-engine/commit/489baca39b14c2de3b827c04785dd95eb7a8c86a))


### Continuous integration

* check that files keep the line endings set in .gitattributes ([#37](https://github.com/MeSeeFoo/argus-quant-engine/issues/37)) ([ef00d65](https://github.com/MeSeeFoo/argus-quant-engine/commit/ef00d6574d8ac94a3d4ebe47bab03df44baec62b))
* check that files keep the line endings set in .gitattributes ([#37](https://github.com/MeSeeFoo/argus-quant-engine/issues/37)) ([71cb534](https://github.com/MeSeeFoo/argus-quant-engine/commit/71cb534e6f66468ca333a78ad8fe6921c0a4372e))
* fix shellcheck findings in the Windows failure description ([#87](https://github.com/MeSeeFoo/argus-quant-engine/issues/87)) ([b11daef](https://github.com/MeSeeFoo/argus-quant-engine/commit/b11daefbf155a719ab854fda82037577d1ea5430))
* keep only the useful Maven errors in the Windows failure issue ([#87](https://github.com/MeSeeFoo/argus-quant-engine/issues/87)) ([7d622c4](https://github.com/MeSeeFoo/argus-quant-engine/commit/7d622c4344d5056fc123d7fd35bf7af6cf8189ff))
* one nightly-failure issue per distinct error, with its details ([#87](https://github.com/MeSeeFoo/argus-quant-engine/issues/87)) ([cab91c6](https://github.com/MeSeeFoo/argus-quant-engine/commit/cab91c6010075e72f15f39b648c32545d31296b6))
* open one nightly-failure issue per distinct error, with its details ([#87](https://github.com/MeSeeFoo/argus-quant-engine/issues/87)) ([4294520](https://github.com/MeSeeFoo/argus-quant-engine/commit/42945205daa0d2963fa59280926f90b4c0868faf))
* reject force-pushes on every branch ([#59](https://github.com/MeSeeFoo/argus-quant-engine/issues/59)) ([c8c7233](https://github.com/MeSeeFoo/argus-quant-engine/commit/c8c723324db76be1f9961224aae9f4b5783291a0))
* reject force-pushes on every branch ([#59](https://github.com/MeSeeFoo/argus-quant-engine/issues/59)) ([9b5373e](https://github.com/MeSeeFoo/argus-quant-engine/commit/9b5373e6643bdab15c4a797624a880cd10278458))
* require the line endings check on main ([#37](https://github.com/MeSeeFoo/argus-quant-engine/issues/37)) ([acae894](https://github.com/MeSeeFoo/argus-quant-engine/commit/acae894dede0858a3b73ff4be7fd7f5d5138467c))
* run the Claude Code hooks on Linux and Windows ([#50](https://github.com/MeSeeFoo/argus-quant-engine/issues/50)) ([f7eb91e](https://github.com/MeSeeFoo/argus-quant-engine/commit/f7eb91ec3de654027f6473a4c0c60f046199b870))
* scan the dependencies Maven resolves instead of the pom.xml files ([#85](https://github.com/MeSeeFoo/argus-quant-engine/issues/85)) ([d6db984](https://github.com/MeSeeFoo/argus-quant-engine/commit/d6db9848166c3b081fd215761b2c43dde5266db9))

## 0.1.0 (2026-10-16)


### Features

* **build:** add ArchUnit rules for the hexagonal architecture ([#8](https://github.com/MeSeeFoo/argus-quant-engine/issues/8)) ([5978b48](https://github.com/MeSeeFoo/argus-quant-engine/commit/5978b4860d9eab45c993a0e78aa6447b7402ca96))
* **contracts:** add fast-path SBE schema and codec generation ([#4](https://github.com/MeSeeFoo/argus-quant-engine/issues/4)) ([a1f7d3d](https://github.com/MeSeeFoo/argus-quant-engine/commit/a1f7d3d95cb9c0392e4dff03077218762cc91587))
* **contracts:** add Kafka Protobuf schemas and code generation ([#5](https://github.com/MeSeeFoo/argus-quant-engine/issues/5)) ([6f3768e](https://github.com/MeSeeFoo/argus-quant-engine/commit/6f3768e602a5f6c4daf31d0c2b99a1c614e6ee33))
* **contracts:** Protobuf schemas for Kafka ([#5](https://github.com/MeSeeFoo/argus-quant-engine/issues/5)) ([c48e2f6](https://github.com/MeSeeFoo/argus-quant-engine/commit/c48e2f64a2c76697059f0d82c4d4fb97972edd6c))
* **contracts:** SBE schemas for the fast path ([#4](https://github.com/MeSeeFoo/argus-quant-engine/issues/4)) ([9a80fa8](https://github.com/MeSeeFoo/argus-quant-engine/commit/9a80fa838880ef8b68d3469ecb23438a4d03b37a))
* **infra:** add local Docker Compose infrastructure ([#6](https://github.com/MeSeeFoo/argus-quant-engine/issues/6)) ([09d5438](https://github.com/MeSeeFoo/argus-quant-engine/commit/09d54387d0b378dace8ca67a1fc7709e64f60168))
* **infra:** automatic Kafka topic provisioning ([#7](https://github.com/MeSeeFoo/argus-quant-engine/issues/7)) ([88ec2ee](https://github.com/MeSeeFoo/argus-quant-engine/commit/88ec2eee85dc3b7d44a3410c4d62634856923b8a))
* **infra:** local infrastructure with Docker Compose ([#6](https://github.com/MeSeeFoo/argus-quant-engine/issues/6)) ([a2cd80e](https://github.com/MeSeeFoo/argus-quant-engine/commit/a2cd80e5a687d07fa9a112f2a89e87d073f964b6))
* **infra:** provision Kafka topics from a versioned definition file ([#7](https://github.com/MeSeeFoo/argus-quant-engine/issues/7)) ([d8badf3](https://github.com/MeSeeFoo/argus-quant-engine/commit/d8badf36f09f9d2a4d14b8888a0a6496f56b6f70))


### Bug fixes

* **build:** override lz4-java to a version without known vulnerabilities ([#29](https://github.com/MeSeeFoo/argus-quant-engine/issues/29)) ([4576e63](https://github.com/MeSeeFoo/argus-quant-engine/commit/4576e6343ab09aa1038a8f74d247a6b50a025bec))
* **ci:** fix the SonarQube organisation and the first release version ([#34](https://github.com/MeSeeFoo/argus-quant-engine/issues/34)) ([5961b81](https://github.com/MeSeeFoo/argus-quant-engine/commit/5961b812bf1ae7dec8b5db299a0ec4c109d8a799))
* **ci:** run the Maven Wrapper from the current directory on Windows ([#29](https://github.com/MeSeeFoo/argus-quant-engine/issues/29)) ([91be410](https://github.com/MeSeeFoo/argus-quant-engine/commit/91be4109da2cf55d79a5667d5a819e1bce5d4a46))
* **ci:** start the release numbering at 0.1.0 ([#34](https://github.com/MeSeeFoo/argus-quant-engine/issues/34)) ([8e22b3d](https://github.com/MeSeeFoo/argus-quant-engine/commit/8e22b3d4e961826e5ce4dc4b694730c67af84ede))
* **ci:** use the real SonarQube Cloud organisation key ([#34](https://github.com/MeSeeFoo/argus-quant-engine/issues/34)) ([3ed6566](https://github.com/MeSeeFoo/argus-quant-engine/commit/3ed6566821a144229b1396a14d67593778d57ae5))


### Refactoring

* **build:** use ArchUnit's onionArchitecture for layer rules ([#8](https://github.com/MeSeeFoo/argus-quant-engine/issues/8)) ([ccb7a01](https://github.com/MeSeeFoo/argus-quant-engine/commit/ccb7a01880d568434fe3583cb12eabae8f240dd5))
* **contracts:** replace Kafka Candle with BestBidAsk ([#5](https://github.com/MeSeeFoo/argus-quant-engine/issues/5)) ([0813c4b](https://github.com/MeSeeFoo/argus-quant-engine/commit/0813c4b7d480148a735917e1214847241b778fbf))


### Documentation

* add the CI badge and describe the pipeline ([#9](https://github.com/MeSeeFoo/argus-quant-engine/issues/9)) ([122c6f9](https://github.com/MeSeeFoo/argus-quant-engine/commit/122c6f9132209b20aa41455d88622595488ae038))
* **contracts:** document fast-path messages and versioning ([#4](https://github.com/MeSeeFoo/argus-quant-engine/issues/4)) ([fc5c515](https://github.com/MeSeeFoo/argus-quant-engine/commit/fc5c515e2fe12525790e279805f5961a37a152c9))
* **contracts:** document Kafka messages, conventions and schema evolution ([#5](https://github.com/MeSeeFoo/argus-quant-engine/issues/5)) ([4150639](https://github.com/MeSeeFoo/argus-quant-engine/commit/41506395eb2c12c8a103fed3f170a6591e8e14fe))
* describe the CI pipelines, when they run and how to run them by hand ([#21](https://github.com/MeSeeFoo/argus-quant-engine/issues/21)) ([ac8beea](https://github.com/MeSeeFoo/argus-quant-engine/commit/ac8beea1a85aefd8a799f7ee6c26cf59c5b382d8))
* document how to start, stop and reset the local environment ([#6](https://github.com/MeSeeFoo/argus-quant-engine/issues/6)) ([290fb91](https://github.com/MeSeeFoo/argus-quant-engine/commit/290fb913496e5d6764bafa248ba02f269872d956))
* document Kafka topic provisioning ([#7](https://github.com/MeSeeFoo/argus-quant-engine/issues/7)) ([cdd1e6b](https://github.com/MeSeeFoo/argus-quant-engine/commit/cdd1e6ba64b47defcd97dc497529edbf67492442))
* document the Actions permission that release-please needs ([#34](https://github.com/MeSeeFoo/argus-quant-engine/issues/34)) ([c1ab217](https://github.com/MeSeeFoo/argus-quant-engine/commit/c1ab217835c43f4cf8e991548762496023c4fd3c))
* explain how new services apply the architecture rules ([#8](https://github.com/MeSeeFoo/argus-quant-engine/issues/8)) ([c3f15fa](https://github.com/MeSeeFoo/argus-quant-engine/commit/c3f15fa6ef9826552690a1bdead1c8411d211aff))
* **infra:** explain the purpose of each Kafka topic ([#7](https://github.com/MeSeeFoo/argus-quant-engine/issues/7)) ([fe7165b](https://github.com/MeSeeFoo/argus-quant-engine/commit/fe7165b0173fe8afdf338786a6f0ec1f08fc78b8))
* keep every market tick on Kafka and compute candles on request ([#5](https://github.com/MeSeeFoo/argus-quant-engine/issues/5)) ([78c9504](https://github.com/MeSeeFoo/argus-quant-engine/commit/78c9504439b2fa1572a56b7ea059b1e0105d647b))
* **readme:** explain how to build the project ([#1](https://github.com/MeSeeFoo/argus-quant-engine/issues/1)) ([4036266](https://github.com/MeSeeFoo/argus-quant-engine/commit/40362666485ee61cf1b4795222ef4c1bdbc807ce))
* remove a duplicated sentence in the hexagonal architecture section ([#9](https://github.com/MeSeeFoo/argus-quant-engine/issues/9)) ([4b0ace9](https://github.com/MeSeeFoo/argus-quant-engine/commit/4b0ace9b9278ac56d9d7b430c7deeeb779d7013a))
* revised architecture and roadmap ([e81ccc3](https://github.com/MeSeeFoo/argus-quant-engine/commit/e81ccc36add0d20bd5c95979f7326ab2aa16db2a))
* revised architecture and roadmap ([#3](https://github.com/MeSeeFoo/argus-quant-engine/issues/3)) ([e81ccc3](https://github.com/MeSeeFoo/argus-quant-engine/commit/e81ccc36add0d20bd5c95979f7326ab2aa16db2a))


### Build

* add Error Prone and NullAway to the compiler ([#23](https://github.com/MeSeeFoo/argus-quant-engine/issues/23)) ([d669644](https://github.com/MeSeeFoo/argus-quant-engine/commit/d669644765bb6c2e0a882bd342e0cc6127fba438))
* add Maven Wrapper pinned to Maven 3.9.16 ([#1](https://github.com/MeSeeFoo/argus-quant-engine/issues/1)) ([3325c0b](https://github.com/MeSeeFoo/argus-quant-engine/commit/3325c0b3a7fbc5657c2a53222c9f4531db6da1af))
* add parent POM with centralised versions, Enforcer and Spotless ([#1](https://github.com/MeSeeFoo/argus-quant-engine/issues/1)) ([64d9f38](https://github.com/MeSeeFoo/argus-quant-engine/commit/64d9f380d09ad952e2f62c8178a8f04d88de5c56))
* enforce coverage thresholds with JaCoCo ([#22](https://github.com/MeSeeFoo/argus-quant-engine/issues/22)) ([fcb2aa2](https://github.com/MeSeeFoo/argus-quant-engine/commit/fcb2aa2294e95b0244193df1e6a619887b774976))
* Maven multi-module build ([#1](https://github.com/MeSeeFoo/argus-quant-engine/issues/1)) ([bd70929](https://github.com/MeSeeFoo/argus-quant-engine/commit/bd70929b5a5764f08af5b5d43cc9593642b9f244))
* rename groupId to com.argus ([#1](https://github.com/MeSeeFoo/argus-quant-engine/issues/1)) ([10558a7](https://github.com/MeSeeFoo/argus-quant-engine/commit/10558a7cbeb14a52e6cc7b41d461cf3ce6068c45))


### Continuous integration

* add a nightly pipeline for Windows, external links and vulnerabilities ([#29](https://github.com/MeSeeFoo/argus-quant-engine/issues/29)) ([ff68633](https://github.com/MeSeeFoo/argus-quant-engine/commit/ff686335ea2589507e3193afb1ea725e3fc57214))
* add pull request checks for conventions, dependencies, links and workflows ([#25](https://github.com/MeSeeFoo/argus-quant-engine/issues/25)) ([4ff3206](https://github.com/MeSeeFoo/argus-quant-engine/commit/4ff3206923fe9afadd811dfc896d64619b2f1aea))
* add the SonarQube Cloud quality gate ([#24](https://github.com/MeSeeFoo/argus-quant-engine/issues/24)) ([37f9e88](https://github.com/MeSeeFoo/argus-quant-engine/commit/37f9e88e4d92009b82364262a5aabe32a0286848))
* automate releases with release-please and attach an SBOM ([#28](https://github.com/MeSeeFoo/argus-quant-engine/issues/28)) ([db4c0f9](https://github.com/MeSeeFoo/argus-quant-engine/commit/db4c0f9ce30867adacb63e7aa11cd3198931c03b))
* build, test and smoke-test the Compose stack on GitHub Actions ([#9](https://github.com/MeSeeFoo/argus-quant-engine/issues/9)) ([6744dfe](https://github.com/MeSeeFoo/argus-quant-engine/commit/6744dfe6ff52505982fd0dc2b5ba490b263c6540))
* detect breaking changes in the Protobuf contracts with buf ([#26](https://github.com/MeSeeFoo/argus-quant-engine/issues/26)) ([a45ddde](https://github.com/MeSeeFoo/argus-quant-engine/commit/a45dddefdb41db366d485315effe12c85d790a46))
* GitHub Actions pipeline with build, test reports and Compose smoke test ([#9](https://github.com/MeSeeFoo/argus-quant-engine/issues/9)) ([487f1dc](https://github.com/MeSeeFoo/argus-quant-engine/commit/487f1dc54fe39b377ec1a3547d73f7a2b9ad0002))
* pin every action to a commit SHA and add Dependabot ([#27](https://github.com/MeSeeFoo/argus-quant-engine/issues/27)) ([2f8e7fd](https://github.com/MeSeeFoo/argus-quant-engine/commit/2f8e7fda1dc04672cad9ba3bcee0e0b30498dad3))
* protect main with a ruleset that requires the CI checks ([#30](https://github.com/MeSeeFoo/argus-quant-engine/issues/30)) ([4e77891](https://github.com/MeSeeFoo/argus-quant-engine/commit/4e778910e81c1491e75f58e8cc8737944bbc04e0))
* quality gates, security checks, releases and nightly pipeline ([#9](https://github.com/MeSeeFoo/argus-quant-engine/issues/9)) ([dbb1469](https://github.com/MeSeeFoo/argus-quant-engine/commit/dbb1469af7758fe10f60ac22ec4fa57ab7086f09))
