import { describe, expect, it } from 'vitest';
import { PayloadAction } from '@reduxjs/toolkit';
import reducer, {
  initialState,
  FETCH_SERVER,
  FETCH_SERVER_BY_PRODUCT,
  FETCH_SERVER_FULFILLED,
  FETCH_SERVER_NOT_FOUND,
  FETCH_SERVER_REJECTED,
  FETCH_SERVERS,
  FETCH_SERVERS_FULFILLED,
  FETCH_SERVERS_REJECTED,
  FETCH_TEMPLATES,
  FETCH_TEMPLATES_FULFILLED,
  FETCH_TEMPLATES_REJECTED,
  DESTROY_SERVER,
  DESTROY_SERVER_FULFILLED,
  DESTROY_SERVER_REJECTED,
  DESTROY_SERVERS,
  DESTROY_SERVERS_FULFILLED,
  DESTROY_SERVERS_REJECTED,
  REBOOT_SERVER,
  REBOOT_SERVER_FULFILLED,
  REBOOT_SERVER_REJECTED,
  REBOOT_SERVERS,
  REBOOT_SERVERS_FULFILLED,
  REBOOT_SERVERS_REJECTED,
  RECONFIGURE_SERVER,
  RECONFIGURE_SERVER_FULFILLED,
  RECONFIGURE_SERVER_REJECTED,
  RECONFIGURE_SERVERS,
  RECONFIGURE_SERVERS_FULFILLED,
  RECONFIGURE_SERVERS_REJECTED,
  PROVISION_SERVER,
  PROVISION_SERVER_FULFILLED,
  PROVISION_SERVER_REJECTED,
  PROVISION_SERVERS,
  PROVISION_SERVERS_FULFILLED,
  PROVISION_SERVERS_REJECTED,
  SET_TEMPLATE_NAME,
  SET_TEMPLATE_VERSION,
  SET_VM_SIZE,
  SET_VM_ACTIVE,
  RESET_SERVER,
  TOGGLE_SERVER,
  TOGGLE_SERVERS,
  SET_FILTERED_SERVERS,
} from '.';
import { ManageServerRequest, ProvisionServerRequest, Server, Template } from './types';

type ServerActionTest = {
  name: string;
  pending: PayloadAction<ManageServerRequest | ProvisionServerRequest | void>;
  fulfilled: PayloadAction<void>;
  rejected: PayloadAction<string>;
};

export const mocks = {
  server: {
    IP: '127.0.0.1',
    Logs: [{ Message: 'Message', Operation: 'Operation', Type: 'Info', Timestamp: 'Timestamp' }],
    ProductId: 1,
    ProductLongName: 'ProductLongName',
    ProductShortName: 'ProductShortName',
    ServerId: 2,
    Status: 'Ready',
    TemplateName: 'TemplateName',
    TemplateVersion: 'TemplateVersion',
    Url: 'Url',
    VMName: 'VMName',
    VMSize: 'medium',
  } as Server,
  template: {
    Name: 'DUMMY',
    Released: ['1.0', '5.1', '2.2'],
    Snapshots: ['2.0', '6.1', '3.2'],
  } as Template,
};

const server1 = { ...mocks.server, ServerId: 123, ProductLongName: 'Product 123' };
const server2 = { ...mocks.server, ServerId: 234, ProductLongName: 'Product 234' };
const server3 = { ...mocks.server, ServerId: 345, ProductLongName: 'Product 345' };
const server4 = { ...mocks.server, ServerId: 456, ProductLongName: 'Product 456' };

