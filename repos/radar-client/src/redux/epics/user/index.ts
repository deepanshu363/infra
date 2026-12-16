import { authenticationEpics } from './authenticationEpics';
import { fetchUsernameEpic } from './fetchUsernameEpic';
import { fetchUserPermissionsEpic } from './fetchUserPermissionsEpic';
import { loginEpic } from './loginEpic';
import { reauthenticateEpic } from './reauthenticateEpic';
import { reloadUserPermissionsEpics } from './reloadUserPermissionsEpics';

export const userEpics = [
  loginEpic,
  reauthenticateEpic,
  fetchUsernameEpic,
  fetchUserPermissionsEpic,
  ...authenticationEpics,
  ...reloadUserPermissionsEpics,
];
