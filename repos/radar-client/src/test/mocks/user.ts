import { FetchUsernameResponse, UserPermissions } from '../../redux/slices/user/types';

export const mock_username: FetchUsernameResponse = {
  Username: 'MOCK_USERNAME',
};

export const mock_permissions: UserPermissions = {
  global: [],
  productGroups: [],
  isRoot: true,
};
