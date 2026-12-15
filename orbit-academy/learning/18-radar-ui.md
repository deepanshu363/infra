# 18 — Radar UI: The React Client Deep Dive

> **Status**: Phase 2 source-code deep dive — every claim is grounded in actual code.  
> **Repo**: `radar-client` (TypeScript/React, Vite, Yarn 4 PnP)  
> **Prerequisites**: [06-radar-backend.md](06-radar-backend.md), [16-radar-data-model.md](16-radar-data-model.md), [17-radar-api-deepdive.md](17-radar-api-deepdive.md)

---

## 1. Architecture at a Glance

```
index.tsx
  └── App.tsx  ← Provider + Wouter Router + ModalRoot + Toasts
        ├── routes/ (pages + co-located components)
        │     ├── Auth/          login, SSO callback, RequireAuth guard
        │     ├── Build/         build detail page (the most complex view)
        │     ├── Builds/        build list for a component/version
        │     ├── Launchpad/     product/component/version config
        │     ├── Product/       per-product sub-pages
        │     ├── Admin/         org-wide admin (users, servers, signing…)
        │     ├── Navigation/    sidebar tree
        │     └── Modals/        all modal dialogs (~20)
        │
        └── redux/
              ├── store/         configureStore, persistence, theme bootstrap
              ├── slices/        26 reducers (one per domain)
              ├── epics/         RxJS epics — ALL side effects
              └── helpers/       requestFactory, ajaxEpicFactory, mapEpicFactory
```

**Key technology choices:**

| Choice | Library | Why relevant |
|--------|---------|-------------|
| Routing | Wouter (not React Router) | Lightweight; breadcrumbs generated from route definition objects |
| State | Redux Toolkit + Redux Observable | Slices handle reducers; epics handle HTTP and side effects |
| HTTP | RxJS `ajax()` | Composable with epics; supports `takeUntil(CANCEL)` for aborting |
| UI kit | React Bootstrap 5 | Bootstrap 5 CSS + React components |
| Charts | Highcharts | Dependency graph (network graph), test coverage charts |
| Virtualisation | react-window | Long build lists |
| Build | Vite 7 | Dev server on localhost:9090; multi-entry-point production build |
| Package manager | Yarn 4 PnP | No `node_modules/`; `.yarn/` checked in; use `yarn dlx` for one-offs |
| Testing | Vitest + MSW 2.x | Mock Service Worker intercepts real `fetch`/`ajax` calls in tests |

---

## 2. Redux Architecture

### 2.1 The 26 Slices

Every domain has its own slice (`src/redux/slices/<name>/index.ts`). The root reducer:

```typescript
// src/redux/slices/index.ts
export default combineReducers({
  build,           // single build detail page state
  buildConfiguration, // per-build editable config groups
  buildNow,        // trigger-a-build wizard
  builds,          // paginated build list
  common,          // app-wide banner message
  docker,          // docker image management
  jobs,            // BuildSystemJob CRUD
  launchpad,       // product/component/version hierarchy config
  logs,            // Jenkins console log viewer
  modals,          // open modal + its props
  navigation,      // sidebar tree state (expanded nodes, filter)
  notifications,   // per-product email notification rules
  permissions,     // user groups + product-level permission CRUD
  product,         // single-product view wrapper
  products,        // admin products list
  scripts,         // in-Jenkins Groovy script runner
  servers,         // Jenkins master provisioning
  signing,         // signing certs / configs / services / types
  tables,          // shared sort/filter state for data tables
  theme,           // dark mode boolean
  toast,           // notification toasts
  triggers,        // webhook/schedule triggers
  user,            // auth state, username, permissions
  vault,           // per-product CredentialConfig CRUD
  webhook,         // webhook URL generation
});
```

### 2.2 The `Fetch<T>` Pattern

Every async data field in every slice uses this shape:

```typescript
// src/redux/helpers/types.ts
export type Fetch<T> = {
  fetching: boolean;  // true while the HTTP call is in-flight
  error: string;      // populated from response on failure
  data: T;            // the actual payload (always initialised — never null)
};
```

Example from `BuildState`:
```typescript
report: Fetch<Build>;          // high-level summary (loaded first)
record: Fetch<BuildRecord>;    // full build record (loaded after report)
milestones: Fetch<MilestoneWithActions[]>;
coverage: Fetch<Coverage[]>;
// … 11 more Fetch<> fields
```

The **global `fetching` flag** on `BuildState` is computed by the slice on every action:

```typescript
// src/redux/slices/build/index.ts:214
const fetching = (state: BuildState) => {
  // true if ANY nested Fetch<> has fetching === true
  state.fetching = Object.values(state).some(prop => {
    if (typeof prop === 'object' && prop !== null && 'fetching' in prop) {
      return prop.fetching;
    } else {
      return false;
    }
  });
};
```

This drives loading spinners in the UI: a single boolean from scanning all sub-states.

