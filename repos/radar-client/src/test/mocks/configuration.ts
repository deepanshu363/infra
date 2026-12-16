import { ConfigurationGroup, ConfigurationValue } from '../../redux/slices/configuration/types';

export const mock_configuration_values: ConfigurationValue[] = [
  {
    Key: 'mock key 1',
    Value: 'mock value 1',
    Description: 'mock description 1',
    Groups: ['mock group a'],
  },
  {
    Key: 'mock key 2',
    Value: 'mock value 2',
    Description: 'mock description 2',
    Groups: ['mock group a', 'mock group b'],
  },
];

export const mock_configuration_groups: ConfigurationGroup[] = [
  { Name: 'mock group a', Description: 'mock group a description' },
  { Name: 'mock group b', Description: 'mock group b description' },
];
