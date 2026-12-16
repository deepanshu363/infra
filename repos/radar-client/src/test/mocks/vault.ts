import { Credential } from '../../redux/slices/vault/types';

export const mock_credentials: Credential[] = [
  {
    Access: 'link https://example.com/ test access 2',
    Available: true,
    Custom: false,
    Description: 'test_description_1',
    Id: 'test_id_1',
    Optional: true,
    Secret: null,
    Type: 'usernamePassword',
    Username: 'test_username_1',
  },
  {
    Access: null,
    Available: true,
    Custom: true,
    Description: 'test_description_2',
    Id: 'test_id_2',
    Optional: true,
    Secret: null,
    Type: 'usernamePassword',
    Username: 'test_username_2',
  },
  {
    Access: 'test access ',
    Available: false,
    Custom: false,
    Description: 'test_description_3',
    Id: 'test_id_3',
    Optional: false,
    Secret: null,
    Type: 'usernamePassword',
    Username: 'test_username_3',
  },
];