### 2.3 Action Naming Convention

Redux Toolkit slices use `SCREAMING_SNAKE_CASE` for all actions (unusual — RTK defaults to camelCase). Each async operation follows a strict three-action pattern:

```
FETCH_<THING>            // triggers the request; sets fetching = true
FETCH_<THING>_FULFILLED  // HTTP 2xx; populates data
FETCH_<THING>_REJECTED   // HTTP error; populates error string
```

Mutations follow:
```
<VERB>_<THING>           // starts mutation; sets managing = true
<VERB>_<THING>_FULFILLED // success; resets managing, updates local state
<VERB>_<THING>_REJECTED  // failure; resets managing
```

---

## 3. The Epic System (Side Effects)

All network calls and side effects live in **epics** — RxJS observables that watch the action stream and emit new actions.

### 3.1 How an Epic Is Wired

```typescript
// src/redux/store/index.ts
const epicMiddleware = createEpicMiddleware({
  dependencies: { ajax, requestFactory }  // injected into every epic
});
const store = configureStore({
  reducer,
  middleware: () => new Tuple(...getPersistanceMiddlewares(), epicMiddleware, theme),
});
epicMiddleware.run(rootEpic as any);  // starts the epic middleware
```

`rootEpic` (`src/redux/epics/index.ts`) is `combineEpics(...)` of all domain epics.

### 3.2 The `ajaxEpicFactory` — How Every HTTP Epic Is Created

```typescript
// src/redux/helpers/ajaxEpicFactory.ts (simplified)
const ajaxEpicFactory =
  (method: 'GET' | 'POST') =>
  <T, F, M, R>(
    urlProvider: UrlProvider<M>,      // endpoint URL or provider function
    action: ActionCreatorWithPayload<T>,    // action that triggers this epic
    fulfilled: ActionCreatorWithPayload<F>, // action dispatched on success
    rejected: ActionCreatorWithPayload<R>,  // action dispatched on failure
    cancel: ActionCreatorWithoutPayload = CANCEL, // abort signal
    createRequestPayload: (payload: T, state: RootState) => M = PENDING_PAYLOAD_FROM_REQUEST,
    createResponsePayload: (response: any, request: T) => F = FULFILLED_PAYLOAD_FROM_RESPONSE,
  ): Epic =>
  (action$, state$, { ajax, requestFactory }) =>
    action$.pipe(
      filter(action.match),           // only react to the trigger action
      switchMap(action => {           // switchMap cancels in-flight call on new action
        const payload = createRequestPayload(action.payload, state$.value);
        const request = requestFactory(method, urlProvider, payload);
        return ajax(request).pipe(
          map(response => fulfilled(createResponsePayload(response.response, action.payload))),
          takeUntil(action$.pipe(filter(cancel.match))),  // abort on CANCEL
          catchError(err => {
            if (err.status === 401) {
              return of(REAUTHENTICATE());   // → triggers re-auth flow
            }
            return of(rejected(parseRejectedResponse(err)));
          }),
        );
      }),
    );

export const ajaxGetEpicFactory  = ajaxEpicFactory('GET');
export const ajaxPostEpicFactory = ajaxEpicFactory('POST');
```

**What each parameter does:**

| Parameter | Purpose | Example |
|-----------|---------|---------|
| `urlProvider` | Endpoint URL. String, `Api` object (`controller/method`), or function `(payload) => url` | `(p) => \`Build/HighLevelBuildReport?productName=${p.product}\`` |
| `action` | The triggering Redux action | `FETCH_BUILD` |
| `fulfilled` | Dispatched with the API response body | `FETCH_BUILD_FULFILLED` |
| `rejected` | Dispatched with the error message | `FETCH_BUILD_REJECTED` |
| `cancel` | Action that aborts the in-flight call | `CANCEL` (default, page-wide) |
| `createRequestPayload` | Transforms action payload + state into the HTTP body | `(_, state) => ({ BuildRecordId: state.build.report.data.BuildRecordID, ...state.build.milestoneForm })` |
| `createResponsePayload` | Transforms the response body before dispatching fulfilled | Usually identity; sometimes used to pass back the original request payload too |

### 3.3 The `Api` Object for Endpoint URLs

```typescript
// src/redux/helpers/types.ts
export type Api = {
  action: string;     // not used in URL construction; shown in auth permission hints
  controller: string; // first segment of URL path
  method: string;     // second segment
};

// requestFactory.ts renders it as:
url = `${provider.controller}/${provider.method}`;
// e.g., {controller: 'build', method: 'buildmilestone'} → 'build/buildmilestone'
```

### 3.4 The Three Epic Helper Factories

Beyond `ajaxEpicFactory`, two pure-action-mapping helpers exist:

```typescript
// src/redux/helpers/mapEpicFactory.ts

// Watches action A, dispatches action B (B has no payload)
mapActionsWithoutPayloads(from, to, when?)

// Watches action A, dispatches action B with a different payload
mapActionsWithDifferentPayloads(from, to, payloadFn, when?)

// Watches action A, dispatches action B with the same payload
mapActionsWithSamePayloads(from, to, when?)
```

