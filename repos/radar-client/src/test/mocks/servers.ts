import { Script } from '../../redux/slices/scripts/types';
import { Server, Template } from '../../redux/slices/servers/types';

export const mock_servers_data: Server[] = [
  {
    Active: true,
    IP: '10.0.0.1',
    Logs: [
      {
        Message: 'test server log message 1',
        Operation: 'test server log operation 1',
        Timestamp: '2020-02-02T00:00:00Z',
        Type: 'Info',
      },
      {
        Message: 'test server log message 2',
        Operation: 'test server log operation 2',
        Timestamp: '2020-02-02T00:00:00Z',
        Type: 'Warn',
      },
      {
        Message: 'test server log message 3',
        Operation: 'test server log operation 3',
        Timestamp: '2020-02-02T00:00:00Z',
        Type: 'Error',
      },
    ],
    ProductId: 1,
    ProductLongName: 'test product 1',
    ProductShortName: 'test_product_1',
    ServerId: 1,
    Status: 'Ready',
    TemplateName: 'test template name 1',
    TemplateVersion: 'test template version 1',
    Url: 'http://jenkins.example.com/1/',
    VMName: 'test vm name 1',
    VMSize: 'small',
  },
  {
    Active: true,
    IP: '10.0.0.2',
    Logs: [],
    ProductId: 2,
    ProductLongName: 'test product 2',
    ProductShortName: 'test_product_2',
    ServerId: 2,
    Status: 'Error',
    TemplateName: 'test template name 2',
    TemplateVersion: 'test template version 2',
    Url: 'http://jenkins.example.com/2/',
    VMName: 'test vm name 2',
    VMSize: 'medium',
  },
];

export const mock_scripts: Script[] = [
  {
    Name: 'test script 1',
    Parameters: [],
  },
  {
    Name: 'test script 2',
    Parameters: ['test parameter 1', 'test parameter 2'],
  },
];

export const mock_templates: Template[] = [
  {
    Name: 'test template name 1',
    Released: ['test template version 1'],
    Snapshots: ['test template version 2'],
  },
  {
    Name: 'test template name 2',
    Released: ['test template version 1'],
    Snapshots: ['test template version 2'],
  },
];
