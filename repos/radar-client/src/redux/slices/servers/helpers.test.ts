import { describe, expect, it } from 'vitest';
import { sortTemplates, mapServer } from './helpers';

describe('servers helpers', () => {
  describe('sortTemplates', () => {
    it('should sort templates', () => {
      expect(
        sortTemplates([
          {
            Name: 'DUMMY',
            Released: ['1.2.3.4.5.6.7', '1.0', '2.0.1', '1.2.4', '1.2.2', '0', '5'],
            Snapshots: ['3', '4', '5'],
          },
          {
            Name: 'DUMMY',
            Released: ['b', 'a', 'c'],
            Snapshots: [],
          },
        ]),
      ).toEqual([
        {
          Name: 'DUMMY',
          Released: ['5', '2.0.1', '1.2.4', '1.2.3.4.5.6.7', '1.2.2', '1.0', '0'],
          Snapshots: ['5', '4', '3'],
        },
        {
          Name: 'DUMMY',
          Released: ['a', 'b', 'c'],
          Snapshots: [],
        },
      ]);
    });
  });
  describe('mapServer', () => {
    it('should create empty server', () => {
      expect(mapServer()).toEqual({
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
      });
    });
    it('should map existing server', () => {
      expect(
        mapServer({
          IP: null,
          Logs: null,
          ProductId: 123,
          ProductLongName: 'ProductLongName',
          ProductShortName: 'ProductShortName',
          ServerId: null,
          Status: null,
          TemplateName: null,
          TemplateVersion: null,
          Url: null,
          VMName: null,
          VMSize: null,
        } as any),
      ).toEqual({
        IP: '',
        Logs: [],
        ProductId: 123,
        ProductLongName: 'ProductLongName',
        ProductShortName: 'ProductShortName',
        ServerId: 0,
        Status: '',
        TemplateName: '',
        TemplateVersion: '',
        Url: '',
        VMName: '',
        VMSize: 'small',
      });
    });
  });
});