These are used for chaining. For example, after `FETCH_BUILD_FULFILLED`, `loadAllDataEpics` dispatches 11 possible fetch actions using `mapActionsWithoutPayloads` — each with a `when` guard that checks the report's count fields.

---

## 4. API Client Layer

### 4.1 `requestFactory` — Building Every HTTP Request

```typescript
// src/redux/helpers/requestFactory.ts

const SERVER_ROOT = import.meta.env.VITE_API_SERVER;
// e.g., "https://radar.orbit.corp.entsec.com"

export const requestFactory: RequestFactory = <M>(
  method: 'GET' | 'POST',
  provider: UrlProvider<M>,
  body: M = {} as M,
): AjaxRequest => {
  const token = getToken();   // reads 'AuthToken' cookie, URL-decoded
  // URL resolution: string → use as-is | Api → controller/method | function → call it
  let url = /* resolve provider */ ...;
  if (!url.startsWith(SERVER_ROOT)) {
    url = SERVER_ROOT + url;  // prepend backend root if not absolute
  }
  if (method === 'GET') {
    return {
      url, method,
      headers: { Authorization: `Bearer ${token}` },
      async: true,
      crossDomain: true,      // sends CORS headers
      responseType: 'json',
      timeout: 0,             // no timeout — long polling endpoints exist
      withCredentials: false, // uses Bearer token, not cookies
    };
  } else {
    return {
      url, method, body,
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
      // … same flags
    };
  }
};
```

**Key design decisions:**
- **`timeout: 0`**: No HTTP timeout. Jenkins console log streaming and long build polls would fail with a fixed timeout.
- **`withCredentials: false`**: Auth is purely JWT Bearer, not browser cookies. The `AuthToken` cookie is read by JS and manually injected into headers — it is not relied on as a credential mechanism.
- **POST always sends `body`**: There is no support for PUT/DELETE/PATCH. All mutations go through `POST`. The backend's `POST /build/buildmilestone`, `POST /provisioning/provision`, etc. are all invoked via `ajaxPostEpicFactory`.

### 4.2 Token Storage and Cookie Details

```typescript
// src/utilities/cookies.ts
import cookies from 'js-cookie';

export const getToken = () => {
  const token = cookies.get('AuthToken');         // reads the cookie
  if (token) return decodeURIComponent(token);    // URL-decode before use
};

export const setToken = (value: string) => {
  cookies.set('AuthToken', encodeURIComponent(value), {
    path: '/',
    domain: import.meta.env.VITE_COOKIE_DOMAIN,  // shared across subdomains
  });
};

export const deleteToken = () => {
  cookies.remove('AuthToken', { path: '/', domain: import.meta.env.VITE_COOKIE_DOMAIN });
};
```

The JWT is URL-encoded before storage to handle base64 `+` and `/` characters that browsers might mishandle in cookie values. `VITE_COOKIE_DOMAIN` enables the same cookie to be shared if Radar has multiple subdomains (e.g., `radar-qa` and `radar`).

---

## 5. Authentication Flow

### 5.1 Step-by-Step: Username/Password Login

```
User visits /Auth/SignIn
  └── SignIn.tsx renders form (username + password inputs)
  └── User types → SET_SIGNIN_USERNAME, SET_SIGNIN_PASSWORD
  └── User submits → LOGIN(returnUrl)

loginEpic (src/redux/epics/user/loginEpic.ts):
  filter(LOGIN.match)
  └── switchMap:
        requestFactory('POST', 'Membership/Authenticate', {
          username: state.user.signInForm.username,
          password: state.user.signInForm.password,
        })
        └── ajax(request)
            ├── success → LOGIN_FULFILLED({ Token, ExpiryDate })
            └── 401    → LOGIN_REJECTED('Incorrect username or password.')
                other  → LOGIN_REJECTED('An error occurred while signing you in.')

authenticationEpics (src/redux/epics/user/authenticationEpics.ts):
  LOGIN_FULFILLED →
    setToken(action.payload.Token)   // writes cookie
    navigate(state.user.signInForm.returnUrl)  // Wouter navigation

  LOGIN_REJECTED →
    TOAST_ERROR({ title: payload })  // shows error toast
```

**The `returnUrl` mechanism**: `RequireAuth` wraps all protected routes. When an unauthenticated user visits a protected URL, `RequireAuth` dispatches `LOGIN(currentUrl)`. After successful login, `authenticationEpics` uses the stored `returnUrl` to navigate back to where the user was going.

### 5.2 Re-authentication on 401

Every epic created by `ajaxEpicFactory` handles 401 the same way:

```typescript
catchError(err => {
  if (err.status === 401) {
    return of(REAUTHENTICATE());  // from src/redux/actions/user.ts
  }
  return of(rejected(parseRejectedResponse(err)));
})
```

