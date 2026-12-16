import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import {
  ManageServerRequest,
  ProvisionServerRequest,
  Server,
  ServersState,
  Template,
} from './types';
import { mapServer, sortServers, sortTemplates } from './helpers';
import { VmSize } from '../launchpad/types';
import unionBy from 'lodash/unionBy';
import uniqBy from 'lodash/uniqBy';

export const initialState: ServersState = {
  // Whether the server for a product is being loaded
  fetchingServer: false,
  // Whether the list of all servers is being loaded
  fetchingServers: false,
  // Whether the list of templates is being loaded
  fetchingTemplates: false,
  // The error that occurred while loading
  // the server or the list of servers or templates
  error: '',
  // Whether the server provisioning form is being submitted
  // or a server action is being executed
  managing: false,
  // The object that backs the server provisioning form
  server: mapServer(),
  // The list of all servers
  servers: [],
  // The list of selected servers in admin server management
  selectedServers: [],
  // The list of filtered server in admin server management
  filteredServers: [],
  // The list of all templates
  templates: [],
};

export const slice = createSlice({
  name: 'servers',
  initialState,
  reducers: {
    FETCH_SERVER: (state, _: PayloadAction<number>) => {
      state.fetchingServer = true;
      state.error = '';
    },
    FETCH_SERVER_BY_PRODUCT: (state, _: PayloadAction<number>) => {
      state.fetchingServer = true;
      state.error = '';
    },
    FETCH_SERVER_FULFILLED: (state, action: PayloadAction<Server>) => {
      state.fetchingServer = false;
      state.server = mapServer(action.payload);
    },
    FETCH_SERVER_NOT_FOUND: state => {
      state.fetchingServer = false;
      state.server = mapServer();
    },
    FETCH_SERVER_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingServer = false;
      state.error = action.payload;
    },
    FETCH_SERVERS: state => {
      state.fetchingServers = true;
      state.error = '';
    },
    FETCH_SERVERS_FULFILLED: (state, action: PayloadAction<Server[]>) => {
      state.fetchingServers = false;
      state.servers = action.payload;
    },
    FETCH_SERVERS_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingServers = false;
      state.error = action.payload;
    },
    FETCH_TEMPLATES: state => {
      state.fetchingTemplates = true;
      state.error = '';
    },
    FETCH_TEMPLATES_FULFILLED: (state, action: PayloadAction<Template[]>) => {
      state.fetchingTemplates = false;
      state.templates = sortTemplates(action.payload);
    },
    FETCH_TEMPLATES_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingTemplates = false;
      state.error = action.payload;
    },
    DESTROY_SERVER: (state, _: PayloadAction<ManageServerRequest>) => {
      state.managing = true;
    },
    DESTROY_SERVER_FULFILLED: state => {
      state.managing = false;
      state.selectedServers = [];
    },
    DESTROY_SERVER_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DESTROY_SERVERS: state => {
      state.managing = true;
    },
    DESTROY_SERVERS_FULFILLED: state => {
      state.managing = false;
      state.selectedServers = [];
    },
    DESTROY_SERVERS_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    REBOOT_SERVER: (state, _: PayloadAction<ManageServerRequest>) => {
      state.managing = true;
    },
    REBOOT_SERVER_FULFILLED: state => {
      state.managing = false;
      state.selectedServers = [];
    },
    REBOOT_SERVER_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    REBOOT_SERVERS: state => {
      state.managing = true;
    },
    REBOOT_SERVERS_FULFILLED: state => {
      state.managing = false;
      state.selectedServers = [];
    },
    REBOOT_SERVERS_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    RECONFIGURE_SERVER: (state, _: PayloadAction<ManageServerRequest>) => {
      state.managing = true;
    },
    RECONFIGURE_SERVER_FULFILLED: state => {
      state.managing = false;
      state.selectedServers = [];
    },
    RECONFIGURE_SERVER_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    RECONFIGURE_SERVERS: state => {
      state.managing = true;
    },
    RECONFIGURE_SERVERS_FULFILLED: state => {
      state.managing = false;
      state.selectedServers = [];
    },
    RECONFIGURE_SERVERS_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    PROVISION_SERVER: (state, _: PayloadAction<ProvisionServerRequest>) => {
      state.managing = true;
    },
    PROVISION_SERVER_FULFILLED: state => {
      state.managing = false;
      state.selectedServers = [];
    },
    PROVISION_SERVER_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    PROVISION_SERVERS: state => {
      state.managing = true;
    },
    PROVISION_SERVERS_FULFILLED: state => {
      state.managing = false;
      state.selectedServers = [];
    },
    PROVISION_SERVERS_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    SET_FILTERED_SERVERS: (state, action: PayloadAction<Server[]>) => {
      state.filteredServers = action.payload;
    },
    TOGGLE_SERVER: (state, action: PayloadAction<Server>) => {
      const isSelected = !!state.selectedServers.find(s => s.ServerId === action.payload.ServerId);
      if (isSelected) {
        state.selectedServers = state.selectedServers.filter(
          s => s.ServerId !== action.payload.ServerId,
        );
      } else {
        state.selectedServers.push(action.payload);
      }
      state.selectedServers = sortServers(state.selectedServers);
    },
    TOGGLE_SERVERS: state => {
      const filtered = state.filteredServers.map(f => f.ServerId);
      const selected = state.selectedServers.map(f => f.ServerId);
      // are all filtered servers in the list of selected servers?
      if (filtered.every(f => selected.indexOf(f) > -1)) {
        // remove filtered from selected
        state.selectedServers = sortServers(
          state.selectedServers.filter(s => filtered.indexOf(s.ServerId) === -1),
        );
      } else {
        // add filtered to selected
        state.selectedServers = sortServers(
          uniqBy(
            unionBy(state.selectedServers, state.filteredServers, s => s.ServerId),
            s => s.ServerId,
          ),
        );
      }
    },
    SET_TEMPLATE_NAME: (state, action: PayloadAction<string>) => {
      const template = state.templates.find(t => t.Name == action.payload)!;
      state.server.TemplateName = template.Name;
      if (template.Released.length) {
        state.server.TemplateVersion = template.Released[0];
      } else if (template.Snapshots.length) {
        state.server.TemplateVersion = template.Snapshots[0];
      } else {
        state.server.TemplateVersion = '';
      }
    },
    SET_TEMPLATE_VERSION: (state, action: PayloadAction<string>) => {
      state.server.TemplateVersion = action.payload;
    },
    SET_VM_SIZE: (state, action: PayloadAction<VmSize>) => {
      state.server.VMSize = action.payload;
    },
    SET_VM_ACTIVE: (state, action: PayloadAction<boolean>) => {
      state.server.Active = action.payload;
    },
    RESET_SERVER: state => {
      state.server = mapServer();
    },
  },
});

export const {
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
  SET_FILTERED_SERVERS,
  TOGGLE_SERVER,
  TOGGLE_SERVERS,
  SET_TEMPLATE_NAME,
  SET_TEMPLATE_VERSION,
  SET_VM_SIZE,
  SET_VM_ACTIVE,
  RESET_SERVER,
} = slice.actions;

export default slice.reducer;
