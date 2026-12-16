import { versionSort } from '../../../utilities/versionSort';
import { Server, Template } from './types';

/**
 * Sort the list of VM templates by their version numbers
 *
 * @param templates The list of templates to sort
 * @returns A sorted list of templates
 */
export const sortTemplates = (templates: Template[]) =>
  templates.map(template => ({
    ...template,
    Snapshots: template.Snapshots.sort(versionSort(v => v)),
    Released: template.Released.sort(versionSort(v => v)),
  }));

/**
 * Sort the list of servers by the name of the product they belong to
 *
 * @param servers The list of servers to sort
 * @returns A sorted list of servers
 */
export const sortServers = (servers: Server[]) =>
  [...servers].sort((a, b) =>
    a.ProductLongName.localeCompare(b.ProductLongName, undefined, { sensitivity: 'base' }),
  );

export const mapServer = (server?: Server): Server => {
  if (!server) {
    return {
      Active: true,
      IP: '',
      Logs: [],
      ProductId: 0,
      ProductLongName: '',
      ProductShortName: '',
      ServerId: 0,
      Status: '',
      TemplateName: '',
      TemplateVersion: '',
      Url: '',
      VMName: '',
      VMSize: 'small',
    };
  } else {
    return {
      Active: server.Active,
      IP: server.IP || '',
      Logs: server.Logs || [],
      ProductId: server.ProductId,
      ProductLongName: server.ProductLongName,
      ProductShortName: server.ProductShortName,
      ServerId: server.ServerId || 0,
      Status: server.Status || '',
      TemplateName: server.TemplateName || '',
      TemplateVersion: server.TemplateVersion || '',
      Url: server.Url || '',
      VMName: server.VMName || '',
      VMSize: server.VMSize || 'small',
    };
  }
};