`REAUTHENTICATE` is a standalone action (not in a slice). `reauthenticateEpic` watches for it:
- Calls `deleteToken()` to clear the cookie
- Navigates to `/Auth/SignIn` with the current URL as `returnUrl`
- This means a session expiry mid-use takes the user back to login and then back to where they were

### 5.3 Error Response Parsing

```typescript
// src/redux/helpers/ajaxEpicFactory.ts
export const parseRejectedResponse = <R>(err: any): R => {
  const response = Array.isArray(err?.response) ? err?.response[0] : err?.response;
  return (
    response?.Error ||
    response?.Message ||
    response?.error ||
    response?.message ||
    response ||
    'Unknown error'
  );
};
```

The backend can return errors in multiple formats (`Error`, `Message`, `error`, `message`). The client tries all four field names before falling back to the raw response or `'Unknown error'`. This handles the Radar backend's `ExceptionHandlingMiddleware` format (`{ "Error": "..." }`) as well as ASP.NET ModelState errors (`{ "errors": {...} }`).

---

## 6. Routing Structure

All routes are defined as data in `App.tsx`, not JSX — this allows breadcrumb generation without duplication.

```typescript
// src/routes/App.tsx (simplified route tree)
[
  { path: 'Auth', children: [
    { path: 'SignIn', element: SignIn },
    { path: 'SignOut', element: SignOut },
    { path: 'Callback', element: Callback },   // SSO OAuth callback
    { element: () => <Redirect to="/SignIn" /> },
  ]},
  { element: RequireAuth, children: [          // all protected routes
    { path: '/', element: Home },
    { path: 'Admin', element: WithAdmin, children: [
      { path: 'Users?', element: Users },
      { path: 'Permissions?', element: Permissions },
      { path: 'Products?', element: ProductAdmin },
      { path: 'Servers?', element: Servers },
      { path: 'Configuration?', element: Configuration },
      { path: 'Docker?', element: DockerImages },
      { path: 'Signing?', element: Signing },
      { path: 'Links?', element: Links },
    ]},
    { path: 'Launchpad', element: WithLaunchpad, children: [
      { path: 'Products?', element: Products },
      { path: 'Components?', element: Components },
      { path: 'Versions?', element: Versions },
      { path: 'Jobs?', element: JobsMessage },
    ]},
    { path: ['Product', ':product', 'Builds', ':component', ':version', ':branch', ':build'],
      element: Build },  // full build detail
    { path: ['Product', ':product', 'Builds', ':component', ':version?'],
      element: Builds }, // build list
    { path: ['Product', ':product'], element: WithProduct, children: [
      { path: 'Docker?', element: DockerImages },
      { path: 'Notifications?', element: Notifications },
      { path: 'Permissions?', element: ProductPermissions },
      { path: 'Server?', element: Server },
      { path: 'Triggers?', element: Triggers },
      { path: 'Vault?', element: Vault },
      { path: 'Jobs?', element: Jobs },
      { path: 'Advanced?', element: Advanced },
      { element: RedirectToServer },  // default: redirect to Server tab
    ]},
  ]},
]
```

**Key routing notes:**
- **Wouter, not React Router**: uses `<Router base={VITE_ROUTE_BASE}>`. The `base` allows deploying under a subpath.
- **`?` suffix** = optional path segment (Wouter syntax for optional params)
- **Nested `<Switch>`**: Each branch renders its children inside a Wouter `<Switch>` — first matching child wins.
- **Historical redirect**: `/Products/*` (old URL scheme) is caught by `HistoricalRedirect` and mapped to the new `/Product/*` paths.

---

## 7. Key User Workflows — Click to Render Traces

### 7.1 Workflow: Loading a Build Detail Page

**Trigger**: User navigates to `/Product/foo/Builds/bar/1.0.0/master/42`

