import { BuildsResponse } from '../../redux/slices/builds/types';

export const mock_builds: BuildsResponse = {
  Builds: new Array(15).fill(0).map((_, index) => ({
    Number: index + 1,
    Branch: 'master',
    ComponentName: 'test component 1',
    ComponentVersion: index % 2 ? '1.0.0' : '2.0.0',
    Created: '2020-02-' + String(index + 1).padStart(2, '0'),
    User: 'user ' + (index + 1),
    Milestone: index % 3 ? 'PASSED' : 'FAILED',
  })),
  Columns: [
    {
      Name: 'Number',
      Type: 'Int32',
      DefaultSortColumn: true,
    },
    {
      Name: 'Branch',
      Type: 'String',
      DefaultSortColumn: true,
    },
    {
      Name: 'ComponentName',
      Type: 'String',
      DefaultSortColumn: false,
    },
    {
      Name: 'ComponentVersion',
      Type: 'String',
      DefaultSortColumn: false,
    },
    {
      Name: 'Created',
      Type: 'DateTime',
      DefaultSortColumn: false,
    },
    {
      Name: 'User',
      Type: 'String',
      DefaultSortColumn: false,
    },
    {
      Name: 'Milestone',
      Type: 'String',
      DefaultSortColumn: false,
    },
  ],
  Count: 100,
};