describe('launchpad reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('FETCH_SERVER', () => {
    expect(
      reducer(
        {
          ...initialState,
          error: 'ERROR',
        },
        FETCH_SERVER(1),
      ),
    ).toEqual({
      ...initialState,
      fetchingServer: true,
    });
  });

  it('FETCH_SERVER_BY_PRODUCT', () => {
    expect(
      reducer(
        {
          ...initialState,
          error: 'ERROR',
        },
        FETCH_SERVER_BY_PRODUCT(1),
      ),
    ).toEqual({
      ...initialState,
      fetchingServer: true,
    });
  });

  it('FETCH_SERVER_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingServer: true,
        },
        FETCH_SERVER_FULFILLED(mocks.server),
      ),
    ).toEqual({
      ...initialState,
      server: mocks.server,
    });
  });

  it('FETCH_SERVER_NOT_FOUND', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingServer: true,
          server: mocks.server,
        },
        FETCH_SERVER_NOT_FOUND(),
      ),
    ).toEqual(initialState);
  });

  it('FETCH_SERVER_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingServer: true,
        },
        FETCH_SERVER_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      error: 'oops',
    });
  });

  it('FETCH_SERVERS', () => {
    expect(
      reducer(
        {
          ...initialState,
          error: 'ERROR',
        },
        FETCH_SERVERS(),
      ),
    ).toEqual({
      ...initialState,
      fetchingServers: true,
    });
  });

  it('FETCH_SERVERS_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingServers: true,
        },
        FETCH_SERVERS_FULFILLED([mocks.server]),
      ),
    ).toEqual({
      ...initialState,
      servers: [mocks.server],
    });
  });

  it('FETCH_SERVERS_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingServers: true,
        },
        FETCH_SERVERS_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      error: 'oops',
    });
  });

  it('FETCH_TEMPLATES', () => {
    expect(
      reducer(
        {
          ...initialState,
          error: 'ERROR',
        },
        FETCH_TEMPLATES(),
      ),
    ).toEqual({
      ...initialState,
      fetchingTemplates: true,
    });
  });

  it('FETCH_TEMPLATES_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingTemplates: true,
        },
        FETCH_TEMPLATES_FULFILLED([mocks.template]),
      ),
    ).toEqual({
      ...initialState,
      templates: [mocks.template],
    });
  });

  it('FETCH_TEMPLATES_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingTemplates: true,
        },
        FETCH_TEMPLATES_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      error: 'oops',
    });
  });

  [
    {
      name: 'DESTROY_SERVER',
      pending: DESTROY_SERVER({ ServerId: 1 }),
      fulfilled: DESTROY_SERVER_FULFILLED(),
      rejected: DESTROY_SERVER_REJECTED('oops'),
    },
    {
      name: 'DESTROY_SERVERS',
      pending: DESTROY_SERVERS(),
      fulfilled: DESTROY_SERVERS_FULFILLED(),
      rejected: DESTROY_SERVERS_REJECTED('oops'),
    },
    {
      name: 'REBOOT_SERVER',
      pending: REBOOT_SERVER({ ServerId: 1 }),
      fulfilled: REBOOT_SERVER_FULFILLED(),
      rejected: REBOOT_SERVER_REJECTED('oops'),
    },
    {
      name: 'REBOOT_SERVERS',
      pending: REBOOT_SERVERS(),
      fulfilled: REBOOT_SERVERS_FULFILLED(),
      rejected: REBOOT_SERVERS_REJECTED('oops'),
    },
    {
      name: 'RECONFIGURE_SERVER',
      pending: RECONFIGURE_SERVER({ ServerId: 1 }),
      fulfilled: RECONFIGURE_SERVER_FULFILLED(),
      rejected: RECONFIGURE_SERVER_REJECTED('oops'),
    },
    {
      name: 'RECONFIGURE_SERVERS',
      pending: RECONFIGURE_SERVERS(),
      fulfilled: RECONFIGURE_SERVERS_FULFILLED(),
      rejected: RECONFIGURE_SERVERS_REJECTED('oops'),
    },
    {
      name: 'PROVISION_SERVER',
      pending: PROVISION_SERVER({ ProductId: 1 }),
      fulfilled: PROVISION_SERVER_FULFILLED(),
      rejected: PROVISION_SERVER_REJECTED('oops'),
    },
    {
      name: 'PROVISION_SERVERS',
      pending: PROVISION_SERVERS(),
      fulfilled: PROVISION_SERVERS_FULFILLED(),
      rejected: PROVISION_SERVERS_REJECTED('oops'),
    },
  ].forEach((test: ServerActionTest) => {
    it(test.name, () => {
      expect(reducer(initialState, test.pending)).toEqual({
        ...initialState,
        managing: true,
      });
    });
    it(`${test.name}_FULFILLED`, () => {
      expect(
        reducer(
          { ...initialState, managing: true, selectedServers: [mocks.server] },
          test.fulfilled,
        ),
      ).toEqual(initialState);
    });
    it(`${test.name}_REJECTED`, () => {
      expect(
        reducer(
          { ...initialState, managing: true, selectedServers: [mocks.server] },
          test.rejected,
        ),
      ).toEqual({ ...initialState, selectedServers: [mocks.server] });
    });
  });

  it('SET_FILTERED_SERVERS', () => {
    expect(
      reducer(
        {
          ...initialState,
          filteredServers: [server2, server4],
        },
        SET_FILTERED_SERVERS([server1, server3]),
      ),
    ).toEqual({
      ...initialState,
      filteredServers: [server1, server3],
    });
  });

  it('TOGGLE_SERVER on', () => {
    expect(
      reducer(
        {
          ...initialState,
          selectedServers: [server1, server2, server4],
        },
        TOGGLE_SERVER(server3),
      ),
    ).toEqual({
      ...initialState,
      selectedServers: [server1, server2, server3, server4],
    });
  });

  it('TOGGLE_SERVER off', () => {
    expect(
      reducer(
        {
          ...initialState,
          selectedServers: [server1, server2, server3, server4],
        },
        TOGGLE_SERVER(server3),
      ),
    ).toEqual({
      ...initialState,
      selectedServers: [server1, server2, server4],
    });
  });

  it('TOGGLE_SERVERS remove filtered from selected', () => {
    expect(
      reducer(
        {
          ...initialState,
          filteredServers: [server2, server3],
          selectedServers: [server1, server2, server3, server4],
        },
        TOGGLE_SERVERS(),
      ),
    ).toEqual({
      ...initialState,
      filteredServers: [server2, server3],
      selectedServers: [server1, server4],
    });
  });

  it('TOGGLE_SERVERS add filtered to selected', () => {
    expect(
      reducer(
        {
          ...initialState,
          filteredServers: [server2, server3],
          selectedServers: [server1, server4],
        },
        TOGGLE_SERVERS(),
      ),
    ).toEqual({
      ...initialState,
      filteredServers: [server2, server3],
      selectedServers: [server1, server2, server3, server4],
    });
  });

  it('SET_TEMPLATE_NAME with released version', () => {
    const templates = [
      {
        Name: 'DUMMY',
        Released: ['1.0', '5.1', '2.2'],
        Snapshots: ['2.0', '6.1', '3.2'],
      },
    ];
    expect(
      reducer(
        {
          ...initialState,
          templates,
        },
        SET_TEMPLATE_NAME('DUMMY'),
      ),
    ).toEqual({
      ...initialState,
      templates,
      server: { ...initialState.server, TemplateName: 'DUMMY', TemplateVersion: '1.0' },
    });
  });

  it('SET_TEMPLATE_NAME with snapshot version', () => {
    const templates = [
      {
        Name: 'DUMMY',
        Released: [],
        Snapshots: ['2.0', '6.1', '3.2'],
      },
    ];
    expect(reducer({ ...initialState, templates }, SET_TEMPLATE_NAME('DUMMY'))).toEqual({
      ...initialState,
      templates,
      server: { ...initialState.server, TemplateName: 'DUMMY', TemplateVersion: '2.0' },
    });
  });

  it('SET_TEMPLATE_NAME without version', () => {
    const templates = [
      {
        Name: 'DUMMY',
        Released: [],
        Snapshots: [],
      },
    ];
    expect(
      reducer(
        {
          ...initialState,
          templates,
        },
        SET_TEMPLATE_NAME('DUMMY'),
      ),
    ).toEqual({
      ...initialState,
      templates,
      server: { ...initialState.server, TemplateName: 'DUMMY' },
    });
  });

  it('SET_TEMPLATE_VERSION', () => {
    expect(reducer(initialState, SET_TEMPLATE_VERSION('DUMMY'))).toEqual({
      ...initialState,
      server: { ...initialState.server, TemplateVersion: 'DUMMY' },
    });
  });

  it('SET_VM_SIZE', () => {
    expect(reducer(initialState, SET_VM_SIZE('medium'))).toEqual({
      ...initialState,
      server: { ...initialState.server, VMSize: 'medium' },
    });
  });

  it('SET_VM_ACTIVE', () => {
    expect(reducer(initialState, SET_VM_ACTIVE(false))).toEqual({
      ...initialState,
      server: { ...initialState.server, Active: false },
    });
  });

  it('RESET_SERVER', () => {
    expect(reducer({ ...initialState, server: mocks.server }, RESET_SERVER())).toEqual(
      initialState,
    );
  });
});