```
URL parse → useRouteParams → { product, component, version, branch, build }

Build/index.tsx mounts:
  useEffect → dispatch(FETCH_BUILD(routeParams))

  slice: build/index.ts
    FETCH_BUILD: { state.report.fetching = true, state.location = routeParams }

  fetchBuildEpic (build/fetchBuildEpic.ts):
    GET /Build/HighLevelBuildReport
      ?productName=foo&componentName=bar&componentVersion=1.0.0
      &branch=master&buildNumber=42

  Response → FETCH_BUILD_FULFILLED(Build)
    slice: { state.report.fetching = false, state.report.data = payload }

  loadAllDataEpics.ts fires on FETCH_BUILD_FULFILLED:
    Always:
      → FETCH_BUILD_RECORD()     // GET /Build/BuildRecord?...
      → FETCH_BUILD_MILESTONES() // GET /build/buildmilestones?...

    Conditionally (checking counts in report.data):
      report.data.Promotions > 0          → FETCH_BUILD_PROMOTIONS()
      report.data.Parameters > 0          → FETCH_BUILD_PARAMETERS()
      deps.Upstream + deps.Downstream > 0 → FETCH_BUILD_DEPENDENCIES()
      report.data.CodeCoverageScans > 0   → FETCH_BUILD_COVERAGE()
      report.data.ProtexScans > 0         → FETCH_BUILD_PROTEX()
      report.data.QwietAiScans > 0        → FETCH_BUILD_QWIETAI()
      report.data.VerDirFailures !== null → FETCH_BUILD_VERDIR()
      report.data.CoverityOutstandingDefects !== null → FETCH_BUILD_COVERITY()
      report.data.InterTestOpResult truthy→ FETCH_BUILD_INTEROP()
      report.data.TestingResult truthy    → FETCH_BUILD_TESTS()

  All fetch epics resolve independently (mergeMap inside loadAllDataEpics),
  each calling its own endpoint and dispatching its FULFILLED/REJECTED action.

Render:
  Build page shows report summary immediately (after step 2)
  Subsequent tabs appear as their data arrives
  build.fetching drives the global loading spinner
```

**Why the two-step load (`Build` then `BuildRecord`):** The high-level report (`Build`) is a thin summary from `GetHighLevelBuildReport` that includes counts (12 dependencies, 3 coverity scans, etc.). This single cheap call determines which secondary fetches are even needed. Without this gate, the page would fire 11 parallel requests regardless of whether a build has any test results. The `Build.Parameters`, `Build.Promotions`, etc. count fields are the optimization — they're `> 0` checks, not full data loads.

### 7.2 Workflow: Advancing a Build Milestone

**Trigger**: User clicks "Promote" in the Milestones tab

```
User selects milestone from <select>:
  dispatch(SET_UPDATE_MILESTONE_VALUE("RTS"))
  → slice: milestoneForm.BuildMilestone = "RTS"

User types a comment:
  dispatch(SET_UPDATE_MILESTONE_COMMENT("Signed off by QA"))
  → slice: milestoneForm.Comment = "Signed off by QA"

User optionally checks "Tag GitHub":
  dispatch(SET_UPDATE_MILESTONE_TAG(true))
  dispatch(SET_UPDATE_MILESTONE_CUSTOM_TAG("v1.0.0-rts"))

User clicks Submit:
  dispatch(UPDATE_MILESTONE())
  → slice: updatingMilestone = true

updateMilestoneEpic (build/updateMilestoneEpic.ts):
  Api: { controller: 'build', method: 'buildmilestone' }
  → POST /build/buildmilestone
  Body assembled by createRequestPayload:
    {
      BuildRecordId: state.build.report.data.BuildRecordID,
      BuildMilestone: "RTS",           // from milestoneForm
      Comment: "Signed off by QA",     // from milestoneForm
      TagGithub: true,                 // from milestoneForm
      CustomTag: "v1.0.0-rts",        // from milestoneForm
    }

Response (success) → UPDATE_MILESTONE_FULFILLED()
  slice:
    updatingMilestone = false
    report.data.MileStone = milestoneForm.BuildMilestone  // optimistic update
    milestoneForm = { ...initialState.milestoneForm }     // reset form

Response (error) → UPDATE_MILESTONE_REJECTED(errorMessage)
  slice: updatingMilestone = false
  → toast error shown via toastEpics
```

**Why optimistic local state update**: After `UPDATE_MILESTONE_FULFILLED`, the `MileStone` field in `report.data` is updated directly from the form value — the UI reflects the new milestone immediately without re-fetching. The backend is the authoritative store, but this avoids a full page reload for user experience.

### 7.3 Workflow: Provisioning a Jenkins Master

**Trigger**: Admin visits Admin → Servers → Provision

```
Admin selects template:
  dispatch(FETCH_TEMPLATES()) → GET /provisioning/templates
  dispatch(SET_TEMPLATE_NAME("orbit-2.11.0"))
  → slice: server.TemplateName = "orbit-2.11.0"
  → slice: server.TemplateVersion = template.Released[0] (first released version)

Admin selects VM size:
  dispatch(SET_VM_SIZE("medium"))
  → slice: server.VMSize = "medium"

Admin submits:
  dispatch(PROVISION_SERVER({ ProductId: 42 }))
  → slice: managing = true

provisionServerEpic (servers/provisionServerEpic.ts):
  Api: { controller: 'provisioning', method: 'provision' }
  → POST /provisioning/provision
  Body assembled by createRequestPayload:
    {
      ...state.servers.server,        // TemplateName, TemplateVersion, VMSize, Active, etc.
      ...payload,                     // { ProductId: 42 } — overwrites ProductId
    }

Response → PROVISION_SERVER_FULFILLED()
  slice: managing = false, selectedServers = []
  → fetch servers list (reload epic fires)

Response → PROVISION_SERVER_REJECTED(err)
  slice: managing = false
  → toast error
```

