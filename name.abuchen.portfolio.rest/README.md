# REST API and MCP server

A local HTTP/JSON API into the *running* Portfolio Performance application, so that scripts and
agents can read and edit the data of open portfolio files. The server listens on the loopback
interface only and is off by default.

It has **two front doors on one port**: this REST API, for `curl`, scripts and the CLI plugin; and
an [MCP endpoint](#the-mcp-endpoint) at `POST /mcp`, for chat clients that cannot run a script. They
are the same operations, and they must answer the same question the same way.

The design decisions behind the API — and the alternatives that were rejected — are recorded in
[ADR 0002](../docs/adr/0002-local-rest-api-for-scripts-and-agents.md); the MCP endpoint's
authentication choice is recorded in
[ADR 0005](../docs/adr/0005-authenticate-the-mcp-endpoint-with-rest-api-tokens.md).

## Enabling it

Preferences → **MCP Server & REST API**:

1. Tick **Enable MCP server and REST API (localhost only)**. Optionally change the port
   (default **5712**).
2. Enable the individual files you want to expose, and optionally give each an **alias**.

Both switches are required: the server only serves a file that is globally enabled *and*
individually enabled. A file that has never been saved has no path and therefore cannot be enabled —
save it first.

## Getting a token (interactive pairing)

Every client holds its **own** bearer token. A program obtains one by asking the user:

```bash
# 1. file an access request — no token needed for this
curl -s -X POST -d '{"clientName": "My Script"}' http://127.0.0.1:5712/v1/auth/requests
# → {"id": "…", "status": "pending"}

# 2. the user approves or declines inside Portfolio Performance; poll every 1–2s
curl -s http://127.0.0.1:5712/v1/auth/requests/<id>
# → {"status": "pending"} … then {"status": "approved", "token": "…", "persistent": true}
```

The approval prompt offers **Allow for this session** (the token dies when the application quits),
**Always allow** (persistent), and **Decline**. The token is delivered **exactly once** — store it.
`persistent` says whether it survives a restart: `false` for a session grant, and also for an
always-allow grant the application could not record — pair again after the next start.
A request expires after 2 minutes; only one may be pending at a time, and a decline imposes a
cool-down (both reported `429` with `Retry-After`). Every `401` names the pairing endpoint in its
`pairingEndpoint` field, so the flow is discoverable at runtime.

The preference page lists all authorized clients with their last use, lets the user **revoke** each
individually (effective immediately), and can mint a token manually via **Add client** — the path
for headless setups where nobody watches the screen. Tokens are stored hashed; a lost token cannot
be re-displayed, only replaced. When the client file cannot be written as a client is revoked, the
page says so: the revocation holds for this run and is written with a later request once the file
can be written again, tried at most once a minute.

## Talking to it

Base URL `http://127.0.0.1:5712/v1`, bearer token on every request:

```bash
TOKEN=<from pairing, or Preferences → MCP Server & REST API → Add client>
curl -s -H "Authorization: Bearer $TOKEN" http://127.0.0.1:5712/v1/files
```

The API can only be addressed as loopback (`127.0.0.1`, `[::1]`, `localhost`), and any request that
carries an `Origin` header is rejected — a web page cannot reach this API, by design.

## The MCP endpoint

`POST /mcp` speaks the Model Context Protocol over Streamable HTTP, offering a named tool for
every operation above but a few deliberate absences — the version endpoint, the OpenAPI document
and the pairing flow, which a model must neither pull into its context nor drive. Point a client
at `http://127.0.0.1:5712/mcp` and give it an
`Authorization: Bearer …` header — **Add client** assembles both, at the one moment the token
exists. Same switch, same port, same tokens; there is nothing extra to install.

- **A tool call is streamed when the client takes a stream.** With `Accept: text/event-stream` a
  `tools/call` is answered as an event stream: `notifications/progress` while it waits for the UI
  thread, for a calculation slot or for the calculation — if the call carries a
  `_meta.progressToken` — a `: keepalive` comment every 15 seconds in any case, and the result as
  the last event. Everything else, and a client that accepts only JSON, gets `application/json`.
  A client that stops reading a stream holds its request for up to 10 minutes — the JDK's response
  time limit — not for the 30 seconds after which a plain answer is given up.
  `GET` answers `405`: the server has nothing to say unasked.
- **A session is optional.** `initialize` returns an `Mcp-Session-Id`. With it, a
  `notifications/cancelled` stops the streamed call it names: a call still waiting for the UI
  thread or for a slot never runs — a write the client no longer wants is not applied — and the
  per-instrument calculations stop before the next instrument; the engines below cannot be
  interrupted, so a single long calculation inside them still runs to its end. Only a streamed call
  can be cancelled: one answered as JSON runs to its end, its answer being all the client gets. Two
  calls running in one session cannot share an id. A client that hangs up on a stream counts as
  having cancelled. `DELETE /mcp` ends the session. `initialize` must not be part of a batch. A
  request without a session id is served as before and only cannot be cancelled; one with an id the
  server does not know — the application was restarted — is answered `404`, the protocol's signal
  to initialize again.
- **Authorisation is per JSON-RPC method.** `initialize`, `tools/list` and `ping` answer without a
  token; `tools/call` requires one and, lacking it, returns HTTP 200 with `isError: true`. A `401`
  is invisible in a chat client's UI, so the refusal has to reach the chat. `/.well-known/*` answers
  `404`: there is no authorization server here.
- **A tool result is compact; its values are the REST API's.** Not one number is rounded or
  recomputed, but the shape is cut down for a model: `items` becomes a table (`columns` once, then
  one array per row, nested groups as dotted columns such as `gains.realizedCapitalGains`); an
  amount in the `reportingCurrency` is a bare number, while one in another currency - or a column
  holding even one such amount - keeps a `<column>.currency` beside it, and a `price` always keeps
  its currency; a holding's four price-age fields become one `priceNote`, present only for a stale
  or a hand-maintained price; the file list drops `id` (always `use` again) and `path`; in a table
  of 20 rows or more, the fields only one row in ten or fewer has move into one column `more` - an
  object per row, or `null`. Each result says in a line what applies to it, and only what applies:
  the `null` line only where a `null` is sent.
- **A list too large for one result comes back as its first page.** The instruments, the stored
  prices, the taxonomies, the transactions, the trades, the trades of one instrument, the statement of
  assets, the watchlists and the rows of the performance report take `cursor` and `limit`; when the whole
  list does not fit, the result holds as many whole items as do, a `page` (`limit`, `total`,
  `nextCursor`) and a line before the items
  naming the `cursor` to ask for next. Over MCP the lists are always in the order paging uses —
  instruments by `uuid`, holdings and performance rows by the `uuid` of what a row is about, watchlists
  by their place in the file — so that any page can be continued. One item is never split: a page of
  watchlists holds whole lists, instruments and all. Any other result cut to fit ends after a whole row,
  and says so.
- **One result holds at most 10,000 characters** — the floor, and what every measured client carries
  whole. A larger result is never cut: it comes back as a page with a cursor. A client measured
  roomier, such as Claude Desktop (cuts at 150,000), can raise the limit so fewer collections need
  paging: `-Dname.abuchen.portfolio.rest.mcpMaxResultChars=100000` in `PortfolioPerformance.ini` after
  `-vmargs`, from 10,000 to 150,000, read when the server starts.
- **Deliberately outside `/v1`,** because MCP negotiates its own version, and therefore outside the
  additive-only promise.
- **The last refused connection is shown on the preference page.** A client with a wrong token never
  becomes an entry in the client list and reports nothing itself.
- **Keep the connector name short — 27 characters at most.** Some clients, Claude among them, cap a
  tool's full name at 64 characters, counting a prefix made from the name you give the connector:
  `mcp__<name>__pp_list_instrument_performance`, whose tool part is the longest at 30 characters.
  `portfolio-performance` fits; a longer name gets tool names truncated and suffixed with a hash.

The tools themselves — names, descriptions, `inputSchema`, annotations — are `mcp-tools.json` in
this bundle. See [For contributors](#for-contributors) before editing a word of it.

## Vocabulary

The API is deliberately more general than the application's own English wording, because an
"investment account" can just as well be a broker account or a crypto exchange account as a bank
Depot:

| API resource | Model class | Holds |
|---|---|---|
| instrument | `Security` | — |
| cash account | `Account` | cash, in one currency |
| investment account | `Portfolio` | positions in instruments |

An investment account holds **only** instrument positions. Its cash side is a separate cash account,
named by the `referenceCashAccount` field.

## Endpoints

All list responses are an envelope — `{"items": [...]}`, never a bare array — so that fields beside
`items` can be added later without breaking clients. A list response is complete unless the caller
asks for a page: `cursor` and `limit` are opt-in on the instruments, the stored prices, the
taxonomies, the transactions, the trades, the trades of one instrument, the statement of assets, the
watchlists and the rows of the
performance report, and only a response to them
carries `page` — `limit` (or `null`), `total` and `nextCursor` (`null` on the last page) — and a
`cursor` on every item. An empty `cursor` asks for the first page; a page continues after the key of
the cursor it was given. Paged, a list is in an order of keys that an edit elsewhere does not change
— instruments by `uuid`; holdings by the `uuid` of the vehicle a row values and the rows of the
performance report by the `uuid` of the instrument a row is about (unpaged both are by
name, as the application shows them); prices by the date of the price; the classes of a taxonomy by
their place in its tree, and the vehicles of one class by their rank within it; the watchlists by
their place in the file with the name behind it, since a hand-edited file can hold two lists of one
name; transactions by the
day and time they were recorded; trades, and equally the trades of one instrument, by instrument,
start, investment account, closing
transaction and the shares, amount and id of the opening transaction — so an item added or removed
between two pages does not shift the others: every item that stays in the list for the whole walk
comes exactly once. An item added before the cursor comes only with a new walk from the first page,
and a trade whose start, investment account or closing transaction changes gets a new key, as does a
watchlist that is renamed — or one added or removed before the cursor, which moves the others. Trades
opened by transactions of the file are told apart by the id of that transaction, so removing one of
several alike lots cannot hide the others from a cursor that has passed them. A cursor is good only
for its own list — the same file, for one instrument's prices or trades that instrument, for the
performance report the same interval, and the same
narrowing: `query`, `watchlist`, `classification` and every `attribute:<id>` for the instruments,
`status`, `grouping`, `from` and `to` for the trades, `date`, `investmentAccount` and `cashAccount`
for the holdings, `instrument` for the watchlists (the `reportingCurrency`, and for the performance
report also `metrics`, `costMethod` and `taxesAndFees`, change the figures of the same rows and keep a
cursor good) — and is refused as `invalid-value` otherwise. REST never
truncates.

### `GET /v1/files` — the files you may address

```json
{"items": [
  {"id": "5f3c…", "use": "5f3c…", "alias": "main", "label": "portfolio.xml", "path": "/Users/me/portfolio.xml"}
]}
```

Lists only files that are open *and* enabled. `use` is the value to send in the `{file}` segment
below; it is always the `id`, because the user can rename an alias at any time. An `alias` is
accepted as well, which is handy in a hand-written script. Check `path` if it matters to your script which file it is writing to: the
identity is keyed by path, so a *different* file copied over an enabled path inherits that path's
identity and enablement.

### `GET /v1/files/{file}/instruments[/{uuid}]`

```json
{"uuid": "8a1e…", "name": "Apple Inc.", "currencyCode": "USD",
 "isin": "US0378331005", "wkn": "865985", "tickerSymbol": "AAPL", "note": "…"}
```

`isin`, `wkn`, `tickerSymbol` and `note` are omitted when not set, and a blank value counts as not
set — for `note` on cash and investment accounts too. A value that is set is returned as stored.

`?query=` narrows the list to the instruments it finds: a name that contains it, or an ISIN, WKN or
ticker symbol equal to it — ignoring case and surrounding whitespace. A large file holds more
instruments than one MCP answer carries, so this is how a client gets from a name to a `uuid`. A
blank `query` is a `400`. `?cursor=` and `?limit=` return one page of the list — of the narrowed
list, when a narrowing was given — in the order of the `uuid`; without them the list is in the file's
order.

Three more narrowings, and every one given has to hold. `?watchlist=` to the members of one
watchlist, named as `/watchlists` names it (a list has no uuid). `?classification=` to what one class
of a taxonomy is assigned, by the class `id` `/taxonomies` reports. And one parameter per custom
attribute, `?attribute:<id>=<value>` with the id from `/instruments/attribute-types`: the value is
compared with what this API reports for the instrument, in the same form it reports it in — a number
as a number, a boolean as `true` or `false`, a date as ISO-8601, a limit price as `<=62.5`, text
exactly and case-sensitively — so an instrument is found by the text a caller could read back out of
it; an empty value asks for the instruments holding no value for that attribute. A watchlist name, a
class id or an attribute id the file does not have is a `400` naming what the file does have, not an
empty list, and an attribute whose value this API never hands out (an image) cannot be asked about.

The trades (`GET .../trades`, `GET .../instruments/{uuid}/trades`) take the same `cursor` and
`limit`; their `fxWarnings` and `warnings` describe the whole list, whichever page is asked for —
also the trades `status`, `from` and `to` leave out, which the collector matches all the same.

### `PATCH /v1/files/{file}/instruments/{uuid}`

A **JSON Merge Patch** (RFC 7386), *not* the full target state: fields you omit stay untouched, and
an explicit `null` clears an optional field. Returns the updated instrument.

```bash
curl -s -X PATCH -H "Authorization: Bearer $TOKEN" \
  -d '{"name": "Apple", "note": null}' \
  http://127.0.0.1:5712/v1/files/main/instruments/8a1e…
```

Writable: `name` (non-empty), `isin`, `wkn`, `tickerSymbol`, `note` (string or `null`), and
`currencyCode` (a known currency; **rejected while the instrument has transactions**, matching the
UI's own rule), and `attributes` — a nested merge patch over the custom attributes keyed by
attribute id (`null` clears one; see `openapi.yaml`). Everything else — prices, quote feeds,
events — is read-only in v1.

An `isin` is checked as the application's ISIN column checks it — twelve characters and a matching
check digit after trimming, or `422 invalid-isin`; a blank value clears it like `null`.

Any field that is unknown or not writable is a **422, never a silent no-op**: a typo must not look
like success. All violations come back at once so you can fix them in one round-trip.

A patch that only restates values the instrument already has changes nothing and does not mark the
file dirty. The response header `X-Portfolio-Changed: true|false` says which of the two happened —
for this patch only: `false` does not mean the file has no unsaved changes, which earlier edits may
have left.

### `DELETE /v1/files/{file}/instruments/{uuid}`

`204 No Content` on success. **409** if transactions or investment plans reference the instrument —
deleting it in the application would cascade into transaction history, which the API refuses to do
on a client's behalf. Watchlist and taxonomy membership do not block the delete. Over MCP the
result names what was removed: `pp_delete_instrument` reads the instrument before deleting it.

### `GET /v1/files/{file}/cash-accounts[/{uuid}]`

```json
{"uuid": "c4b2…", "name": "Cash Account", "currencyCode": "EUR", "note": "…"}
```

### `GET /v1/files/{file}/investment-accounts[/{uuid}]`

```json
{"uuid": "d9f0…", "name": "Broker", "referenceCashAccount": "c4b2…", "note": "…"}
```

## Compatibility

Everything under `/v1` is additive: nothing changes meaning, changes type or disappears, and a
breaking change means `/v2` at a new path. `GET /v1/version` reports the contract version. In return,
a client must **ignore properties it does not know**, and must **accept unknown values in an open
set**: a response field marked `x-extensible-enum` in `openapi.yaml` — problem `type`, `FieldError`
`code`, trade warning `code`, attribute `type`, holding `type` — can gain values within v1, and each
says what an unknown value means. A field with a plain `enum` is closed for v1.

## Writes are not saved

A write mutates the in-memory file and marks it dirty, exactly as if you had edited it in the UI —
the change is visible immediately, and the user saves it (or discards it by closing without saving).
**There is no save endpoint in v1.** If your script needs the change on disk, the user has to press
save.

## Errors

`application/problem+json` (RFC 9457):

```json
{"type": "https://portfolio-performance.info/rest/problems/validation",
 "title": "Validation failed", "status": 422,
 "errors": [{"field": "currencyCode", "code": "unknown-currency", "message": "XYZ is not a known currency"}]}
```

| Status | `type` | When |
|---|---|---|
| 400 | `invalid-request` | body is not a JSON object, or an unknown query parameter — see `errors` |
| 401 | `unauthorized` | missing or wrong bearer token; the body's `pairingEndpoint` says where to pair |
| 403 | `forbidden-host` | not addressed as loopback |
| 403 | `browser-origin-forbidden` | request carries an `Origin` header |
| 403 | `write-declined` | the user answered *no* to this write in the application — that answer stands, sending it again asks again |
| 404 | `not-found` | unknown file, **file not enabled**, or unknown entity |
| 409 | `file-not-open` | file is enabled but not currently open — a human has to open it |
| 409 | `ambiguous-alias` | alias matches several records; use the UUID |
| 409 | `delete-blocked` | instrument is referenced by transactions or plans |
| 422 | `validation` | one or more fields rejected; see `errors` |
| 423 | `user-interaction` | a dialog is open in the app — **retry**, see `Retry-After` |
| 423 | `write-unanswered` | the approval question was not answered within two minutes — nothing changed, **retry** |
| 429 | `pairing-pending` | another pairing request awaits the user — retry after `Retry-After` |
| 429 | `pairing-cooldown` | a pairing request was declined — retry after `Retry-After` |
| 429 | `write-pending` | another write still awaits the user's answer — retry after `Retry-After` |
| 503 | `ui-busy` | the app's UI thread did not take the request on in time; it was not executed (or it was a read) — **retry**, see `Retry-After` |
| 503 | `ui-request-underway` | a write was already running on the UI thread and will finish — **do not retry**, read the state back |
| 503 | `calculation-timeout` | a calculation did not finish in time — ask a smaller question (shorter interval, one instrument) |
| 503 | `server-busy` | more requests in flight than the server serves at once, or no calculation slot came free in time — retry after `Retry-After` |

Three of these regularly surprise clients:

**404 does not mean "does not exist."** A file that exists but is not enabled answers exactly like a
file that does not exist. That is deliberate: the token must not let a client enumerate files the
user did not share.

**423 is normal and temporary.** While the user has a modal dialog open, writes are rejected rather
than silently clobbered by whatever the dialog writes back on OK. Reads still work. Respect
`Retry-After` and try again.

**503 says different things.** The API hands every read and write of the model to the UI thread
and waits for it with a deadline (10 seconds); a calculation resolves its file there the same way,
then computes off it (see below). Whether the request ran is decided on the UI
thread itself, so the answer is exact: for a write, `ui-busy` means the UI thread had not started it
when the wait expired — it is refused, will never run, nothing changed, and `Retry-After` is safe to
honour. `ui-request-underway` means a write was already running — it will complete, so there is
no `Retry-After` and sending it again would apply the same change twice. Read the state back
with the tool that lists or describes what the call changes, and report what is actually there.
A read that was already running is answered `ui-busy` as well: it changes nothing, and sending it
again is the only way to get the answer that was thrown away.

Calculations (holdings, performance, trades) run off the UI thread with their own deadline (120
seconds). `calculation-timeout` means the answer did not come in time; the same question would take
just as long again, so narrow it. The engines cannot be interrupted, so a calculation past its
deadline still runs to its end — and keeps its calculation slot until it does.

By default, two calculations run at once — on a machine with at least three processors; with one
or two, one does. One that finds every slot taken waits for a free one, first come first served, for up to 30
seconds; at most two per slot may wait. `server-busy` means more requests are in
flight than the server serves at once, the queue is full, or no slot came free in time; no work was
started, so retrying after `Retry-After` is cheap.

The number of slots can be raised from 1 to 8 with a system property in `PortfolioPerformance.ini`,
after `-vmargs`; it is read when the server first starts, and a restart of the server keeps the
slots, as calculations still running hold them:

```
-Dname.abuchen.portfolio.rest.calculationSlots=4
```

At most the number of processors less one is used, so that one stays free for the user interface,
but always at least one — on a single processor none stays free. A number outside 1 to 8 is logged
and replaced by the nearer bound, anything else by the default. The server then serves three
requests per slot plus six more at once (12 with the default on three or more processors, 9 with
one or two), so that every running and waiting calculation has
room and the cheap calls still get through. Each calculation holds a whole file's daily valuation in
memory, so raise the number only when several questions are really asked at the same time — one
calculation does not get faster.

## Computed collections

Some collections are not stored in the file but computed per request — `trades` is the first. Two
rules apply to all of them.

**They have no ids.** A computed item gets no `uuid`, and there is no `…/trades/{id}`: an id minted
per request would not survive the next one. Address such an item by the filter that produced it
(`GET .../instruments/{uuid}/trades?status=closed`, or `?from=2025-01-01&to=2025-12-31` for the
trades held at some point of a period). Ordering carries the weight identity otherwise
would, so these collections sort stably — repeated identical requests return identical lists.

**They can half succeed.** Where the computation runs over independent units and can fail on some of
them, the response is `200` with the results it has plus a `warnings` array naming each unit that
failed and why. One unreconcilable security must not make the resource unreadable for the other four
hundred, and `problem+json` stays reserved for a *total* failure — a response is either a problem or
a result, never both. `warnings` is always present, empty when nothing failed, so that "nothing went
wrong" is distinguishable from "this endpoint cannot report problems". **A client that ignores
`warnings` reads a partial list as a complete one.**

**A trade can count transactions booked ahead.** Trades are matched over every transaction, as in
the application's trades view, while an open trade is valued at the price of `valuationDate`. A trade
with transactions dated after it — a savings plan booked ahead — carries
`transactionsAfterValuationDate`: its shares and values are those after the last of them, not the
position held today, which `GET .../holdings` gives.

**An old exchange rate is named.** Every computed report carries `fxStaleRates` beside `fxWarnings`:
the pairs it converted at a rate more than seven days older than the conversion date (or than today,
for a later date), with the oldest `rateDate` and the largest `daysOld` of those stale conversions
— for a pair reached through a third currency (USD to CHF through EUR), the oldest of its steps. A series that stopped being published
goes on answering with its last rate, and the currency effect is then frozen rather than measured.
It is a real rate, not a 1:1 fallback, so that conversion is no `fxWarnings` entry; the same pair
still is one when another of its conversions fell back.

## Query parameters are strict

An endpoint accepts only the query parameters documented for it, and one that documents none accepts
none. Anything else is `400 invalid-request` with one `errors` entry per offending name
(`code: unknown-parameter`) naming what the endpoint does accept:

```json
{"type": "https://portfolio-performance.info/rest/problems/invalid-request",
 "title": "Invalid request", "status": 400,
 "errors": [{"field": "currency", "code": "unknown-parameter",
             "message": "unknown query parameter 'currency'; this endpoint accepts: date, reportingCurrency"}]}
```

Ignoring the parameter instead would be worse than it sounds: the endpoint still computes, from
defaults, and answers `200` with a full report. `?currency=USD` — a plausible misremembering of
`reportingCurrency` — would return the base-currency statement of assets, and only a client that
compared the echoed `reportingCurrency` against what it sent would ever notice.

**Names are case-sensitive.** `reportingcurrency` is rejected rather than read as
`reportingCurrency`; accepting it would mean guessing, which is the failure being avoided. The
message points at the name that was meant, since working from memory is exactly how the case gets
lost.

**Each name at most once.** A repeated name is rejected (`code: duplicate-parameter`) rather than
reduced to one of its values: `?metrics=risk&metrics=gains` would otherwise answer as if only `gains`
had been asked for. A list parameter takes one comma-separated value — `?metrics=risk,gains`.

## Naming

Three registers, each uniform. What you *name* is `camelCase`; what you *choose* and what appears in
a URL is `lower-kebab`.

| | Style | Examples |
|---|---|---|
| Query parameter names | `camelCase` | `reportingCurrency`, `costMethod`, `openingDate`, `taxesAndFees` |
| JSON field names | `camelCase` | `holdingPeriodDays`, `periodCostBasis`, `referenceCashAccount` |
| Path segments | `lower-kebab` | `cash-accounts`, `investment-accounts`, `attribute-types` |
| Enum values | `lower-kebab` | `moving-average`, `cash-account`, `per-lot`, `limit-price` |
| `FieldError` codes, problem types | `lower-kebab` | `unknown-parameter`, `no-activity-in-period` |

A query string therefore shows both registers at once — `?costMethod=moving-average` — and the `=` is
the boundary. That looks mixed and is not: no identifier anywhere is kebab, and no value is camel
except the case below.

**The exception: a value that names a field is spelled like a field.** The `metrics` values are
*field references*, not ordinary enum values — each one is literally the response property it
switches on, so `?metrics=timeWeighted` turns on the `timeWeighted` object and the echoed
`"metrics": ["timeWeighted"]` matches the key it enabled. Spelling them `time-weighted` would make a
caller translate between what it asks for and what it gets back. Five of the seven are single words,
so only `moneyWeighted` and `timeWeighted` show the difference.

This applies only where the value genuinely *is* a field name. `per-lot`, `moving-average` and
`cash-account` name no property and are kebab like every other value.

## For contributors

The plugin depends on the model plugin and **must not depend on the UI plugin**. The UI side is
reached through the SPI interfaces in `rest/spi/` (`HostApplication`, `OpenFile`,
`ApiAccessRequest`), implemented by `name.abuchen.portfolio.ui/…/ui/addons/RestApiAddon.java`, which
also starts and stops the server and shows the pairing approval dialog. Tokens live in
`ClientStore` (persistent clients as SHA-256 hashes in an owner-only JSON file in the plugin state
location, session clients in memory only); the pairing state machine is `PairingService`.

`mcp-tools.json` is **hand-authored and guarded by a test**, like `openapi.yaml` — there is no
generator and no `package.json`, and none is to be introduced. `McpToolsDriftTest` holds it against
the routing table: a tool pointing at a route that does not exist, a query binding the route would
reject, or an annotation that contradicts the method all fail the build. Two things about that file
are not ordinary code:

- **It is published contract.** Claude Desktop hashes a tool's description and parameters into the
  user's "always allow" grant, so revising wording silently revokes it. Change the words
  deliberately, in a release, on purpose.
- **It is English only** and excluded from translation: it is read by a model, not by a user.

The endpoint that serves it lives in `rest/internal/mcp/` and dispatches *into* `ApiRoutes` rather
than beside it, so UI-thread marshalling, file-scope resolution and the modal write gate are solved
once. `McpEnvelope` and `McpExplain` hold the result envelope and problem explanations;
`McpEndpoint`'s javadoc carries the transport reasoning.

Adding an endpoint means writing a handler and a serializer, and registering the route in
`ApiRoutes`. The cross-cutting concerns are in the pipeline and cannot be forgotten per endpoint:
authentication and the loopback/Origin checks in `RestApiServer`, the query-parameter check in
`Router.add(…)`, file-scope resolution in `FileResolver`, and — via the `read(…)` / `write(…)`
wrappers in `ApiRoutes` — UI-thread marshalling plus the modal-dialog gate on writes. Note that
handler classes keep the *model's* vocabulary (`SecuritiesHandler`), while the routes and
user-facing strings use the API vocabulary.

A route's query parameters are the trailing arguments of `router.add(…)`; naming none means the
endpoint takes none, so a new endpoint is strict without doing anything. Document them in
`openapi.yaml` in the same change, and give the operation a `400` response — every endpoint can
now return one. `OpenApiSpecDriftTest` fails if any of that drifts apart, and `McpToolsDriftTest`
fails until the new route either has a tool or is listed as one that deliberately has none.

`Router.match` answers with the **most specific** route of the ones that match, not the first
registered: a route with fewer placeholders wins. A literal segment therefore reserves a name for
free — `GET /v1/files/{file}/instruments/attribute-types` is never answered by
`GET /v1/files/{file}/instruments/{uuid}` with `attribute-types` taken as a uuid, whichever is
added first. Registration order only breaks a tie between routes of equal specificity, so adding an
endpoint does not silently re-route an existing one.

Paths are normalized before routing and before the bearer check, and both see the same result:
repeated leading slashes collapse into one and trailing slashes are dropped, so `/v1/files/` is the
same route as `/v1/files`, and `/mcp/` is exempt from the bearer check exactly like `/mcp`. An empty
segment in the middle (`/v1//files`) stays unmatched. `Authorization` is read case-insensitively
(`bearer …` is accepted); a header that carries a token under a different scheme is refused as a
wrong scheme rather than as a missing token, and the preference page says which of the two
happened.

The drift tests compare the specification with the code; the `openapi-compat` Maven profile
compares it with the published contract. It runs [oasdiff](https://github.com/oasdiff/oasdiff)
against `openapi.yaml` as tagged `rest-api-v1.0.0`, and fails on anything that would break a
1.0 client: a removed path, parameter or response property, a changed type, or a new value in
a closed enum (if the set is meant to grow, declare it `x-extensible-enum` instead). It needs Go
on the `PATH`; add `-Popenapi-compat` to any `verify` command that builds this bundle. When the
tag is pushed, add `-Popenapi-compat` next to `-Popenapi-lint` in both Maven jobs of
`.github/workflows/main.yml`. Until then the profile fails, because there is no baseline.

Run the tests:

```bash
mvn -f portfolio-app/pom.xml verify -Plocal-dev -o \
  -pl :portfolio-target-definition,:name.abuchen.portfolio.pdfbox1,:name.abuchen.portfolio.pdfbox3,\
:name.abuchen.portfolio,:name.abuchen.portfolio.junit,:name.abuchen.portfolio.rest,\
:name.abuchen.portfolio.rest.tests -am -amd
```
