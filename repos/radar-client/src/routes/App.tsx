import { Redirect, Route, Router, Switch } from 'wouter';
import { Toasts } from './Toast';
import { Provider } from 'react-redux';
import { ReactNode } from 'react';
import { RouteDefinition } from './types';
import { store } from '../redux/store';

import { Advanced } from './Product/Advanced';
import { Build } from './Build';
import { Builds } from './Builds';
import { Callback } from './Auth/Callback';
import { Components } from './Launchpad/Components';
import { Configuration } from './Admin/Configuration';
import { DockerImages } from './Docker/DockerImages';
import { HistoricalRedirect } from './Routing/HistoricalRedirect';
import { Home } from './Home/Home';
import { Jobs } from './Product/Jobs';
import { JobsMessage } from './Launchpad/JobsMessage';
import { Links } from './Admin/Links';
import { ModalRoot } from './Modals';
import { Notifications } from './Product/Notifications';
import { Permissions } from './Admin/Permissions';
import { PleaseSelect } from './Common/PleaseSelect';
import { ProductAdmin } from './Admin/Products/Products';
import { ProductPermissions } from './Product/Permissions';
import { Products } from './Launchpad/Products';
import { RedirectToServer } from './Product/RedirectToServer';
import { RequireAuth } from './Auth/RequireAuth';
import { RouteNotFound } from './Routing/RouteNotFound';
import { Server } from './Product/Server';
import { Servers } from './Admin/Servers';
import { SignIn } from './Auth/SignIn';
import { Signing } from './Admin/Signing';
import { SignOut } from './Auth/SignOut';
import { Triggers } from './Product/Triggers';
import { Users } from './Admin/Users';
import { Vault } from './Product/Vault';
import { Versions } from './Launchpad/Versions';
import { WithAdmin } from './Admin/WithAdmin';
import { WithLaunchpad } from './Launchpad/WithLaunchpad';
import { WithProduct } from './Product/WithProduct';
import { WithReloadContext } from './Common/Layout/Reload/WithReloadContext';

/**
 * Return all the routes for the application.
 *
 * Previously we defined the routes directly as JSX, but
 * this was not flexible enough to generate breadcrumbs
 * without duplicating some of the routing information in
 * a second location. By defining the routes with all the
 * required information here, it is possible to generate the
 * JSX representation using the `rollup()` method below and
 * it is also possible to extract the breadcrumbs specific
 * routing information with the `parseRoutes()` method.
 */
export const getRoutes = (): RouteDefinition[] => [
  {
    path: [{ value: 'Auth' }],
    children: [
      { path: [{ value: 'SignIn' }], element: SignIn },
      { path: [{ value: 'SignOut' }], element: SignOut },
      { path: [{ value: 'Callback' }], element: Callback },
      { element: () => <Redirect to="/SignIn" /> },
    ],
  },
  {
    element: RequireAuth,
    children: [
      { path: [{ value: '/' }], element: Home },
      {
        path: [{ value: 'Admin' }],
        element: WithAdmin,
        children: [
          { path: [{ value: 'Users', optional: true }], element: Users },
          { path: [{ value: 'Permissions', optional: true }], element: Permissions },
          { path: [{ value: 'Products', optional: true }], element: ProductAdmin },
          { path: [{ value: 'Servers', optional: true }], element: Servers },
          { path: [{ value: 'Configuration', optional: true }], element: Configuration },
          { path: [{ value: 'Docker', optional: true }], element: DockerImages },
          { path: [{ value: 'Signing', optional: true }], element: Signing },
          { path: [{ value: 'Links', optional: true }], element: Links },
          { element: () => <PleaseSelect style={{ margin: 15 }} /> },
        ],
      },
      {
        path: [{ value: 'Launchpad' }],
        element: WithLaunchpad,
        children: [
          { path: [{ value: 'Products', optional: true }], element: Products },
          { path: [{ value: 'Components', optional: true }], element: Components },
          { path: [{ value: 'Versions', optional: true }], element: Versions },
          { path: [{ value: 'Jobs', optional: true }], element: JobsMessage },
          { element: () => <PleaseSelect /> },
        ],
      },
      {
        // Redirect from historical product URLs.
        // We have changed the routing to make other product
        // pages routable (permissions, triggers, etc).
        // But there are links to historical build records
        // in confluence and in other places that we need
        // to make sure those are not dead.
        path: [{ value: 'Products' }, { value: '*' }],
        element: HistoricalRedirect,
      },
      {
        path: [{ value: 'Product', hide: true }],
        children: [
          {
            path: [{ value: ':product' }, { value: 'Builds', hide: true }],
            children: [
              {
                path: [
                  { value: ':component' },
                  { value: ':version' },
                  { value: ':branch', hide: true },
                  { value: ':build' },
                ],
                element: Build,
              },
              {
                path: [{ value: ':component' }, { value: ':version?' }],
                element: Builds,
              },
            ],
          },
          {
            path: [{ value: ':product' }],
            element: WithProduct,
            children: [
              { path: [{ value: 'Docker', optional: true }], element: DockerImages },
              { path: [{ value: 'Notifications', optional: true }], element: Notifications },
              { path: [{ value: 'Permissions', optional: true }], element: ProductPermissions },
              { path: [{ value: 'Server', optional: true }], element: Server },
              { path: [{ value: 'Triggers', optional: true }], element: Triggers },
              { path: [{ value: 'Vault', optional: true }], element: Vault },
              { path: [{ value: 'Jobs', optional: true }], element: Jobs },
              { path: [{ value: 'Advanced', optional: true }], element: Advanced },
              { element: RedirectToServer },
            ],
          },
          { element: () => <RouteNotFound /> },
        ],
      },
      { element: () => <RouteNotFound /> },
    ],
  },
];

/**
 * Renders a route and its children as JSX
 *
 * @param route A route to render as JSX
 * @returns The rendered route
 */
const rollup = (route: RouteDefinition): ReactNode => {
  const path = route.path?.map(part => (typeof part === 'string' ? part : part.value)).join('/');
  if (!route.element) {
    // Container route
    const children = route.children.map(rollup);
    return (
      <Route path={path ?? '/'} key={path} nest={true}>
        <Switch>{children}</Switch>
      </Route>
    );
  } else if (route.children) {
    // Branch route
    const Element = route.element;
    const children = route.children.map(rollup);
    return (
      <Route path={path ?? '/'} key={route?.element?.name} nest={true}>
        <Element>
          <Switch>{children}</Switch>
        </Element>
      </Route>
    );
  } else {
    // Leaf route or index route
    const Element = route.element;
    return (
      <Route path={path} key={route?.element?.name}>
        <Element />
      </Route>
    );
  }
};

/**
 * This is the entry point to the entire application.
 * It sets up all the required global contexts and
 * wires up the routing.
 */
export const App = () => (
  <Provider store={store}>
    <Toasts />
    <ModalRoot />
    <WithReloadContext>
      <Router base={import.meta.env.VITE_ROUTE_BASE}>{getRoutes().map(rollup)}</Router>
    </WithReloadContext>
  </Provider>
);