**VM size constants** (from `servers/constants.ts`):
```typescript
export const VM_SIZES = ['small', 'medium', 'large'] as const;
export const VM_SIZE_STYLES = { small: 'success', medium: 'warning', large: 'danger' } as const;
```

`VmSize` is the TypeScript type `'small' | 'medium' | 'large'` derived via `(typeof VM_SIZES)[number]`. The backend maps these to actual GCP machine types in `orbit-provisioner`.

---

## 8. State Shape — Complete Slice Reference

### 8.1 `build` Slice — Most Complex

```typescript
type BuildState = {
  location: BuildRouteParams | null;  // { product, component, version, branch, build }
  fetching: boolean;       // computed: true if any sub-state is fetching
  retainingBuild: boolean;
  reschedulingAvScan: boolean;
  updatingMilestone: boolean;

  // Two-phase load: report (summary) → record (full details)
  report:   Fetch<Build>;       // thin summary: milestone name, result, counts
  record:   Fetch<BuildRecord>; // full entity: steps, artifact URLs, AV status

  // Loaded conditionally based on report counts:
  parameters:  Fetch<Parameter[]>;
  promotions:  Fetch<Promotion[]>;
  milestones:  Fetch<MilestoneWithActions[]>;
  coverage:    Fetch<Coverage[]>;
  coverity:    Fetch<Coverity[]> & { selected: number };
  protex:      Fetch<Protex[]>;
  qwietAi:     Fetch<QwietAiScan<SourceCode>[]>;
  verdir:      Fetch<Verdir>;
  dependencies: Fetch<Dependencies> & { selected: 'UpstreamOrbitDependencies' | ... };
  graph:       Fetch<DependencyGraphData> & { depth: number; ready: boolean };
  interop:     Fetch<InteropRecord[]> & { summary, chart, selected };
  tests:       Fetch<TestRecord[]> & { summary, chart, selected };

  // Form state for the milestone update UI
  milestoneForm: {
    BuildMilestone: string;
    Comment: string;
    TagGithub: boolean;
    CustomTag: string;
  };
};
```

### 8.2 `user` Slice

```typescript
type UserState = {
  username: string;
  fetchingUsername: boolean;
  fetchingUserPermissions: boolean;
  userPermissions: {
    isRoot: boolean;           // superuser flag
    global: string[];          // global permission names
    productGroups: {           // RBAC groups
      name: string;
      permissions: string[];   // allowed action names
      productIds: number[];    // which products this group covers
    }[];
  };
  signInForm: {
    username: string;
    password: string;
    managing: boolean;    // true while login is in-flight
    returnUrl: string;    // where to go after login
    initialised: boolean; // true after first FETCH_USERNAME response
  };
};
```

### 8.3 `servers` Slice

```typescript
type ServersState = {
  managing: boolean;         // true during any provision/destroy/reboot/reconfigure
  fetchingTemplates: boolean;
  fetchingServer: boolean;
  fetchingServers: boolean;
  error: string;
  server: Server;            // form backing object for provision dialog
  servers: Server[];         // all servers in admin view
  selectedServers: Server[]; // multi-select for bulk operations
  filteredServers: Server[]; // filter result for bulk-select scope
  templates: Template[];
};

type Server = {
  ServerId: number;
  ProductId: number;
  ProductLongName: string;
  ProductShortName: string;
  Status: string;            // "ready" | "error" | "provisioning" | "destroying" | …
  IP: string;
  Url: string;
  VMName: string;
  VMSize: 'small' | 'medium' | 'large';
  TemplateName: string;
  TemplateVersion: string;
  Active: boolean;
  Logs: { Type, Operation, Timestamp, Message }[];
};
```

### 8.4 `launchpad` Slice

```typescript
// Confusing naming: Product.ComponentConfigs = Component[] (the entities)
//                   Product.Components = Version[] (the component-version pairings)
type Product = {
  ProductID: number;
  ProductLongName: string;
  ProductShortName: string;
  GUID: string;
  Active: boolean;
  CanKeepNodeOnFailure: boolean;
  MaxVMSize: 'small' | 'medium' | 'large';
  ComponentConfigs: Component[];  // the Component entities
  Components: Version[];           // the ComponentConfig-per-version entities
  ServerStatus: string;
};

type Version = {
  ComponentID: number;
  ComponentConfigId: number;
  ComponentVersion: string;
  ComponentLongName: string;
  ComponentName: string;
  ProductID: number;
  NextBuildNumber: number;
  Active: boolean;
};
```

### 8.5 `signing` Slice

```typescript
type SigningData = {
  Certificates: SigningCertificate[]; // PKI certs: Name, Hash, ExpirationDate, SelfSigned
  Configs: SigningConfig[];            // 3-key lookup: Name + CustomCert + CertificateName + TypeName
  Services: SigningService[];          // URL + IsCloud (cloud vs on-prem routing)
  Types: SigningType[];                // HostedOn (windows/osx/linux), FileDifference, ServiceId
};
```

