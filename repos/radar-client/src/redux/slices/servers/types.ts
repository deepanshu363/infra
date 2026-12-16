import { VmSize } from '../launchpad/types';

export type ProvisionServerRequest = {
  ProductId: number;
};

export type ManageServerRequest = {
  ServerId: number;
};

export type Log = {
  Type: string;
  Operation: string;
  Timestamp: string;
  Message: string;
};

export type Server = {
  Active: boolean;
  IP: string;
  Logs: Log[];
  ProductId: number;
  ProductLongName: string;
  ProductShortName: string;
  ServerId: number;
  Status: string;
  TemplateName: string;
  TemplateVersion: string;
  Url: string;
  VMName: string;
  VMSize: VmSize;
};

export type Template = {
  Name: string;
  Released: string[];
  Snapshots: string[];
};

export type ServersState = {
  managing: boolean;
  fetchingTemplates: boolean;
  fetchingServer: boolean;
  fetchingServers: boolean;
  error: string;
  server: Server;
  servers: Server[];
  selectedServers: Server[];
  filteredServers: Server[];
  templates: Template[];
};
