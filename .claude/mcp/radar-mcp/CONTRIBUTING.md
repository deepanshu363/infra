# Contributing to radar-mcp

Short guide for adding tools, working with the client, and avoiding the two patterns that are easy to get wrong (write_guard, caching).

## Add a new tool

A "tool" is the trio of: pydantic input/output schema, an async function that takes `(client, args)`, and a `register(server, client)` hook that wires it into the MCP server.

1. **Schema** - add input + output models to `src/radar_mcp/schemas/<domain>.py`. Pydantic v2. Use `Field(...)` for required, `Field(default=...)` for optional. JSON-serializable types only.
2. **Function** - add the async function to `src/radar_mcp/tools/<domain>_tools.py`. Signature:

   ```python
   async def radar_<verb>_<noun>(
       client: RadarClient,
       args: <verb><Noun>Input,
       confirm_prod_write: bool = False,   # writes only; omit for reads
   ) -> <VerbNoun>Output:
       """One-line summary that Claude will see as the tool description.

       Longer body explaining behavior, args, returns, errors. The first
       sentence is the most important - MCP clients show it inline.
       """
       # Writes: ALWAYS call write_guard FIRST, before any HTTP.
       await client.write_guard("radar_<verb>_<noun>", "<op summary>", confirm_prod_write)

       raw = await client.<get|post|put|patch|delete>("/api/...", json=...)
       return <VerbNoun>Output.model_validate(raw)
   ```
3. **Registration** - in the same module, add a block inside `register(server, client)`:

   ```python
   @decorator(name="radar_<verb>_<noun>", description=radar_<verb>_<noun>.__doc__ or "")
   async def _tool(...) -> dict[str, Any]:
       result = await radar_<verb>_<noun>(client, <Input>(...))
       return result.model_dump(by_alias=False)
   ```
4. **Register the module** - if you added a new `tools/<domain>_tools.py` file, append its dotted path to `_TOOL_MODULES` in `src/radar_mcp/server.py`.
5. **Unit test** - add `tests/unit/test_<domain>_tools.py`. Use `respx` to mock the Radar route; assert the tool both makes the right HTTP call and parses the response into the schema. Writes also need a "blocked on PROD without confirmation" test.

## Critical: write_guard contract

Every write-shaped tool MUST call `client.write_guard` as its first await, before any HTTP traffic. This is the single source of truth for the QA/PROD policy. Not following this is the only way to ship a tool that mutates PROD without confirmation.

```python
await client.write_guard(
    tool_name="radar_create_job",     # exact MCP tool name
    op_summary="create BuildSystemJob 'X' under ComponentConfig N",  # short, specific
    confirm_prod_write=confirm_prod_write,  # passthrough; never hard-code True
)
```

Rules:

- **NEVER** hard-code `confirm_prod_write=True`. It always comes from the caller.
- **NEVER** call `write_guard` from anywhere outside a tool function. Helpers and shared HTTP wrappers do not call it; tools do.
- **NEVER** add a second audit record for the same call. `write_guard` already audits the outcome (success / blocked / fail). Domain code does not re-audit.
- **For script-console tools only**: use `client.assert_not_prod_script(tool_name)` BEFORE `write_guard`. PROD script execution is denied outright - there is no confirmation flag.

Read tools (`radar_list_*`, `radar_get_*`, `radar_search_*`, ...) must NOT call `write_guard`. They run in both envs identically.

## Caching pattern

Use the named caches in `radar_mcp/cache.py`. Never invent a local cache - the `RadarCache` already handles per-key in-flight deduplication, so two concurrent calls share one round-trip.

```python
async def _fetch_something(client: RadarClient, key: int) -> SomeDto:
    async def _compute() -> SomeDto:
        raw = await client.get("/api/...", params={"id": key})
        return SomeDto.model_validate(raw)
    return await client.cache.get_or_compute("<cache_name>", key, _compute)
```

Cache name must be one of those declared in `cache.py` (`products`, `servers`, `github_instances`, `jobs_per_product`, `permissions`). If you need a new cache, add it to `_CACHE_DEFS` with explicit `(maxsize, ttl)`.

When a write tool affects a cached surface, invalidate the affected entry:

```python
client.cache.invalidate("jobs_per_product", key=product_id)
# or, when you don't know the product_id:
client.cache.invalidate("jobs_per_product", key=None)  # wipes the whole cache
```

## Audit pattern

`write_guard` already writes one audit record per call. Do not write a second one from the tool. If you need extra diagnostic logging, use `structlog` via `radar_mcp.logging_setup.get_logger`:

```python
from radar_mcp.logging_setup import get_logger
_LOG = get_logger(__name__)
_LOG.info("did_thing", build_record_id=brid, dependency_count=n)
```

structlog goes to stderr; audit goes to the JSON-lines file. They are complementary.

## Errors

Use the typed errors in `radar_mcp/errors.py`. `RadarClient.request` already maps 4xx/5xx to the right class, so most tools never need to raise manually. When you do need to raise from a tool:

- Invalid input that the schema couldn't catch: `RadarValidationError("clear message")`.
- Missing referenced entity (you looked it up, it isn't there): `RadarNotFoundError(resource="<label>", identifier=<id>)`.
- Backend gave 200 but the payload is malformed: still `RadarValidationError` (with the parse details if useful).

Never raise a bare `Exception` or `RuntimeError` from a tool. Claude reads the message verbatim; typed errors give it actionable context.

## Style

- Pure async. No blocking I/O in the request path. If you need filesystem, use `asyncio.to_thread`.
- Pydantic v2 only. `BaseModel.model_validate`, `model_dump`, `Field(...)`. No legacy `parse_obj` / `dict()`.
- Type-hint everything. `mypy --strict` runs in CI.
- Format with `ruff format`, lint with `ruff check`. The `[tool.ruff]` block in `pyproject.toml` is the canonical config.
- No emojis in code, log messages, or docstrings.
- Tests live in `tests/unit/` (always) and `tests/integration/` (gated). One test file per tool module.

## Local test loop

```powershell
uv run pytest tests/unit -x        # unit tests, mocked Radar
uv run ruff check .                # lint
uv run ruff format --check .       # format
uv run mypy                        # types
```

Integration tests (gated on `RADAR_INTEGRATION=1` and a QA-shaped base URL):

```powershell
$env:RADAR_INTEGRATION = "1"
$env:RADAR_BASE_URL = "https://radar-qa.orbit.corp.entsec.com:8080/v1"
$env:RADAR_USER     = "svc-pdsval-test"
$env:RADAR_PASSWORD = "<from vault>"
uv run pytest tests/integration -x
```