This mirrors the backend's `SigningController` exactly — `{controller: 'signing', method: 'getall'}` fetches all four arrays in one call.

---

## 9. State Persistence

Four pieces of state are persisted to `localStorage` via debounced middleware:

```typescript
// src/redux/store/persistance.ts
export const getPreloadedState = () => ({
  navigation: {
    favorites: localStorage.getItem('navigation-favorites') == 'true',
    filter: localStorage.getItem('navigation-filter') || initialState.filter,
    width: str2int(localStorage.getItem('navigation-width'), initialState.width),
  },
  theme: Boolean(localStorage.getItem('dark-mode') === 'true'),
});

// Debounced middlewares (1-second debounce):
createDebouncedMiddleware([SET_NAVIGATION_FILTER_TEXT], store => {
  localStorage.setItem('navigation-filter', store.getState().navigation.filter);
})
createDebouncedMiddleware([SET_NAVIGATION_WIDTH, TOGGLE_NAVIGATION], store => {
  localStorage.setItem('navigation-width', String(store.getState().navigation.width));
})
createDebouncedMiddleware([TOGGLE_FAVORITES], store => {
  localStorage.setItem('navigation-favorites', String(store.getState().navigation.favorites));
})
createDebouncedMiddleware([SET_DARK_THEME], store => {
  localStorage.setItem('dark-mode', String(store.getState().theme));
})
```

Persisted: sidebar width, navigation filter text, favorites toggle, dark mode. Everything else resets on reload.

---

## 10. UI → Backend Endpoint Mapping

Complete mapping of UI actions to backend endpoints (all via `POST` or `GET`):

### Build Endpoints

| UI Action | Action | Endpoint |
|-----------|--------|----------|
| Open build page | `FETCH_BUILD` | `GET /Build/HighLevelBuildReport?productName=…&componentName=…` |
| Build detail tab | `FETCH_BUILD_RECORD` | `GET /Build/BuildRecord?…` |
| Milestones tab | `FETCH_BUILD_MILESTONES` | `GET /build/buildmilestones?…` |
| Promote build | `UPDATE_MILESTONE` | `POST /build/buildmilestone` |
| Retain build | `RETAIN` | `POST /build/retain` |
| Reschedule AV scan | `RESCHEDULE_AV_SCAN` | `POST /build/reschedule-av-scan` |
| Coverage tab | `FETCH_BUILD_COVERAGE` | `GET /Build/CodeCoverage?…` |
| Coverity tab | `FETCH_BUILD_COVERITY` | `GET /Build/Coverity?…` |
| Protex tab | `FETCH_BUILD_PROTEX` | `GET /Build/Protex?…` |
| QwietAI tab | `FETCH_BUILD_QWIETAI` | `GET /Build/QwietAi?…` |
| Verdir tab | `FETCH_BUILD_VERDIR` | `GET /Build/VerDir?…` |
| Tests tab | `FETCH_BUILD_TESTS` | `GET /Build/Tests?…` |
| Interop tab | `FETCH_BUILD_INTEROP` | `GET /Build/InterTestOp?…` |
| Dependencies tab | `FETCH_BUILD_DEPENDENCIES` | `GET /Build/Dependencies?…` |
| Dep graph | `FETCH_BUILD_GRAPH` | `GET /Build/DependencyGraph?…` |
| Promotions tab | `FETCH_BUILD_PROMOTIONS` | `GET /Build/BuildMilestonesHistory?…` |
| Parameters tab | `FETCH_BUILD_PARAMETERS` | `GET /Build/Parameters?…` |

### Server / Provisioning Endpoints

| UI Action | Endpoint |
|-----------|---------|
| List all servers | `GET /provisioning/servers` |
| Get server for product | `GET /provisioning/serverbyproduct?productId=…` |
| List templates | `GET /provisioning/templates` |
| Provision server | `POST /provisioning/provision` |
| Destroy server | `POST /provisioning/destroy` |
| Reboot server | `POST /provisioning/reboot` |
| Reconfigure server | `POST /provisioning/reconfigure` |

### Launchpad (Product Hierarchy) Endpoints

| UI Action | Endpoint |
|-----------|---------|
| List products | `GET /launchpad/products` |
| Create product | `POST /launchpad/createproduct` |
| Update product | `POST /launchpad/updateproduct` |
| Create component | `POST /launchpad/createcomponent` |
| Update component | `POST /launchpad/updatecomponent` |
| Create version | `POST /launchpad/createversion` |
| Update version | `POST /launchpad/updateversion` |
| List milestones | `GET /launchpad/milestones` |

### Authentication Endpoints

| UI Action | Endpoint |
|-----------|---------|
| Login | `POST /Membership/Authenticate` |
| Get current username | `GET /Membership/GetCurrentUser` |
| Get user permissions | `GET /Membership/GetUserPermissions` |

---

## 11. Frontend Type System vs Backend DTOs

