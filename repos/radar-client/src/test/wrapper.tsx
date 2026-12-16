import { AnyAction } from 'redux';
import { Api } from '../redux/helpers/types';
import { BuildRouteParams } from '../hooks/useRouteParams';
import { cleanup, render, screen, within } from '@testing-library/react';
import { FETCH_PRODUCT_ID_FULFILLED } from '../redux/slices/product';
import { FunctionComponent, createElement } from 'react';
import { getStore } from '../redux/store';
import { handlers } from './network';
import { MockedFunction, beforeEach, describe, vi, it, expect, afterEach } from 'vitest';
import { ModalRoot } from '../routes/Modals';
import { Provider } from 'react-redux';
import { SetupServerApi, setupServer } from 'msw/node';
import { Toasts } from '../routes/Toast';
import { usePermission, usePermissions } from '../hooks/usePermissions';
import { WithReloadContext } from '../routes/Common/Layout/Reload/WithReloadContext';
import { Route, Router, Switch } from 'wouter';

/**
 * The different ways the ui is rendered when the user
 * has or doesn't have certain permissions is controlled
 * by over-riding the `usePermission` and `usePermissions` hooks.
 */
vi.mock('../hooks/usePermissions', () => ({
  usePermission: vi.fn(),
  usePermissions: vi.fn(),
}));

vi.mock('date-fns', async original => {
  const actual = (await original()) as object;
  return {
    ...actual,
    format: vi.fn().mockImplementation(() => 'MOCK_DATE'),
    formatDistanceToNow: vi.fn().mockImplementation(() => 'MOCK_DISTANCE_TO_NOW'),
    parseISO: vi.fn().mockImplementation(() => new Date(2020, 2, 2)),
    isValid: vi.fn().mockImplementation(() => true),
  };
});

// Sinkhole all the icons that are in use
// to avoid cluttering the renders.
vi.mock('react-icons/fa');
vi.mock('react-icons/fa6');
vi.mock('react-icons/fc');
vi.mock('react-icons/md');
vi.mock('react-icons/pi');
vi.mock('react-icons/vsc');

/**
 * The mocks for the `usePermission` and `usePermissions` hooks
 */
const usePermissionMock = usePermission as MockedFunction<typeof usePermission>;
const usePermissionsMock = usePermissions as MockedFunction<typeof usePermissions>;

/**
 * The first parameter to __wrap
 */
export type ComponentProp<Props> = {
  [key: string]: FunctionComponent<Props>;
};

type OptionsBuilder = {
  location: (value: string) => OptionsBuilder;
  hash: (value: string) => OptionsBuilder;
  permission: (...api: Api[]) => OptionsBuilder;
  params: (params: Partial<BuildRouteParams>) => OptionsBuilder;
  product: (id: number) => OptionsBuilder;
  network: (callback: (server: SetupServerApi) => void) => OptionsBuilder;
  dispatch: (action: AnyAction) => OptionsBuilder;
  execute: (callback: () => Promise<void>) => void;
};

type Callback = (builder: OptionsBuilder) => Promise<void>;

type Test = (it: (name: string, callback: Callback) => Promise<void>) => void;

/**
 * This helper object can be be used to add commnly used
 * shortcuts that don't have any dependencies.
 */
type Helper = {
  textSnapshotByRole: (role: string) => void;
  tableSnapshot: (container?: HTMLElement, num_header_rows?: number) => void;
};
export const helper: Helper = {
  textSnapshotByRole: role => {
    expect(screen.getAllByRole(role).map(i => i.textContent)).toMatchSnapshot();
  },
  tableSnapshot: (container?: HTMLElement, num_header_rows: number = 1) => {
    let table: HTMLElement;
    if (!container) {
      table = screen.getByRole('table');
    } else {
      table = within(container).getByRole('table');
    }
    const rows = within(table)
      .getAllByRole('row')
      .map((row, index) =>
        within(row)
          .getAllByRole(index < num_header_rows ? 'columnheader' : 'cell')
          .map(row => row.textContent),
      );
    expect(rows).toMatchSnapshot();
  },
};

/**
 * Test wrapper for react components
 *
 * @param component The component to test
 * @param test The test method
 */
export const __wrap = <Props extends {}>(component: ComponentProp<Props>, test: Test) => {
  const name = Object.keys(component)[0];
  const Fn = component[name];
  describe(name, () => {
    const server = setupServer(...handlers);
    server.listen({ onUnhandledRequest: 'error' });
    beforeEach(() => {
      cleanup();
      vi.clearAllMocks();
    });
    afterEach(() => {
      window.location.hash = '';
      server.resetHandlers();
    });
    test(async (name, callback) => {
      it(name, { timeout: 30000 }, async () => {
        const store = getStore();
        const actions: AnyAction[] = [];
        let location: string = '';
        const params: BuildRouteParams = {
          branch: '',
          build: '',
          component: '',
          product: '',
          version: '',
        };
        const permissions: Api[] = [];
        const builder: OptionsBuilder = {
          dispatch: (action: AnyAction) => {
            actions.push(action);
            return builder;
          },
          location: (value: string) => {
            location = value;
            return builder;
          },
          hash: (value: string) => {
            window.location.hash = value;
            return builder;
          },
          product: (id: number) => {
            store.dispatch(FETCH_PRODUCT_ID_FULFILLED(id));
            return builder;
          },
          params: (p: Partial<BuildRouteParams>) => {
            let key: keyof typeof params;
            for (key in params) {
              params[key] = p[key] ?? '';
            }
            return builder;
          },
          permission: (...apis: Api[]) => {
            for (let api of apis) {
              permissions.push(api);
            }
            return builder;
          },
          network: (callback: (server: SetupServerApi) => void) => {
            callback(server);
            return builder;
          },
          execute: async done => {
            const element = createElement(Fn);
            usePermissionMock.mockImplementation(api => permissions?.indexOf(api) !== -1);
            usePermissionsMock.mockImplementation(actions =>
              actions.map(api => ({
                ...api,
                allowed: permissions?.indexOf(api) !== -1,
              })),
            );
            let path = '';
            if (location) {
              path = location;
            }
            let k: keyof BuildRouteParams;
            for (k in params) {
              if (params[k]) {
                location += '/' + params[k];
                path += '/:' + k;
              }
            }
            for (const action of actions) {
              store.dispatch(action);
            }
            render(
              <Provider store={store}>
                <Toasts />
                <ModalRoot />
                <WithReloadContext>
                  <Router hook={() => [location, () => void 0]}>
                    {/* Hook is mocked to always return the location set by the test */}
                    <Switch>
                      <Route path={path}>{element}</Route>
                    </Switch>
                  </Router>
                </WithReloadContext>
              </Provider>,
            );
            await done();
          },
        };
        await callback(builder);
      });
    });
  });
};
