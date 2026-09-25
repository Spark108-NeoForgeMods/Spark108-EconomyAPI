# Spark108-EconomyApi

Единый серверный API экономики для модов Spark108 на NeoForge 1.21.1.

## Режимы

Настройки создаются в `config/spark108/economyapi/config.yml`:

```yaml
provider: builtin
currency: coins
sdm_currency: auto
```

Значения `provider`:

- `builtin` — собственный баланс, который хранится в `config/spark108/economyapi/balances.yml` с точностью до 0.01.
- `magic-coins-legacy` — встроенный целочисленный счёт Magic Coins **1.0.9**.
- `sg-economy` — баланс SG Economy **1.1.0**. Magic Coins 1.2.0 для этого режима не требуется.
- `sdm-economy` — баланс SDM Economy. `sdm_currency: auto` выбирает первую валюту.

Также принимаются старые имена `eg-economy-api` и `sdm-economy-api`.
Переключение режима **не переносит балансы** между модами. Изменения вступают в силу после перезапуска или `/spark108economy reload` (OP 2).

## API

Класс `ru.spark108.economyapi.SparkEconomyApi` предоставляет:

- `balance(server, uuid[, currency])`;
- `set(server, uuid, amount[, currency])`;
- `deposit(server, uuid, amount[, currency])`;
- `withdraw(server, uuid, amount[, currency])`;
- `transfer(server, sender, receiver, amount[, currency])`;
- `accounts(server)`, `currency([requested])`, `provider()`, `available()`, `supportsOffline()`, `validAmount(amount)`.

Операции возвращают `EconomyResult` со статусом и итоговым балансом при успехе. Вызывайте API из серверного потока. Необязательный аргумент `currency` имеет смысл для SDM Economy; `auto` выбирает настроенную валюту.

Magic Coins 1.0.9 и SG Economy предоставляют доступ только к онлайн-игрокам; для них `accounts` перечисляет только онлайн-игроков. В Magic Coins суммы целые. В SG Economy точность соответствует настройке десятичной валюты самого мода. Встроенный режим и SDM Economy поддерживают офлайн-счета.

При ошибке сохранения встроенного баланса операция возвращает `STORAGE_ERROR`, а изменение в памяти отменяется.