### Where they match

Frontend types mirror the backend's PascalCase wire format exactly — there is no camelCase conversion. The backend returns `BuildMilestone`, `BuildRecordID`, `ProductShortName` and the frontend types use those exact same names.

### Where they differ or add

| Difference | Frontend Type | Backend Entity / Note |
|------------|--------------|----------------------|
| `Build` vs `BuildRecord` | Two separate types | Backend has one `BuildRecord` entity. The frontend's `Build` (from `GetHighLevelBuildReport`) is a subset: counts + summary only |
| `MilestoneWithActions` | Typed `Actions: MilestoneAction[]` with `MinPromotionState: number` | Backend stores actions as serialized config strings; the API resolves them to this structure |
| `VmSize` | `'small' \| 'medium' \| 'large'` literal union | Backend accepts these strings in the provisioning API; no enum exists in the backend DTOs |
| `Product.ComponentConfigs` | `Component[]` — the component entities | Named confusingly: in the backend this is actually `ComponentConfig` → `Component` relationship |
| `Product.Components` | `Version[]` — the component-config per version | Maps to backend `ComponentConfig` with `ComponentVersion` |
| `Server.Status` | `string` | Backend has provisioner state strings but no formal enum exposed in the API |
| `BuildRecord.RetainPermanently` | `number` (0 or 1) | Backend stores as int, not bool |
| `GithubToken` | Not exposed in UI | Backend `GithubInstance.Token` is never surfaced to the frontend |

### Why no camelCase conversion

The Radar backend returns PascalCase JSON (ASP.NET default). The frontend uses PascalCase throughout, avoiding a conversion layer. This means you can compare `types.ts` field names directly against C# entity property names.

---

## 12. Testing Infrastructure

```
src/test/
  setup.ts              # Vitest global setup (MSW server start/stop)
  ajaxEpicTester.ts     # RxJS TestScheduler wrapper for epic tests
  epicTestCreators.ts   # Convenience builders for testing epic sequences
  wrapper.tsx           # RTL render() wrapper with Redux Provider + store
  mocks/                # Static data fixtures (matching API response shapes)
  network/              # MSW 2.x request handlers
    index.ts            # Combines all domain handlers
    build.ts, servers.ts, user.ts, …
```

**Epic tests** use `TestScheduler` (RxJS marble testing) — each test defines an input action stream and asserts the output action stream. Example pattern:

```typescript
// from a fetchBuildEpic test (illustrative)
const inputActions  = hot('-a', { a: FETCH_BUILD(params) });
const outputActions = cold('-b', { b: FETCH_BUILD_FULFILLED(mockBuild) });
expect(fetchBuildEpic(inputActions, ...)).toBeObservable(outputActions);
```

**Component tests** use MSW to intercept real `ajax()` calls — no mocking of `requestFactory` or `ajax`. The test renders the component, the epic fires a real HTTP-ish call, MSW intercepts and returns a fixture, and the component re-renders. This tests the full slice → epic → component loop.

---

## 13. What the UI Reveals About the Backend

Reading the frontend's type definitions is the fastest way to understand the backend's wire format — and the frontend code surfaced several non-obvious backend behaviours:

1. **`Build.Parameters` is a count, not an array**: The high-level report has `Parameters: number` (a count). The actual `Parameter[]` array is a separate fetch from `/Build/Parameters`. This means the backend deliberately makes the summary cheap by excluding heavy arrays.

2. **Milestone form sends the milestone *name* as a string, not an ID**: `milestoneForm.BuildMilestone = "RTS"` is a human-readable name, not a `BuildMilestoneId`. The backend resolves it.

3. **`RetainPermanently` is an int (0/1), not a boolean**: After `RETAIN_FULFILLED`, the slice does `state.record.data.RetainPermanently = 1` — an int assignment, not `true`.

4. **Signing config is POST-only for all mutations**: There is no PUT or PATCH in the frontend. All create, update, and delete calls are `ajaxPostEpicFactory`. This confirms the backend's all-POST design.

5. **`AvScanStatus` is optimistically reset to `'Submitted'` on reschedule**: After `RESCHEDULE_AV_SCAN_FULFILLED`, the slice sets `record.data.AVScanStatus = 'Submitted'` and clears `AvScanError` locally. The backend may asynchronously change this to a terminal state later.

6. **Navigation tree favorites are persisted client-side only**: The `favorites` toggle in the sidebar (whether to show only favorited products) is purely localStorage — there is no backend persistence for user preferences.

---

## 14. Cross-References

- [06-radar-backend.md](06-radar-backend.md) — Backend entity model; the API this UI calls
- [17-radar-api-deepdive.md](17-radar-api-deepdive.md) — Controller-level detail for every endpoint the UI hits
- [16-radar-data-model.md](16-radar-data-model.md) — Entity relationships and enums
- [09-credentials-security.md](09-credentials-security.md) — JWT auth model, RBAC, Vault integration
